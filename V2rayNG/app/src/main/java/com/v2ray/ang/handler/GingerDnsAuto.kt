package com.v2ray.ang.handler

/**
 * Built-in plain-DNS choices for Ginger DNS Auto.
 *
 * The catalog is deliberately data-only: it does not change the active DNS configuration.
 * Remote and domestic routing must be probed and selected independently by the runtime.
 */
object GingerDnsAuto {

    data class Provider(
        val id: String,
        val name: String,
        val primary: String,
        val secondary: String
    )

    data class ProbeResult(
        val providerId: String,
        val medianLatencyMs: Long,
        val successfulQueries: Int,
        val totalQueries: Int
    ) {
        val successRate: Double
            get() = if (totalQueries <= 0) 0.0 else successfulQueries.toDouble() / totalQueries
    }

    /**
     * Ten independent provider choices. These are candidate resolvers, not a claim that
     * every provider is reachable or fastest on every ISP or VPN route.
     */
    val providers = listOf(
        Provider("cloudflare", "Cloudflare", "1.1.1.1", "1.0.0.1"),
        Provider("google", "Google Public DNS", "8.8.8.8", "8.8.4.4"),
        Provider("quad9", "Quad9", "9.9.9.9", "149.112.112.112"),
        Provider("adguard", "AdGuard DNS", "94.140.14.14", "94.140.15.15"),
        Provider("opendns", "Cisco OpenDNS", "208.67.222.222", "208.67.220.220"),
        Provider("controld", "Control D", "76.76.2.0", "76.76.10.0"),
        Provider("cleanbrowsing", "CleanBrowsing", "185.228.168.9", "185.228.169.9"),
        Provider("dnssb", "DNS.SB", "185.222.222.222", "45.11.45.11"),
        Provider("alidns", "AliDNS", "223.5.5.5", "223.6.6.6"),
        Provider("dnspod", "DNSPod", "119.29.29.29", "119.28.28.28")
    )

    /**
     * Select a replacement only when measurements show a meaningful, repeatable win.
     *
     * A candidate needs at least 3 successful samples and an 80% success rate.
     * It must beat the current resolver by both 25% and 50 ms to avoid DNS flapping.
     * A missing/failed current measurement is not enough evidence to change settings.
     */
    fun chooseReplacement(
        currentProviderId: String,
        results: List<ProbeResult>
    ): Provider? {
        val current = results.firstOrNull { it.providerId == currentProviderId }
            ?.takeIf(::isReliable) ?: return null

        val best = results.asSequence()
            .filter(::isReliable)
            .filter { it.providerId != currentProviderId }
            .minByOrNull { it.medianLatencyMs } ?: return null

        val improvementMs = current.medianLatencyMs - best.medianLatencyMs
        val requiredImprovementMs = maxOf(50L, current.medianLatencyMs / 4L)
        if (improvementMs < requiredImprovementMs) return null

        return providers.firstOrNull { it.id == best.providerId }
    }

    private fun isReliable(result: ProbeResult): Boolean {
        return result.medianLatencyMs > 0 &&
            result.successfulQueries >= 3 &&
            result.totalQueries >= result.successfulQueries &&
            result.successRate >= 0.80
    }
}
