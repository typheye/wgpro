package com.typheye.tcar

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.net.Inet4Address

/**
 * Typheye Car 车机 WiFi 的扫描与连接。
 *
 * <p>车机 AP 与腕管Pro 的上网网络是两件事：</p>
 * <ul>
 *   <li>连接车机走 {@link WifiNetworkSpecifier}（Android 10+，必须由系统弹窗确认）；
 *       Android 9 及以下退回旧的 {@link WifiConfiguration}。</li>
 *   <li>连接成功后把**进程默认网络**固定回原来的上网网络，只把 tCar 的 HTTP/UDP/MJPEG
 *       显式绑定到车机 {@link Network}，避免腕管Pro 在车机局域网里离线。</li>
 *   <li>会话结束（离开车况页/添加页）时释放请求，车机 WiFi 随之断开。</li>
 * </ul>
 */
object TCarWifi {

    /** 车机 SSID 前缀：大小写敏感，且保留末尾空格。 */
    const val SSID_PREFIX = "Typheye Car "

    /** 车机 WiFi 固定密码（用户确认可硬编码）。 */
    const val PASSWORD = "hitypheye"

    /**
     * 车机发现入口。这个地址只负责返回设备清单；真正的 Core host 地址
     * 要从 {@code devices[].ip} 读取，不能把它当成固定 Core host。
     */
    const val DISCOVERY_HOST = "192.168.66.1"

    /** 设备库里的 tCar 设备 id 前缀。 */
    const val DEVICE_ID_PREFIX = "tcar:"

    @JvmStatic
    fun deviceId(ssid: String): String = DEVICE_ID_PREFIX + ssid

    @JvmStatic
    fun ssidOfDeviceId(id: String?): String? {
        if (id == null || !id.startsWith(DEVICE_ID_PREFIX)) return null
        return id.substring(DEVICE_ID_PREFIX.length)
    }

    @JvmStatic
    fun isWifiEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return false
        return manager.isWifiEnabled
    }

    @JvmStatic
    fun wifiSettingsIntent(): Intent = Intent(Settings.ACTION_WIFI_SETTINGS)

    @JvmStatic
    fun locationSettingsIntent(): Intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)

    /**
     * 扫描附近 WiFi 所需的运行时权限。
     *
     * <p>Android 13+ 官方 API 虽然新增了 {@code NEARBY_WIFI_DEVICES}，但部分 Android 14
     * ROM 的 {@link WifiManager#startScan()} 仍会检查精确定位权限，只申请附近设备权限会出现
     * “UID has no location permission”并且扫描结果始终为空。这里同时申请两者，兼容原生与 OEM 行为。</p>
     */
    @JvmStatic
    fun scanPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    @JvmStatic
    fun hasScanPermission(context: Context): Boolean =
        scanPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        }

    /** Android 12 及以下扫描 WiFi 还要求系统位置信息开关打开。 */
    @JvmStatic
    fun needsLocationServices(): Boolean = Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2

    @JvmStatic
    fun locationServicesEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    /** 移除该 SSID 已保存的旧式 WiFi 配置（Android 9 及以下连接时会写入）。 */
    @JvmStatic
    fun forgetSavedNetworks(context: Context, ssid: String) {
        val manager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        try {
            manager.configuredNetworks
                ?.filter { it.SSID == quoted(ssid) }
                ?.forEach { manager.removeNetwork(it.networkId) }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                manager.saveConfiguration()
            }
        } catch (_: Exception) {
            // 部分 ROM 不允许移除系统保存的网络；这里只是尽力清理，不阻断移除设备。
        }
    }

    private fun quoted(ssid: String): String = "\"$ssid\""
}

/** 一次附近 WiFi 扫描。扫描结束或调用 [stop] 后自动注销广播接收器。 */
class TCarWifiScanner(private val context: Context) {

    interface Listener {
        fun onResults(ssids: List<String>)
        fun onError(message: String)
    }

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var receiver: BroadcastReceiver? = null
    private var finished = false
    private var listener: Listener? = null

    fun start(listener: Listener) {
        stop()
        this.listener = listener
        finished = false
        if (!TCarWifi.hasScanPermission(appContext)) {
            listener.onError("缺少扫描附近 WiFi 所需的权限")
            return
        }
        val manager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (manager == null) {
            listener.onError("当前设备不支持 WiFi")
            return
        }
        if (!manager.isWifiEnabled) {
            listener.onError("WLAN 未开启")
            return
        }
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        val scanReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                finish(manager)
            }
        }
        receiver = scanReceiver
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(scanReceiver, filter)
            }
        } catch (error: Exception) {
            listener.onError("无法监听 WiFi 扫描：" + (error.message ?: "未知错误"))
            return
        }
        // startScan 可能因系统节流返回 false；此时读缓存结果即可，不必干等 4 秒。
        val started = try {
            manager.startScan()
        } catch (error: Exception) {
            listener.onError(scanErrorMessage("无法启动 WiFi 扫描", error))
            return
        }
        if (started) {
            handler.postDelayed({ finish(manager) }, SCAN_TIMEOUT_MS)
        } else {
            handler.postDelayed({ finish(manager) }, THROTTLED_FINISH_DELAY_MS)
        }
    }

    fun stop() {
        receiver?.let {
            runCatching { appContext.unregisterReceiver(it) }
        }
        receiver = null
        handler.removeCallbacksAndMessages(null)
        finished = true
        listener = null
    }

    private fun finish(manager: WifiManager) {
        if (finished) return
        finished = true
        receiver?.let {
            runCatching { appContext.unregisterReceiver(it) }
        }
        receiver = null
        handler.removeCallbacksAndMessages(null)
        val current = listener ?: return
        listener = null
        val ssids = try {
            manager.scanResults
                .mapNotNull { it.SSID }
                .filter { it.startsWith(TCarWifi.SSID_PREFIX) }
                .distinct()
                .sorted()
        } catch (error: Exception) {
            current.onError("读取 WiFi 扫描结果失败：" + (error.message ?: "未知错误"))
            return
        }
        current.onResults(ssids)
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 4_000L

        /** startScan 被系统节流时的兜底等待：给缓存结果一点时间刷新即可。 */
        const val THROTTLED_FINISH_DELAY_MS = 350L

        fun scanErrorMessage(prefix: String, error: Exception): String {
            val raw = error.message ?: "未知错误"
            return if (error is SecurityException ||
                raw.contains("location permission", ignoreCase = true)
            ) {
                "$prefix：缺少定位权限，请下拉刷新并授权后再试"
            } else {
                "$prefix：$raw"
            }
        }
    }
}

/**
 * 连接一台车机 WiFi，并交付该车机对应的 {@link Network}。
 *
 * <p>同一时间只保留一个连接；再次 [connect] 会先释放上一个。页面退出时调用 [release]。</p>
 */
class TCarWifiConnector(private val context: Context) {

    interface Listener {
        fun onConnected(network: Network)
        fun onFailed(message: String)
    }

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var network: Network? = null
        private set

    @Volatile
    var ssid: String? = null
        private set

    /** 连接成功后再断开（例如系统回收了 request）时通知页面。 */
    @Volatile
    var onNetworkLost: (() -> Unit)? = null

    private var callback: ConnectivityManager.NetworkCallback? = null
    private var legacyCallback: ConnectivityManager.NetworkCallback? = null
    private var legacyNetworkId = -1
    private var delivered = false
    private var released = true
    private var legacyPoller: Runnable? = null

    fun connect(targetSsid: String, listener: Listener) {
        connect(targetSsid, listener, true)
    }

    /**
     * @param preserveInternet true：车机会话期间让腕管Pro继续走原上网网络；
     *        false：把进程默认网络绑到车机，供内置浏览器直接访问 192.168.66.1。
     */
    fun connect(targetSsid: String, listener: Listener, preserveInternet: Boolean) {
        release(disconnectWifi = false)
        released = false
        delivered = false
        ssid = targetSsid
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            connectWithSpecifier(targetSsid, listener, preserveInternet)
        } else {
            connectLegacy(targetSsid, listener, preserveInternet)
        }
    }

    /**
     * 释放车机连接。
     *
     * @param disconnectWifi 是否同时断开/清理 WiFi。页面正常退出传 true；
     *        只是切换连接时传 false。
     */
    @JvmOverloads
    fun release(disconnectWifi: Boolean = true) {
        released = true
        legacyPoller?.let { mainHandler.removeCallbacks(it) }
        legacyPoller = null
        callback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        callback = null
        legacyCallback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        legacyCallback = null
        // 解除进程绑定：tCar 连接期间为了保持腕管Pro 在线曾绑定到原上网网络。
        runCatching { connectivityManager.bindProcessToNetwork(null) }
        if (!disconnectWifi) {
            network = null
            ssid = null
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val manager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (manager != null) {
                try {
                    if (legacyNetworkId != -1) {
                        @Suppress("DEPRECATION")
                        manager.disableNetwork(legacyNetworkId)
                        manager.removeNetwork(legacyNetworkId)
                        @Suppress("DEPRECATION")
                        manager.saveConfiguration()
                        legacyNetworkId = -1
                    }
                    @Suppress("DEPRECATION")
                    manager.disconnect()
                    @Suppress("DEPRECATION")
                    manager.reconnect()
                } catch (_: Exception) {
                }
            }
        }
        network = null
        ssid = null
    }

    // ---------------------------------------------------------------- API 29+

    private fun connectWithSpecifier(targetSsid: String, listener: Listener,
                                      preserveInternet: Boolean) {
        if (!TCarWifi.hasScanPermission(appContext)) {
            fail(listener, "缺少附近 WiFi 权限")
            return
        }
        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(targetSsid)
            .setWpa2Passphrase(TCarWifi.PASSWORD)
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build()
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (released || delivered) return
                delivered = true
                this@TCarWifiConnector.network = network
                if (preserveInternet) keepProcessOnline(network)
                else runCatching { connectivityManager.bindProcessToNetwork(network) }
                mainHandler.post {
                    if (!released) listener.onConnected(network)
                }
            }

            override fun onUnavailable() {
                if (released || delivered) return
                delivered = true
                mainHandler.post {
                    if (!released) {
                        listener.onFailed("未能连接车机 WiFi（可能取消了确认，或密码不匹配）")
                    }
                }
            }

            override fun onLost(network: Network) {
                if (this@TCarWifiConnector.network != network) return
                this@TCarWifiConnector.network = null
                mainHandler.post {
                    if (!released) onNetworkLost?.invoke()
                }
            }
        }
        callback = networkCallback
        try {
            connectivityManager.requestNetwork(request, networkCallback, REQUEST_TIMEOUT_MS)
        } catch (error: Exception) {
            fail(listener, "无法请求连接车机 WiFi：" + (error.message ?: "未知错误"))
        }
    }

    // ---------------------------------------------------------------- API < 29

    @Suppress("DEPRECATION")
    private fun connectLegacy(targetSsid: String, listener: Listener, preserveInternet: Boolean) {
        val manager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (manager == null) {
            fail(listener, "当前设备不支持 WiFi")
            return
        }
        if (!manager.isWifiEnabled) {
            fail(listener, "WLAN 未开启")
            return
        }
        val configuration = WifiConfiguration().apply {
            SSID = "\"$targetSsid\""
            preSharedKey = "\"${TCarWifi.PASSWORD}\""
            allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
        }
        try {
            manager.configuredNetworks
                ?.filter { it.SSID == configuration.SSID }
                ?.forEach { manager.removeNetwork(it.networkId) }
            val networkId = manager.addNetwork(configuration)
            if (networkId == -1) {
                fail(listener, "无法添加车机 WiFi 配置")
                return
            }
            legacyNetworkId = networkId
            manager.disconnect()
            if (!manager.enableNetwork(networkId, true)) {
                fail(listener, "无法启用车机 WiFi 配置")
                return
            }
            manager.reconnect()
        } catch (error: Exception) {
            fail(listener, "连接车机 WiFi 失败：" + (error.message ?: "未知错误"))
            return
        }

        val startedAt = SystemClock.elapsedRealtime()
        val poller = object : Runnable {
            override fun run() {
                if (released || delivered) return
                val info = runCatching { manager.connectionInfo }.getOrNull()
                val connectedSsid = info?.ssid?.trim('"')
                if (connectedSsid == targetSsid &&
                    info.ipAddress != 0 &&
                    info.supplicantState == SupplicantState.COMPLETED
                ) {
                    val candidate = findCarNetwork()
                    if (candidate != null) {
                        delivered = true
                        legacyPoller = null
                        network = candidate
                        if (preserveInternet) keepProcessOnline(candidate)
                        else runCatching { connectivityManager.bindProcessToNetwork(candidate) }
                        watchLegacyNetwork(candidate)
                        mainHandler.post {
                            if (!released) listener.onConnected(candidate)
                        }
                        return
                    }
                }
                if (SystemClock.elapsedRealtime() - startedAt > LEGACY_TIMEOUT_MS) {
                    fail(listener, "连接车机 WiFi 超时")
                    return
                }
                mainHandler.postDelayed(this, LEGACY_POLL_INTERVAL_MS)
            }
        }
        legacyPoller = poller
        mainHandler.postDelayed(poller, LEGACY_POLL_INTERVAL_MS)
    }

    @Suppress("DEPRECATION")
    private fun findCarNetwork(): Network? {
        return try {
            val wifiNetworks = connectivityManager.allNetworks.filter { net ->
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
            wifiNetworks.firstOrNull { isCarLink(connectivityManager.getLinkProperties(it)) }
                ?: wifiNetworks.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun isCarLink(properties: LinkProperties?): Boolean {
        val addresses = properties?.linkAddresses ?: return false
        return addresses.any { link ->
            val address = link.address
            address is Inet4Address &&
                address.hostAddress?.startsWith("192.168.66.") == true
        }
    }

    private fun watchLegacyNetwork(car: Network) {
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                if (network != car) return
                if (this@TCarWifiConnector.network != car) return
                this@TCarWifiConnector.network = null
                mainHandler.post {
                    if (!released) onNetworkLost?.invoke()
                }
            }
        }
        legacyCallback = networkCallback
        runCatching {
            connectivityManager.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build(),
                networkCallback,
            )
        }
    }

    // ---------------------------------------------------------------- shared

    /**
     * 车机 AP 通常没有外网。把进程默认网络绑回一个可上网的网络，
     * tCar 自身的 socket 仍然显式使用车机 {@link Network}。
     */
    private fun keepProcessOnline(car: Network) {
        val candidate = try {
            val networks = connectivityManager.allNetworks.filter { it != car }
            networks.firstOrNull { net ->
                connectivityManager.getNetworkCapabilities(net)?.let { capabilities ->
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                } == true
            } ?: networks.firstOrNull { net ->
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        } catch (_: Exception) {
            null
        }
        if (candidate != null) {
            runCatching { connectivityManager.bindProcessToNetwork(candidate) }
        }
    }

    private fun fail(listener: Listener, message: String) {
        if (released || delivered) return
        delivered = true
        mainHandler.post {
            if (!released) listener.onFailed(message)
        }
    }

    private companion object {
        const val REQUEST_TIMEOUT_MS = 120_000
        const val LEGACY_TIMEOUT_MS = 30_000L
        const val LEGACY_POLL_INTERVAL_MS = 400L
    }
}
