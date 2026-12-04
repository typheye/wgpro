package com.typheye.remote.rdp

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Native 验证线程等待用户确认；退出和取消都会立即唤醒。 */
class RemoteCertificate(val endpoint: String, val fingerprint: String, val changed: Boolean) {
    private val latch = CountDownLatch(1)
    @Volatile var resolved = false; private set
    @Volatile private var accepted = false
    @Synchronized fun answer(trust: Boolean) {
        if (resolved) return
        accepted = trust; resolved = true; latch.countDown()
    }
    fun await(timeoutMs: Long = 90_000): Boolean = latch.await(timeoutMs, TimeUnit.MILLISECONDS) && accepted
}

