package dev.shizzi

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ObserverCallbackGateTest {

    @Test
    fun ignoresCallbacksBeforeStartAndAfterStop() {
        val gate = ObserverCallbackGate()
        var calls = 0

        gate.dispatch { calls++ }
        assertTrue(gate.activate())
        gate.dispatch { calls++ }
        assertTrue(gate.deactivate())
        gate.dispatch { calls++ }

        assertFalse(gate.activate().not())
        assertFalse(gate.deactivate().not())
        assertTrue(calls == 1)
    }

    @Test
    fun deactivationWaitsForAnInFlightCallbackAndBlocksQueuedCallbacks() {
        val gate = ObserverCallbackGate()
        val callbackEntered = CountDownLatch(1)
        val releaseCallback = CountDownLatch(1)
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
            gate.deactivate()
            deactivationFinished.countDown()
        }
        stopThread.start()

        assertFalse(deactivationFinished.await(100, TimeUnit.MILLISECONDS))
        releaseCallback.countDown()
        assertTrue(deactivationFinished.await(2, TimeUnit.SECONDS))
        callbackThread.join(2_000)
        stopThread.join(2_000)

        var queuedCalls = 0
        gate.dispatch { queuedCalls++ }
        assertTrue(callbackCompleted.get())
        assertTrue(queuedCalls == 0)
    }
}
