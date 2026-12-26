package dev.shizzi

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HotspotServicePolicyTest {

    @Test
    fun refusesToReplaceAnExistingWifiDownstream() {
        assertFalse(HotspotServicePolicy.canStartWifiDownstream(existingWifiDownstream = true))
    }

    @Test
    fun allowsStartWhenNoWifiDownstreamExists() {
        assertTrue(HotspotServicePolicy.canStartWifiDownstream(existingWifiDownstream = false))
    }

    @Test
    fun acceptsOnlyTheOwnedTestNetworkAsTheSoleUpstream() {
        assertTrue(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("testtun0")))
        assertFalse(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("wlan0")))
        assertFalse(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("testtun0", "rmnet_data0")))
    }
}
