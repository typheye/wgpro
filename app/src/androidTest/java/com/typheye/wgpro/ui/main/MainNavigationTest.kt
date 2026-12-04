package com.typheye.wgpro.ui.main

import android.os.SystemClock
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.tabs.TabLayout
import com.typheye.wgpro.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    private fun settle() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(450)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    @Test fun rapidSelection_isImmediate_andRestoresDeviceTabsAfterRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settle()
            scenario.onActivity { activity ->
                val nav = activity.findViewById<BottomNavigationView>(R.id.bottom_navigation)
                val pager = activity.findViewById<ViewPager2>(R.id.fragment_container)
                for ((id, page) in listOf(R.id.nav_device to 1, R.id.nav_account to 2,
                        R.id.nav_home to 0, R.id.nav_device to 1)) {
                    nav.selectedItemId = id
                    assertEquals("点击导航应立即选页，不等待退场动画", page, pager.currentItem)
                }
            }
            settle()
            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager2>(R.id.fragment_container)
                assertEquals(1f, pager.alpha, 0f)
                assertEquals(1f, pager.scaleX, 0f)
                assertEquals(1f, pager.scaleY, 0f)
            }
            scenario.recreate()
            settle()
            scenario.onActivity { activity ->
                assertEquals(1, activity.findViewById<ViewPager2>(R.id.fragment_container).currentItem)
                val tabs = activity.findViewById<TabLayout>(R.id.page_tabs)
                assertEquals(View.VISIBLE, tabs.visibility)
                assertEquals(2, tabs.tabCount)
                assertEquals("穿戴设备", tabs.getTabAt(0)?.text)
                assertEquals("其他设备", tabs.getTabAt(1)?.text)
            }
        }
    }
}
