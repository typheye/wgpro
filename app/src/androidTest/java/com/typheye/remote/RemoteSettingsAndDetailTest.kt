package com.typheye.remote

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.materialswitch.MaterialSwitch
import com.typheye.remote.data.RdpHost
import com.typheye.remote.data.RemoteHostRepository
import com.typheye.remote.data.RemoteSettingsRepository
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.function.settings.SettingsActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RemoteSettingsAndDetailTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private fun settle() {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(400)
    }
    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("capturePipScreenshots") != "true") return
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }

    @Test fun advancedSwitch_defaultsOff_andPersistsAfterRecreation() {
        val prefs = context.getSharedPreferences("remote_settings", 0)
        val hadKey = prefs.contains("picture_in_picture")
        val old = prefs.getBoolean("picture_in_picture", false)
        try {
            instrumentation.runOnMainSync { prefs.edit().remove("picture_in_picture").commit() }
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                scenario.onActivity { it.findViewById<View>(R.id.remote_row_settings).performClick() }
                settle()
                scenario.onActivity {
                    assertFalse(it.findViewById<MaterialSwitch>(R.id.remote_switch_picture_in_picture).isChecked)
                    assertFalse(RemoteSettingsRepository(it).settings.value.pictureInPicture)
                }
                capture("remote-pip-settings")
                scenario.onActivity { it.findViewById<View>(R.id.remote_row_picture_in_picture).performClick() }
                scenario.recreate()
                settle()
                scenario.onActivity {
                    assertTrue(it.findViewById<MaterialSwitch>(R.id.remote_switch_picture_in_picture).isChecked)
                    assertTrue(RemoteSettingsRepository(it).settings.value.pictureInPicture)
                    it.findViewById<MaterialSwitch>(R.id.remote_switch_picture_in_picture).performClick()
                }
                scenario.recreate()
                settle()
                scenario.onActivity {
                    assertFalse(it.findViewById<MaterialSwitch>(R.id.remote_switch_picture_in_picture).isChecked)
                }
            }
        } finally {
            instrumentation.runOnMainSync {
                prefs.edit().apply { if (hadKey) putBoolean("picture_in_picture", old) else remove("picture_in_picture") }.commit()
            }
        }
    }

    private fun awaitStatus(text: String) {
        val until = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < until) {
            if (instrumentation.uiAutomation.rootInActiveWindow
                    ?.findAccessibilityNodeInfosByText(text)?.any { it.text?.toString() == text } == true) return
            SystemClock.sleep(100)
        }
        fail("设备详情应显示：$text")
    }

    private fun awaitCompleteDetailOnFirstAppearance(text: String) {
        val until = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < until) {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root?.findAccessibilityNodeInfosByText("设备详情")?.isNotEmpty() == true) {
                assertTrue("详情首次出现就应包含地址，不能先展示半行状态",
                    root.findAccessibilityNodeInfosByText(text).any { it.text?.toString() == text })
                return
            }
            SystemClock.sleep(16)
        }
        fail("设备详情未显示")
    }

    @Test fun detailShowsAddress_andUpdatesWhileOpen() {
        val host = RdpHost(id = "pip-detail-${UUID.randomUUID()}", name = "测试电脑", address = "example.com")
        val repository = RemoteHostRepository(context)
        val owner = Any()
        repository.save(host)
        try {
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                scenario.onActivity {
                    it.findViewById<View>(R.id.remote_row_settings).performClick()
                }
                settle()
                fun open() = scenario.onActivity {
                    val fragment = it.supportFragmentManager.findFragmentById(R.id.settings)!!
                    RemoteDeviceActions.detail(fragment, host.id, host.name, null, Runnable {})
                }
                open()
                awaitCompleteDetailOnFirstAppearance("已断开 | example.com")
                instrumentation.runOnMainSync {
                    RemoteDevices.claimSession(owner) {}
                    RemoteDevices.update(context, host.id, true, owner)
                }
                awaitStatus("已连接 | example.com")
                settle()
                capture("remote-pip-detail")
                instrumentation.runOnMainSync { RemoteDevices.update(context, host.id, false, owner) }
                awaitStatus("已断开 | example.com")
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                repository.save(host.copy(address = "1.1.1.1"))
                open()
                awaitStatus("已断开 | 1.1.1.1")
            }
        } finally {
            instrumentation.runOnMainSync {
                RemoteDevices.update(context, host.id, false, owner)
                RemoteDevices.releaseSession(owner)
            }
            repository.delete(host.id)
        }
    }
}
