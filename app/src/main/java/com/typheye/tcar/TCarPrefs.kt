package com.typheye.tcar

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * 车机登录凭据（账号 / 密码 / 最近一次 SSID）。
 *
 * <p>使用**独立的加密 SharedPreferences**（{@value #FILE_NAME}）：账号密码属于车机内部凭据，
 * 不写进设备库，也不和腕管Pro 的账户信息混在一起。每次进入车况页/添加页都会重新要求登录，
 * 这里只负责"预填上次文本"与成功后保存。</p>
 */
class TCarPrefs(context: Context) {

    private val preferences: SharedPreferences = createPreferences(context.applicationContext)

    var username: String
        get() = preferences.getString(KEY_USERNAME, DEFAULT_USERNAME).orEmpty()
        set(value) = preferences.edit().putString(KEY_USERNAME, value).apply()

    var password: String
        get() = preferences.getString(KEY_PASSWORD, DEFAULT_PASSWORD).orEmpty()
        set(value) = preferences.edit().putString(KEY_PASSWORD, value).apply()

    /** 最近一次成功添加/连接的车机 SSID；从设备卡片进入时可作为兜底。 */
    var lastSsid: String
        get() = preferences.getString(KEY_LAST_SSID, "").orEmpty()
        set(value) = preferences.edit().putString(KEY_LAST_SSID, value).apply()

    fun clearCredentials() {
        preferences.edit()
            .remove(KEY_USERNAME)
            .remove(KEY_PASSWORD)
            .remove(KEY_LAST_SSID)
            .apply()
    }

    private companion object {
        const val FILE_NAME = "tcar_auth"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_LAST_SSID = "last_ssid"
        const val DEFAULT_USERNAME = "tcar"
        const val DEFAULT_PASSWORD = "admin123"

        fun createPreferences(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    FILE_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            } catch (error: Exception) {
                // 个别 ROM 的 Keystore 不可用。此时仍要保证车机页面能打开，
                // 退化为普通 prefs，但会明确记录，便于后续排查。
                Log.w("TCarPrefs", "加密存储不可用，退化为普通 SharedPreferences", error)
                context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            }
        }
    }
}
