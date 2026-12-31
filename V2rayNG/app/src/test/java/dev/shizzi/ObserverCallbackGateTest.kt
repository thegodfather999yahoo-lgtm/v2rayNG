package dev.shizzi

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ObserverCallbackGateTest {

    @Test
    fun ignoresCallbacksBeforeStartAndAfterStopAndMakesTransitionsIdempotent() {
        val gate = ObserverCallbackGate()
        var calls = 0

        gate.dispatch { calls++ }
        assertTrue(gate.activate())
        assertFalse(gate.activate())
        gate.dispatch { calls++ }
        assertTrue(gate.deactivate())
        assertFalse(gate.deactivate())
        gate.dispatch { calls++ }

        assertEquals(1, calls)
    }

    @Test
    fun failedRegistrationRollsBackTheActiveState() {
        val gate = ObserverCallbackGate()
        var rolledBack = false
        assertTrue(runCatching {
            gate.activate(
                register = { error("registration failed") },
                rollback = { rolledBack = true },
            )
        }.isFailure)
        assertTrue(rolledBack)

        var calls = 0
        gate.dispatch { calls++ }
        assertTrue(gate.activate())
        assertEquals(0, calls)
    }

    @Test
    fun deactivationWaitsForAnInFlightCallbackAndBlocksQueuedCallbacks() {
        val gate = ObserverCallbackGate()
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
        val stopStarted = CountDownLatch(1)
        val deactivationFinished = CountDownLatch(1)
        val callbackCompleted = AtomicBoolean(false)
        gate.activate()

        val callbackThread = Thread {
            gate.dispatch {
                callbackEntered.countDown()
                check(releaseCallback.await(2, TimeUnit.SECONDS))
                callbackCompleted.set(true)
            }
        }
        callbackThread.start()
        assertTrue(callbackEntered.await(2, TimeUnit.SECONDS))

        val stopThread = Thread {
            stopStarted.countDown()
            gate.deactivate()
            deactivationFinished.countDown()
        }
        stopThread.start()
        assertTrue(stopStarted.await(2, TimeUnit.SECONDS))

        assertFalse(deactivationFinished.await(100, TimeUnit.MILLISECONDS))
        releaseCallback.countDown()
        assertTrue(deactivationFinished.await(2, TimeUnit.SECONDS))
        callbackThread.join(2_000)
        stopThread.join(2_000)

        var queuedCalls = 0
        gate.dispatch { queuedCalls++ }
        assertTrue(callbackCompleted.get())
        assertEquals(0, queuedCalls)
    }
}
