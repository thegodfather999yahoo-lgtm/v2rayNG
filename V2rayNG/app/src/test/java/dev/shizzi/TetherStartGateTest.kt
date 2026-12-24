package dev.shizzi

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TetherStartGateTest {

    @Test
    fun timeoutKeepsResourceCleanupBlockedUntilFrameworkResponds() {
        val gate = TetherStartGate()
        gate.begin()

        gate.markTimedOut()

        assertTrue(gate.isPending())
        assertFalse(gate.canReleaseResources(downstreamMayBeUp = false))
        assertFalse(gate.complete(started = false))
        assertFalse(gate.isPending())
    }

    @Test
    fun lateSuccessfulStartPublishesDownstreamBeforeClearingPendingGate() {
        val gate = TetherStartGate()
        gate.begin()
        gate.markTimedOut()
        var downstreamMayBeUp = false

        val lateStart = gate.complete(started = true) {
            assertTrue(gate.isPending())
            downstreamMayBeUp = true
        }

        assertTrue(lateStart)
        assertTrue(downstreamMayBeUp)
        assertFalse(gate.isPending())
        assertFalse(gate.canReleaseResources(downstreamMayBeUp))
        assertTrue(gate.canReleaseResources(downstreamMayBeUp = false))
    }

    @Test
    fun onTimeStartDoesNotRunLateStartHandler() {
        val gate = TetherStartGate()
        gate.begin()
        var lateHandlerCalled = false

        val lateStart = gate.complete(started = true) {
            lateHandlerCalled = true
        }

        assertFalse(lateStart)
        assertFalse(lateHandlerCalled)
        assertFalse(gate.isPending())
    }

    @Test
    fun synchronousStartFailureClearsPendingGate() {
        val gate = TetherStartGate()
        gate.begin()

        assertFalse(gate.complete(started = false))
        assertFalse(gate.isPending())
    }
}
