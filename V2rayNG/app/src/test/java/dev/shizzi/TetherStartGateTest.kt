package dev.shizzi

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.jupiter.api.Test

class TetherStartGateTest {

    @Test
    fun timeoutKeepsResourceCleanupBlockedUntilFrameworkResponds() {
        val gate = TetherStartGate()
        gate.begin()

        gate.markTimedOut()

        assertTrue(gate.isPending())
        assertFalse(gate.canReleaseResources { false })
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
        assertFalse(gate.canReleaseResources { downstreamMayBeUp })
        assertTrue(gate.canReleaseResources { false })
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

    @Test
    fun failedLateStartPublicationKeepsCleanupGateClosed() {
        val gate = TetherStartGate()
        gate.begin()
        gate.markTimedOut()

        assertThrows<IllegalStateException> {
            gate.complete(started = true) {
                throw IllegalStateException("Could not publish downstream state")
            }
        }

        // A failed publication must not make an unresolved downstream look releasable.
        assertTrue(gate.isPending())
        assertFalse(gate.canReleaseResources { false })
    }

    @Test
    fun cleanupCannotReleaseResourcesDuringLateStartCallbackRace() {
        repeat(500) {
            val gate = TetherStartGate()
            gate.begin()
            gate.markTimedOut()

            val downstreamMayBeUp = AtomicBoolean(false)
            val cleanupReleased = AtomicBoolean(false)
            val startTogether = CountDownLatch(1)

            val cleanup = Thread {
                startTogether.await()
                cleanupReleased.set(gate.canReleaseResources { downstreamMayBeUp.get() })
            }
            val lateCallback = Thread {
                startTogether.await()
                gate.complete(started = true) {
                    downstreamMayBeUp.set(true)
                }
            }

            cleanup.start()
            lateCallback.start()
            startTogether.countDown()
            cleanup.join()
            lateCallback.join()

            assertFalse(cleanupReleased.get())
            assertTrue(downstreamMayBeUp.get())
            assertFalse(gate.isPending())
            assertFalse(gate.canReleaseResources { downstreamMayBeUp.get() })
        }
    }

}
