package com.typheye.remote

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.materialswitch.MaterialSwitch
import com.typheye.remote.data.RemoteSettingsRepository
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder

/** 与关于应用共用 SettingsActivity 容器、毛玻璃应用栏、滚动 inset 和转场。 */
class RemoteDesktopSettingsFragment : Fragment(R.layout.fragment_remote_settings) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val repository = RemoteSettingsRepository(requireContext())
        val config = repository.settings.value
        fun toggle(rowId: Int, switchId: Int, key: String, initial: Boolean) {
            val control = view.findViewById<MaterialSwitch>(switchId)
            control.isChecked = initial
            control.setOnCheckedChangeListener { _, checked -> repository.setBoolean(key, checked) }
            view.findViewById<View>(rowId).setOnClickListener { control.toggle() }
        }
        toggle(R.id.remote_row_keep_screen_on, R.id.remote_switch_keep_screen_on, "keep_screen_on", config.keepScreenOn)
        toggle(R.id.remote_row_quick_paste, R.id.remote_switch_quick_paste, "quick_paste", config.quickPaste)
        toggle(R.id.remote_row_show_mouse, R.id.remote_switch_show_mouse, "show_mouse", config.showMouseButton)
        toggle(R.id.remote_row_show_keyboard, R.id.remote_switch_show_keyboard, "show_keyboard", config.showKeyboardButton)
        toggle(R.id.remote_row_picture_in_picture, R.id.remote_switch_picture_in_picture,
            "picture_in_picture", config.pictureInPicture)
        fun choice(rowId: Int, summaryId: Int, title: String, labels: Array<String>, values: Array<String>, current: String, key: String) {
            val summary = view.findViewById<TextView>(summaryId)
            summary.text = labels[values.indexOf(current).coerceAtLeast(0)]
            view.findViewById<View>(rowId).setOnClickListener {
                WGProAlertDialogBuilder(requireContext()).setTitle(title).setItems(labels) { _, index ->
                    repository.setString(key, values[index])
                    summary.text = labels[index]
                }.show()
            }
        }
        choice(R.id.remote_row_orientation, R.id.remote_summary_orientation, "屏幕方向",
            arrayOf("自适应", "横屏", "竖屏"), arrayOf("AUTO", "LANDSCAPE", "PORTRAIT"), config.sessionOrientation.name, "orientation")
        choice(R.id.remote_row_paste_shortcut, R.id.remote_summary_paste_shortcut, "粘贴快捷键",
            arrayOf("Ctrl+V", "Ctrl+Shift+V", "Shift+Insert"), arrayOf("CTRL_V", "CTRL_SHIFT_V", "SHIFT_INSERT"), config.pasteShortcut.name, "paste_shortcut")
    }
}
