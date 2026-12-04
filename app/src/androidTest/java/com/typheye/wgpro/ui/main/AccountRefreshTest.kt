package com.typheye.wgpro.ui.main

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.GeneralSwipeAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Swipe
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.main.mainFragments.AccountFragment
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountRefreshTest {
    @Test fun firstEntryIsSilent_butUserCanPullToRefresh() {
        var sawAutomaticSpinner = false
        var manualRequests = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.supportFragmentManager.registerFragmentLifecycleCallbacks(
                    object : FragmentManager.FragmentLifecycleCallbacks() {
                        override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View,
                                                           state: android.os.Bundle?) {
                            if (f !is AccountFragment) return
                            val refresh = v.findViewById<SwipeRefreshLayout>(R.id.account_refresh)
                            refresh.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                                override fun onPreDraw(): Boolean {
                                    if (manualRequests == 0 && refresh.isRefreshing) sawAutomaticSpinner = true
                                    return true
                                }
                            })
                            // 包装已有动作以确认真实手势触发业务入口，不替换它的刷新逻辑。
                            val field = SwipeRefreshLayout::class.java.getDeclaredField("mListener")
                                .apply { isAccessible = true }
                            val original = field.get(refresh) as SwipeRefreshLayout.OnRefreshListener
                            refresh.setOnRefreshListener { manualRequests++; original.onRefresh() }
                        }
                    }, false)
                activity.findViewById<BottomNavigationView>(R.id.bottom_navigation).selectedItemId = R.id.nav_account
            }
            SystemClock.sleep(1000)
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            scenario.onActivity {
                assertFalse("账户首次进入不自动亮起圆圈", sawAutomaticSpinner)
                assertFalse(it.findViewById<SwipeRefreshLayout>(R.id.account_refresh).isRefreshing)
                assertNotNull(it.findViewById<View>(R.id.card_loginless))
            }
            onView(withId(R.id.account_refresh)).perform(GeneralSwipeAction(Swipe.SLOW,
                { v -> IntArray(2).let { v.getLocationOnScreen(it); floatArrayOf(it[0] + v.width / 2f, it[1] + v.height * 0.3f) } },
                { v -> IntArray(2).let { v.getLocationOnScreen(it); floatArrayOf(it[0] + v.width / 2f, it[1] + v.height * 0.8f) } },
                Press.FINGER))
            scenario.onActivity { assertTrue("手动下拉仍应进入原刷新动作", manualRequests > 0) }
        }
    }
}
