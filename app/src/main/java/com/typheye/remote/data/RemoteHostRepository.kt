package com.typheye.remote.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.typheye.wgpro.data.DeviceDatabase

/** 所有调用在 IO 线程执行；加密不可用时报告错误，绝不回退为明文。 */
class RemoteHostRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs by lazy {
        val key = MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(app, "remote_hosts_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    fun trustedFingerprint(id: String): String? = prefs.getString("cert:$id", null)
    fun trustFingerprint(id: String, fingerprint: String) {
        check(prefs.edit().putString("cert:$id", fingerprint).commit()) { "无法保存证书指纹" }
    }
    fun get(id: String): RdpHost? {
        val json = prefs.getString(id, null) ?: return null
        return Gson().fromJson(json, RdpHost::class.java)
    }
    fun save(host: RdpHost) {
        val previous = prefs.getString(host.id, null)
        val oldHost = previous?.let { Gson().fromJson(it, RdpHost::class.java) }
        val edit = prefs.edit().putString(host.id, Gson().toJson(host))
        if (oldHost != null && (oldHost.address != host.address || oldHost.port != host.port)) edit.remove("cert:${host.id}")
        check(edit.commit()) { "无法保存连接资料" }
        try {
            DeviceDatabase(app).use { db ->
                db.upsertWithClass(host.id, host.displayName, DeviceDatabase.TYPE_OTHER, DeviceDatabase.CLASS_RDP,
                    com.typheye.remote.RemoteDevices.isConnected(host.id))
            }
        } catch (e: Exception) {
            val rollback = prefs.edit()
            if (previous == null) rollback.remove(host.id) else rollback.putString(host.id, previous)
            rollback.commit()
            throw e
        }
    }
    fun delete(id: String) {
        check(prefs.edit().remove(id).remove("cert:$id").commit()) { "无法清除连接资料" }
        DeviceDatabase(app).use { it.remove(id) }
    }
}
