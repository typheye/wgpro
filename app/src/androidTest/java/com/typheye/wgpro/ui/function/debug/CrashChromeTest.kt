package com.typheye.wgpro.ui.function.debug

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.wgpro.R
import com.typheye.wgpro.utils.BarBlurController
import com.typheye.wgpro.utils.SystemBars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 固定底栏必须始终占满导航区域，重复 inset 不能冲掉滚动内容的底栏留白。 */
@RunWith(AndroidJUnit4::class)
class CrashChromeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun settle() {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(300)
        instrumentation.waitForIdleSync()
    }

    private fun assertChrome(scenario: ActivityScenario<CrashActivity>) {
        settle()
        scenario.onActivity { activity ->
            val root = activity.findViewById<View>(R.id.container)
            val top = activity.findViewById<View>(R.id.app_bar_layout)
            val bottom = activity.findViewById<View>(R.id.crash_actions_bar)
            val scroll = activity.findViewById<NestedScrollView>(R.id.crash_content)
            assertEquals("整页不能再叠加系统栏留白", 0, root.paddingTop)
            assertEquals("顶部只预留应用栏高度", top.height, scroll.paddingTop)
            assertEquals("底部必须预留完整操作栏，而不是仅导航条", bottom.height, scroll.paddingBottom)
            val insets = requireNotNull(ViewCompat.getRootWindowInsets(bottom))
            val base = (8f * activity.resources.displayMetrics.density + .5f).toInt()
            assertEquals("操作栏背景应延伸到导航条，按钮位于安全区内",
                base + SystemBars.bottomInsetForView(bottom, insets), bottom.paddingBottom)
            assertTrue("滚动内容可从模糊栏下穿过", !scroll.clipToPadding)
            if (Build.VERSION.SDK_INT >= 31 && BarBlurController.isBlurEnabled(activity)) {
                val topImage = activity.findViewById<ImageView>(R.id.app_bar_blur)
                val bottomImage = activity.findViewById<ImageView>(R.id.crash_actions_blur)
                assertEquals(View.VISIBLE, topImage.visibility)
                assertEquals(View.VISIBLE, bottomImage.visibility)
                assertSame("顶栏和底栏共用快照，避免重复绘制",
                    (topImage.drawable as BitmapDrawable).bitmap,
                    (bottomImage.drawable as BitmapDrawable).bitmap)
            }
        }
    }

    @Test
    fun fixedActions_keepScrollClearance_afterInsetsResumeAndRecreation() {
        val intent = Intent(instrumentation.targetContext, CrashActivity::class.java)
        ActivityScenario.launch<CrashActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<TextView>(R.id.tv_crash_log).text =
                    (1..80).joinToString("\n") { "布局回归检查，第 $it 行" }
            }
            assertChrome(scenario)
            repeat(3) {
                scenario.onActivity { activity ->
                    val root = activity.findViewById<View>(R.id.container)
                    ViewCompat.dispatchApplyWindowInsets(root,
                        requireNotNull(ViewCompat.getRootWindowInsets(root)))
                }
                assertChrome(scenario)
            }
            scenario.onActivity {
                it.findViewById<NestedScrollView>(R.id.crash_content).fullScroll(View.FOCUS_DOWN)
            }
            assertChrome(scenario)
            scenario.onActivity { activity ->
                val content = Rect()
                val actions = Rect()
                activity.findViewById<View>(R.id.tv_crash_log).getGlobalVisibleRect(content)
                activity.findViewById<View>(R.id.crash_actions_bar).getGlobalVisibleRect(actions)
                assertTrue("日志最后一行应能完整滚出操作栏上方", content.bottom <= actions.top)
            }
            if (InstrumentationRegistry.getArguments().getString("captureAppBarScreenshots") == "true") {
                val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                File(instrumentation.targetContext.cacheDir, "crash-chrome.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertChrome(scenario)
            scenario.recreate()
            assertChrome(scenario)
        }
    }
}
