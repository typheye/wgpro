package com.typheye.remote

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.typheye.remote.data.RdpHost
import com.typheye.remote.data.RemoteHostRepository
import com.typheye.wgpro.R
import com.typheye.wgpro.ui.widget.WGProHint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** 由 AddDeviceActivity 承载，系统栏、毛玻璃应用栏及滚动留白沿用宿主页。 */
class RemoteHostEditorFragment : Fragment(R.layout.fragment_remote_host_editor) {
    private var host: RdpHost? = null
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val save = view.findViewById<View>(R.id.remote_host_save)
        save.isEnabled = false
        val app = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val id = arguments?.getString(RemoteDeviceActions.EXTRA_HOST_ID)
                host = withContext(Dispatchers.IO) {
                    if (id == null) RdpHost(id = "rdp:${UUID.randomUUID()}")
                    else RemoteHostRepository(app).get(id) ?: error("连接资料不存在，请重新添加")
                }
                if (savedInstanceState == null) bind(view, requireNotNull(host))
                else field(view, R.id.remote_password).setText(host?.password.orEmpty())
                save.isEnabled = true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (isAdded) WGProHint.showError(requireContext(), "读取失败", e.message ?: "无法读取连接资料")
            }
        }
        save.setOnClickListener { save(view) }
    }
    private fun field(view: View, id: Int) = view.findViewById<TextInputEditText>(id)
    private fun bind(view: View, host: RdpHost) {
        field(view, R.id.remote_name).setText(host.name)
        field(view, R.id.remote_address).setText(host.address)
        field(view, R.id.remote_port).setText(host.port.toString())
        field(view, R.id.remote_username).setText(host.username)
        field(view, R.id.remote_domain).setText(host.domain)
        field(view, R.id.remote_password).setText(host.password)
        view.findViewById<MaterialSwitch>(R.id.remote_save_password).isChecked = host.password.isNotEmpty()
    }
    private fun save(view: View) {
        val previous = host ?: return
        fun text(id: Int) = field(view, id).text.toString().trim()
        val address = text(R.id.remote_address).removePrefix("[").removeSuffix("]")
        val port = text(R.id.remote_port).toIntOrNull()
        val error = when {
            address.isBlank() || address.any { it.isWhitespace() } || address.contains('/') -> "请输入有效的电脑地址，不包含协议或路径"
            port == null || port !in 1..65535 -> "端口应为 1–65535"
            text(R.id.remote_username).isBlank() -> "请输入用户名"
            else -> null
        }
        val errorView = view.findViewById<TextView>(R.id.remote_editor_error)
        errorView.visibility = if (error == null) View.GONE else View.VISIBLE
        errorView.text = error
        if (error != null) return
        val next = previous.copy(name = text(R.id.remote_name), address = address, port = port!!,
            username = text(R.id.remote_username), domain = text(R.id.remote_domain),
            password = if (view.findViewById<MaterialSwitch>(R.id.remote_save_password).isChecked)
                field(view, R.id.remote_password).text.toString() else "")
        val app = requireContext().applicationContext
        val save = view.findViewById<View>(R.id.remote_host_save)
        save.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { RemoteHostRepository(app).save(next) }
                if (isAdded) requireActivity().finish()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (isAdded) {
                    save.isEnabled = true
                    WGProHint.showError(requireContext(), "保存失败", e.message ?: "无法加密保存连接资料")
                }
            }
        }
    }
}
