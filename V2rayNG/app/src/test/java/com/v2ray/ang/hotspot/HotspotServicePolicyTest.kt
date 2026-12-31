package com.v2ray.ang.hotspot

import java.net.Inet6Address
import dev.shizzi.HelperSessionState
import dev.shizzi.HotspotServicePolicy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HotspotServicePolicyTest {
    @Test
    fun engineApiSupportMatchesAndroid12Minimum() {
        assertFalse(HotspotServicePolicy.isEngineApiSupported(30))
        assertTrue(HotspotServicePolicy.isEngineApiSupported(31))
        assertTrue(HotspotServicePolicy.isEngineApiSupported(36))
    }

    @Test
    fun startWithoutRoutingEngineFailsClosed() {
        val result = HotspotServicePolicy.start(engineReady = false)
        assertEquals(HelperSessionState.ERROR, result.state)
        assertEquals(
            "Hotspot engine is not attached; refusing to start without VPN routing.",
            result.detail,
        )
    }

    @Test
    fun onlyVpnRequiredWifiModeCanStart() {
        assertNull(HotspotServicePolicy.startProblem("ALWAYS", "OFF", true))
        assertNotNull(HotspotServicePolicy.startProblem("AUTO", "OFF", true))
        assertNotNull(HotspotServicePolicy.startProblem("NEVER", "OFF", true))
        assertNotNull(HotspotServicePolicy.startProblem("ALWAYS", "ON", true))
        assertNotNull(HotspotServicePolicy.startProblem("ALWAYS", "OFF", false))
    }

    @Test
    fun dnsAcceptsIpv4LiteralAndRejectsIpv6OrInvalidAddress() {
        assertEquals("1.1.1.1", HotspotServicePolicy.parseIpv4Literal("1.1.1.1")?.hostAddress)
        assertNull(HotspotServicePolicy.parseIpv4Literal("2001:4860:4860::8888"))
        assertNull(HotspotServicePolicy.parseIpv4Literal("256.1.1.1"))
        assertNull(HotspotServicePolicy.parseIpv4Literal("dns.example"))
    }

    @Test
    fun dnsAcceptsNumericIpv4AndIpv6LiteralsAndRejectsHostnames() {
        assertEquals("1.1.1.1", HotspotServicePolicy.parseIpLiteral("1.1.1.1")?.hostAddress)
        assertTrue(HotspotServicePolicy.parseIpLiteral("2001:4860:4860::8888") is Inet6Address)
        assertNull(HotspotServicePolicy.parseIpLiteral("dns.example"))
        assertNull(HotspotServicePolicy.parseIpLiteral(":::"))
        assertNull(HotspotServicePolicy.parseIpLiteral("2001:4860:4860::8888%wlan0"))
    }

    @Test
    fun upstreamMustBeExactlyTheOwnedTestNetwork() {
        assertTrue(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("testtun0")))
        assertFalse(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("wlan0")))
        assertFalse(HotspotServicePolicy.isSoleUpstream("testtun0", listOf("testtun0", "rmnet0")))
        assertFalse(HotspotServicePolicy.isSoleUpstream("testtun0", emptyList()))
    }

    @Test
    fun cleanupRetriesWhileDownstreamOrOwnedResourcesRemain() {
        assertTrue(HotspotServicePolicy.shouldRetryCleanup(downstreamMayBeUp = true, resourcesReleased = false))
        assertTrue(HotspotServicePolicy.shouldRetryCleanup(downstreamMayBeUp = false, resourcesReleased = false))
        assertFalse(HotspotServicePolicy.shouldRetryCleanup(downstreamMayBeUp = false, resourcesReleased = true))
    }

    @Test
    fun repeatedStopIsIdempotent() {
        val first = HotspotServicePolicy.stop()
        val second = HotspotServicePolicy.stop()
        assertEquals(first, second)
        assertEquals(HelperSessionState.IDLE, second.state)
    }

    @Test
    fun detectsWifiDownstreamFromTetheringStateOutput() {
        assertTrue(HotspotServicePolicy.hasWifiDownstream("wlan0 - TetheredState - serving"))
        assertFalse(HotspotServicePolicy.hasWifiDownstream("wlan0 - AvailableState - idle"))
        assertFalse(HotspotServicePolicy.hasWifiDownstream("no tethered interfaces"))
    }

    @Test
    fun tetheringParserIgnoresUnrelatedInterfaceMentionsAndAcceptsIndentedHints() {
        val output = """
                unrelated interface: wlan0
                  CURRENT UPSTREAM: testtun12
                other upstream-looking text: rmnet0
            """.trimIndent()

        assertEquals(listOf("testtun12"), HotspotServicePolicy.parseUpstreams(output))
        assertFalse(
            HotspotServicePolicy.hasWifiDownstream(
                "wlan0 - AvailableState - idle\nrmnet0 - TetheredState - serving",
            ),
        )
        assertTrue(
            HotspotServicePolicy.hasWifiDownstream(
                "  wlan1 - TetheredState - serving",
            ),
        )
    }

    @Test
    fun extractsUpstreamInterfacesFromTetheringOutput() {
        val output = """
            Current upstream interface(s): testtun0
            Other status: wlan0
        """.trimIndent()
        assertEquals(listOf("testtun0"), HotspotServicePolicy.parseUpstreams(output))
        assertEquals(
            listOf("rmnet_data0"),
            HotspotServicePolicy.parseUpstreams("Current upstream: rmnet_data0"),
        )
    }
}
