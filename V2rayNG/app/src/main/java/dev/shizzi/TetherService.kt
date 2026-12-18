package dev.shizzi

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import org.json.JSONObject

/**
 * Shizuku UserService entry point. The helper owns the privileged TestNetwork,
 * VPN-pinned datapath, and Wi-Fi downstream for the lifetime of one session.
 */
@Keep
class TetherService : ITetherService.Stub() {
    private val shellContext: Context by lazy { asShellContext(acquireSystemContext()) }
    private val engine: VpnHotspotEngine by lazy { VpnHotspotEngine(shellContext) }

    @Volatile
    private var loggingEnabled = true

    override fun getContractVersion(): Int = CONTRACT_VERSION

    @Synchronized
    override fun start(
        logging: Boolean,
        vpnMode: String?,
        wiredTethering: String?,
        isWifiHotspotOn: Boolean,
        dnsServers: String?,
    ): String {
        loggingEnabled = logging
        if (!vpnMode.equals("ALWAYS", ignoreCase = true)) {
            return errorStatus("VPN-required mode is mandatory; direct-network mode is disabled")
        }
        if (!wiredTethering.equals("OFF", ignoreCase = true)) {
            return errorStatus("Only Wi-Fi hotspot is supported")
        }
        if (!isWifiHotspotOn) {
            return errorStatus("Wi-Fi hotspot was not selected")
        }
        return runCatching { engine.start(dnsServers.orEmpty()) }
            .getOrElse { failure ->
                Log.e(TAG, "start failed", failure)
                errorStatus("${failure.javaClass.simpleName}: ${failure.message}")
            }
    }

    override fun setLogging(enabled: Boolean) {
        loggingEnabled = enabled
    }

    @Synchronized
    override fun stop(): String =
        runCatching { engine.stop() }
            .getOrElse { failure ->
                Log.e(TAG, "stop failed", failure)
                errorStatus("${failure.javaClass.simpleName}: ${failure.message}")
            }

    override fun releaseOrphanedDownstream(types: Array<String>?): String? {
        if (types.isNullOrEmpty()) return null
        // This helper owns Wi-Fi only. Unknown downstreams are never stopped.
        if (types.any { !it.equals("WIFI", ignoreCase = true) }) {
            return "Only Wi-Fi downstream cleanup is supported"
        }
        return stop().takeIf { JSONObject(it).optString("state") != "IDLE" }
    }

    override fun getStatus(): String =
        runCatching { engine.status() }
            .getOrElse { failure ->
                Log.e(TAG, "status failed", failure)
                errorStatus("${failure.javaClass.simpleName}: ${failure.message}")
            }

    override fun destroy() {
        runCatching { stop() }
            .onFailure { Log.e(TAG, "destroy: helper stop failed", it) }
        Log.i(TAG, "Shizuku UserService destroyed")
    }

    private fun errorStatus(detail: String): String = JSONObject().apply {
        put("state", "ERROR")
        put("detail", detail)
        put("engineReady", Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        put("logging", loggingEnabled)
        put("contractVersion", CONTRACT_VERSION)
    }.toString()

    companion object {
        const val CONTRACT_VERSION = 1
        private const val TAG = "ShizziTetherService"
        private const val SHELL_PACKAGE = "com.android.shell"

        @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
        private fun acquireSystemContext(): Context {
            val activityThread = Class.forName("android.app.ActivityThread")
            val systemMain = activityThread.getMethod("systemMain").invoke(null)
            return activityThread.getMethod("getSystemContext").invoke(systemMain) as Context
        }

        private fun asShellContext(context: Context): Context {
            val shell = context.createPackageContext(SHELL_PACKAGE, 0)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val field = shell.javaClass.getDeclaredField("mAttributionSource")
                    field.isAccessible = true
                    val current = field.get(shell) ?: error("mAttributionSource is null")
                    field.set(
                        shell,
                        current.javaClass.getMethod("withPackageName", String::class.java)
                            .invoke(current, SHELL_PACKAGE),
                    )
                } else {
                    val field = shell.javaClass.getDeclaredField("mOpPackageName")
                    field.isAccessible = true
                    field.set(shell, SHELL_PACKAGE)
                }
            }.getOrElse { failure ->
                throw IllegalStateException("Could not attribute helper context to shell", failure)
            }
            return shell
        }
    }
}
