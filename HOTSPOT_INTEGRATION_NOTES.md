# Hotspot / Shizzi Integration Engineering Notes

Updated: 2026-12-18
Working branch: `hotspot-shizzi`

## Upstream source inspected

Repository: https://github.com/carlelieser/shizzi
Branch inspected: `main`

The upstream implementation is not an AIDL-only feature. Its core path consists of:

1. A Shizuku UserService (`TetherService`) running with shell context/UID and exposing `ITetherService`.
2. `TetherSession` creating a TestNetwork TUN, starting the Go datapath, following the active Android VPN network, selecting the test network as the tethering upstream, starting downstream tethering, and verifying the upstream.
3. `SessionResources` owning the TUN descriptor, test network, Go datapath session, keep-alive callback, and teardown.
4. `VpnUpstream` + `VpnWatchdog` tracking VPN changes and rebinding the datapath.
5. Lifecycle/recovery/watchdog classes for helper death, tethering state changes, orphaned downstream cleanup, and orderly stop.
6. A gomobile-built AAR from `datapath/`, which is required by `SessionResources`.

The exact upstream AIDL contract was compared with this repository's `V2rayNG/app/src/main/aidl/dev/shizzi/ITetherService.aidl`; the method transaction IDs and signatures currently match the inspected upstream interface.

## Build and compatibility constraints discovered

- Upstream Shizzi requires Android API 30+ and Shizuku 13.6.0+.
- This v2rayNG app has a lower minSdk than upstream Shizzi; every entry point must be API-gated and unsupported devices must get an explicit unavailable state.
- Upstream datapath declares Go 1.26.3 and depends on gVisor plus gomobile. It cannot be treated as a Kotlin-only dependency.
- Upstream Gradle builds a gomobile AAR for arm64 and arm. The target app's existing build workflow does not currently provision Go/gomobile or build/package this AAR.
- The Shizzi source includes IPv4 and IPv6 tunnel addresses and dual-stack datapath behavior. The user explicitly requested to leave the IPv6 path alone/out of scope. Integration must therefore be reviewed and deliberately constrained to the requested IPv4 scope; do not silently import or enable the upstream IPv6 configuration.
- Shizzi documents that split tunneling/per-app proxy settings can prevent correct VPN detection. Hotspot must not be presented as working unless the active v2rayNG VPN is confirmed to cover all intended phone apps and the tethered clients' upstream is verified as the VPN-backed test network.
- The upstream Shizzi UI/app is not to be embedded wholesale. Only the engine/service/lifecycle pieces required for the in-app Hotspot feature should be integrated; v2rayNG remains the host application.

## Existing target-repository state

- Shizuku API/provider and HiddenApiBypass dependencies are already declared in `V2rayNG/app/build.gradle.kts`.
- Shizuku API permission is already declared in the target manifest.
- The AIDL interface exists at `V2rayNG/app/src/main/aidl/dev/shizzi/ITetherService.aidl`.
- No matching embedded `TetherService`, `TetherSession`, `SessionResources`, Go datapath, gomobile AAR task, Shizuku binding client, or Hotspot UI was found in the target branch tree at the time of this inspection.
- Therefore, the current AIDL file is only an interface contract; it cannot start a real hotspot by itself.

## Safe implementation order

1. Vendor and review the upstream engine/lifecycle sources and license notices, excluding upstream app UI and unrelated automation/tiles unless needed.
2. Adapt package/application IDs and the Shizuku UserService component to v2rayNG without changing the existing Xray/VPN service.
3. Reconcile upstream Go/gomobile toolchain with the target CI and supported ABIs; build and verify the datapath AAR.
4. Implement a lifecycle-owned Shizuku client with binder death handling, version/contract validation, serialized start/stop, and orphan cleanup.
5. Add an in-app Hotspot screen with explicit states (Shizuku missing/not running/permission required, VPN unavailable, starting, active, stopping, error); no fake active state.
6. Require the v2rayNG VPN to be active and full-tunnel before starting tethering; if VPN disappears or upstream verification fails, tear down tethering and prevent direct-network leakage.
7. Add deterministic unit tests, then run Gradle unit tests, Kotlin compilation, assemble, and physical-device tests on POCO/MIUI.
8. Keep IPv6 out of scope per the user's instruction and record any unavoidable upstream dual-stack dependency as a blocker requiring a deliberate implementation decision.

## Verification status

This document records source inspection only. It is not evidence that the Hotspot engine has been integrated, built, or tested.
