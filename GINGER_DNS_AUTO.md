# Ginger DNS Auto

## Goal

Offer a pool of ten public DNS providers and later switch automatically only when measured DNS
resolution performance demonstrates a stable, material improvement. A slow file download alone
is not proof of slow DNS and must never trigger a DNS change.

## Initial provider pool

Cloudflare, Google Public DNS, Quad9, AdGuard, Cisco OpenDNS, Control D, CleanBrowsing, DNS.SB,
AliDNS, and DNSPod. Their IPv4 primary/secondary resolver addresses are defined in
`GingerDnsAuto.kt`.

These are candidates, not guaranteed fastest choices. Reachability and performance vary by ISP,
region, transport, and VPN route. The app must not assume that all ten are reachable.

## Selection guardrails

- Probe DNS resolution latency and successful-query ratio; do not infer DNS quality from download
  throughput.
- Require at least three successful measurements and an 80% success ratio.
- Switch only when the candidate is at least 25% and 50 ms faster than the currently active
  provider.
- Keep separate measurements and active selections for remote/proxy DNS and domestic/direct DNS.
- Never merge those two lists or bypass the configured routing policy.
- Keep the last known working configuration and roll back if resolution fails after a switch.
- Add cooldown and cancellation before runtime integration to prevent repeated switching.
- Run probes off the main thread and bind them to the owning connection lifecycle.
- Do not run continuous probes while idle; use a bounded check after connection start and on
  meaningful DNS failures or repeated resolution delays.

## Not yet implemented

This first change adds the provider catalog and deterministic replacement policy with unit tests.
It does not yet probe live DNS, change the running Xray configuration, expose a UI toggle, or
monitor download sessions. Those require lifecycle-aware integration and device validation.
