package dev.shizzi

import android.content.Context
import android.os.Handler
import android.os.Looper
import rikka.shizuku.Shizuku

/**
 * Serializes observer registration, delivery, and deactivation. A callback already in progress
 * completes before deactivate() returns; queued callbacks are ignored after deactivation.
 */
internal class ObserverCallbackGate {
    private var active = false

    @Synchronized
    fun activate(register: () -> Unit = {}, rollback: () -> Unit = {}): Boolean {
        if (active) return false
        active = true
        try {
            register()
        } catch (failure: Throwable) {
            runCatching(rollback).onFailure(failure::addSuppressed)
            active = false
            throw failure
        }
        return true
    }

    @Synchronized
    fun deactivate(unregister: () -> Unit = {}): Boolean {
        if (!active) return false
        active = false
        unregister()
        return true
    }

    @Synchronized
    fun dispatch(callback: () -> Unit) {
        if (active) callback()
    }
}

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
    private val callbackGate = ObserverCallbackGate()

    private val binderReceived = Shizuku.OnBinderReceivedListener { publish() }
    private val binderDead = Shizuku.OnBinderDeadListener { publish() }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> publish() }

    fun start() {
        if (!callbackGate.activate(
                register = {
                    Shizuku.addRequestPermissionResultListener(permissionResult, mainHandler)
                    Shizuku.addBinderReceivedListenerSticky(binderReceived, mainHandler)
                    Shizuku.addBinderDeadListener(binderDead, mainHandler)
                },
                rollback = {
                    Shizuku.removeBinderReceivedListener(binderReceived)
                    Shizuku.removeBinderDeadListener(binderDead)
                    Shizuku.removeRequestPermissionResultListener(permissionResult)
                },
            )
        ) return
        publish()
    }

    fun stop() {
        callbackGate.deactivate {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permissionResult)
        }
    }

    private fun publish() {
        callbackGate.dispatch {
            onStateChanged(ShizukuGate.currentState(appContext))
        }
    }
}
