package com.typheye.remote.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 只保存会话配置；外观始终由腕管 Pro 的全局主题决定。 */
enum class PasteShortcut { CTRL_SHIFT_V, CTRL_V, SHIFT_INSERT }
enum class SessionOrientation { AUTO, LANDSCAPE, PORTRAIT }
data class RemoteSettings(
    val pasteShortcut: PasteShortcut = PasteShortcut.CTRL_V,
    val sessionOrientation: SessionOrientation = SessionOrientation.AUTO,
    val keepScreenOn: Boolean = true,
    val quickPaste: Boolean = true,
    val showMouseButton: Boolean = true,
    val showKeyboardButton: Boolean = true,
    val pictureInPicture: Boolean = false,
)

class RemoteSettingsRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("remote_settings", Context.MODE_PRIVATE)
    val settings: StateFlow<RemoteSettings> = flow(context)
    fun setBoolean(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }
    fun setString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    fun setShowMouseButton(value: Boolean) = setBoolean("show_mouse", value)
    fun setShowKeyboardButton(value: Boolean) = setBoolean("show_keyboard", value)

    companion object {
        private var state: MutableStateFlow<RemoteSettings>? = null
        private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
        @Synchronized private fun flow(context: Context): StateFlow<RemoteSettings> {
            state?.let { return it }
            val prefs = context.applicationContext.getSharedPreferences("remote_settings", Context.MODE_PRIVATE)
            fun snapshot() = RemoteSettings(
                pasteShortcut = PasteShortcut.entries.firstOrNull { it.name == prefs.getString("paste_shortcut", "CTRL_V") } ?: PasteShortcut.CTRL_V,
                sessionOrientation = SessionOrientation.entries.firstOrNull { it.name == prefs.getString("orientation", "AUTO") } ?: SessionOrientation.AUTO,
                keepScreenOn = prefs.getBoolean("keep_screen_on", true),
                quickPaste = prefs.getBoolean("quick_paste", true),
                showMouseButton = prefs.getBoolean("show_mouse", true),
                showKeyboardButton = prefs.getBoolean("show_keyboard", true),
                pictureInPicture = prefs.getBoolean("picture_in_picture", false),
            )
            val result = MutableStateFlow(snapshot())
            listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> result.value = snapshot() }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            state = result
            return result
        }
    }
}
