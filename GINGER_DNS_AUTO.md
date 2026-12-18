# Ginger DNS Auto — design note only

## Status

This is a future design specification, not an implemented feature. The unused provider-catalog
helper and its unit tests were removed during the reliability audit because they had no runtime
call sites and could not probe or change the active DNS configuration.

The app currently uses its existing remote/proxy DNS, domestic/direct DNS, and VPN-interface DNS
settings. Invalid or blank VPN-interface DNS values now fall back to 1.1.1.1. No automatic provider
switching is active.

## Goal if implemented later

Offer a pool of public DNS providers and switch automatically only when measured DNS resolution
performance demonstrates a stable, material improvement. A slow file download alone is not proof
of slow DNS and must never trigger a DNS change.

## Selection guardrails

- Probe actual DNS resolution latency and successful-query ratio; do not infer DNS quality from
  download throughput.
- Require at least three successful measurements and an 80% success ratio.
- Switch only when a candidate is at least 25% and 50 ms faster than the currently active provider.
- Keep separate measurements and active selections for remote/proxy DNS and domestic/direct DNS.
- Never merge those two lists or bypass the configured routing policy.
- Keep the last known working configuration and roll back if resolution fails after a switch.
- Add cooldown and cancellation before runtime integration to prevent repeated switching.
- Run probes off the main thread and bind them to the owning connection lifecycle.
- Do not run continuous probes while idle; use bounded checks after connection start and on
  meaningful DNS failures or repeated resolution delays.

## Not implemented

There is no live DNS probe, automatic provider selection, running Xray configuration update, or
UI toggle. Do not describe Ginger DNS Auto as an active app feature until those pieces and
device-level validation exist.
