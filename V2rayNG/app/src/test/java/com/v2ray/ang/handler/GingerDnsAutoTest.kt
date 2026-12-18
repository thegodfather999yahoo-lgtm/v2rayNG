package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GingerDnsAutoTest {

    @Test
    fun exposesTenDnsProviders() {
        assertEquals(10, GingerDnsAuto.providers.size)
        assertEquals(10, GingerDnsAuto.providers.map { it.id }.distinct().size)
    }

    @Test
    fun selectsOnlyMeaningfullyFasterReliableProvider() {
        val selected = GingerDnsAuto.chooseReplacement(
            currentProviderId = "google",
            results = listOf(
                GingerDnsAuto.ProbeResult("google", 240, 5, 5),
                GingerDnsAuto.ProbeResult("cloudflare", 150, 5, 5),
                GingerDnsAuto.ProbeResult("quad9", 190, 5, 5)
            )
        )

        assertEquals("cloudflare", selected?.id)
    }

    @Test
    fun doesNotSwitchForSmallLatencyDifference() {
        val selected = GingerDnsAuto.chooseReplacement(
            currentProviderId = "google",
            results = listOf(
                GingerDnsAuto.ProbeResult("google", 200, 5, 5),
                GingerDnsAuto.ProbeResult("cloudflare", 170, 5, 5)
            )
        )

        assertNull(selected)
    }

    @Test
    fun rejectsUnreliableCandidateAndMissingCurrentMeasurement() {
        assertNull(
            GingerDnsAuto.chooseReplacement(
                currentProviderId = "google",
                results = listOf(
                    GingerDnsAuto.ProbeResult("google", 300, 5, 5),
                    GingerDnsAuto.ProbeResult("cloudflare", 80, 2, 5)
                )
            )
        )
        assertNull(
            GingerDnsAuto.chooseReplacement(
                currentProviderId = "google",
                results = listOf(GingerDnsAuto.ProbeResult("cloudflare", 80, 5, 5))
            )
        )
    }
}
