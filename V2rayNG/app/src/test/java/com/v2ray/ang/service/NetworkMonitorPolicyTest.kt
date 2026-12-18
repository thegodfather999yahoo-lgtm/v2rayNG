package com.v2ray.ang.service

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NetworkMonitorPolicyTest {
    @Test
    fun staleOldNetworkLossCannotClearCurrentUpstream() {
        assertFalse(isCurrentUpstream("wifi-new", "cellular-old"))
    }

    @Test
    fun currentNetworkLossClearsCurrentUpstream() {
        assertTrue(isCurrentUpstream("wifi-current", "wifi-current"))
    }
}
