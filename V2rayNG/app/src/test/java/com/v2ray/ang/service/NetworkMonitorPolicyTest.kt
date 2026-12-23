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

    @Test
    fun staleCapabilitiesCannotPublishAnOldUnderlyingNetwork() {
        assertFalse(shouldPublishUnderlyingNetworks(true, "wifi-new", "cellular-old"))
    }

    @Test
    fun unregisteredMonitorDoesNotPublishUnderlyingNetworks() {
        assertFalse(shouldPublishUnderlyingNetworks(false, "wifi-current", "wifi-current"))
    }

    @Test
    fun staleHandoverDoesNotReloadCoreAfterNewNetworkArrives() {
        assertFalse(shouldHandleHandover(true, "wifi-new", "cellular-old"))
    }

    @Test
    fun unregisteredMonitorDoesNotHandlePendingHandover() {
        assertFalse(shouldHandleHandover(false, "wifi-current", "wifi-current"))
    }
}
