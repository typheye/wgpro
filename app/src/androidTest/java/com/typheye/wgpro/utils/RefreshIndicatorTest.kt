package com.typheye.wgpro.utils

import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.wgpro.ui.function.settings.SettingsActivity
import com.typheye.wgpro.ui.widget.WGProRefreshLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 首页先自动刷新、应用栏下一帧才校准时，不能丢失加载反馈。 */
@RunWith(AndroidJUnit4::class)
class RefreshIndicatorTest {
    private fun settle() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(250)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    @Test fun deferredAppBarOffset_preservesAutomaticRefresh_withoutTriggeringAnotherRequest() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            lateinit var refresh: WGProRefreshLayout
            var requests = 0
            scenario.onActivity { activity ->
                refresh = WGProRefreshLayout(activity)
                refresh.addView(FrameLayout(activity))
                refresh.setOnRefreshListener { requests++ }
                activity.setContentView(refresh)
                // 与首页相同：加载先开始，应用栏尺寸随后才确定。
                refresh.post { refresh.isRefreshing = true }
            }
            settle()
            scenario.onActivity {
                assertTrue(refresh.isRefreshing)
                AppBarBlur.offsetRefreshIndicator(refresh, 180)
                assertTrue("校准应用栏不能关闭自动刷新", refresh.isRefreshing)
                AppBarBlur.offsetRefreshIndicator(refresh, 260)
                assertTrue("标签行高度变化时仍应显示加载", refresh.isRefreshing)
            }
            settle()
            scenario.onActivity {
                val circle = (0 until refresh.childCount).map(refresh::getChildAt)
                    .single { it !is FrameLayout }
                assertTrue("指示器应在应用栏下方可见", circle.top >= 260)
                assertTrue(circle.getGlobalVisibleRect(Rect()))
                assertEquals(View.VISIBLE, circle.visibility)
                assertTrue(circle.scaleX > 0f && circle.scaleY > 0f)
                assertEquals("位置校准不能重复发请求", 0, requests)
                // 同高度校准应幂等，加载完成后位置变化也不能重新开启刷新。
                val top = circle.top
                AppBarBlur.offsetRefreshIndicator(refresh, 260)
                assertEquals(top, circle.top)
                refresh.isRefreshing = false
            }
            settle()
            scenario.onActivity {
                AppBarBlur.offsetRefreshIndicator(refresh, 300)
                assertFalse(refresh.isRefreshing)
            }
        }
    }
}
