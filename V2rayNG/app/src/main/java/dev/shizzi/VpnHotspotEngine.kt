package dev.shizzi

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.annotation.RequiresApi
import datapath.Datapath
import datapath.Session
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Owns the complete Wi-Fi downstream -> TestNetwork TUN -> Go netstack -> active VPN path.
 *
 * The helper runs as Shizuku shell. Every unsupported/ambiguous platform operation fails
 * closed. In particular, if downstream shutdown cannot be confirmed, the TestNetwork is
 * deliberately retained so tethering cannot fall back to the physical default network.
 */
internal class VpnHotspotEngine(private val context: Context) {
    private val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val testNetworkManager: Any? by lazy { context.getSystemService("test_network") }
    private val testNetworkManagerClass: Class<*>? by lazy {
        runCatching { Class.forName("android.net.TestNetworkManager") }.getOrNull()
    }
    private val tetheringManager: Any? by lazy { context.getSystemService("tethering") }

    private var tunInterface: Any? = null
    private var lifetimeToken: IBinder? = null
    private var tunDescriptor: ParcelFileDescriptor? = null
    private var testNetwork: Network? = null
    private var keepAlive: ConnectivityManager.NetworkCallback? = null
    private var datapath: Session? = null
    private var interfaceName: String? = null
    @Volatile private var downstreamMayBeUp = false
    private var isRunning = false
    private var state = "IDLE"
    private var detail = "not started"
    private var boundVpnHandle = 0L
    private var preferTestNetworksEnabled = false
    private val tetherStartGate = TetherStartGate()
    private var watcher: Thread? = null

    @Synchronized
    fun start(customDnsText: String): String {
        if (isRunning) return status()
        if (hasOwnedResources()) {
            state = "ERROR"
            detail = "previous session still owns resources; stop it before starting again"
            return status()
        }
        state = "STARTING"
        detail = "checking active VPN"
        try {
            check(isPlatformSupported()) {
                "This Android build lacks the required TestNetwork/tethering APIs (Android 12+ required)"
            }
            val vpn = activeVpn()
                ?: error("VPN_REQUIRED: connect the phone VPN before enabling Hotspot")
            // Never replace or stop a Wi-Fi hotspot that may belong to the user.
            // If tethering state cannot be read, fail closed before acquiring resources.
            val initialTetheringState = runDumpsysTethering()
                ?: error("Unable to verify existing Wi-Fi tethering state")
            check(HotspotServicePolicy.canStartWifiDownstream(
                HotspotServicePolicy.hasWifiDownstream(initialTetheringState),
            )) {
                "WIFI_DOWNSTREAM_ALREADY_ACTIVE: stop the existing Wi-Fi hotspot manually before using VPN Hotspot"
            }
            val dns = resolveDns(customDnsText, vpn)
            val manager = testNetworkManager
                ?: error("TestNetwork service is unavailable for the Shizuku helper")
            val managerClass = testNetworkManagerClass
                ?: error("TestNetworkManager API is unavailable on this Android build")

            val tun = createTun(managerClass, manager)
            tunInterface = tun
            interfaceName = invokeString(tun, "getInterfaceName")
            tunDescriptor = invoke(tun, "getFileDescriptor") as? ParcelFileDescriptor
                ?: error("TestNetworkInterface returned no TUN file descriptor")

            val lifetime = Binder()
            lifetimeToken = lifetime
            // Keep the API-level guard at the call site: lint does not infer the
            // API contract from isPlatformSupported() or the helper annotation.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                error("TestNetwork setup requires Android 10 or newer")
            }
            setupTestNetwork(managerClass, manager, interfaceName!!, dns, lifetime)
            testNetwork = awaitTestNetwork(interfaceName!!, TEST_NETWORK_TIMEOUT_MS)
            requestTestNetworkKeepAlive()

            val session = Datapath.start(tunDescriptor!!.fd.toLong(), TUN_MTU.toLong())
            datapath = session
            session.setNetwork(vpn.networkHandle)
            boundVpnHandle = vpn.networkHandle

            // Recheck immediately before the start request to avoid replacing a
            // hotspot that became active while protected resources were prepared.
            val tetheringStateBeforeStart = runDumpsysTethering()
                ?: error("Unable to recheck Wi-Fi tethering state before Hotspot start")
            check(HotspotServicePolicy.canStartWifiDownstream(
                HotspotServicePolicy.hasWifiDownstream(tetheringStateBeforeStart),
            )) {
                "WIFI_DOWNSTREAM_ALREADY_ACTIVE: refusing to replace an existing Wi-Fi hotspot"
            }
            setPreferTestNetworks(true)
            // Treat the downstream as possibly started before invoking the platform;
            // an OEM may accept the request and then throw while reporting the result.
            downstreamMayBeUp = true
            startWifiTethering()

            check(awaitSoleUpstream(interfaceName!!, UPSTREAM_TIMEOUT_MS)) {
                "UPSTREAM_NOT_VERIFIED: tethering did not select only ${interfaceName}"
            }

            isRunning = true
            state = "ACTIVE"
            detail = "Wi-Fi clients are routed through VPN via ${interfaceName}"
            startVpnWatchdog(vpn.networkHandle)
            Log.i(TAG, "Hotspot active; datapath pinned to VPN handle ${vpn.networkHandle}")
            return status()
        } catch (failure: Throwable) {
            Log.e(TAG, "Hotspot start failed", failure)
            state = "ERROR"
            detail = "${failure.javaClass.simpleName}: ${failure.message}"
            // If startTetheredHotspot may have succeeded, keep the protected TUN and
            // TestNetwork until downstream shutdown is positively confirmed.
            if (downstreamMayBeUp && !stopDownstreamAndConfirm()) {
                datapath?.setNetwork(0L)
                detail += "; downstream shutdown unconfirmed, protected TestNetwork retained"
                startCleanupRetry()
            } else if (!releaseResources()) {
                detail += "; resource cleanup incomplete, retrying safely"
                startCleanupRetry()
            }
            isRunning = false
            return status()
        }
    }


    /**
     * Recovers only a downstream whose live tethering report still points at this
     * app's TestNetwork interface. If ownership is ambiguous, leave Wi-Fi untouched.
     */
    @Synchronized
    fun releaseOrphanedDownstream(types: Array<String>): String {
        if (types.isEmpty() || types.any { !it.equals("WIFI", ignoreCase = true) }) {
            state = "ERROR"
            detail = "Only explicitly requested Wi-Fi orphan recovery is supported"
            return status()
        }
        val snapshot = runDumpsysTethering()
        if (snapshot == null) {
            state = "ERROR"
            detail = "Cannot inspect tethering state; left downstream untouched"
            return status()
        }
        if (!HotspotServicePolicy.isOwnedOrphanedWifiDownstream(snapshot)) {
            val downstreamPresent = HotspotServicePolicy.hasWifiDownstream(snapshot)
            state = if (downstreamPresent) "ERROR" else "IDLE"
            detail = if (downstreamPresent) {
                "Wi-Fi hotspot detected but ownership is not provable; left it untouched"
            } else {
                "No orphaned project-owned Wi-Fi downstream detected"
            }
            return status()
        }

        // The TestNetwork interface is the ownership proof. From here on, treat the
        // downstream as possibly active and retain fail-closed cleanup semantics.
        downstreamMayBeUp = true
        state = "STOPPING"
        isRunning = false
        if (!stopDownstreamAndConfirm()) {
            state = "ERROR"
            detail = "Owned orphaned Wi-Fi downstream could not be confirmed stopped; protected cleanup retained"
            startCleanupRetry()
            return status()
        }
        if (!releaseResources()) {
            state = "ERROR"
            detail = "Owned orphaned Wi-Fi downstream stopped; protected resource cleanup is retrying"
            startCleanupRetry()
            return status()
        }
        state = "IDLE"
        detail = "Recovered and stopped the orphaned project-owned Wi-Fi downstream"
        return status()
    }

    @Synchronized
    fun stop(): String {
        if (!hasOwnedResources() && !downstreamMayBeUp) {
            state = "IDLE"
            detail = "stopped"
            return status()
        }
        state = "STOPPING"
        isRunning = false
        stopVpnWatchdog()
        // Stop new upstream dials immediately. Existing sockets remain pinned to the
        // old VPN Network; they are never rebound to the physical default network.
        runCatching { datapath?.setNetwork(0L) }
            .onFailure { Log.e(TAG, "Could not unbind datapath during stop", it) }

        if (downstreamMayBeUp && !stopDownstreamAndConfirm()) {
            state = "ERROR"
            detail = "Wi-Fi downstream is still present or its shutdown cannot be verified; protected TestNetwork retained"
            startCleanupRetry()
            return status()
        }

        if (!releaseResources()) {
            state = "ERROR"
            detail = "Wi-Fi downstream is down, but protected network cleanup is incomplete; retrying"
            startCleanupRetry()
            return status()
        }
        state = "IDLE"
        detail = "stopped; Wi-Fi downstream and protected resources released"
        return status()
    }

    @Synchronized
    fun status(): String = org.json.JSONObject().apply {
        put("state", state)
        put("detail", detail)
        put("engineReady", isPlatformSupported())
        put("vpnBound", boundVpnHandle != 0L && isRunning)
        // Keep the daemon only while a downstream or an owned protected resource
        // still needs cleanup. ERROR alone does not mean cleanup is pending.
        put("cleanupPending", hasOwnedResources() || downstreamMayBeUp)
        put("interface", interfaceName ?: org.json.JSONObject.NULL)
    }.toString()

    private fun activeVpn(): Network? {
        val active = connectivity.activeNetwork ?: return null
        val caps = connectivity.getNetworkCapabilities(active) ?: return null
        return active.takeIf { caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && it.networkHandle != 0L }
    }

    private fun resolveDns(text: String, vpn: Network): List<InetAddress> {
        val custom = text.split(Regex("[\\s,]+")).filter(String::isNotBlank)
        if (custom.isNotEmpty()) {
            return custom.map { literal ->
                HotspotServicePolicy.parseIpLiteral(literal)
                    ?: error("DNS values must be numeric IPv4 or IPv6 literals: $literal")
            }.distinct()
        }
        val vpnDns = connectivity.getLinkProperties(vpn)?.dnsServers.orEmpty()
            .filter { it is Inet4Address || it is Inet6Address }
        return vpnDns.ifEmpty { listOf(InetAddress.getByName("1.1.1.1") as Inet4Address) }
    }

    private fun createTun(owner: Class<*>, manager: Any): Any {
        // TestNetworkManager is @TestApi and its TUN creator is hidden from the SDK;
        // reflection is required on Android 10+ until Android exposes a stable public API.
        val addressConstructor = LinkAddress::class.java
            .getDeclaredConstructor(InetAddress::class.java, Int::class.javaPrimitiveType)
            .apply { isAccessible = true }
        val addresses = listOf(
            addressConstructor.newInstance(InetAddress.getByName(TUN_ADDRESS), TUN_PREFIX),
            addressConstructor.newInstance(InetAddress.getByName(TUN_ADDRESS_V6), TUN_PREFIX_V6),
        )
        val collection = runCatching {
            owner.getMethod("createTunInterface", java.util.Collection::class.java)
                .invoke(manager, addresses)
        }.getOrNull()
        if (collection != null) return collection

        val arrayType = Class.forName("[Landroid.net.LinkAddress;")
        val method = owner.getMethod("createTunInterface", arrayType)
        val array = java.lang.reflect.Array.newInstance(LinkAddress::class.java, addresses.size)
        addresses.forEachIndexed { index, address -> java.lang.reflect.Array.set(array, index, address) }
        return method.invoke(manager, array)
            ?: error("createTunInterface returned null")
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun setupTestNetwork(
        owner: Class<*>,
        manager: Any,
        name: String,
        dns: List<InetAddress>,
        lifetime: IBinder,
    ) {
        val properties = LinkProperties().apply {
            setInterfaceName(name)
            dns.forEach { address ->
                // LinkProperties.addDnsServer is hidden from the public compile SDK.
                // Keep both address families in the TestNetwork DNS list without adding an SDK dependency.
                LinkProperties::class.java
                    .getMethod("addDnsServer", InetAddress::class.java)
                    .invoke(this, address)
            }
        }
        // Do not fall back to the interface-only overload: it cannot guarantee the
        // dual-stack DNS configuration that the protected tethering network requires.
        val method = owner.getMethod(
            "setupTestNetwork",
            LinkProperties::class.java,
            Boolean::class.javaPrimitiveType,
            IBinder::class.java,
        )
        method.invoke(manager, properties, true, lifetime)
    }

    private fun awaitTestNetwork(name: String, timeoutMs: Long): Network {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            connectivity.allNetworks.firstOrNull { network ->
                val capabilities = connectivity.getNetworkCapabilities(network)
                connectivity.getLinkProperties(network)?.interfaceName == name &&
                    capabilities?.hasTransport(testTransportType()) == true
            }?.let { return it }
            Thread.sleep(POLL_MS)
        }
        error("TestNetwork $name did not become available")
    }

    private fun requestTestNetworkKeepAlive() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            error("Clearing NetworkRequest capabilities requires Android 11 or newer")
        }
        val transport = testTransportType()
        val request = NetworkRequest.Builder()
            .clearCapabilities()
            .addTransportType(transport)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {}
        connectivity.requestNetwork(request, callback)
        keepAlive = callback
    }

    private fun testTransportType(): Int = runCatching {
        NetworkCapabilities::class.java.getField("TRANSPORT_TEST").getInt(null)
    }.getOrDefault(7) // AOSP API 29+ value; remove fallback when the constant becomes public.

    private fun setPreferTestNetworks(prefer: Boolean) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "TetheringManager test-network preference requires Android 12 or newer"
        }
        // @TestApi on Android 12+; required to prevent the tethering stack choosing the physical underlay.
        val manager = tetheringManager ?: error("TetheringManager unavailable")
        val method = manager.javaClass.getMethod(
            "setPreferTestNetworks",
            Boolean::class.javaPrimitiveType,
        )
        method.invoke(manager, prefer)
        preferTestNetworksEnabled = prefer
    }

    private fun startWifiTethering() {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "TetheringManager.startTethering requires Android 11 or newer"
        }
        val manager = tetheringManager ?: error("TetheringManager unavailable")
        val requestClass = Class.forName("android.net.TetheringManager\$TetheringRequest")
        val builderClass = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
        val callbackClass = Class.forName("android.net.TetheringManager\$StartTetheringCallback")
        val builder = builderClass
            .getConstructor(Int::class.javaPrimitiveType)
            .newInstance(WIFI_TETHERING)
        val request = builderClass.getMethod("build").invoke(builder)
            ?: error("TetheringRequest.Builder returned null")

        val completed = CountDownLatch(1)
        val failure = AtomicReference<String?>()
        val callback = Proxy.newProxyInstance(
            callbackClass.classLoader,
            arrayOf(callbackClass),
        ) { _, method, args ->
            when (method.name) {
                "onTetheringStarted" -> {
                    // A callback after our wait timed out means the platform may have
                    // brought Wi-Fi up after cleanup began. Publish that fact before
                    // releasing the pending gate so cleanup cannot drop TestNetwork.
                    tetherStartGate.complete(started = true) {
                        downstreamMayBeUp = true
                    }
                    completed.countDown()
                }
                "onTetheringFailed" -> {
                    failure.set(args?.firstOrNull()?.toString() ?: "unknown")
                    tetherStartGate.complete(started = false)
                    completed.countDown()
                }
            }
            null
        }
        val executor = Executor { command -> command.run() }
        val startMethod = manager.javaClass.getMethod(
            "startTethering",
            requestClass,
            Executor::class.java,
            callbackClass,
        )
        tetherStartGate.begin()
        try {
            startMethod.invoke(manager, request, executor, callback)
        } catch (invocation: InvocationTargetException) {
            tetherStartGate.complete(started = false)
            throw invocation.targetException
        } catch (failureToStart: Throwable) {
            tetherStartGate.complete(started = false)
            throw failureToStart
        }

        if (!completed.await(START_TETHERING_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            // Keep the gate pending until the framework eventually reports success or
            // failure. A down-looking dumpsys result alone cannot prove a timed-out
            // asynchronous start request will not activate later.
            tetherStartGate.markTimedOut()
            error("TetheringManager did not report a Wi-Fi hotspot start result")
        }
        failure.get()?.let { error("TetheringManager rejected Wi-Fi tethering: $it") }
    }

    private fun stopDownstreamAndConfirm(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val manager = tetheringManager ?: return false
        runCatching {
            manager.javaClass.getMethod("stopTethering", Int::class.javaPrimitiveType)
                .invoke(manager, WIFI_TETHERING)
        }.onFailure { Log.e(TAG, "Wi-Fi stop request failed; checking actual downstream state", it) }
        val down = awaitWifiDown(DOWNSTREAM_STOP_TIMEOUT_MS)
        if (down) downstreamMayBeUp = false
        // The observed downstream state is authoritative. A stop request can report
        // failure after the interface has already gone down; never retain resources then.
        return down
    }

    private fun awaitWifiDown(timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val output = runDumpsysTethering()?.takeIf(String::isNotBlank) ?: return false
            if (!HotspotServicePolicy.hasWifiDownstream(output)) return true
            Thread.sleep(POLL_MS)
        }
        return false
    }

    private fun awaitSoleUpstream(expected: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val output = runDumpsysTethering() ?: return false
            val observed = HotspotServicePolicy.parseUpstreams(output)
            if (HotspotServicePolicy.isSoleUpstream(expected, observed)) return true
            Thread.sleep(POLL_MS)
        }
        return false
    }

    private fun runDumpsysTethering(): String? = runCatching {
        val process = ProcessBuilder("dumpsys", "tethering").redirectErrorStream(true).start()
        val output = java.util.concurrent.FutureTask<String> {
            process.inputStream.bufferedReader().use { it.readText() }
        }
        Thread(output, "shizzi-dumpsys-reader").apply { isDaemon = true; start() }
        val deadline = System.nanoTime() +
            TimeUnit.MILLISECONDS.toNanos(DUMPSYS_TIMEOUT_MS)
        var exited = false
        while (System.nanoTime() < deadline) {
            try {
                process.exitValue()
                exited = true
                break
            } catch (_: IllegalThreadStateException) {
                Thread.sleep(50)
            }
        }
        if (!exited) {
            process.destroyForcibly()
            // waitFor() without a timeout is available on the app's full minSdk range.
            runCatching { process.waitFor() }
            return null
        }
        if (process.exitValue() != 0) return null
        output.get(DUMPSYS_TIMEOUT_MS, TimeUnit.MILLISECONDS).takeIf(String::isNotBlank)
    }.getOrNull()

    private fun startVpnWatchdog(handle: Long) {
        stopVpnWatchdog()
        watcher = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(VPN_POLL_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                val current = runCatching { activeVpn()?.networkHandle ?: 0L }.getOrDefault(0L)
                if (current != handle) {
                    Log.e(TAG, "VPN lost or replaced; stopping Wi-Fi downstream fail-closed")
                    synchronized(this) {
                        if (!isRunning || boundVpnHandle != handle) return@Thread
                        runCatching { datapath?.setNetwork(0L) }
                        state = "ERROR"
                        detail = "VPN lost or replaced; shutting down Hotspot"
                        isRunning = false
                        stopDownstreamAndConfirm()
                        if (!downstreamMayBeUp && !releaseResources()) {
                            startCleanupRetry()
                        } else if (downstreamMayBeUp) {
                            startCleanupRetry()
                        }
                    }
                    return@Thread
                }
            }
        }, "shizzi-vpn-watchdog").apply {
            isDaemon = true
            start()
        }
    }

    private fun startCleanupRetry() {
        val previous = watcher
        if (previous?.isAlive == true && previous !== Thread.currentThread()) return
        watcher = null
        watcher = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(CLEANUP_RETRY_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                synchronized(this) {
                    if (downstreamMayBeUp && !stopDownstreamAndConfirm()) {
                        return@synchronized
                    }
                    val resourcesReleased = !downstreamMayBeUp && releaseResources()
                    if (!HotspotServicePolicy.shouldRetryCleanup(downstreamMayBeUp, resourcesReleased)) {
                        state = "ERROR"
                        detail = "VPN path stopped; protected resource cleanup completed"
                        return@Thread
                    }
                }
            }
        }, "shizzi-downstream-cleanup").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopVpnWatchdog() {
        val thread = watcher
        watcher = null
        if (thread != null && thread !== Thread.currentThread()) {
            thread.interrupt()
        }
    }

    /**
     * Release in dependency order and retain ownership of anything whose cleanup failed.
     * The retry worker can then retry the exact resource instead of losing its handle.
     */
    private fun releaseResources(): Boolean {
        if (!tetherStartGate.canReleaseResources { downstreamMayBeUp }) {
            Log.w(TAG, "Tethering start is unresolved or downstream may still be active; retaining protected TestNetwork resources")
            return false
        }

        try {
            datapath?.stop()
            datapath = null
        } catch (failure: Throwable) {
            Log.e(TAG, "Datapath stop failed; retaining TUN/TestNetwork ownership", failure)
            return false
        }

        val network = testNetwork
        if (network != null) {
            try {
                val manager = testNetworkManager ?: error("TestNetworkManager unavailable")
                val owner = testNetworkManagerClass ?: error("TestNetworkManager class unavailable")
                owner.getMethod("teardownTestNetwork", Network::class.java).invoke(manager, network)
                testNetwork = null
            } catch (failure: Throwable) {
                Log.e(TAG, "TestNetwork teardown failed; retaining protected resources", failure)
                return false
            }
        }

        keepAlive?.let { callback ->
            try {
                connectivity.unregisterNetworkCallback(callback)
                keepAlive = null
            } catch (_: IllegalArgumentException) {
                // Android reports this when the callback was already unregistered.
                keepAlive = null
            } catch (failure: Throwable) {
                Log.e(TAG, "TestNetwork keep-alive unregister failed", failure)
                return false
            }
        }

        try {
            tunDescriptor?.close()
            tunDescriptor = null
        } catch (failure: Throwable) {
            Log.e(TAG, "TUN descriptor close failed", failure)
            return false
        }

        tunInterface = null
        lifetimeToken = null
        interfaceName = null
        boundVpnHandle = 0L
        downstreamMayBeUp = false
        isRunning = false

        if (preferTestNetworksEnabled) {
            try {
                setPreferTestNetworks(false)
            } catch (failure: Throwable) {
                Log.e(TAG, "Could not clear test-network preference; retrying", failure)
                return false
            }
        }
        return true
    }

    private fun isPlatformSupported(): Boolean = runCatching {
        val testClass = testNetworkManagerClass ?: return@runCatching false
        val tethering = tetheringManager ?: return@runCatching false
        val requestClass = Class.forName("android.net.TetheringManager\$TetheringRequest")
        val callbackClass = Class.forName("android.net.TetheringManager\$StartTetheringCallback")
        val builderClass = Class.forName("android.net.TetheringManager\$TetheringRequest\$Builder")
        val hasRequestBuilder = runCatching {
            builderClass.getConstructor(Int::class.javaPrimitiveType)
            builderClass.getMethod("build")
            true
        }.getOrDefault(false)
        val hasStartTethering = tethering.javaClass.methods.any { method ->
            method.name == "startTethering" && method.parameterTypes.size == 3 &&
                method.parameterTypes[0] == requestClass &&
                method.parameterTypes[1] == Executor::class.java &&
                method.parameterTypes[2] == callbackClass
        }
        HotspotServicePolicy.isEngineApiSupported(Build.VERSION.SDK_INT) &&
            testNetworkManager != null &&
            testClass.methods.any { it.name == "createTunInterface" } &&
            testClass.methods.any { it.name == "setupTestNetwork" } &&
            hasRequestBuilder &&
            hasStartTethering &&
            tethering.javaClass.methods.any { it.name == "setPreferTestNetworks" } &&
            tethering.javaClass.methods.any {
                it.name == "stopTethering" && it.parameterTypes.size == 1 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType
            }
    }.getOrDefault(false)

    private fun hasOwnedResources(): Boolean =
        tunInterface != null || lifetimeToken != null || tunDescriptor != null ||
            testNetwork != null || keepAlive != null || datapath != null || preferTestNetworksEnabled ||
            tetherStartGate.isPending()

    companion object {
        private const val TAG = "ShizziVpnHotspot"
        private const val TUN_ADDRESS = "192.0.2.2"
        private const val TUN_PREFIX = 24
        private const val TUN_ADDRESS_V6 = "2001:db8::2"
        private const val TUN_PREFIX_V6 = 64
        private const val TUN_MTU = 1500
        private const val WIFI_TETHERING = 0
        private const val TEST_NETWORK_TIMEOUT_MS = 10_000L
        private const val UPSTREAM_TIMEOUT_MS = 8_000L
        private const val DOWNSTREAM_STOP_TIMEOUT_MS = 8_000L
        private const val START_TETHERING_TIMEOUT_MS = 15_000L
        private const val DUMPSYS_TIMEOUT_MS = 3_000L
        private const val POLL_MS = 250L
        private const val VPN_POLL_MS = 1_000L
        private const val CLEANUP_RETRY_MS = 1_000L
        private fun invoke(target: Any, name: String): Any? =
            target.javaClass.getMethod(name).invoke(target)

        private fun invokeString(target: Any, name: String): String =
            invoke(target, name) as? String ?: error("$name returned no interface name")
    }
}
