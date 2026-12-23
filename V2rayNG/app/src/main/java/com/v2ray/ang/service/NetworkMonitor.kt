package com.v2ray.ang.service

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.v2ray.ang.AppConfig
import com.v2ray.ang.extension.delay
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Watches the network that carries the tunnel and reports topology changes.
 *
 * Cellular -> Wi-Fi is a make-before-break handover: the new network is announced while the old one
 * is still connected, so the socket to the server is never reset and the core keeps using a dead
 * connection. Deciding that a handover happened is what this class is for, acting on it is not.
 *
 * Only used from Android P and above, see CoreServiceManager.startNetworkMonitor().
 * [onHandover] is invoked on a background thread after the debounce window and may block.
 */
class NetworkMonitor(
    private val connectivity: ConnectivityManager,
    private val scope: CoroutineScope,
    private val onUnderlyingNetworksChanged: (Array<Network>?) -> Unit,
    private val onHandover: () -> Unit,
) {
    private companion object {
        const val HANDOVER_DEBOUNCE_MS = 1000L
    }

    private var upstream: Network? = null
    private var handoverJob: Job? = null
    private var registered = false

    /**
     * Unfortunately registerDefaultNetworkCallback is going to return our VPN interface:
     * https://android.googlesource.com/platform/frameworks/base/+/dda156ab0c5d66ad82bdcf76cda07cbc0a9c8a2e
     *
     * This makes doing a requestNetwork with REQUEST necessary so that we don't get ALL possible networks that
     * satisfies default network capabilities but only THE default network. Unfortunately we need to have
     * android.permission.CHANGE_NETWORK_STATE to be able to call requestNetwork.
     *
     * Source: https://android.googlesource.com/platform/frameworks/base/+/2df4c7d/services/core/java/com/android/server/ConnectivityService.java#887
     */
    private val request by lazy {
        NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .build()
    }

    private val underlyingCallbackLock = Any()
    private val handoverCallbackLock = Any()
    private var upstreamGeneration = 0L

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val change = synchronized(this@NetworkMonitor) {
                if (!registered) return
                val previous = upstream
                upstream = network
                upstreamGeneration++
                upstreamGeneration to previous
            }
            publishUnderlyingNetworks(change.first, arrayOf(network))
            if (change.second != null && change.second != network) {
                scheduleHandover(network)
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val generation = synchronized(this@NetworkMonitor) {
                if (!shouldPublishUnderlyingNetworks(registered, upstream, network)) return
                upstreamGeneration
            }
            publishUnderlyingNetworks(generation, arrayOf(network))
        }

        override fun onLost(network: Network) {
            val generation = synchronized(this@NetworkMonitor) {
                // During make-before-break, Android may report the old network lost after
                // the new one is already active. Never clear the new upstream for that stale event.
                if (!registered || !isCurrentUpstream(upstream, network)) return
                upstream = null
                ++upstreamGeneration
            }
            publishUnderlyingNetworks(generation, null)
        }
    }

    private fun publishUnderlyingNetworks(generation: Long, networks: Array<Network>?) {
        synchronized(underlyingCallbackLock) {
            val isCurrent = synchronized(this) {
                registered && upstreamGeneration == generation
            }
            if (isCurrent) onUnderlyingNetworksChanged(networks)
        }
    }

    /**
     * Starts watching. Safe to call more than once, only the first call registers.
     */
    @Synchronized
    fun register(): Boolean {
        if (registered) return true
        registered = true
        return try {
            connectivity.requestNetwork(request, callback)
            true
        } catch (e: Exception) {
            registered = false
            LogUtil.e(AppConfig.TAG, "NetworkMonitor: Failed to request network", e)
            false
        }
    }

    /**
     * Stops watching and drops the tracked state. Safe to call more than once.
     * Wait for any already-running publication or handover callback after marking this
     * monitor inactive, so no callback can outlive unregister().
     */
    fun unregister() {
        // Mark inactive under the same lock used by callbacks, then unregister outside
        // the lock. A callback already queued by ConnectivityManager can still arrive,
        // but it observes registered=false and performs no work. Avoid holding this
        // monitor while calling into ConnectivityManager to prevent callback/unregister
        // lock inversion on some Android builds.
        val wasRegistered = synchronized(this) {
            handoverJob?.cancel()
            handoverJob = null
            val wasActive = registered
            registered = false
            upstream = null
            upstreamGeneration++
            wasActive
        }
        // Do not wait while holding the state monitor: a callback may need it to
        // observe registered=false and exit. These independent locks serialize only
        // externally visible work and are reentrant for callbacks that stop the monitor.
        synchronized(underlyingCallbackLock) {}
        synchronized(handoverCallbackLock) {}
        if (!wasRegistered) return
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (e: Exception) {
            LogUtil.w(AppConfig.TAG, "NetworkMonitor: Failed to unregister callback", e)
        }
    }

    @Synchronized
    private fun scheduleHandover(network: Network) {
        if (!registered || upstream != network) return
        LogUtil.i(AppConfig.TAG, "NetworkMonitor: Upstream is now $network")
        handoverJob?.cancel()
        handoverJob = scope.launch {
            try {
                delay(HANDOVER_DEBOUNCE_MS)
                synchronized(handoverCallbackLock) {
                    val isCurrent = synchronized(this@NetworkMonitor) {
                        shouldHandleHandover(registered, upstream, network)
                    }
                    // Run core reload outside the state monitor. reloadCore may
                    // stop/restart services and call back into this monitor.
                    if (isCurrent) onHandover()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "NetworkMonitor: Failed to handle upstream change", e)
            }
        }
    }
}

internal fun <T> isCurrentUpstream(current: T?, lost: T): Boolean = current == lost

internal fun <T> shouldPublishUnderlyingNetworks(registered: Boolean, current: T?, event: T): Boolean =
    registered && current == event

internal fun <T> shouldHandleHandover(registered: Boolean, current: T?, expected: T): Boolean =
    registered && current == expected
