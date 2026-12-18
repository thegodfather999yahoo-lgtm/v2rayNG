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
        val octet = "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)"
        if (!Regex("^$octet(\\.$octet){3}$").matches(value)) return null
        return runCatching { InetAddress.getByName(value) as? Inet4Address }.getOrNull()
    }

    fun isSoleUpstream(expected: String, observed: List<String>): Boolean =
        observed.size == 1 && observed.single() == expected

    fun stop(): HelperSessionStatus =
        HelperSessionStatus(HelperSessionState.IDLE, "stopped")
}
