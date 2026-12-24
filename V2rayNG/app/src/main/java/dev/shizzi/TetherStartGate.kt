package dev.shizzi

/**
 * Tracks an asynchronous framework tether-start request.
 *
 * A timeout is not a terminal result: Android may still report that tethering started later.
 * Resource cleanup must remain blocked until the callback reports a terminal result.
 */
internal class TetherStartGate {
    private val lock = Any()
    private var pending = false
    private var timedOut = false

    fun begin() = synchronized(lock) {
        check(!pending) { "A tethering start request is already pending" }
        pending = true
        timedOut = false
    }

    fun markTimedOut() = synchronized(lock) {
        if (pending) timedOut = true
    }

    /**
     * Completes the pending request. onLateStart runs under the gate lock, before pending
     * is cleared, so cleanup cannot observe both "not pending" and "downstream is down"
     * in the interval before the late-start state is published.
     */
    fun complete(started: Boolean, onLateStart: () -> Unit = {}): Boolean = synchronized(lock) {
        if (!pending) return@synchronized false
        val lateStart = started && timedOut
        if (lateStart) onLateStart()
        pending = false
        timedOut = false
        lateStart
    }

    fun isPending(): Boolean = synchronized(lock) { pending }

    fun canReleaseResources(isDownstreamMayBeUp: () -> Boolean): Boolean = synchronized(lock) {
        !pending && !isDownstreamMayBeUp()
    }
}
