package com.typheye.tcar

import android.app.Application
import android.net.Network
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Discovering : ConnectionState
    data class Connected(val coreHost: String) : ConnectionState
    data class Failed(val message: String) : ConnectionState
}

data class TelemetryState(
    val available: Boolean = false,
    val pitch: Float = 0f,
    val roll: Float = 0f,
    val yaw: Float = 0f,
    val heading: Float = 0f,
    val cameraHeading: Float = 0f,
    val headingAbsolute: Boolean = false,
    val magneticHeading: Float? = null,
    val cameraPan: Float = 0f,
    val distanceMm: Float = 0f,
    val batteryVoltage: Float = 0f,
    val batteryPercent: Float = 0f,
    val infraredMask: Int = 0,
    val sampleRateHz: Float = 0f,
    val lastUpdatedElapsed: Long = 0L,
)

data class PerformanceState(
    val available: Boolean = false,
    val uptimeSeconds: Float = 0f,
    val cpuPercent: Float = 0f,
    val memoryPercent: Float = 0f,
    val latencyMs: Float = 0f,
    val networkMbPerSecond: Float = 0f,
    val hostname: String = "Raspberry Pi 4B",
    val platform: String = "Linux",
    val python: String = "--",
)

/**
 * 车机会话 ViewModel。
 *
 * <p>相对 tCar 原工程多了三件事：</p>
 * <ol>
 *   <li>连接前先用 {@link TCarWifiConnector} 建立车机 WiFi（系统确认框）；</li>
 *   <li>所有 HTTP/UDP/MJPEG 都绑定到该车机 {@link Network}，进程默认网络保持原样；</li>
 *   <li>退出/断开时释放 WiFi 请求，并同步设备库里的连接状态。</li>
 * </ol>
 *
 * <p>正常入口先由设备页完成 Wi-Fi、Core host 和登录凭据预检，再把已有网络会话交给本
 * ViewModel；车内不再弹出内部登录页。预检失败时由设备页弹出“登录凭据”修改。</p>
 */
class ConnectionViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = TCarPrefs(application)

    /** 卡片点进来时带上的车机 SSID；为空则本次不连接。 */
    var targetSsid: String = ""

    var state: ConnectionState by mutableStateOf(ConnectionState.Disconnected)
        private set
    var telemetry: TelemetryState by mutableStateOf(TelemetryState())
        private set
    var performance: PerformanceState by mutableStateOf(PerformanceState())
        private set

    private var telemetryJob: Job? = null
    private var performanceJob: Job? = null
    private var connector: TCarWifiConnector? = null
    private var client: TCarClient? = null

    /** 当前车机 Network；仅用于 MJPEG 等仍按 URL 打开连接的场景。 */
    val activeNetwork: Network?
        get() = client?.network

    /** 接管设备页预检好的连接；成功后直接进入车况主界面。 */
    fun adoptPrepared(deviceId: String): Boolean {
        val network = TCarManager.activeNetwork() ?: return false
        val host = TCarManager.activeCoreHost() ?: return false
        val prepared = TCarManager.takePreparedConnector(deviceId) ?: return false
        connector = prepared
        client = TCarClient(network)
        prepared.onNetworkLost = { onWifiLost() }
        state = ConnectionState.Connected(host)
        startTelemetry(host)
        startPerformance(host)
        return true
    }

    fun connect(username: String, password: String) {
        if (state is ConnectionState.Discovering) return
        val ssid = targetSsid
        if (ssid.isBlank()) {
            state = ConnectionState.Failed("未指定车机 WiFi，请从设备卡片重新进入")
            return
        }
        // 凭据只在登录成功后落盘：避免把一次输错的密码保存成下次预填值。
        state = ConnectionState.Discovering
        viewModelScope.launch {
            var connectedNetwork: Network? = null
            runCatching {
                val network = withTimeout(WIFI_TIMEOUT_MS) { connectWifi(ssid) }
                connectedNetwork = network
                val tcarClient = TCarClient(network)
                client = tcarClient
                withContext(Dispatchers.IO) {
                    val host = tcarClient.discoverCoreHost()
                    tcarClient.login(host, username, password)
                    host
                }
            }.onSuccess { host ->
                val network = connectedNetwork ?: error("车机 WiFi 不可用")
                prefs.username = username
                prefs.password = password
                prefs.lastSsid = ssid
                TCarManager.attach(getApplication(), TCarWifi.deviceId(ssid), network)
                connector?.onNetworkLost = { onWifiLost() }
                state = ConnectionState.Connected(host)
                startTelemetry(host)
                startPerformance(host)
            }.onFailure { error ->
                releaseWifi()
                state = ConnectionState.Failed(error.message ?: "Connection failed")
            }
        }
    }

    fun disconnect() {
        telemetryJob?.cancel()
        telemetryJob = null
        performanceJob?.cancel()
        performanceJob = null
        telemetry = TelemetryState()
        performance = PerformanceState()
        releaseWifi()
        state = ConnectionState.Disconnected
    }

    private suspend fun connectWifi(ssid: String): Network {
        val wifi = TCarWifiConnector(getApplication())
        connector = wifi
        return suspendCancellableCoroutine { continuation ->
            wifi.connect(ssid, object : TCarWifiConnector.Listener {
                override fun onConnected(network: Network) {
                    if (continuation.isActive) continuation.resume(network)
                }

                override fun onFailed(message: String) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(IllegalStateException(message))
                    }
                }
            })
            continuation.invokeOnCancellation { wifi.release() }
        }
    }

    private fun onWifiLost() {
        viewModelScope.launch {
            if (state !is ConnectionState.Connected) return@launch
            telemetryJob?.cancel()
            telemetryJob = null
            performanceJob?.cancel()
            performanceJob = null
            telemetry = TelemetryState()
            performance = PerformanceState()
            releaseWifi()
            state = ConnectionState.Failed("与车机 WiFi 的连接已断开")
        }
    }

    private fun releaseWifi() {
        connector?.release()
        connector = null
        client = null
        TCarManager.detach(getApplication())
    }

    private fun startPerformance(host: String) {
        performanceJob?.cancel()
        performanceJob = viewModelScope.launch {
            var previousBytes: Long? = null
            var previousTime = 0L
            while (isActive && (state as? ConnectionState.Connected)?.coreHost == host) {
                val started = SystemClock.elapsedRealtime()
                val result = withContext(Dispatchers.IO) { pollPerformance(host) }
                if (result != null) {
                    val (json, latency) = result
                    val now = SystemClock.elapsedRealtime()
                    val bytes = json.optLong("network_bytes", 0L)
                    val network = if (previousBytes != null && previousTime > 0L) {
                        ((bytes - previousBytes).coerceAtLeast(0L) * 1000.0 /
                            (now - previousTime).coerceAtLeast(1L) / 1_048_576.0).toFloat()
                    } else {
                        0f
                    }
                    previousBytes = bytes
                    previousTime = now
                    performance = PerformanceState(
                        available = true,
                        uptimeSeconds = json.optDouble("uptime").toFloat(),
                        cpuPercent = json.optDouble("cpu").toFloat(),
                        memoryPercent = json.optDouble("memory").toFloat(),
                        latencyMs = latency,
                        networkMbPerSecond = network,
                        hostname = json.optString("hostname", "Raspberry Pi 4B"),
                        platform = json.optString("platform", "Linux"),
                        python = json.optString("python", "--"),
                    )
                } else {
                    performance = performance.copy(available = false)
                }
                delay((1_000L - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(100L))
            }
        }
    }

    private fun pollPerformance(host: String): Pair<JSONObject, Float>? {
        val payload = "performance_status".toByteArray(Charsets.UTF_8)
        val response = ByteArray(2048)
        val started = SystemClock.elapsedRealtimeNanos()
        return try {
            val socket = client?.openUdpSocket() ?: return null
            socket.use {
                it.soTimeout = 800
                it.send(DatagramPacket(payload, payload.size, InetAddress.getByName(host), 8888))
                val packet = DatagramPacket(response, response.size)
                it.receive(packet)
                val latency = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000f
                JSONObject(String(packet.data, packet.offset, packet.length, Charsets.UTF_8)) to latency
            }
        } catch (_: SocketTimeoutException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun startTelemetry(host: String) {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            var previousSample = 0L
            while (isActive && (state as? ConnectionState.Connected)?.coreHost == host) {
                val started = SystemClock.elapsedRealtime()
                val sample = withContext(Dispatchers.IO) {
                    runCatching {
                        client?.request("GET", "http://$host:8080/api/v1/telemetry")
                    }.getOrNull()
                }
                if (sample != null) {
                    val now = SystemClock.elapsedRealtime()
                    val rate = if (previousSample > 0L) {
                        1000f / (now - previousSample).coerceAtLeast(1L)
                    } else {
                        0f
                    }
                    previousSample = now
                    telemetry = parseTelemetry(sample, rate, now)
                } else if (SystemClock.elapsedRealtime() - telemetry.lastUpdatedElapsed > 2_000L) {
                    telemetry = telemetry.copy(available = false)
                }
                delay((200L - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(40L))
            }
        }
    }

    private fun parseTelemetry(json: JSONObject, rate: Float, now: Long) = TelemetryState(
        available = true,
        pitch = json.optDouble("pitch").toFloat(),
        roll = json.optDouble("roll").toFloat(),
        yaw = json.optDouble("yaw").toFloat(),
        heading = json.optDouble("heading").toFloat(),
        cameraHeading = json.optDouble("camera_heading", json.optDouble("heading")).toFloat(),
        headingAbsolute = json.optBoolean("heading_absolute", false),
        magneticHeading = json.opt("mag_heading")?.takeUnless { it == JSONObject.NULL }?.let {
            (it as? Number)?.toFloat()
        },
        cameraPan = json.optDouble("camera_pan").toFloat(),
        distanceMm = json.optDouble("distance_mm").toFloat(),
        batteryVoltage = json.optDouble("battery_voltage").toFloat(),
        batteryPercent = json.optDouble("battery_percent").toFloat().coerceIn(0f, 100f),
        infraredMask = json.optInt("infrared_mask"),
        sampleRateHz = rate,
        lastUpdatedElapsed = now,
    )

    override fun onCleared() {
        telemetryJob?.cancel()
        performanceJob?.cancel()
        connector?.release()
        connector = null
        client = null
        TCarManager.detach(getApplication())
        super.onCleared()
    }

    private companion object {
        /** 系统 WiFi 确认框 + 连接 + 登录的总等待时间。 */
        const val WIFI_TIMEOUT_MS = 125_000L
    }
}
