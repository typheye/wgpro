package com.typheye.wgpro.utils

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.wgpro.ui.function.settings.SettingsActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 检查实际快照像素和绘制次数，防止顶底栏取景重新退化成整页软绘。 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class BarBlurWorkTest {
    private fun settle() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(250)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    @Test fun capturesSeparateBands_andStopsWhenHiddenOrBackgrounded() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val enabled = BarBlurController.isBlurEnabled(context)
        try {
            // 三键模式下 SettingsActivity 自带另一份导航条快照；只启用待测控制器，
            // 避免它的软绘次数混入 source 的计数。
            instrumentation.runOnMainSync { BarBlurController.setBlurEnabled(context, false) }
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                lateinit var controller: BarBlurController
                lateinit var top: ImageView
                lateinit var bottom: ImageView
                var softwareDraws = 0
                scenario.onActivity { activity ->
                    val root = FrameLayout(activity)
                    val source = object : View(activity) {
                        override fun onDraw(canvas: Canvas) {
                            if (!canvas.isHardwareAccelerated) softwareDraws++
                            canvas.drawColor(Color.MAGENTA)
                        }
                    }
                    root.addView(source, FrameLayout.LayoutParams(-1, -1))
                    top = ImageView(activity)
                    bottom = ImageView(activity)
                    root.addView(top, FrameLayout.LayoutParams(-1, 96, Gravity.TOP))
                    root.addView(bottom, FrameLayout.LayoutParams(-1, 96, Gravity.BOTTOM))
                    activity.setContentView(root)
                    controller = BarBlurController.install(activity, source, top, bottom)
                    controller.setEnabled(true)
                }
                settle()
                scenario.onActivity {
                    val bitmap = (top.drawable as BitmapDrawable).bitmap
                    assertSame(bitmap, (bottom.drawable as BitmapDrawable).bitmap)
                    assertEquals(Color.MAGENTA, bitmap.getPixel(bitmap.width / 2, 4))
                    assertEquals("顶底栏之间的内容不应进入快照", Color.TRANSPARENT,
                        bitmap.getPixel(bitmap.width / 2, bitmap.height / 2))
                    assertEquals(Color.MAGENTA, bitmap.getPixel(bitmap.width / 2, bitmap.height - 4))
                    // 已有快照后追加快照层，应立即共享位图，而非等页面尺寸变化。
                    val late = ImageView(it)
                    controller.addBackdrop(late)
                    assertSame(bitmap, (late.drawable as BitmapDrawable).bitmap)
                    top.visibility = View.GONE
                    bottom.visibility = View.GONE
                }
                settle()
                val hiddenDraws = softwareDraws
                scenario.onActivity { repeat(10) { controller.scheduleUpdate() } }
                settle()
                assertEquals("隐藏的模糊层不应软绘页面", hiddenDraws, softwareDraws)
                scenario.onActivity {
                    top.visibility = View.VISIBLE
                    bottom.visibility = View.VISIBLE
                    controller.scheduleUpdate()
                }
                settle()
                assertTrue(softwareDraws > hiddenDraws)
                scenario.moveToState(Lifecycle.State.CREATED)
                settle()
                val stoppedDraws = softwareDraws
                scenario.onActivity { repeat(10) { controller.scheduleUpdate() } }
                settle()
                assertEquals("后台页面不应继续软绘", stoppedDraws, softwareDraws)
                scenario.moveToState(Lifecycle.State.RESUMED)
                settle()
                assertTrue("回到前台后应刷新快照", softwareDraws > stoppedDraws)
            }
        } finally {
            instrumentation.runOnMainSync { BarBlurController.setBlurEnabled(context, enabled) }
        }
    }
}
