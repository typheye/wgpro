package com.typheye.remote

import android.content.Context
import android.os.Build
import com.typheye.wgpro.data.DeviceDatabase
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/** 设备卡片以本进程会话为准，冷启动不沿用数据库中的已连接状态。 */
object RemoteDevices {
    private val connected = ConcurrentHashMap.newKeySet<String>()
    private val writer = Executors.newSingleThreadExecutor()
    private val listeners = CopyOnWriteArrayList<Runnable>()
    private var reset = false
    private var owner: Any? = null
    private var releaseOwner: (() -> Unit)? = null
    @Synchronized fun claimSession(candidate: Any, close: () -> Unit) {
        if (owner === candidate) return
        val previous = releaseOwner
        previous?.invoke()
        owner = candidate
        releaseOwner = close
    }
    @Synchronized fun releaseSession(candidate: Any) {
        if (owner === candidate) { owner = null; releaseOwner = null }
    }
    @JvmStatic fun supported() = Build.VERSION.SDK_INT >= 26 && Build.SUPPORTED_ABIS.contains("arm64-v8a")
    @JvmStatic fun isConnected(id: String) = connected.contains(id)
    @JvmStatic fun addListener(listener: Runnable) { listeners.addIfAbsent(listener) }
    @JvmStatic fun removeListener(listener: Runnable) { listeners.remove(listener) }
    @JvmStatic @Synchronized fun resetStaleOnce(context: Context) {
        if (reset) return
        reset = true
        val app = context.applicationContext
        writer.execute { runCatching { DeviceDatabase(app).use { it.markClassConnectedOffline(DeviceDatabase.CLASS_RDP) } } }
    }
    @Synchronized fun update(context: Context, id: String, active: Boolean, candidate: Any) {
        if (owner !== candidate) return
        resetStaleOnce(context)
        val changed = if (active) connected.add(id) else connected.remove(id)
        val app = context.applicationContext
        writer.execute { runCatching { DeviceDatabase(app).use { it.updateConnection(id, active) } } }
        if (changed) listeners.forEach { listener -> runCatching { listener.run() } }
    }
}
