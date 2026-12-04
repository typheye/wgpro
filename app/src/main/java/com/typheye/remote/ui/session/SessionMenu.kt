package com.typheye.remote.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.typheye.wgpro.R
import com.typheye.remote.ui.components.PreferenceCard
import com.typheye.remote.ui.components.PreferenceDivider
import com.typheye.remote.ui.components.PreferenceRow
import com.typheye.remote.ui.components.SectionLabel
import com.typheye.remote.ui.components.SwitchPreferenceRow
import com.typheye.remote.ui.insets.rememberSystemBarInsets

/** 右上角「三」按钮：与左下/右下两个浮标同一套尺寸、底色与按下反馈。 */
@Composable
internal fun SessionMenuButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SessionFloatButton(
        icon = painterResource(R.drawable.remote_ic_menu_lines),
        contentDescription = stringResource(R.string.remote_session_menu),
        onClick = onClick,
        modifier = modifier,
    )
}

/** 「显示」分组里列出的一个显示器条目。 */
internal data class SessionDisplay(val index: Int, val width: Int, val height: Int)

/** 会话菜单：竖屏复用腕管底部弹窗，横屏保留不拦截远端手势的侧栏。 */
@Composable
internal fun SessionMenu(
    visible: Boolean,
    isLandscape: Boolean,
    display: SessionDisplay?,
    showMouseButton: Boolean,
    showKeyboardButton: Boolean,
    onShowMouseButtonChange: (Boolean) -> Unit,
    onShowKeyboardButtonChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    if (isLandscape) {
        LandscapeSessionMenu(visible = visible, onDismiss = onDismiss) { contentPadding ->
            SessionMenuContent(
                display = display,
                showMouseButton = showMouseButton,
                showKeyboardButton = showKeyboardButton,
                onShowMouseButtonChange = onShowMouseButtonChange,
                onShowKeyboardButtonChange = onShowKeyboardButtonChange,
                contentPadding = contentPadding,
            )
        }
    } else if (visible) {
        PortraitSessionSheet(
            display = display,
            showMouseButton = showMouseButton,
            showKeyboardButton = showKeyboardButton,
            onShowMouseButtonChange = onShowMouseButtonChange,
            onShowKeyboardButtonChange = onShowKeyboardButtonChange,
            onDismiss = onDismiss,
        )
    }
}

/** 原生弹窗与腕管统一；状态回调写入同一份会话配置。 */
@Composable
private fun PortraitSessionSheet(
    display: SessionDisplay?,
    showMouseButton: Boolean,
    showKeyboardButton: Boolean,
    onShowMouseButtonChange: (Boolean) -> Unit,
    onShowKeyboardButtonChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val latestMouse = androidx.compose.runtime.rememberUpdatedState(onShowMouseButtonChange)
    val latestKeyboard = androidx.compose.runtime.rememberUpdatedState(onShowKeyboardButtonChange)
    androidx.compose.runtime.DisposableEffect(Unit) {
        val content = android.view.LayoutInflater.from(context).inflate(R.layout.remote_session_menu, null)
        content.findViewById<android.widget.TextView>(R.id.remote_menu_display).text =
            if (display == null) "等待会话连接" else "显示器 1 · ${display.width} × ${display.height}"
        val mouse = content.findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.remote_switch_show_mouse)
        val keyboard = content.findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.remote_switch_show_keyboard)
        mouse.isChecked = showMouseButton
        keyboard.isChecked = showKeyboardButton
        mouse.setOnCheckedChangeListener { _, checked -> latestMouse.value(checked) }
        keyboard.setOnCheckedChangeListener { _, checked -> latestKeyboard.value(checked) }
        content.findViewById<android.view.View>(R.id.remote_row_show_mouse).setOnClickListener { mouse.toggle() }
        content.findViewById<android.view.View>(R.id.remote_row_show_keyboard).setOnClickListener { keyboard.toggle() }
        val dialog = com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder(context)
            .setTitle("会话菜单").setView(content).create()
        dialog.setOnDismissListener { onDismiss() }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}

/**
 * 横屏：右侧滑出侧边栏（自绘，不用 ModalNavigationDrawer）。
 *
 * 遮罩只吃掉自己的点击（点一下关闭），面板本身是独立的 Surface，不含任何拖拽/滑动手势，
 * 因此不会和远端画面的单指拖动、双指缩放/滚动抢事件。
 */
@Composable
private fun LandscapeSessionMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    // 菜单打开时返回键先关菜单，而不是走退出会话确认。
    BackHandler(enabled = visible, onBack = onDismiss)

    // 与竖屏抽屉同一个底部/侧边安全区口径：沉浸时是 0，三键导航/小窗/横屏侧边栏时
    // 把面板内容让到系统栏之内，避免抽屉最后一行压在三颗按键上。
    val windowInsets = rememberSystemBarInsets()

    val scrimInteraction = remember { MutableInteractionSource() }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = SCRIM_FADE_MS)),
        exit = fadeOut(animationSpec = tween(durationMillis = SCRIM_FADE_MS)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                // 无涟漪：遮罩只是"点空白关闭"，不要弹出一圈水波纹。
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss,
                ),
        )
    }

    // 侧边栏宽度按屏幕宽度取比例，手机横屏约 340dp，平板也不会铺满半个屏幕。
    val configuration = LocalConfiguration.current
    val panelWidth = (configuration.screenWidthDp * LANDSCAPE_PANEL_WIDTH_RATIO)
        .coerceIn(LANDSCAPE_PANEL_MIN_DP, LANDSCAPE_PANEL_MAX_DP)
        .dp

    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = PANEL_SLIDE_MS, easing = FastOutSlowInEasing),
            initialOffsetX = { it },
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = PANEL_SLIDE_MS, easing = FastOutSlowInEasing),
            targetOffsetX = { it },
        ),
    ) {
        // AnimatedVisibility 的内容默认按 TopStart 摆放，这里用一个满屏 Box 把它推到右侧。
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(panelWidth)
                    .windowInsetsPadding(windowInsets),
                // 和设置页 Scaffold 同色（background），不要再叠 tonalElevation ——
                // 那会把这层面板染成介于二者之间的颜色，卡片就"看不出底"了。
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
            ) {
                // 不再套一层 verticalScroll：正文自己有滚动，嵌套同向滚动会在测量时
                // 拿到无限高约束而崩溃。
                content(PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp))
            }
        }
    }
}

/**
 * 菜单正文：设置页同款分组（SectionLabel + PreferenceCard + Row）。
 *
 * 「显示」分组按 RDP 协议的能力如实展示：标准 RDP 的方向是「客户端把 monitor layout
 * 下发给服务端」，协议里没有「枚举服务端显示器」的通用机制（见报告里的 disp 通道调研），
 * 所以这里只列出当前会话使用的分辨率，不编造多显示器。
 */
@Composable
private fun SessionMenuContent(
    display: SessionDisplay?,
    showMouseButton: Boolean,
    showKeyboardButton: Boolean,
    onShowMouseButtonChange: (Boolean) -> Unit,
    onShowKeyboardButtonChange: (Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = stringResource(R.string.remote_session_menu_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 12.dp),
        )

        SectionLabel(stringResource(R.string.remote_session_section_display))
        PreferenceCard {
            PreferenceRow(
                icon = Icons.Filled.Monitor,
                title = stringResource(R.string.remote_session_display_item, display?.index ?: 1),
                subtitle = if (display != null) {
                    stringResource(
                        R.string.remote_session_display_current,
                        display.width,
                        display.height,
                    )
                } else {
                    stringResource(R.string.remote_session_display_pending)
                },
            )
        }
        Text(
            text = stringResource(R.string.remote_session_display_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp),
        )

        SectionLabel(stringResource(R.string.remote_session_section_layout), topSpace = true)
        PreferenceCard {
            SwitchPreferenceRow(
                icon = Icons.Filled.Mouse,
                title = stringResource(R.string.remote_session_layout_mouse),
                subtitle = stringResource(R.string.remote_session_layout_mouse_desc),
                checked = showMouseButton,
                onCheckedChange = onShowMouseButtonChange,
            )
            PreferenceDivider()
            SwitchPreferenceRow(
                icon = Icons.Filled.Keyboard,
                title = stringResource(R.string.remote_session_layout_keyboard),
                subtitle = stringResource(R.string.remote_session_layout_keyboard_desc),
                checked = showKeyboardButton,
                onCheckedChange = onShowKeyboardButtonChange,
            )
        }
    }
}

/** 横屏侧边栏遮罩透明度。 */
private const val SCRIM_ALPHA = 0.45f

/** 侧边栏宽度：屏幕宽度的比例，并限制在 [LANDSCAPE_PANEL_MIN_DP]..[LANDSCAPE_PANEL_MAX_DP]。 */
private const val LANDSCAPE_PANEL_WIDTH_RATIO = 0.42f
private const val LANDSCAPE_PANEL_MIN_DP = 288f
private const val LANDSCAPE_PANEL_MAX_DP = 380f

/** 侧边栏滑入/滑出时长。 */
private const val PANEL_SLIDE_MS = 220

/** 遮罩淡入/淡出时长。 */
private const val SCRIM_FADE_MS = 160
