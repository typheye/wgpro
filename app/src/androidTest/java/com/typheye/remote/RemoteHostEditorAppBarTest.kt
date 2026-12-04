package com.typheye.remote

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.function.device.AddDeviceActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 对比同宿主的正常发现页，防止延迟装配应用栏使全局兜底再补一层系统栏。 */
@RunWith(AndroidJUnit4::class)
class RemoteHostEditorAppBarTest {
    private data class Geometry(
        val rootTop: Int,
        val barTop: Int,
        val barHeight: Int,
        val barPaddingTop: Int,
        val toolbarHeight: Int,
    )

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun launch(mode: String): ActivityScenario<AddDeviceActivity> =
        ActivityScenario.launch(Intent(instrumentation.targetContext, AddDeviceActivity::class.java)
            .putExtra(AddDeviceActivity.EXTRA_MODE, mode))

    private fun settle() {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(350)
        instrumentation.waitForIdleSync()
    }

    private fun geometry(scenario: ActivityScenario<AddDeviceActivity>): Geometry {
        settle()
        lateinit var result: Geometry
        scenario.onActivity { activity ->
            val root = activity.findViewById<View>(R.id.container)
            val bar = activity.findViewById<View>(R.id.app_bar_layout)
            val toolbar = activity.findViewById<View>(R.id.add_device_toolbar)
            val location = IntArray(2)
            bar.getLocationInWindow(location)
            result = Geometry(root.paddingTop, location[1], bar.height,
                bar.paddingTop, toolbar.height)
        }
        Log.i("RemoteEditorAppBarTest", result.toString())
        return result
    }

    private fun assertRemoteContent(scenario: ActivityScenario<AddDeviceActivity>) {
        scenario.onActivity { activity ->
            val bar = activity.findViewById<View>(R.id.app_bar_layout)
            val name = activity.findViewById<View>(R.id.remote_name_layout)
            val scroll = activity.findViewById<NestedScrollView>(R.id.remote_host_editor_content)
            assertEquals("应用栏高度只补一次", bar.height, scroll.paddingTop)
            val barBounds = Rect()
            val nameBounds = Rect()
            bar.getGlobalVisibleRect(barBounds)
            name.getGlobalVisibleRect(nameBounds)
            assertTrue("初次打开名称字段应完整位于应用栏下", nameBounds.top >= barBounds.bottom)
            assertEquals("初次打开不能自动滚掉名称字段", 0, scroll.scrollY)
            assertTrue("滚动内容应能从毛玻璃下穿过", !scroll.clipToPadding)
            assertTrue("应用栏应收到窗口 inset", ViewCompat.getRootWindowInsets(bar) != null)
        }
    }

    private fun capture(label: String) {
        if (InstrumentationRegistry.getArguments().getString("captureAppBarScreenshots") != "true") return
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("无法截图")
        File(instrumentation.targetContext.cacheDir, "$label.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun remoteEditor_matchesDiscoverAppBar_afterLaunchAndRecreation() {
        val expected = launch(AddDeviceActivity.MODE_WEARABLE).use {
            geometry(it).also { capture("appbar-discover") }
        }
        launch(AddDeviceActivity.MODE_REMOTE).use { scenario ->
            assertEquals("远程页和附近设备页的应用栏几何应一致", expected, geometry(scenario))
            assertRemoteContent(scenario)
            capture("appbar-remote")

            scenario.onActivity {
                it.findViewById<NestedScrollView>(R.id.remote_host_editor_content).scrollTo(0, 220)
            }
            settle()
            assertEquals("滚动不能改变应用栏高度", expected, geometry(scenario))
            capture("appbar-remote-scrolled")
            scenario.onActivity {
                it.findViewById<NestedScrollView>(R.id.remote_host_editor_content).scrollTo(0, 0)
            }
            scenario.recreate()
            assertEquals("重建后应用栏不能叠加留白", expected, geometry(scenario))
            assertRemoteContent(scenario)

            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            repeat(3) {
                scenario.onActivity { activity ->
                    ViewCompat.requestApplyInsets(activity.findViewById(R.id.container))
                }
                assertEquals("返回前台或重复派发 inset 后不能叠加留白", expected, geometry(scenario))
            }
            assertRemoteContent(scenario)
        }
    }
}
