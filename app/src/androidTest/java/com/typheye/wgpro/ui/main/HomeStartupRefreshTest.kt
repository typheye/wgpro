package com.typheye.wgpro.ui.main

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.typheye.wgpro.R
import com.typheye.wgpro.data.CloudCacheDatabase
import com.typheye.wgpro.utils.tAccUtils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeStartupRefreshTest {
    @Test fun pendingFirstLoad_keepsIndicatorVisibleBelowAppBar() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val client = tAccUtils(context).client
        val dispatcher = client.dispatcher
        val previousLimit = dispatcher.maxRequests
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        // 暂停同一 dispatcher 的后续请求，稳定覆盖慢网首屏，不依赖服务端响应时间。
        val blocker = client.newBuilder().addInterceptor { chain ->
            entered.countDown()
            if (!release.await(30, TimeUnit.SECONDS)) throw IOException("test gate timed out")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("test gate").body("".toResponseBody()).build()
        }.build().newCall(Request.Builder().url("http://127.0.0.1/wgpro-test-gate").build())
        val timestamps = linkedMapOf<String, Long>()
        val application = context.applicationContext as Application
        var startupProbeRan = false
        var refreshingBeforeDelay = false
        val startupProbe = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                if (activity !is MainActivity || startupProbeRan) return
                activity.window.decorView.postDelayed({
                    val refresh = activity.findViewById<SwipeRefreshLayout>(R.id.page_community)
                    refreshingBeforeDelay = refresh?.isRefreshing != false
                    startupProbeRan = true
                }, 180L)
            }
            override fun onActivityCreated(a: Activity, state: Bundle?) = Unit
            override fun onActivityStarted(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        }
        try {
            dispatcher.maxRequests = 1
            blocker.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = Unit
                override fun onResponse(call: Call, response: Response) { response.close() }
            })
            assertTrue("网络暂停器应先就绪", entered.await(5, TimeUnit.SECONDS))
            // 先等既有请求全部结束，再过期缓存；避免前序测试的在途响应把缓存重新写鲜。
            // 只暂时过期首页缓存时间戳，保留正文；结束后恢复，避免删除测试设备的数据。
            CloudCacheDatabase(context).use { cache ->
                val db = cache.writableDatabase
                db.query("responses", arrayOf("cache_key", "updated_at"),
                    "cache_key LIKE ?", arrayOf("home2|%"), null, null, null).use { cursor ->
                    while (cursor.moveToNext()) timestamps[cursor.getString(0)] = cursor.getLong(1)
                }
                db.update("responses", ContentValues().apply { put("updated_at", 0L) },
                    "cache_key LIKE ?", arrayOf("home2|%"))
            }
            application.registerActivityLifecycleCallbacks(startupProbe)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                try {
                    // 覆盖首轮布局和标签行绑定之后，以及等待数据的一段时间。
                    for (delay in listOf(700L, 1000L)) {
                        SystemClock.sleep(delay)
                        instrumentation.waitForIdleSync()
                        scenario.onActivity { activity ->
                            val refresh = activity.findViewById<SwipeRefreshLayout>(R.id.page_community)
                            assertNotNull(refresh)
                            assertTrue("应已检查过首屏 400ms 前的未激活状态", startupProbeRan)
                            assertFalse("冷启动前 400ms 不提前激活下拉控件", refreshingBeforeDelay)
                            assertTrue("首页等待数据时必须保留自动刷新指示器", refresh.isRefreshing)
                            val tabs = activity.findViewById<com.google.android.material.tabs.TabLayout>(R.id.page_tabs)
                            assertEquals("推荐", tabs.getTabAt(0)?.text)
                            assertEquals("应用", tabs.getTabAt(1)?.text)
                            assertEquals("资源", tabs.getTabAt(2)?.text)
                            val circle = (0 until refresh.childCount).map(refresh::getChildAt)
                                .single { it is android.widget.ImageView }
                            val bounds = Rect()
                            assertEquals(View.VISIBLE, circle.visibility)
                            assertTrue(circle.getGlobalVisibleRect(bounds))
                            val bar = Rect()
                            activity.findViewById<View>(R.id.app_bar_layout).getGlobalVisibleRect(bar)
                            assertTrue("转圈不能被应用栏盖住", bounds.top >= bar.bottom)
                        }
                    }
                    if (InstrumentationRegistry.getArguments().getString("captureRefreshScreenshot") == "true") {
                        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
                            File(context.getExternalFilesDir(null), "home-startup-refresh.png")
                                .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            bitmap.recycle()
                        }
                    }
                } finally {
                    // ActivityScenario.close 可能等待主线程/生命周期空闲，先放行请求再关闭宿主。
                    release.countDown()
                }
            }
        } finally {
            application.unregisterActivityLifecycleCallbacks(startupProbe)
            release.countDown()
            dispatcher.maxRequests = previousLimit
            CloudCacheDatabase(context).use { cache ->
                timestamps.forEach { (key, timestamp) ->
                    cache.writableDatabase.update("responses",
                        ContentValues().apply { put("updated_at", timestamp) },
                        "cache_key=? AND updated_at=0", arrayOf(key))
                }
            }
        }
    }
}
