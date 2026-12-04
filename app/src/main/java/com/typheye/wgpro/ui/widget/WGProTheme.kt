package com.typheye.wgpro.ui.widget

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import android.os.Build

/** 移植 OtoDoneTheme 的系统明暗、动态取色默认值和静态回退色。 */
@Composable
fun WGProTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = remember(context, dark) { otoDoneColorScheme(context, dark) }
    MaterialTheme(colorScheme = colors, content = content)
}

private fun otoDoneColorScheme(context: Context, dark: Boolean): ColorScheme {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        com.typheye.wgpro.tApplication.isDynamicColorEnabled(context)
    ) {
        return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return if (dark) {
        darkColorScheme(
            primary = Color(0xFF9DB6FF),
            onPrimary = Color(0xFF002B75),
            primaryContainer = Color(0xFF1B3E86),
            onPrimaryContainer = Color(0xFFDCE6FF),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF2F6BFF),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE6FF),
            onPrimaryContainer = Color(0xFF001A41),
        )
    }
}
