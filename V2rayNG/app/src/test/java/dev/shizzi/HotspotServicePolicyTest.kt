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

    @Test
    fun orphanRecoveryRequiresWifiDownstreamAndOwnedTestNetworkUpstream() {
        val owned = """
            wlan0 - TetheredState - lastError = 0
            Current upstream interface(s): testtun0
        """.trimIndent()
        val userHotspot = """
            wlan0 - TetheredState - lastError = 0
            Current upstream interface(s): rmnet_data0
        """.trimIndent()
        val noWifiDownstream = """
            Current upstream interface(s): testtun0
        """.trimIndent()
        val mixedUpstreams = """
            wlan0 - TetheredState - lastError = 0
            Current upstream interface(s): testtun0 rmnet_data0
        """.trimIndent()

        assertTrue(HotspotServicePolicy.isOwnedOrphanedWifiDownstream(owned))
        assertFalse(HotspotServicePolicy.isOwnedOrphanedWifiDownstream(userHotspot))
        assertFalse(HotspotServicePolicy.isOwnedOrphanedWifiDownstream(noWifiDownstream))
        assertFalse(HotspotServicePolicy.isOwnedOrphanedWifiDownstream(mixedUpstreams))
        assertFalse(HotspotServicePolicy.isOwnedOrphanedWifiDownstream("unreadable"))
    }
}
