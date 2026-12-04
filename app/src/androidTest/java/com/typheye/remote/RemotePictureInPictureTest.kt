package com.typheye.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.app.AppOpsManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.remote.data.RdpHost
import com.typheye.remote.rdp.RdpSession
import com.typheye.remote.rdp.RdpState
import com.typheye.remote.rdp.RdpSurfaceView
import com.typheye.remote.ui.session.RdpSessionViewModel
import com.typheye.remote.ui.session.SessionPictureInPicture
import com.typheye.wgpro.ui.main.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 用内存桌面帧验证真实系统画中画；不绕过正式入口，也不依赖 x86 不支持的 ARM64 JNI。 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class RemotePictureInPictureTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun field(target: Any, name: String): Any? = target.javaClass.getDeclaredField(name)
        .apply { isAccessible = true }.get(target)
    private fun assign(target: Any, name: String, value: Any?) = target.javaClass.getDeclaredField(name)
        .apply { isAccessible = true }.set(target, value)
    private fun main(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(
        instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    private fun await(message: String, condition: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + 8000
        while (SystemClock.uptimeMillis() < until) {
            var ready = false
            main { ready = condition() }
            if (ready) return
            SystemClock.sleep(80)
        }
        fail(message)
    }

    private class Fixture(val activity: RemoteSessionActivity, val model: RdpSessionViewModel,
                          val nativeSession: RdpSession, val host: RdpHost)

    private fun withSession(enabled: Boolean, block: (Fixture) -> Unit) {
        val application = context.applicationContext as Application
        val prefs = context.getSharedPreferences("remote_settings", 0)
        val original = prefs.getBoolean("picture_in_picture", false)
        val existed = prefs.contains("picture_in_picture")
        val abi = Build.SUPPORTED_ABIS[0]
        val fixtures = mutableListOf<Fixture>()
        val callback = object : Application.ActivityLifecycleCallbacks {
            @Suppress("UNCHECKED_CAST")
            override fun onActivityPreCreated(activity: Activity, state: Bundle?) {
                if (activity !is RemoteSessionActivity) return
                // 仅测试进程内注入已建立状态；startedHostId 避免连接/加载任何 native 库。
                val model = ViewModelProvider(activity, RdpSessionViewModel.Factory)[RdpSessionViewModel::class.java]
                val host = RdpHost(id = activity.intent.getStringExtra(RemoteDeviceActions.EXTRA_HOST_ID)
                    ?: "pip-instrumentation", name = "画中画测试", address = "example.com")
                assign(model, "lastHost", host)
                assign(model, "startedHostId", host.id)
                val native = field(model, "session") as RdpSession
                val bitmap = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.rgb(24, 45, 70))
                val paint = Paint().apply { color = Color.rgb(80, 190, 210); textSize = 90f }
                canvas.drawRect(40f, 40f, 220f, 220f, paint)
                canvas.drawRect(1380f, 680f, 1560f, 860f, paint)
                canvas.drawText("Remote desktop", 400f, 480f, paint)
                (field(native, "_bitmap") as MutableStateFlow<Bitmap?>).value = bitmap
                RemoteDevices.claimSession(model) { model.closeSession() }
                (field(native, "_state") as MutableStateFlow<RdpState>).value = RdpState.Connected(1600, 900)
                RemoteDevices.update(context, host.id, true, model)
                fixtures += Fixture(activity, model, native, host)
            }
            override fun onActivityCreated(a: Activity, state: Bundle?) = Unit
            override fun onActivityStarted(a: Activity) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        }
        try {
            main {
                Build.SUPPORTED_ABIS[0] = "arm64-v8a"
                prefs.edit().putBoolean("picture_in_picture", enabled).commit()
                application.registerActivityLifecycleCallbacks(callback)
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                main {
                    context.startActivity(Intent(context, RemoteSessionActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(RemoteDeviceActions.EXTRA_HOST_ID, "pip-instrumentation"))
                }
                await("会话应进入前台") { fixtures.lastOrNull()?.activity?.hasWindowFocus() == true }
                val fixture = fixtures.last()
                await("应显示桌面帧") { surface(fixture.activity.window.decorView) != null }
                SystemClock.sleep(800)
                try { block(fixture) } finally {
                    main { fixtures.forEach { if (!it.activity.isDestroyed) it.activity.finish() } }
                    await("清理测试会话") { fixtures.all { it.activity.isDestroyed } }
                }
            }
        } finally {
            main {
                fixtures.forEach { if (!it.activity.isDestroyed) it.activity.finish() }
                application.unregisterActivityLifecycleCallbacks(callback)
                Build.SUPPORTED_ABIS[0] = abi
                prefs.edit().apply {
                    if (existed) putBoolean("picture_in_picture", original) else remove("picture_in_picture")
                }.commit()
            }
        }
    }

    private fun surface(root: View): RdpSurfaceView? {
        if (root is RdpSurfaceView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) surface(root.getChildAt(i))?.let { return it }
        return null
    }

    private fun capture(label: String) {
        if (InstrumentationRegistry.getArguments().getString("capturePipScreenshots") != "true") return
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(context.getExternalFilesDir(null), "$label.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }

    @Test fun backMinimizes_withoutDisconnectOrRemoteResize_andReopeningReusesActivity() = withSession(true) { fixture ->
        var width = 0
        var height = 0
        var fullWidth = 0
        var fullHeight = 0
        main {
            fullWidth = fixture.activity.window.decorView.width
            fullHeight = fixture.activity.window.decorView.height
            width = field(fixture.model, "lastWidth") as Int
            height = field(fixture.model, "lastHeight") as Int
            fixture.activity.onBackPressedDispatcher.onBackPressed()
        }
        await("返回应进入系统画中画") { fixture.activity.isInPictureInPictureMode }
        await("小窗布局应完成") { fixture.activity.window.decorView.width < fullWidth }
        SystemClock.sleep(1000)
        main {
            assertTrue(RemoteDevices.isConnected(fixture.host.id))
            assertTrue(fixture.model.state.value is RdpState.Connected)
            assertEquals(width, field(fixture.model, "lastWidth"))
            assertEquals(height, field(fixture.model, "lastHeight"))
            assertTrue(surface(fixture.activity.window.decorView)?.fitOnly == true)
            assertNull("开启画中画不弹退出确认", field(fixture.activity, "exitDialog"))
        }
        capture("remote-pip-back")
        main {
            RemoteSessionActivity.open(context, fixture.host.id)
        }
        await("再次进入应展开原会话") {
            !fixture.activity.isInPictureInPictureMode && fixture.activity.hasWindowFocus() &&
                fixture.activity.window.decorView.width == fullWidth &&
                fixture.activity.window.decorView.height == fullHeight
        }
        SystemClock.sleep(600)
        main {
            assertFalse(fixture.activity.isDestroyed)
            assertSame(fixture.model, ViewModelProvider(fixture.activity, RdpSessionViewModel.Factory)[RdpSessionViewModel::class.java])
            assertTrue(RemoteDevices.isConnected(fixture.host.id))
        }
        await("展开后恢复交互") { surface(fixture.activity.window.decorView)?.fitOnly == false }
        capture("remote-pip-expanded")
    }

    @Test fun disabledBack_keepsConfirmation_untilExplicitExit() = withSession(false) { fixture ->
        main { fixture.activity.onBackPressedDispatcher.onBackPressed() }
        await("默认关闭时应保留退出确认") { (field(fixture.activity, "exitDialog") as? Dialog)?.isShowing == true }
        main {
            assertFalse(fixture.activity.isInPictureInPictureMode)
            assertTrue(RemoteDevices.isConnected(fixture.host.id))
            (field(fixture.activity, "exitDialog") as Dialog).cancel()
        }
        main { fixture.activity.finish() }
        await("真正退出后应断开") { !RemoteDevices.isConnected(fixture.host.id) }
    }

    @Suppress("UNCHECKED_CAST")
    @Test fun homeEntersPictureInPicture_andSystemCloseReleasesConnection() = withSession(true) { fixture ->
        main {
            (field(fixture.nativeSession, "_state") as MutableStateFlow<RdpState>).value =
                RdpState.Connected(900, 1600)
        }
        instrumentation.waitForIdleSync()
        assertTrue(instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))
        await("Home 应进入画中画") { fixture.activity.isInPictureInPictureMode }
        await("Home 自动进入也应取实际横屏帧的比例") {
            val decor = fixture.activity.window.decorView
            decor.width > decor.height &&
                kotlin.math.abs(decor.width.toDouble() / decor.height - 16.0 / 9.0) < 0.05
        }
        SystemClock.sleep(1500)
        capture("remote-pip-home")
        // 打开系统小窗菜单，使用系统自己的关闭按钮验证实际生命周期。
        var x = 0
        var y = 0
        main {
            val decor = fixture.activity.window.decorView
            val location = IntArray(2)
            decor.getLocationOnScreen(location)
            x = location[0] + decor.width / 2
            y = location[1] + decor.height / 2
        }
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("input tap $x $y"))
            .use { it.readBytes() }
        SystemClock.sleep(300)
        capture("remote-pip-menu")
        val until = SystemClock.uptimeMillis() + 5000
        var clicked = false
        while (!clicked && SystemClock.uptimeMillis() < until) {
            for (window in instrumentation.uiAutomation.windows) {
                val node = findClose(window.root) ?: continue
                clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) break
            }
            if (!clicked) SystemClock.sleep(100)
        }
        assertTrue("应找到系统画中画关闭按钮", clicked)
        await("关闭小窗后必须释放连接") { !RemoteDevices.isConnected(fixture.host.id) }
    }

    private fun findClose(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.contentDescription?.toString() in listOf("Close", "关闭", "关闭窗口")) return node
        for (i in 0 until node.childCount) findClose(node.getChild(i))?.let { return it }
        return null
    }

    @Test fun deniedPictureInPicture_keepsSessionAndOffersSettings() = withSession(true) { fixture ->
        val ops = context.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val oldMode = ops.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
            android.os.Process.myUid(), context.packageName)
        try {
            shell("appops set ${context.packageName} PICTURE_IN_PICTURE deny")
            main { fixture.activity.onBackPressedDispatcher.onBackPressed() }
            await("系统拒绝时应提供处理入口") {
                (field(fixture.activity, "pipFailureDialog") as? Dialog)?.isShowing == true
            }
            main {
                assertFalse(fixture.activity.isInPictureInPictureMode)
                assertFalse(fixture.activity.isFinishing)
                assertTrue(RemoteDevices.isConnected(fixture.host.id))
            }
        } finally {
            val mode = when (oldMode) {
                AppOpsManager.MODE_ALLOWED -> "allow"
                AppOpsManager.MODE_IGNORED -> "ignore"
                AppOpsManager.MODE_ERRORED -> "deny"
                else -> "default"
            }
            shell("appops set ${context.packageName} PICTURE_IN_PICTURE $mode")
        }
    }

    @Suppress("UNCHECKED_CAST")
    @Test fun disconnectedPictureInPicture_updatesStatus_andDoesNotReenterOnBack() = withSession(true) { fixture ->
        main { fixture.activity.onBackPressedDispatcher.onBackPressed() }
        await("进入画中画") { fixture.activity.isInPictureInPictureMode }
        main {
            (field(fixture.nativeSession, "_state") as MutableStateFlow<RdpState>).value =
                RdpState.Disconnected(fixture.host.endpoint, "test disconnect")
        }
        await("小窗断线后设备状态应立即断开") { !RemoteDevices.isConnected(fixture.host.id) }
        main {
            RemoteSessionActivity.open(context, fixture.host.id)
        }
        await("断线会话仍可展开") { !fixture.activity.isInPictureInPictureMode && fixture.activity.hasWindowFocus() }
        main { fixture.activity.onBackPressedDispatcher.onBackPressed() }
        await("已断开页面直接退出，不再次进入小窗") { fixture.activity.isDestroyed }
    }

    @Test fun desktopAspectRatio_staysWithinSystemLimits() {
        assertEquals(16.0 / 9.0, SessionPictureInPicture.aspectRatio(1920, 1080).toDouble(), 0.001)
        assertTrue(SessionPictureInPicture.aspectRatio(10000, 100).toDouble() <= 2.39)
        assertTrue(SessionPictureInPicture.aspectRatio(100, 10000).toDouble() >= 1.0 / 2.39)
    }

    @Suppress("UNCHECKED_CAST")
    @Test fun actualFrameOverridesStaleOrientation_andPipTracksDesktopResize() = withSession(true) { fixture ->
        main {
            // 真实桌面已横屏，但连接状态还保留首连时的竖屏尺寸。
            (field(fixture.nativeSession, "_state") as MutableStateFlow<RdpState>).value =
                RdpState.Connected(900, 1600)
            fixture.activity.onBackPressedDispatcher.onBackPressed()
        }
        await("进入画中画") { fixture.activity.isInPictureInPictureMode }
        await("横屏桌面必须使用横向小窗，不能沿用竖屏连接状态") {
            val decor = fixture.activity.window.decorView
            decor.width > decor.height &&
                kotlin.math.abs(decor.width.toDouble() / decor.height - 16.0 / 9.0) < 0.05
        }
        SystemClock.sleep(1000)
        capture("remote-pip-stale-portrait-fixed")
        main {
            // PiP 中只收到新帧尺寸也要更新比例，不能依赖 Connected 再次发出。
            (field(fixture.nativeSession, "_bitmap") as MutableStateFlow<Bitmap?>).value =
                Bitmap.createBitmap(900, 1600, Bitmap.Config.ARGB_8888)
        }
        await("实际竖屏桌面应切换为竖向小窗") {
            val decor = fixture.activity.window.decorView
            decor.height > decor.width &&
                kotlin.math.abs(decor.width.toDouble() / decor.height - 9.0 / 16.0) < 0.05
        }
        main {
            (field(fixture.nativeSession, "_bitmap") as MutableStateFlow<Bitmap?>).value =
                Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        }
        await("画中画内再次横屏也应更新窗口") {
            val decor = fixture.activity.window.decorView
            decor.width > decor.height &&
                kotlin.math.abs(decor.width.toDouble() / decor.height - 16.0 / 9.0) < 0.05
        }
        main { assertTrue(RemoteDevices.isConnected(fixture.host.id)) }
    }

    @Test fun graphicsResize_updatesConnectedDimensions_withoutLoadingNativeEngine() = withSession(true) { fixture ->
        main {
            val resize = RdpSession::class.java.getDeclaredMethod("onGraphicsResize",
                Long::class.javaPrimitiveType, Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType, Int::class.javaPrimitiveType).apply { isAccessible = true }
            // 只调用位图/状态更新分支，返回前清除假实例号，清理时不调用 JNI。
            try {
                assign(fixture.nativeSession, "instance", 7L)
                resize.invoke(fixture.nativeSession, 7L, 1280, 720, 32)
                assertEquals(RdpState.Connected(1280, 720), fixture.model.state.value)
                assertEquals(1280, fixture.model.bitmap.value!!.width)
                assertEquals(720, fixture.model.bitmap.value!!.height)
                resize.invoke(fixture.nativeSession, 6L, 720, 1280, 32)
                assertEquals("旧实例回调不能覆盖尺寸", RdpState.Connected(1280, 720), fixture.model.state.value)
            } finally {
                assign(fixture.nativeSession, "instance", 0L)
            }
        }
    }

    @Test fun selectingAnotherHost_replacesOnlyRemoteTask_andReleasesPreviousSession() = withSession(true) { fixture ->
        main { fixture.activity.onBackPressedDispatcher.onBackPressed() }
        await("进入画中画") { fixture.activity.isInPictureInPictureMode }
        main { RemoteSessionActivity.open(context, "pip-switch") }
        await("应释放旧会话并显示新的电脑") {
            fixture.activity.isDestroyed && !RemoteDevices.isConnected(fixture.host.id) &&
                RemoteDevices.isConnected("pip-switch")
        }
    }
}
