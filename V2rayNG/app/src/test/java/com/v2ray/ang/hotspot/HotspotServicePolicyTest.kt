package com.v2ray.ang.hotspot

import dev.shizzi.HelperSessionState
import dev.shizzi.HotspotServicePolicy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HotspotServicePolicyTest {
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
    fun repeatedStopIsIdempotent() {
        val first = HotspotServicePolicy.stop()
        val second = HotspotServicePolicy.stop()
        assertEquals(first, second)
        assertEquals(HelperSessionState.IDLE, second.state)
    }
}
