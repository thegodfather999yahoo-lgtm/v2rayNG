package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SubscriptionUpdaterBatteryPolicyTest {

    @Test
    fun `defers automatic refresh at or below 30 percent`() {
        assertTrue(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(30, 100))
        assertTrue(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(3, 10))
    }

    @Test
    fun `does not defer automatic refresh above 30 percent`() {
        assertFalse(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(31, 100))
        assertFalse(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(4, 10))
    }

    @Test
    fun `unknown or invalid battery readings do not suppress refresh`() {
        assertFalse(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(-1, 100))
        assertFalse(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(10, 0))
        assertFalse(SubscriptionUpdater.isAtOrBelowEcoBatteryThreshold(101, 100))
    }
}
