package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SubscriptionUpdaterBatteryPolicyTest {

    @Test
    fun `defers automatic refresh at or below 30 percent`() {
        assertTrue(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(30, 100))
        assertTrue(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(3, 10))
    }

    @Test
    fun `does not defer automatic refresh above 30 percent`() {
        assertFalse(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(31, 100))
        assertFalse(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(4, 10))
    }

    @Test
    fun `unknown or invalid battery readings do not suppress refresh`() {
        assertFalse(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(-1, 100))
        assertFalse(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(10, 0))
        assertFalse(EcoPowerPolicy.isAtOrBelowLowBatteryThreshold(101, 100))
    }

    @Test
    fun `parallel DNS queries are disabled only when battery saving is active`() {
        assertFalse(EcoPowerPolicy.shouldEnableParallelDnsQuery(true, true))
        assertTrue(EcoPowerPolicy.shouldEnableParallelDnsQuery(true, false))
        assertFalse(EcoPowerPolicy.shouldEnableParallelDnsQuery(false, false))
        assertFalse(EcoPowerPolicy.shouldEnableParallelDnsQuery(true, false, true))
        assertFalse(EcoPowerPolicy.shouldEnableParallelDnsQuery(true, true, false))
        assertTrue(EcoPowerPolicy.shouldEnableParallelDnsQuery(true, false, false))
    }
}
