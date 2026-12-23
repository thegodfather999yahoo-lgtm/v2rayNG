package dev.shizzi

import android.content.Context
import android.os.Handler
import android.os.Looper
import rikka.shizuku.Shizuku

/**
 * Lifecycle-bound observer for Shizuku startup and permission-result changes.
 * Call start() while the owning screen/service is active and stop() on teardown.
 */
class ShizukuStateObserver(
    context: Context,
    private val onStateChanged: (ShizukuState) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var observing = false

    private val binderReceived = Shizuku.OnBinderReceivedListener { publish() }
    private val binderDead = Shizuku.OnBinderDeadListener { publish() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> publish() }

    @Synchronized
    fun start() {
        if (observing) return
        observing = true
        Shizuku.addRequestPermissionResultListener(permissionResult, mainHandler)
        Shizuku.addBinderReceivedListenerSticky(binderReceived, mainHandler)
        Shizuku.addBinderDeadListener(binderDead, mainHandler)
        publish()
    }

    @Synchronized
    fun stop() {
        if (!observing) return
        observing = false
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permissionResult)
    }

    private fun publish() {
        val shouldPublish = synchronized(this) { observing }
        if (shouldPublish) onStateChanged(ShizukuGate.currentState(appContext))
    }
}
