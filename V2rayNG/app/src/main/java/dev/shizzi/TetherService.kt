package dev.shizzi

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import org.json.JSONObject
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Shizuku UserService entry point. The helper owns the privileged TestNetwork,
 * VPN-pinned datapath, and Wi-Fi downstream for the lifetime of one session.
 */
@Keep
class TetherService : ITetherService.Stub() {
    private val shellContext: Context by lazy { asShellContext(acquireSystemContext()) }
    private val engine: VpnHotspotEngine by lazy { VpnHotspotEngine(shellContext) }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // The helper deliberately uses a small set of Android system APIs that are
            // hidden from the public SDK. Exempt only the exact framework classes used
            // by the shell context, TestNetwork, tethering, and Wi-Fi control paths.
            check(
                HiddenApiBypass.addHiddenApiExemptions(
                    "Landroid/app/ActivityThread;",
                    "Landroid/app/ContextImpl;",
                    "Landroid/content/AttributionSource;",
                    "Landroid/net/TestNetworkManager;",
                    "Landroid/net/LinkProperties;",
                    "Landroid/net/LinkAddress;",
                    "Landroid/net/TetheringManager;",
                )
            ) {
                "Unable to enable the required Android system API access for Hotspot"
            }
        }
    }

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
        HotspotServicePolicy.startProblem(vpnMode, wiredTethering, isWifiHotspotOn)
            ?.let { return errorStatus(it) }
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

    @Synchronized
    override fun releaseOrphanedDownstream(types: Array<String>?): String? {
        if (types.isNullOrEmpty()) return null
        // A newly started helper has no in-memory handles from the dead helper.
        // Recover only when dumpsys proves this Wi-Fi downstream still uses our TestNetwork.
        return runCatching { engine.releaseOrphanedDownstream(types) }
            .getOrElse { failure ->
                Log.e(TAG, "orphaned downstream recovery failed", failure)
                errorStatus("${failure.javaClass.simpleName}: ${failure.message}")
            }
    }

    override fun getStatus(): String =
        runCatching { engine.status() }
            .getOrElse { failure ->
                Log.e(TAG, "status failed", failure)
                errorStatus("${failure.javaClass.simpleName}: ${failure.message}")
            }

    override fun destroy() {
        val finalStatus = runCatching { stop() }
            .onFailure { Log.e(TAG, "destroy: helper stop failed", it) }
            .getOrNull()
        val safelyStopped = runCatching {
            finalStatus != null && JSONObject(finalStatus).optString("state") == "IDLE"
        }.getOrDefault(false)
        Log.i(TAG, "Shizuku UserService destroy requested; safelyStopped=$safelyStopped")
        // Shizuku requires the reserved destroy transaction to terminate a removed
        // UserService. Never exit while the engine still owns a downstream or protected
        // TestNetwork: its cleanup retry must remain alive to avoid a physical-network leak.
        if (safelyStopped) System.exit(0)
    }

    private fun errorStatus(detail: String): String = JSONObject().apply {
        put("state", "ERROR")
        put("detail", detail)
        put("engineReady", HotspotServicePolicy.isEngineApiSupported(Build.VERSION.SDK_INT))
        // If helper status itself failed, cleanup cannot be certified safe.
        put("cleanupPending", true)
        put("logging", loggingEnabled)
        put("contractVersion", CONTRACT_VERSION)
    }.toString()

    companion object {
        const val CONTRACT_VERSION = 2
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
