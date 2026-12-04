package com.typheye.remote.ui.insets

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.ViewCompat
import com.typheye.wgpro.utils.SystemBars

/** Compose 只订阅 inset 变化；小窗与系统栏口径复用腕管公共入口。 */
@Composable
fun rememberSystemBarInsets(): WindowInsets {
    val view = LocalView.current
    val base = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    return object : WindowInsets {
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = base.getLeft(density, layoutDirection)
        override fun getRight(density: Density, layoutDirection: LayoutDirection) = base.getRight(density, layoutDirection)
        override fun getTop(density: Density): Int {
            val value = base.getTop(density)
            val insets = ViewCompat.getRootWindowInsets(view) ?: return value
            return SystemBars.topInset(view, insets)
        }
        override fun getBottom(density: Density): Int {
            val value = base.getBottom(density)
            val insets = ViewCompat.getRootWindowInsets(view) ?: return value
            return SystemBars.bottomInsetForView(view, insets).coerceAtLeast(SystemBars.navigationBarBottom(insets))
        }
    }
}
