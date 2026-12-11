# V2RayNG Eco — implementation plan

This fork is being adapted as **V2RayNG Eco**. Preserve upstream functionality and the existing Xray core unless a requirement below explicitly changes behavior.

## Accepted product requirements

- Keep the Xray core and all existing supported proxy protocols.
- A VPN/proxy session must never start automatically merely because Wi-Fi becomes available or the network changes. The user starts it explicitly from the app. Preserve user-initiated reconnect behavior while a session is active.
- Adaptive power policy: normal behavior while the user is actively using the connection; reduce optional background work while idle.
- Enter the stronger battery-saving policy at or below 30% battery.
- The accepted all-app blocking mechanism is Android **Always-on VPN + Block connections without VPN (lockdown)**. It is system-wide at all times, not screen-off-only. The user must enable it in Android Settings; the app must not silently change this Android-owned setting. See `docs/ECO_ANDROID_LOCKDOWN.md`. Do not claim that an ordinary app can switch off the device Wi-Fi/mobile radios.
- DNS selection should test a small, bounded candidate set when the user requests it or when a network becomes available, then select a stable resolver using measured success/latency. Do not continuously probe DNS or claim that one resolver is universally best.
- Remove periodic ping/latency polling and automatic speed tests from background operation. Retain any explicitly user-invoked connection test only if needed for existing functionality.
- Remove the app's separate battery-monitoring/battery-bank feature if one exists; do not remove Android's required battery-state handling used by the 30% policy.
- Keep diagnostic logs to errors/recoverable failures; never log credentials, full proxy URLs, or exported configurations.
- Use bounded exponential backoff for reconnect attempts; reset the backoff after a successful connection.
- Reduce optional work under thermal stress; do not attempt unsupported CPU-frequency control.
- Keep the interface lightweight: no unnecessary animations, continuous counters, or auto-refreshing charts.

## Engineering constraints

- Preserve VPN, proxy-only, and root modes and their existing lifecycle ownership.
- Do not change the Xray/native core or generated AAR/HEV binaries as part of routine app-level power optimization.
- All network probes, DNS checks, disk I/O, and CPU-intensive work must run off the main thread and be cancellable.
- Respect Android background execution and foreground-service requirements. Screen-off behavior must not silently break the foreground VPN lifecycle.
- All-app blocking uses Android Always-on VPN + lockdown as described above; this is system-wide and requires user activation. A normal app cannot toggle Wi-Fi/mobile radios on modern Android.
- Build artifacts must be produced by GitHub Actions; no Android Studio on the user's phone is required.

## Delivery sequence

1. Inspect upstream architecture and identify existing polling, DNS, battery, and connection lifecycle owners.
2. Implement small, independently testable changes and add regression tests.
3. Add/adjust a GitHub Actions workflow for a reproducible APK build that does not require private signing secrets for a debug artifact.
4. Run required unit tests and build checks; perform device-only VPN/screen-off tests before describing those behaviors as verified.

## Current status

Implemented on the `eco-development` branch:
- Removed the periodic 3-second traffic-stat polling and speed-updating notification, including its settings toggle and screen on/off hooks. The persistent foreground VPN notification and its stop/restart actions remain.
- Disabled Xray outbound traffic counters for normal and custom configurations, removing the now-unused counter-query path. Custom user policy fields other than the two traffic-stat flags are preserved.
- A shared 30% battery policy defers automatic subscription refresh (manual refresh is unaffected) and disables parallel DNS queries in generated profiles while low battery is active or Android reports severe thermal stress (checked only when building a profile; no thermal polling/listener is added). The user's saved parallel-DNS preference and DNS server/routing lists are preserved; unknown battery readings fail open.
- Changed fresh-install core, HEV tunnel, and app log defaults to errors only; removed the full generated runtime-config debug dump.
- Set the visible application name to `V2RayNG Eco` in the updated locale resources.
- The Play Store debug flavor uses the distinct application ID suffix `.eco`, so the fork can be installed alongside the original package without a signature/package collision.

Not yet implemented:
- Broader adaptive power policy for the running tunnel and optional tasks beyond automatic subscription refresh and configuration-time parallel-DNS reduction. Thermal state is not monitored dynamically while a tunnel is running.
- Bounded DNS candidate testing/selection (separate from the implemented low-battery parallel-query reduction).
- Runtime verification of Android Always-on VPN + lockdown on a physical device. Settings now explains that the user must enable both Always-on VPN and Block connections without VPN, and warns that all apps lose internet if the tunnel disconnects. The operating-system feature is system-wide, not screen-off-only, and is not controlled silently by this app.
- A full audit/removal of other optional background work.

Validation:
- GitHub Actions builds are running for the branch. Do not treat the APK or these changes as verified until the latest branch-head workflow passes.
- Android Always-on VPN + lockdown behavior still requires physical-device testing (enable it in Android Settings, verify all-app blocking while connected and disconnected, and verify recovery after disabling lockdown). This is system-wide, not screen-off-only.
- DNS candidate selection is not implemented; existing user-configured remote/domestic DNS lists and routing rules must be preserved by any future bounded selector.
