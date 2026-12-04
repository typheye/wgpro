package com.typheye.remote.rdp

import org.junit.Assert.*
import org.junit.Test

class RemoteCertificateTest {
    @Test fun positiveActionSurvivesSubsequentDialogDismiss() {
        val request = RemoteCertificate("example:3389", "fingerprint", false)
        request.answer(true)
        request.answer(false)
        assertTrue(request.await(10))
    }
    @Test fun cancellationCannotBeReversedByLatePositiveAction() {
        val request = RemoteCertificate("example:3389", "fingerprint", true)
        request.answer(false)
        request.answer(true)
        assertFalse(request.await(10))
        assertTrue(request.resolved)
    }
    @Test fun unansweredRequestTimesOutWithoutTrusting() {
        val request = RemoteCertificate("example:3389", "fingerprint", false)
        assertFalse(request.await(1))
        request.answer(false)
        assertFalse(request.await(10))
    }
}
