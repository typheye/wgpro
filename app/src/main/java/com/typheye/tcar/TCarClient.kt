package com.typheye.tcar

import android.net.Network
import org.json.JSONObject
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.URL

/**
 * tCar 车机接口客户端。
 *
 * <p>所有请求都**显式走车机 [network]**，不依赖进程默认网络：
 * 这样腕管Pro 的账户/消息仍走原来的上网网络，车机局域网只承载 tCar 流量。</p>
 */
class TCarClient(val network: Network) {

    fun openConnection(address: String): HttpURLConnection {
        val connection = network.openConnection(URL(address)) as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.useCaches = false
        return connection
    }

    /** 性能上报用 UDP：socket 必须先绑定到车机网络。 */
    fun openUdpSocket(): DatagramSocket {
        val socket = DatagramSocket()
        network.bindSocket(socket)
        return socket
    }

    /**
     * 按原 tCar 协议发现 Core host：
     * GET {@value TCarWifi#DISCOVERY_HOST}/test，再从 {@code devices} 中找到
     * {@code name == "Core host" && status == true} 项的实际 {@code ip}。
     *
     * <p>发现入口与 Core host 不是同一个地址；Core host 可以是车机局域网中的任意有效
     * IPv4，后续登录、遥测和视频流都必须使用这里返回的地址。</p>
     */
    fun discoverCoreHost(): String {
        val json = request("GET", "http://${TCarWifi.DISCOVERY_HOST}/test")
        val devices = json.getJSONArray("devices")
        for (index in 0 until devices.length()) {
            val device = devices.getJSONObject(index)
            if (device.optString("name") != "Core host" || !device.optBoolean("status")) {
                continue
            }
            val address = device.optString("ip").trim()
            val parsed = runCatching { Inet4Address.getByName(address) }.getOrNull()
            if (parsed != null && !parsed.isAnyLocalAddress && !parsed.isLoopbackAddress) {
                return address
            }
        }
        error("Core host is offline")
    }

    fun login(host: String, username: String, password: String) {
        val body = JSONObject()
            .put("username", username)
            .put("password", password)
            .toString()
        if (request("POST", "http://$host:8080/api/login", body).optInt("status") != 1) {
            error("Invalid username or password")
        }
    }

    fun request(method: String, address: String, body: String? = null): JSONObject {
        val connection = openConnection(address)
        return try {
            connection.requestMethod = method
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val content = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val reason = runCatching { JSONObject(content).optString("error") }.getOrNull()
                error(reason?.takeIf { it.isNotBlank() } ?: "Connection failed ($status)")
            }
            JSONObject(content)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 2_500
        const val READ_TIMEOUT_MS = 4_000
    }
}
