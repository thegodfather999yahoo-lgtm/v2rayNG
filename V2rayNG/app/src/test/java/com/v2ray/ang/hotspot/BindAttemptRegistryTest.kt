package com.v2ray.ang.hotspot

import dev.shizzi.BindAttemptRegistry
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BindAttemptRegistryTest {
    @Test
    fun staleCallbackCannotPublishAfterTimeoutInvalidatesAttempt() {
        val registry = BindAttemptRegistry<Any>()
        val timedOut = Any()
        registry.activate(timedOut)

        assertTrue(registry.invalidate(timedOut))
        assertFalse(registry.isActive(timedOut))
    }

    @Test
    fun invalidatingOldAttemptCannotCancelNewerAttempt() {
        val registry = BindAttemptRegistry<Any>()
        val oldAttempt = Any()
        val newAttempt = Any()
        registry.activate(oldAttempt)
        registry.activate(newAttempt)

        assertFalse(registry.invalidate(oldAttempt))
        assertTrue(registry.isActive(newAttempt))
    }

    @Test
    fun serviceDisconnectInvalidatesAttemptSoLateReconnectCannotPublish() {
        val registry = BindAttemptRegistry<Any>()
        val disconnectedAttempt = Any()
        val replacementAttempt = Any()
        registry.activate(disconnectedAttempt)

        assertTrue(registry.invalidate(disconnectedAttempt))
        registry.activate(replacementAttempt)

        assertFalse(registry.isActive(disconnectedAttempt))
        assertTrue(registry.isActive(replacementAttempt))
        assertFalse(registry.invalidate(disconnectedAttempt))
    }

    @Test
    fun explicitUnbindInvalidatesCurrentAttemptExactlyOnce() {
        val registry = BindAttemptRegistry<Any>()
        val attempt = Any()
        registry.activate(attempt)

        assertSame(attempt, registry.invalidateActive())
        assertFalse(registry.isActive(attempt))
        assertSame(null, registry.invalidateActive())
    }
}
