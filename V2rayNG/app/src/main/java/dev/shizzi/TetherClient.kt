package dev.shizzi

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.handler.MmkvManager
import org.json.JSONObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

/** Owns one Shizuku UserService binding and its binder-death lifecycle. */
class TetherClient(context: Context) {
    private val appContext = context.applicationContext
    private val bindMutex = Mutex()
    private val operationMutex = Mutex()
    @Volatile private var remote: ITetherService? = null
    private val attempts = BindAttemptRegistry<BindAttempt>()
    @Volatile private var deathRecipient: IBinder.DeathRecipient? = null
    @Volatile private var recoveryRequired = false

    @Volatile
    var onServiceLost: (() -> Unit)? = null

    private val args = Shizuku.UserServiceArgs(
        ComponentName(appContext.packageName, TetherService::class.java.name),
    )
        .daemon(true)
        .tag(SERVICE_TAG)
        .processNameSuffix("hotspot")
        .debuggable(BuildConfig.DEBUG)
        .version(TetherService.CONTRACT_VERSION)

    private class BindAttempt(
        val deferred: CompletableDeferred<ITetherService> = CompletableDeferred(),
    ) {
        lateinit var connection: ServiceConnection
    }

    suspend fun contractVersion(): Int = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            requireService().contractVersion.also(::verifyContract)
        }
    }

    suspend fun status(): String = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            val service = requireService()
            verifyContract(service.contractVersion)
            val current = service.status
            val marker = recoveryRequired || MmkvManager.decodeSettingsBool(RECOVERY_MARKER_KEY, false)
            if (!marker) return@withLock current

            val currentJson = JSONObject(current)
            // Do not tear down a helper that survived the app-side binder interruption.
            // Its ACTIVE state proves the original engine still owns the live session.
            if (currentJson.optString("state") == "ACTIVE" || currentJson.optBoolean("cleanupPending")) {
                return@withLock current
            }

            // A restarted helper has no old in-memory handles. Recover only if dumpsys
            // proves that Wi-Fi still uses this app's TestNetwork upstream.
            val recovery = service.releaseOrphanedDownstream(arrayOf("WIFI"))
            if (!recovery.isNullOrBlank()) {
                if (isConfirmedIdle(recovery)) setRecoveryMarker(false)
                return@withLock recovery
            }
            current
        }
    }

    suspend fun start(
        logging: Boolean = true,
        vpnMode: String = "ALWAYS",
        dnsServers: String = "",
    ): String = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            val service = requireService()
            verifyContract(service.contractVersion)
            // Persist intent before creating downstream resources so a later app-process
            // restart can request ownership-checked recovery if the helper also disappears.
            setRecoveryMarker(true)
            val result = service.start(logging, vpnMode, "OFF", true, dnsServers)
            if (isConfirmedIdle(result)) setRecoveryMarker(false)
            result
        }
    }

    suspend fun stop(): String = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            val service = requireService()
            verifyContract(service.contractVersion)
            val result = service.stop()
            if (isConfirmedIdle(result)) setRecoveryMarker(false)
            result
        }
    }

    suspend fun releaseOrphanedDownstream(types: Array<String>): String? =
        withContext(Dispatchers.IO) {
            operationMutex.withLock {
                val service = requireService()
                verifyContract(service.contractVersion)
                service.releaseOrphanedDownstream(types)
            }
        }

    suspend fun setLogging(enabled: Boolean) = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            val service = requireService()
            verifyContract(service.contractVersion)
            service.setLogging(enabled)
        }
    }

    private suspend fun requireService(): ITetherService = bindMutex.withLock {
        val existing = remote
        if (existing != null && existing.asBinder().pingBinder()) return@withLock existing
        invalidateActiveAttempt(remove = true)

        check(ShizukuGate.currentState(appContext) is ShizukuState.Ready) {
            "Shizuku is unavailable or permission has not been granted"
        }

        val attempt = BindAttempt()
        attempt.connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                synchronized(this@TetherClient) {
                    if (!attempts.isActive(attempt)) return
                    val service = binder?.let { ITetherService.Stub.asInterface(it) }
                    if (service == null) {
                        attempt.deferred.completeExceptionally(
                            IllegalStateException("Shizuku returned a null binder"),
                        )
                        return
                    }
                    if (!attachRemote(service)) {
                        attempt.deferred.completeExceptionally(
                            IllegalStateException("Shizuku UserService binder died during connection"),
                        )
                        return
                    }
                    attempt.deferred.complete(service)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                handleBindingLoss(attempt)
            }

            @RequiresApi(Build.VERSION_CODES.O)
            override fun onBindingDied(name: ComponentName?) {
                // Android does not guarantee a later disconnect callback for a dead binding.
                handleBindingLoss(attempt)
            }

            @RequiresApi(Build.VERSION_CODES.P)
            override fun onNullBinding(name: ComponentName?) {
                // A null service binder is terminal for this bind attempt.
                handleBindingLoss(attempt)
            }
        }

        attempts.activate(attempt)
        try {
            Shizuku.bindUserService(args, attempt.connection)
            val bound = try {
                withTimeout(ShizukuBindPolicy.BIND_TIMEOUT_MS) { attempt.deferred.await() }
            } catch (timeout: TimeoutCancellationException) {
                invalidateAttempt(attempt, remove = true)
                throw IllegalStateException(
                    "Shizuku UserService did not connect within ${ShizukuBindPolicy.BIND_TIMEOUT_MS}ms. Check that Shizuku is running and inspect `adb logcat -s ShizukuServiceStarter:*` for helper startup failures.",
                    timeout,
                )
            }
            val stillCurrent = synchronized(this) {
                attempts.isActive(attempt) && remote === bound && bound.asBinder().pingBinder()
            }
            check(stillCurrent) { "Shizuku UserService binding was cancelled or became stale" }
            verifyContract(bound.contractVersion)
            bound
        } catch (failure: Throwable) {
            invalidateAttempt(attempt, remove = true)
            throw failure
        }
    }

    private fun handleBindingLoss(attempt: BindAttempt) {
        synchronized(this) {
            if (!attempts.isActive(attempt)) return
            val wasBound = remote != null || deathRecipient != null
            invalidateAttempt(attempt, remove = true)
            if (wasBound) {
                markRecoveryRequired()
                onServiceLost?.invoke()
            }
        }
    }

    /**
     * Installs the death recipient and publishes the remote binder under the same monitor.
     * Binder death callbacks take this monitor too, so a death between linkToDeath and
     * publication cannot clear an empty remote and then leave a dead binder published.
     */
    @Synchronized
    private fun attachRemote(service: ITetherService): Boolean {
        val binder = service.asBinder()
        val recipient = IBinder.DeathRecipient {
            synchronized(this@TetherClient) {
                if (clearRemote()) {
                    markRecoveryRequired()
                    onServiceLost?.invoke()
                }
            }
        }
        if (!runCatching { binder.linkToDeath(recipient, 0); true }.getOrDefault(false)) {
            return false
        }
        deathRecipient = recipient
        remote = service
        return true
    }

    private fun verifyContract(remoteVersion: Int) {
        check(remoteVersion == TetherService.CONTRACT_VERSION) {
            "Shizuku helper contract mismatch: app=${TetherService.CONTRACT_VERSION}, helper=$remoteVersion. Stop and start Hotspot again."
        }
    }

    @Synchronized
    private fun clearRemote(): Boolean {
        val wasBound = remote != null || deathRecipient != null
        deathRecipient?.let { recipient ->
            runCatching { remote?.asBinder()?.unlinkToDeath(recipient, 0) }
        }
        deathRecipient = null
        remote = null
        return wasBound
    }

    @Synchronized
    private fun invalidateAttempt(attempt: BindAttempt, remove: Boolean) {
        if (!attempts.invalidate(attempt)) return
        clearRemote()
        attempt.deferred.completeExceptionally(
            IllegalStateException("Shizuku UserService binding was invalidated"),
        )
        runCatching { Shizuku.unbindUserService(args, attempt.connection, remove) }
    }

    @Synchronized
    private fun invalidateActiveAttempt(remove: Boolean) {
        val attempt = attempts.invalidateActive()
        if (attempt != null) {
            clearRemote()
            attempt.deferred.completeExceptionally(
                IllegalStateException("Shizuku UserService binding was invalidated"),
            )
            runCatching { Shizuku.unbindUserService(args, attempt.connection, remove) }
        } else {
            clearRemote()
        }
    }

    suspend fun stopAndUnbind(): String = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            try {
                val service = requireService()
                verifyContract(service.contractVersion)
                service.stop()
            } finally {
                unbind(remove = true)
            }
        }
    }

    fun unbind(remove: Boolean = false) {
        invalidateActiveAttempt(remove)
    }

    private fun markRecoveryRequired() {
        recoveryRequired = true
        runCatching { MmkvManager.encodeSettings(RECOVERY_MARKER_KEY, true) }
    }

    private fun setRecoveryMarker(enabled: Boolean) {
        check(MmkvManager.encodeSettings(RECOVERY_MARKER_KEY, enabled)) {
            "Could not persist Hotspot recovery ownership state"
        }
        recoveryRequired = enabled
    }

    private fun isConfirmedIdle(raw: String): Boolean = runCatching {
        val json = JSONObject(raw)
        json.optString("state") == "IDLE" && !json.optBoolean("cleanupPending")
    }.getOrDefault(false)

    companion object {
        private const val SERVICE_TAG = "v2rayng-hotspot"
        private const val RECOVERY_MARKER_KEY = "HOTSPOT_OWNED_SESSION_RECOVERY_REQUIRED"
    }
}
