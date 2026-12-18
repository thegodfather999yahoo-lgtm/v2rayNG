package dev.shizzi

import android.util.Log
import androidx.annotation.Keep
import org.json.JSONObject

/**
 * Shizuku UserService entry point. Shizuku instantiates this class in its privileged
 * user-service process through the public no-argument constructor.
 *
 * The binder/lifecycle contract is independent of the app process. The actual TUN
 * and tethering engine is wired in the VPN-routing phase; until then start() fails
 * closed rather than exposing a hotspot with unprotected traffic.
 */
@Keep
class TetherService : ITetherService.Stub() {

    @Volatile
    private var current = HotspotServicePolicy.stop()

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
        current = HotspotServicePolicy.start(engineReady = false)
        Log.w(TAG, "start refused: VPN-protected hotspot engine is not installed yet")
        return statusJson()
    }

    override fun setLogging(enabled: Boolean) {
        loggingEnabled = enabled
    }

    @Synchronized
    override fun stop(): String {
        current = HotspotServicePolicy.stop()
        return statusJson()
    }

    override fun releaseOrphanedDownstream(types: Array<out String>?): String? =
        if (types.isNullOrEmpty()) null else
            "Orphan cleanup is unavailable until the tethering engine is integrated: ${types.joinToString()}"

    override fun getStatus(): String = statusJson()

    override fun destroy() {
        runCatching { stop() }
            .onFailure { Log.e(TAG, "destroy: helper stop failed", it) }
        Log.i(TAG, "Shizuku UserService destroy requested")
    }

    private fun statusJson(): String = JSONObject().apply {
        put("state", current.state.name)
        put("detail", current.detail)
        put("engineReady", false)
        put("logging", loggingEnabled)
        put("contractVersion", CONTRACT_VERSION)
    }.toString()

    companion object {
        const val CONTRACT_VERSION = 1
        private const val TAG = "ShizziTetherService"
    }
}
