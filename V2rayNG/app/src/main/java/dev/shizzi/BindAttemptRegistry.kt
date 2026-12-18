package dev.shizzi

/**
 * Tracks the currently valid asynchronous bind attempt.
 *
 * A callback may publish a result only while its exact token remains active.
 * Invalidating an old token never invalidates a newer attempt.
 */
internal class BindAttemptRegistry<T : Any> {
    private var active: T? = null

    @Synchronized
    fun activate(attempt: T) {
        active = attempt
    }

    @Synchronized
    fun isActive(attempt: T): Boolean = active === attempt

    @Synchronized
    fun invalidate(attempt: T): Boolean {
        if (active !== attempt) return false
        active = null
        return true
    }

    @Synchronized
    fun invalidateActive(): T? {
        val previous = active
        active = null
        return previous
    }
}
