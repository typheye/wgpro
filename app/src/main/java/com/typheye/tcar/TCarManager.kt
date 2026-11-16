package com.typheye.tcar

import android.content.Context
import android.net.Network
import com.typheye.wgpro.data.DeviceDatabase
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 当前车机会话（同一时间只连接一台 Typheye Car）。
 *
 * <p>设备页卡片不直接轮询网络，而是读这里的进程内状态；连接/断开时通知监听者刷新。
 * 车机连接仍由 {@link TCarWifiConnector} 持有，离开车况页时释放。</p>
 */
object TCarManager {

    @Volatile
    private var sessionDeviceId: String? = null

    @Volatile
    private var sessionNetwork: Network? = null

    @Volatile
    private var sessionCoreHost: String? = null

    /** 设备页完成凭据预检后，把仍然存活的连接交给 TCarActivity 接管。 */
    @Volatile
    private var preparedConnector: TCarWifiConnector? = null

    @Volatile
    private var staleChecked = false

    private val listeners = CopyOnWriteArrayList<Runnable>()

    @JvmStatic
    fun isConnected(deviceId: String?): Boolean =
        deviceId != null && sessionDeviceId == deviceId && sessionNetwork != null

    @JvmStatic
    fun activeDeviceId(): String? = sessionDeviceId

    @JvmStatic
    fun activeNetwork(): Network? = sessionNetwork

    @JvmStatic
    fun activeCoreHost(): String? = sessionCoreHost

    /** 会话建立：记录当前车机、把设备库状态置为已连接，并通知设备页。 */
    @JvmStatic
    fun attach(context: Context, deviceId: String, network: Network) {
        attach(context, deviceId, network, null, null)
    }

    /** 凭据预检成功后携带 Wi-Fi 会话、Core host 和连接器进入车况页。 */
    @JvmStatic
    fun attach(context: Context, deviceId: String, network: Network, coreHost: String?,
               connector: TCarWifiConnector?) {
        preparedConnector?.takeUnless { it === connector }?.release()
        preparedConnector = connector
        sessionDeviceId = deviceId
        sessionNetwork = network
        sessionCoreHost = coreHost
        updateDatabase(context, deviceId, true)
        notifyListeners()
    }

    /** TCarActivity 接管设备页预检建立的连接。 */
    @JvmStatic
    fun takePreparedConnector(deviceId: String): TCarWifiConnector? {
        if (sessionDeviceId != deviceId) return null
        val connector = preparedConnector ?: return null
        preparedConnector = null
        return connector
    }

    /** 会话结束：清除进程内状态并更新设备库。 */
    @JvmStatic
    fun detach(context: Context?) {
        val previous = sessionDeviceId
        preparedConnector?.release()
        preparedConnector = null
        sessionDeviceId = null
        sessionNetwork = null
        sessionCoreHost = null
        if (previous != null) {
            updateDatabase(context, previous, false)
        }
        notifyListeners()
    }

    /** 移除某台车机时，如果它正在连接，先结束会话。 */
    @JvmStatic
    fun detachIfActive(context: Context?, deviceId: String) {
        if (sessionDeviceId == deviceId) {
            detach(context)
        }
    }

    @JvmStatic
    fun addListener(listener: Runnable) {
        listeners.addIfAbsent(listener)
    }

    @JvmStatic
    fun removeListener(listener: Runnable) {
        listeners.remove(listener)
    }

    /**
     * 进程重启后，设备库里的 {@code connected=1} 一定是上次遗留的。
     * 每进程只纠正一次，避免设备页每次刷新都写库。
     */
    @JvmStatic
    fun resetStaleOnce(context: Context) {
        if (staleChecked) return
        staleChecked = true
        try {
            DeviceDatabase(context.applicationContext).use { database ->
                database.markClassConnectedOffline(DeviceDatabase.CLASS_TCAR)
            }
        } catch (_: Exception) {
        }
    }

    private fun updateDatabase(context: Context?, deviceId: String, connected: Boolean) {
        if (context == null) return
        try {
            DeviceDatabase(context.applicationContext).use { database ->
                database.updateConnection(deviceId, connected)
            }
        } catch (_: Exception) {
        }
    }

    private fun notifyListeners() {
        for (listener in listeners) {
            runCatching { listener.run() }
        }
    }
}
