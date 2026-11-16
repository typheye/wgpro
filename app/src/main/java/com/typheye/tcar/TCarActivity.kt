package com.typheye.tcar

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.typheye.tcar.ui.TCarDark
import com.typheye.tcar.ui.TCarKitApp

/**
 * Typheye Car 车况页面（tCar 原 MainActivity 的移植版）。
 *
 * <p>作为腕管Pro「其他设备」里的内嵌页面：</p>
 * <ul>
 *   <li>不导出、无 LAUNCHER，只能由设备卡片进入；</li>
 *   <li>横屏、全屏沉浸、保持亮屏，沿用 tCar 原 UI；</li>
 *   <li>进入前由设备页完成 Wi-Fi、Core host 和登录凭据预检；
 *       本页接管连接后直接展示车况界面。</li>
 *   <li>退出时释放车机 WiFi（由 ViewModel 的 onCleared 完成）。</li>
 * </ul>
 */
class TCarActivity : ComponentActivity() {

    private val connection: ConnectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val requestedSsid = intent.getStringExtra(EXTRA_SSID).orEmpty()
        val ssid = requestedSsid.ifBlank { TCarPrefs(this).lastSsid }
        connection.targetSsid = ssid
        connection.adoptPrepared(TCarWifi.deviceId(ssid))

        setContent {
            MaterialTheme(colorScheme = TCarDark) {
                TCarKitApp(connection)
            }
        }
    }

    override fun onDestroy() {
        // 明确结束页面时断开 WLAN；配置变化（已通过 configChanges 避免）不触发。
        if (isFinishing) {
            connection.disconnect()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SSID = "tcar_ssid"
    }
}
