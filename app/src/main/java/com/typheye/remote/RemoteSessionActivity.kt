package com.typheye.remote

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.app.Dialog
import android.app.KeyguardManager
import android.app.PictureInPictureUiState
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.addCallback
import com.typheye.remote.ui.session.SessionPictureInPicture
import kotlinx.coroutines.flow.combine
import java.lang.ref.WeakReference
import android.os.Bundle
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.typheye.remote.data.RemoteHostRepository
import com.typheye.remote.data.RemoteSettingsRepository
import com.typheye.remote.data.RdpHost
import com.typheye.remote.ui.session.RdpSessionViewModel
import com.typheye.remote.ui.session.SessionStatusOverlay
import com.typheye.remote.rdp.RdpState
import com.typheye.wgpro.ui.widget.WGProTheme
import com.typheye.remote.ui.session.SessionScreen
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder
import com.typheye.wgpro.ui.widget.WGProHint
import com.typheye.wgpro.utils.SystemBars
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RemoteSessionActivity : AppCompatActivity() {
    private val session: RdpSessionViewModel by viewModels { RdpSessionViewModel.Factory }
    private var host by mutableStateOf<RdpHost?>(null)
    private val settings by lazy { RemoteSettingsRepository(applicationContext) }
    private var compactWindow by mutableStateOf(false)
    private var exitDialog: Dialog? = null
    private var pipFailureDialog: Dialog? = null
    private var openingSystemSettings = false
    private var hasEnteredPictureInPicture = false
    private var pendingExpand = false
    private var pendingHostId: String? = null
    private var retriedExpand = false
    private var fullWindowWidth = 0
    private var fullWindowHeight = 0
    private var lastDesktopDimensions = 16 to 9

    companion object {
        private var current = WeakReference<RemoteSessionActivity>(null)

        fun open(context: Context, id: String) {
            current.get()?.let { activity ->
                if (!activity.isFinishing && (activity.compactWindow ||
                        (Build.VERSION.SDK_INT >= 26 && activity.isInPictureInPictureMode))) {
                    // 进入动画中系统可能连 onNewIntent 都不派发，先在现有宿主登记请求。
                    activity.pendingExpand = true
                    activity.pendingHostId = id
                }
            }
            context.startActivity(Intent(context, RemoteSessionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(RemoteDeviceActions.EXTRA_HOST_ID, id))
        }

        fun closeForHost(id: String) {
            current.get()?.takeIf { it.intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID) == id }
                ?.finish()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        compactWindow = Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode
        hasEnteredPictureInPicture = compactWindow
        session.setCompactWindow(compactWindow)
        onBackPressedDispatcher.addCallback(this) { requestLeave() }
        restoreSessionWindow()
        // 在读取 Keystore / 加密资料前绘制首屏，转场期间也有准备状态和取消出口。
        setContent {
            WGProTheme {
                val config by settings.settings.collectAsState()
                val current = host
                if (current == null) {
                    SessionStatusOverlay(RdpState.Idle, {})
                } else {
                    SessionScreen(current, config.sessionOrientation, config.keepScreenOn, config.quickPaste,
                        config.showMouseButton, config.showKeyboardButton,
                        settings::setShowMouseButton, settings::setShowKeyboardButton, session, compactWindow, ::requestLeave)
                }
            }
        }
        if (!RemoteDevices.supported()) {
            WGProHint.showError(this, "远程桌面", "远程桌面需要 Android 8.0 或更高版本的 ARM64 设备。") { finish() }
            return
        }
        RemoteDevices.resetStaleOnce(this)
        // 凭据仅在内存和加密存储中流转，不写入 Intent 或实例状态。
        lifecycleScope.launch {
            try {
                session.currentHost?.let { showSession(it); return@launch }
                val id = intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID) ?: error("未选择远程电脑")
                val current = withContext(Dispatchers.IO) { RemoteHostRepository(applicationContext).get(id) }
                    ?: error("连接资料不存在，请重新添加")
                if (current.password.isEmpty()) requestPassword(current) else showSession(current)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                WGProHint.showError(this@RemoteSessionActivity, "无法打开远程桌面", e.message ?: "无法读取连接资料") { finish() }
            }
        }
        window.decorView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updatePictureInPictureParams()
            expandAfterEntryIfNeeded()
        }
        lifecycleScope.launch {
            // 位图只在实际桌面尺寸改变时替换；逐帧更新另走 frameTick，不会每帧调用系统接口。
            combine(session.state, settings.settings, session.bitmap) { _, _, _ -> Unit }.collect {
                updatePictureInPictureParams()
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                session.certificate.collectLatest { challenge ->
                    if (challenge == null || challenge.resolved) return@collectLatest
                    val dialog = WGProAlertDialogBuilder(this@RemoteSessionActivity)
                        .setTitle(if (challenge.changed) "远程电脑证书已变化" else "确认远程电脑证书")
                        .setMessage("请核对电脑证书指纹，确认是你要连接的电脑。\n${challenge.endpoint}\n\n${challenge.fingerprint}")
                        .setNegativeButton("取消") { _, _ -> challenge.answer(false) }
                        .setPositiveButton("信任并连接") { _, _ -> challenge.answer(true) }
                        .create()
                    dialog.setOnDismissListener { challenge.answer(false) }
                    try {
                        dialog.show()
                        awaitCancellation()
                    } finally {
                        challenge.answer(false)
                        dialog.dismiss()
                    }
                }
            }
        }
    }
    private fun requestPassword(current: RdpHost) {
        val field = TextInputEditText(this).apply { isSaveEnabled = false; if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val layout = TextInputLayout(this).apply { hint = "密码"; endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE; addView(field) }
        val dialog = WGProAlertDialogBuilder(this).setTitle("登录凭据").setMessage(current.displayName)
            .setView(layout).setNegativeButton("取消") { _, _ -> finish() }
            .setPositiveButton("连接") { _, _ -> showSession(current.copy(password = field.text.toString())) }.create()
        dialog.setOnCancelListener { finish() }
        dialog.show()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    private fun showSession(current: RdpHost) {
        host = current
    }

    // 返回前台时 Compose 通常仍在，不会再次执行首次组合的窗口副作用。
    // 窗口重新获得焦点（含关闭弹窗）及配置变化后，都通过公共入口恢复沉浸布局。
    private fun restoreSessionWindow() {
        if (!isFinishing && !isDestroyed && !compactWindow) SystemBars.setSessionImmersive(this, true)
    }

    override fun onResume() {
        super.onResume()
        openingSystemSettings = false
        if (Build.VERSION.SDK_INT < 26 || !isInPictureInPictureMode) applyCompactWindow(false)
        restoreSessionWindow()
        updatePictureInPictureParams()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) restoreSessionWindow()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        restoreSessionWindow()
    }

    /** 独立任务内复用同一台电脑；换电脑时仅重建远程任务，不清除主界面。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val id = intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID)
        if (id == this.intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID)) {
            setIntent(intent)
            // 系统可能忽略「正在进入 PiP」期间的展开请求；等小窗实际布局完成补发一次。
            if (compactWindow && !retriedExpand) pendingExpand = true
            return
        }
        session.closeSession()
        startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    private fun requestLeave() {
        if (session.state.value !is RdpState.Connected) {
            finish()
        } else if (settings.settings.value.pictureInPicture) {
            enterSessionPictureInPicture(showFailure = true)
        } else if (exitDialog?.isShowing != true) {
            exitDialog = WGProAlertDialogBuilder(this)
                .setTitle("退出远程桌面")
                .setMessage("退出后将断开与这台电脑的连接。")
                .setNegativeButton("取消", null)
                .setPositiveButton("退出") { _, _ -> finish() }.create().also { it.show() }
        }
    }

    private fun canEnterPictureInPicture() = !isFinishing && !openingSystemSettings &&
        settings.settings.value.pictureInPicture && session.state.value is RdpState.Connected

    private fun updatePictureInPictureParams() {
        if (Build.VERSION.SDK_INT < 26) return
        val fullWindow = !isInPictureInPictureMode && !compactWindow
        val decor = window.decorView
        if (fullWindow && decor.width > 0 && decor.height > 0) {
            fullWindowWidth = decor.width
            fullWindowHeight = decor.height
        }
        val (width, height) = desktopDimensions()
        runCatching {
            setPictureInPictureParams(SessionPictureInPicture.parameters(this,
                width, height, canEnterPictureInPicture() && SessionPictureInPicture.available(this),
                includeSourceRect = fullWindow))
        }
    }

    /** 实际帧比连接时记录的尺寸更可靠：服务器可能在连接后才完成旋转/分辨率协商。 */
    private fun desktopDimensions(): Pair<Int, Int> {
        val frame = session.bitmap.value
        val connected = session.state.value as? RdpState.Connected
        if (frame != null && !frame.isRecycled) {
            lastDesktopDimensions = frame.width to frame.height
        } else if (connected != null && connected.width > 0 && connected.height > 0) {
            lastDesktopDimensions = connected.width to connected.height
        }
        return lastDesktopDimensions
    }

    private fun expandAfterEntryIfNeeded() {
        if (!pendingExpand || retriedExpand || isFinishing || Build.VERSION.SDK_INT < 26 ||
            !isInPictureInPictureMode) return
        val decor = window.decorView
        if (decor.width >= fullWindowWidth || decor.height >= fullWindowHeight) return
        pendingExpand = false
        retriedExpand = true
        val id = pendingHostId ?: intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID)
        pendingHostId = null
        decor.post {
            if (!isFinishing && !isDestroyed && isInPictureInPictureMode) {
                startActivity(Intent(this, RemoteSessionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    .putExtra(RemoteDeviceActions.EXTRA_HOST_ID, id))
            }
        }
    }

    private fun applyCompactWindow(compact: Boolean) {
        session.setCompactWindow(compact)
        compactWindow = compact
        if (compact) {
            exitDialog?.dismiss()
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            getSystemService(InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        }
    }

    private fun enterSessionPictureInPicture(showFailure: Boolean): Boolean {
        if (!canEnterPictureInPicture()) return false
        if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode) return true
        val (width, height) = desktopDimensions()
        val entered = if (SessionPictureInPicture.available(this) && Build.VERSION.SDK_INT >= 26) {
            applyCompactWindow(true)
            runCatching {
                enterPictureInPictureMode(SessionPictureInPicture.parameters(this,
                    width, height, autoEnter = true))
            }.getOrDefault(false)
        } else false
        if (!entered) {
            applyCompactWindow(false)
            if (showFailure && pipFailureDialog?.isShowing != true) {
                pipFailureDialog = WGProAlertDialogBuilder(this).setTitle("无法进入画中画")
                    .setMessage("请确认系统允许腕管 Pro 使用画中画。当前远程连接仍然保留。")
                    .setNegativeButton("留在会话", null)
                    .setPositiveButton("系统设置") { _, _ ->
                        openingSystemSettings = true
                        updatePictureInPictureParams()
                        runCatching {
                            startActivity(Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",
                                Uri.parse("package:$packageName")))
                        }.onFailure {
                            openingSystemSettings = false
                            WGProHint.showError(this, "无法打开设置", "当前系统不提供画中画设置入口。")
                        }
                    }.create().also { it.show() }
            }
        }
        return entered
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canEnterPictureInPicture()) enterSessionPictureInPicture(showFailure = false)
    }

    override fun onPictureInPictureModeChanged(inPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(inPictureInPictureMode, newConfig)
        hasEnteredPictureInPicture = inPictureInPictureMode
        applyCompactWindow(inPictureInPictureMode)
        if (!inPictureInPictureMode) {
            pendingExpand = false
            pendingHostId = null
            retriedExpand = false
            restoreSessionWindow()
            updatePictureInPictureParams()
        } else {
            window.decorView.post { expandAfterEntryIfNeeded() }
        }
    }

    override fun onPictureInPictureUiStateChanged(pipState: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(pipState)
        if (Build.VERSION.SDK_INT >= 35 && pipState.isTransitioningToPip) applyCompactWindow(true)
    }

    override fun onStop() {
        super.onStop()
        // 可见画中画处于 STARTED，系统关闭小窗后才 STOP。
        // 锁屏/息屏暂时隐藏小窗时保留连接；展开时 mode 已恢复，不走关闭分支。
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive != false
        if (hasEnteredPictureInPicture && !isChangingConfigurations && !locked && interactive) finish()
    }

    override fun onDestroy() {
        if (current.get() === this) current.clear()
        exitDialog?.dismiss()
        pipFailureDialog?.dismiss()
        if (isFinishing) {
            session.closeSession()
        }
        super.onDestroy()
    }
}
