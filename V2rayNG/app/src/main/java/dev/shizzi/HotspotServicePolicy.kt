package dev.shizzi

import java.net.Inet4Address
import java.net.InetAddress

internal enum class HelperSessionState { IDLE, STARTING, ACTIVE, ERROR }

internal data class HelperSessionStatus(
    val state: HelperSessionState,
    val detail: String,
)

/** Pure fail-closed decisions shared by the Shizuku binder and protected routing engine. */
internal object HotspotServicePolicy {
    // TestNetwork and protected tethering APIs used by this engine require Android 12 (API 31).
    const val MINIMUM_ENGINE_API = 31

    fun isEngineApiSupported(sdkInt: Int): Boolean = sdkInt >= MINIMUM_ENGINE_API

    fun start(engineReady: Boolean): HelperSessionStatus =
        if (engineReady) {
            HelperSessionStatus(HelperSessionState.STARTING, "engine accepted start")
        } else {
            HelperSessionStatus(
                HelperSessionState.ERROR,
                "Hotspot engine is not attached; refusing to start without VPN routing.",
            )
        }

    fun startProblem(vpnMode: String?, wiredTethering: String?, wifiEnabled: Boolean): String? = when {
        !vpnMode.equals("ALWAYS", ignoreCase = true) ->
            "VPN-required mode is mandatory; direct-network mode is disabled"
        !wiredTethering.equals("OFF", ignoreCase = true) ->
            "Only Wi-Fi hotspot is supported"
        !wifiEnabled -> "Wi-Fi hotspot was not selected"
        else -> null
    }

    fun parseIpv4Literal(value: String): Inet4Address? {
        val octet = """(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)"""
        if (!Regex("""^$octet(\.$octet){3}$""").matches(value)) return null
        return runCatching { InetAddress.getByName(value) as? Inet4Address }.getOrNull()
    }

    /** Accept numeric IPv4 or IPv6 literals without resolving hostnames. */
    fun parseIpLiteral(value: String): InetAddress? {
        parseIpv4Literal(value)?.let { return it }
        if (!value.contains(':') || !Regex("""^[0-9A-Fa-f:.]+$""").matches(value)) return null
        return runCatching {
            InetAddress.getByName(value).takeIf { it is java.net.Inet6Address }
        }.getOrNull()
    }

    // Kotlin raw strings require one backslash for regex escapes; doubled escapes
    // would match literal backslashes and silently miss Android tethering state lines.
    private val tetheredStateLine = Regex("""^\s*\S+\s+-\s+TetheredState\s+-""")
    private val wifiInterface = Regex("""\b(wlan\d+|ap\d+|swlan\d+)\b""")
    private val upstreamHints = listOf(
        "current upstream interface(s):",
        "current upstream:",
        "selected upstream:",
        "upstream network:",
        "mCurrentUpstream",
    )
    private val upstreamInterface =
        Regex("""\b(testtun\d+|wlan\d+|rmnet[a-z_]*\d*|eth\d+|ap\d+|swlan\d+)\b""")

    fun hasWifiDownstream(output: String): Boolean =
        output.lineSequence().any { line ->
            tetheredStateLine.containsMatchIn(line) && wifiInterface.containsMatchIn(line)
        }

    fun parseUpstreams(output: String): List<String> =
        output.lineSequence()
            .map(String::trim)
            .filter { line -> upstreamHints.any { line.startsWith(it, ignoreCase = true) } }
            .flatMap { line -> upstreamInterface.findAll(line).map { it.value } }
            .distinct()
            .toList()

    fun isSoleUpstream(expected: String, observed: List<String>): Boolean =
        observed.size == 1 && observed.single() == expected

    /** Existing Wi-Fi tethering is user-owned unless this engine started it in this session. */
    fun canStartWifiDownstream(existingWifiDownstream: Boolean): Boolean =
        !existingWifiDownstream

    /**
     * A downstream is safe to treat as an orphan from this app only while its
     * reported upstream is one of our TestNetwork TUN interfaces. Never stop an
     * arbitrary Wi-Fi hotspot merely because the Shizuku helper reconnected.
     */
    fun isOwnedOrphanedWifiDownstream(output: String): Boolean {
        if (!hasWifiDownstream(output)) return false
        val observedUpstreams = parseUpstreams(output)
        // Mixed/ambiguous upstreams are not sufficient proof of ownership: stopping
        // Wi-Fi in that state could interrupt a user-owned or OEM-managed hotspot.
        return observedUpstreams.size == 1 &&
            observedUpstreams.single().matches(Regex("""testtun\d+"""))
    }

    /**
     * Remove the daemon only after a successful status confirms a terminal state
     * with no owned resources left to clean up. ERROR can be terminal after a
     * failed start or after the VPN-loss cleanup worker has fully completed.
     */
    fun shouldRemoveHelperOnExit(
        statusKnown: Boolean,
        sessionState: String,
        cleanupPending: Boolean,
    ): Boolean {
        val terminal = sessionState.equals("IDLE", ignoreCase = true) ||
            sessionState.equals("ERROR", ignoreCase = true)
        return statusKnown && terminal && !cleanupPending
    }

    fun shouldRetryCleanup(downstreamMayBeUp: Boolean, resourcesReleased: Boolean): Boolean =
        downstreamMayBeUp || !resourcesReleased

    fun stop(): HelperSessionStatus =
        HelperSessionStatus(HelperSessionState.IDLE, "stopped")
}
