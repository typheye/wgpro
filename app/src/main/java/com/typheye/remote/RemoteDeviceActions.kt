package com.typheye.remote

import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.typheye.remote.data.RemoteHostRepository
import com.typheye.wgpro.data.DeviceDatabase
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.function.device.AddDeviceActivity
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder
import com.typheye.wgpro.ui.widget.WGProHint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object RemoteDeviceActions {
    const val EXTRA_HOST_ID = "remote_host_id"
    private val pendingDetails = java.util.WeakHashMap<Fragment, kotlinx.coroutines.Job>()

    @JvmStatic fun detail(fragment: Fragment, id: String, name: String, note: String?, onChanged: Runnable) {
        pendingDetails.remove(fragment)?.cancel()
        val root = fragment.view ?: return
        val app = fragment.requireContext().applicationContext
        pendingDetails[fragment] = fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                val address = try {
                    withContext(Dispatchers.IO) { RemoteHostRepository(app).get(id)?.address }
                        ?.takeIf { it.isNotBlank() } ?: "地址不可用"
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    "地址不可用"
                }
                if (fragment.view === root && fragment.viewLifecycleOwner.lifecycle.currentState
                        .isAtLeast(Lifecycle.State.STARTED)) {
                    showDetail(fragment, id, name, note, address, onChanged)
                }
            } finally {
                val job = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
                if (pendingDetails[fragment] === job) pendingDetails.remove(fragment)
            }
        }
    }

    private fun showDetail(fragment: Fragment, id: String, name: String, note: String?,
                           address: String, onChanged: Runnable) {
        val content = fragment.layoutInflater.inflate(R.layout.sheet_device_detail, null, false)
        content.findViewById<TextView>(R.id.sheet_device_initial).text =
            if (name.isEmpty()) "?" else name.substring(0, name.offsetByCodePoints(0, 1))
        content.findViewById<TextView>(R.id.sheet_device_name).text = name
        val status = content.findViewById<TextView>(R.id.sheet_device_status_version)
        fun updateStatus() {
            val connected = if (RemoteDevices.isConnected(id)) "已连接" else "已断开"
            status.text = "$connected | $address"
        }
        updateStatus()
        content.findViewById<View>(R.id.sheet_device_actions).visibility = View.VISIBLE
        content.findViewById<View>(R.id.sheet_device_more_group).visibility = View.VISIBLE
        content.findViewById<TextView>(R.id.sheet_device_action_primary_label).text = "进入远程桌面"
        content.findViewById<TextView>(R.id.sheet_device_action_secondary_label).text = "编辑设备信息"
        val dialog = WGProAlertDialogBuilder(fragment.requireContext())
            .setTitle("设备详情").setView(content).setNegativeButton("关闭", null).create()
        content.findViewById<View>(R.id.sheet_device_transfer).setOnClickListener {
            dialog.dismissForReplacement()
            open(fragment, id)
        }
        content.findViewById<View>(R.id.sheet_device_logs).setOnClickListener {
            dialog.dismissForReplacement()
            fragment.startActivity(Intent(fragment.requireContext(), AddDeviceActivity::class.java)
                .putExtra(AddDeviceActivity.EXTRA_MODE, AddDeviceActivity.MODE_REMOTE)
                .putExtra(EXTRA_HOST_ID, id))
        }
        content.findViewById<View>(R.id.sheet_device_more).setOnClickListener {
            dialog.dismissForReplacement()
            manage(fragment, id, note, onChanged)
        }
        val listener = Runnable { content.post { updateStatus() } }
        val lifecycle = fragment.viewLifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) dialog.dismiss()
        }
        dialog.setOnDismissListener {
            lifecycle.removeObserver(observer)
            RemoteDevices.removeListener(listener)
            if (fragment.isAdded) onChanged.run()
        }
        dialog.show()
        lifecycle.addObserver(observer)
        RemoteDevices.addListener(listener)

    }

    @JvmStatic fun open(fragment: Fragment, id: String) {
        if (!RemoteDevices.supported()) {
            WGProHint.showInfo(fragment.requireContext(), "远程桌面", "远程桌面需要 Android 8.0 或更高版本的 ARM64 设备。")
            return
        }
        RemoteSessionActivity.open(fragment.requireContext(), id)
    }
    @JvmStatic fun manage(fragment: Fragment, id: String, note: String?, onChanged: Runnable) {
        val app = fragment.requireContext().applicationContext
        WGProAlertDialogBuilder(fragment.requireContext()).setTitle("设备管理")
            .setItems(arrayOf("修改备注", "移除设备")) { _, which ->
                when (which) {
                    0 -> {
                        val field = com.google.android.material.textfield.TextInputEditText(fragment.requireContext())
                        field.setText(note.orEmpty())
                        val layout = com.google.android.material.textfield.TextInputLayout(fragment.requireContext())
                        layout.hint = "备注"; layout.addView(field)
                        WGProAlertDialogBuilder(fragment.requireContext()).setTitle("修改备注").setView(layout)
                            .setNegativeButton("取消", null).setPositiveButton("保存") { _, _ ->
                                val value = field.text.toString().trim()
                                fragment.viewLifecycleOwner.lifecycleScope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { DeviceDatabase(app).use { it.updateNote(id, value) } }
                                        if (fragment.isAdded) onChanged.run()
                                    } catch (e: Exception) {
                                        if (e is kotlinx.coroutines.CancellationException) throw e
                                        if (fragment.isAdded) WGProHint.showError(fragment.requireContext(), "保存失败", e.message ?: "无法保存备注")
                                    }
                                }
                            }.show()
                    }
                    1 -> WGProAlertDialogBuilder(fragment.requireContext()).setTitle("移除远程桌面")
                        .setMessage("移除后将清除这台电脑的连接资料与已保存密码。")
                        .setNegativeButton("取消", null).setPositiveButton("移除") { _, _ ->
                            fragment.viewLifecycleOwner.lifecycleScope.launch {
                                try {
                                    withContext(Dispatchers.IO) { RemoteHostRepository(app).delete(id) }
                                    RemoteSessionActivity.closeForHost(id)
                                    if (fragment.isAdded) onChanged.run()
                                } catch (e: Exception) {
                                    if (e is kotlinx.coroutines.CancellationException) throw e
                                    if (fragment.isAdded) WGProHint.showError(fragment.requireContext(), "移除失败", e.message ?: "无法清除连接资料")
                                }
                            }
                        }.show()
                }
            }.show()
    }
}
