package com.typheye.remote.data

import java.util.UUID

/** 远程电脑连接资料；密码只存于 Keystore 加密存储。 */
data class RdpHost(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val address: String = "",
    val port: Int = DEFAULT_PORT,
    val username: String = "",
    val domain: String = "",
    val password: String = "",
    val lastConnectedAt: Long = 0L,
) {
    val displayName: String
        get() = name.ifBlank { address }

    val endpoint: String
        get() = if (address.contains(':')) "[$address]:$port" else "$address:$port"

    companion object {
        const val DEFAULT_PORT = 3389
    }
}
