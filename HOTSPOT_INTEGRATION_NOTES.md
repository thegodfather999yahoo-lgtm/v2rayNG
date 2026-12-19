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

## Additional implementation blockers confirmed in this continuation

### Datapath is explicitly dual-stack today
The upstream `datapath/datapath.go` currently registers both `ipv4.NewProtocol` and `ipv6.NewProtocol`, installs both ICMPv4 and ICMPv6, and adds both IPv4 and IPv6 default routes. Its Kotlin session also provisions an IPv6 TUN address and logs/uses IPv6 DNS selection. This means copying the upstream datapath unchanged would bring IPv6 behavior into scope, contrary to the user's instruction. The datapath must be adapted and tested as IPv4-only before it is embedded; simply omitting an IPv6 address in Kotlin is insufficient because the Go netstack still registers IPv6 and routes it.

### ABI mismatch
The upstream gomobile task builds only `android/arm64` and `android/arm` (arm64-v8a and armeabi-v7a). The target v2rayNG app defaults to four ABI splits: arm64-v8a, armeabi-v7a, x86_64, and x86. A build that adds this AAR without reconciling ABI support risks producing x86/x86_64 APKs without the Go JNI library. The integration must either explicitly constrain the supported build outputs for this feature or provide and verify compatible native outputs for every declared ABI. The user's POCO X4 GT is arm64, but that does not justify silently breaking the other target ABIs.

### Toolchain mismatch
The upstream Shizzi workflow installs Go 1.26.3, gomobile, and NDK 27.0.12077973. The target v2rayNG workflow/build configuration currently uses NDK 30.0.16248370 and does not install Go or gomobile. The target Gradle project uses AGP 9.5.3 and Kotlin 2.5.0, while upstream Shizzi uses a separate build configuration. The gomobile task must be integrated into the target build and validated against the target's actual NDK/AGP setup; copying the upstream Gradle task verbatim is not yet proven compatible.

### Scope of tethering
Shizzi supports Wi-Fi, USB, Bluetooth, NCM, and Ethernet downstream handling. The requested in-app feature is a Hotspot feature; initially integrate and validate Wi-Fi hotspot only unless the user explicitly expands scope. Do not expose unsupported tethering modes as functional UI.

### Fail-closed requirement
The upstream Go datapath can bind sockets to the observed VPN network, but the session watchdog and teardown ordering are security-critical: on VPN loss, the tethering session must stop and downstream sharing must be released before any unbound socket can follow the physical default network. Tests must cover VPN disappearance during active client traffic and confirm no direct-network fallback.

## Existing target-repository state

- Shizuku API/provider and HiddenApiBypass dependencies are already declared in `V2rayNG/app/build.gradle.kts`.
- Shizuku API permission is already declared in the target manifest.
- The AIDL interface exists at `V2rayNG/app/src/main/aidl/dev/shizzi/ITetherService.aidl`.
- At the time of the initial inspection, no matching embedded `TetherService`, `TetherSession`, `SessionResources`, Go datapath, gomobile AAR task, Shizuku binding client, or Hotspot UI was present. A later continuation has now vendored the upstream Go datapath source under `V2rayNG/datapath/` and adapted its production protocol stack to IPv4-only.
- The target still has no gomobile AAR build/Gradle wiring, Kotlin `TetherService`/`TetherSession`/`SessionResources`, Shizuku binding client, or Hotspot UI. The AIDL file remains only an interface contract and cannot start a real hotspot by itself.

## Current implementation delta (2026-12-18)

- Vendored the Shizzi Go datapath implementation files into `V2rayNG/datapath/`, including `go.mod`, `go.sum`, and the upstream MIT license text as `SHIZZI-LICENSE`.
- Adapted `datapath.go` so its shared production stack factory registers IPv4 only, installs ICMPv4 only, and installs only the IPv4 default route. The Go ping implementation was already IPv4-specific.
- Added `ipv4_only_test.go`, which uses the same production stack factory and asserts that IPv4 routing succeeds while IPv6 routing is unavailable.
- Added `.github/workflows/hotspot-datapath.yml` to run `go test ./... -count=1` and `go vet ./...` with Go 1.26.3.
- Code commit: `97ad5aaf753c0019e62e4da268c5faa1d8abca58`; CI workflow commit: `51534380231e79fec748a8e1ea58d62f20ecda2f`; project status commit: `eeb71e0add08a1e4a8180852fc6ad11ab91679d7`.
- No Go test or vet result has been observed yet. This is source-level progress, not a verified native datapath build.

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


## Android AAR build automation added (2026-12-18)

- Added `.github/workflows/hotspot-aar.yml` in commit `f8f34f04f8d0e5d8c4d96f9a2b95ad5159189cb4`.
- The workflow installs Go 1.26.3, the exact `golang.org/x/mobile` revision pinned in `datapath/go.mod`, Java 21, and Android NDK 27.0.12077973.
- It runs `gomobile init`, then attempts `gomobile bind -target=android/arm64,android/arm -androidapi 30` and uploads the resulting AAR as a GitHub Actions artifact.
- Workflow run `50349713911` completed successfully. Artifact `shizzi-datapath-android-aar` (artifact ID `17250157242`, 7,966,496 bytes) was uploaded. This confirms AAR generation for arm64 and arm; it does not confirm Gradle consumption or app runtime.
- This workflow currently produces only arm64 and arm AAR outputs. The app still declares x86_64 and x86 APK splits. Do not silently add an incomplete AAR to the app's `libs` folder or break those ABI outputs. Resolve ABI policy and add explicit packaging/build checks before app integration.
- The separate Go test/vet workflow passed in run `50323425055` on commit `e06c52d7099bf7debed791f151a973813e22af28`.


## AAR build result confirmed (2026-12-18)

- Run: [50349713911](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50349713911) — conclusion: success.
- Build steps confirmed successful: Android NDK installation, pinned gomobile installation, `gomobile init`, `gomobile bind -target=android/arm64,android/arm -androidapi 30`, and artifact upload.
- Artifact: `shizzi-datapath-android-aar`, ID `17250157242`, size 7,966,496 bytes.
- This is a standalone native datapath library artifact only. It is not yet added to the app's Gradle dependency resolution, not yet packaged into an APK, and not yet called by a Kotlin Shizuku service.
- Important compatibility issue before integration: the app declares four ABI outputs by default, while the AAR only contains arm64 and ARMv7 native libraries. Any build consuming it must either restrict the supported ABI set for that build or supply/test all remaining ABI libraries. Do not claim x86 support with missing `libgojni.so`.
- Next work: implement a pinned, reproducible artifact handoff into the Android app build; then port/adapt Shizzi's service lifecycle and VPN-upstream enforcement. The upstream session currently includes an IPv6 TUN address and IPv6 DNS behavior; those must be removed or gated in the adapted implementation to respect the user's explicit IPv6 exclusion.


## App packaging validation pipeline added (2026-12-18)

- Added `.github/workflows/hotspot-app-build.yml` to validate the app packaging path on the working branch.
- The workflow initializes submodules, builds both HEV native libraries, uses Go 1.27 and the exact x/mobile revision pinned by the checked-out AndroidLibXrayLite submodule, creates a Go workspace over AndroidLibXrayLite and the IPv4-only Shizzi datapath, binds both packages in one gomobile invocation into a single AAR, and runs `:app:assemblePlaystoreDebug`.
- It intentionally limits this validation APK build to `arm64-v8a` and `armeabi-v7a`, matching the two ABIs generated by gomobile. It then inspects each APK ZIP and requires `libgojni.so`, `libhev-socks5-tunnel.so`, and `libhevsockstun.so` for that APK's ABI.
- Workflow creation commit: `5ea63e1f1172fdd318a57aa33ac725975719a2f1`. Workflow hardening commit: `94084d06a46e85c4d2a3627c2a6b1707f11b310f`.
- Run `50350212153` was started against the initial workflow commit; run `50350251453` tested the two-AAR approach and failed because both AARs bundled duplicate `go.Seq` runtime classes. Run `50351591000` is validating the single-AAR workspace correction from commit `b6870f5201ed32a960b875bb5d2ee36be2ae6b3a`; it is currently in progress.
- This is CI-only artifact handoff. The normal local Gradle build still does not generate or acquire the AAR automatically, and the Kotlin Shizuku UserService/session implementation is still absent.


## Duplicate gomobile runtime diagnosis and single-AAR correction (2026-12-18)

- App build run `50350251453` completed with failure at `:app:checkPlaystoreDebugDuplicateClasses`. The log explicitly reports duplicate `go.Seq`, `go.Universe`, and related runtime classes in both `libv2ray.aar` and `shizzi-datapath.aar`.
- This is a known gomobile multi-AAR limitation: separate AARs each package the shared Go Java runtime. The safe correction is to bind both Go packages in one gomobile invocation and package one AAR, rather than disabling duplicate-class checks or deleting Xray. See the upstream gomobile bind docs and the reported duplicate-runtime issue: https://golang.org/x/mobile/cmd/gomobile and https://github.com/golang/go/issues/56567.
- Updated `.github/workflows/hotspot-app-build.yml` to use Go 1.27.0, the x/mobile revision pinned by the AndroidLibXrayLite submodule, a Go workspace linking the exact checked-out Xray submodule and the IPv4-only Shizzi datapath module, and a single `gomobile bind` invocation over both packages.
- Correction commit: `b6870f5201ed32a960b875bb5d2ee36be2ae6b3a`.
- Validation run `50351591000` is queued. Do not mark the combined AAR or APK as built until this run passes.
- The standalone AAR build workflow remains useful as an isolated datapath compile check, but its artifact must not be added beside libv2ray as a second gomobile AAR.


## Single-AAR validation update (2026-12-18)

- The previous two-AAR app build is confirmed failed due to duplicate gomobile Java runtime classes, not Kotlin compilation or Xray source.
- The corrected workflow binds `./AndroidLibXrayLite` and `./datapath` together in one gomobile invocation. This preserves the Xray package and avoids embedding a second copy of the `go` runtime in the app.
- Current validation run: `50351591000`, head commit `b6870f5201ed32a960b875bb5d2ee36be2ae6b3a`. Latest observed steps: checkout, Android SDK setup, and both NDK installations passed; HEV native build is running. Combined binding, Gradle packaging, APK inspection, and artifact upload are not yet run.
- The branch also contains documentation commits after the workflow's triggering commit; they do not change the workflow code.
- No APK is verified or available yet.


## Workspace path correction (2026-12-18)

- Validation run [50351591000](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50351591000) failed in the combined gomobile step before compilation. Exact error: `go: directory AndroidLibXrayLite does not exist`.
- Root cause: the workflow ran the workspace command with `working-directory: V2rayNG`, but `AndroidLibXrayLite` is a repository-root submodule while the Shizzi module is `V2rayNG/datapath`. The workspace paths were inconsistent with the actual repository tree.
- Corrected `.github/workflows/hotspot-app-build.yml` to execute the gomobile workspace from repository root and use `./AndroidLibXrayLite` plus `./V2rayNG/datapath`, writing the combined AAR to `V2rayNG/app/libs/libv2ray-hotspot.aar`.
- Fix commit: `bf313546bfb23bc29e687517d430499374718170`.
- A push-triggered validation run was requested by the commit; its status must be checked before claiming the combined AAR or APK succeeded.
- The prior steps (HEV native build, Java/Go setup, gomobile installation) passed. The combined bind, Gradle assembly, APK verification, and artifact upload were skipped after the path failure.
- No APK is verified yet. Kotlin Shizuku service, Hotspot UI, tether routing, fail-closed behavior, and device tests remain unimplemented.


## Shizzi source audit and current validation (2026-12-18)

- Run [50352977978](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50352977978) is progressing after the workspace path correction. Latest observed: checkout, Android SDK, NDK installation, HEV native build, and Java setup passed; Go setup was running. The combined gomobile bind and Gradle packaging had not started at the last poll. No APK artifact was present at that poll.
- Confirmed from upstream gomobile documentation/source that `gomobile bind` accepts package arguments and calls `packages.Load(..., args...)`; a single invocation can bind multiple packages. This supports the combined-AAR strategy. Source: https://golang.org/x/mobile/cmd/gomobile and https://github.com/golang/mobile/blob/master/cmd/gomobile/bind.go.
- Audited upstream Shizzi's key session sources. Its current `TetherSession` still provisions both IPv4 and IPv6 TUN addresses, defines IPv6 DNS defaults, and uses an IPv6 TUN constant; `SessionDns` accepts IPv6 DNS addresses. These files must be deliberately adapted to IPv4-only before importing the service/session layer. The embedded Go datapath already registers IPv4 only, but that alone does not make the Kotlin session IPv4-only.
- Shizzi's service also depends on a substantial set of session, watchdog, network inspection, tethering, and permission classes; do not copy only `TetherService.kt` and claim integration. The AIDL interface already present in this repository is a groundwork copy, not a running Shizuku service.
- No production Kotlin files were changed in this audit. No Hotspot runtime feature is claimed complete.


## Combined AAR linker failure and targeted compatibility retry (2026-12-18)

- Run [50352977978](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50352977978) completed with failure at the single combined gomobile AAR step. Exact linker error: `link: github.com/wlynxg/anet: invalid reference to net.zoneCache`. HEV native libraries, Java, Go, and gomobile installation all passed; Gradle APK assembly and APK verification were skipped. No artifact was uploaded.
- Root cause identified in upstream `github.com/wlynxg/anet v0.0.5` Android source: it declares `//go:linkname zoneCache net.zoneCache` and accesses Go's private IPv6 zone cache. AndroidLibXrayLite's module currently requires Go 1.27 and depends indirectly on anet v0.0.5, so downgrading the toolchain below the module's declared Go version is not a valid fix.
- Targeted retry: invoke only the combined gomobile bind with `GOFLAGS="-ldflags=-checklinkname=0"`. This preserves the dependency's existing linkname behavior while bypassing Go 1.27's linker check for this one native bind step; it does not remove Xray or modify the Go source. This is a compatibility workaround, not a long-term upstream fix, and must be validated by the resulting AAR and APK checks.
- Workflow edit is committed separately; inspect the next Actions run before claiming success. No APK or runtime feature is verified yet.


## Targeted linker-workaround validation run (2026-12-18)

- Workflow fix commit: `d9498b55b3c633d735f1c2b245abf95484bae3f2`.
- New validation run: [50354300707](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50354300707).
- Latest observed state: checkout and Android SDK setup succeeded; NDK installation succeeded; HEV native-library build was running. The Go 1.27 / gomobile bind step with the narrowly scoped `-checklinkname=0` compatibility flag had not started at the latest poll. No APK artifact exists for this run yet.
- Important: this is a build-only validation workflow. Even if it succeeds, it proves native packaging and APK assembly only, not the Shizuku service, Hotspot UI, VPN routing, leak prevention, or physical-device behavior.


## Combined AAR success / Gradle still running (2026-12-18)

- Rechecked Actions run [50354300707](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50354300707), head `d9498b55b3c633d735f1c2b245abf95484bae3f2`.
- Confirmed successful completion of `Build a single combined Xray + Shizzi AAR`; the Go 1.27 `-checklinkname=0` workaround allowed gomobile binding to pass.
- HEV native-library build, Java setup, Go setup, and pinned gomobile installation also completed successfully.
- `Assemble ARM Android debug APKs` remains `in_progress`; `Verify native libraries in APKs` and `Upload debug APKs` remain pending. No artifact is listed yet.
- This is still packaging validation only. It does not prove Shizuku service, Hotspot UI, tether-to-VPN routing, IPv4-only Kotlin session, fail-closed behavior, or physical-device compatibility.
- Do not announce an installable APK until APK assembly, native-library verification, and artifact upload all succeed.


## Android minSdk manifest compatibility fix (2026-12-18)

- Run [50354300707](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50354300707) completed with failure during `:app:processPlaystoreDebugMainManifest`.
- Exact cause: generated `libv2ray-hotspot.aar` declared `minSdkVersion 30` because the combined `gomobile bind` command used `-androidapi 30`, while the app intentionally supports `minSdk = 24`.
- Changed the bind target to `-androidapi 24` so the generated AAR manifest matches the app's existing supported minimum instead of raising the app minimum or forcing `tools:overrideLibrary`.
- This is a manifest compatibility correction; it does not prove that every Go dependency's runtime behavior is safe on API 24. APK assembly and native packaging must pass, and API 24+ runtime coverage remains to be tested.
- Next validation must confirm the manifest merger succeeds, then verify both ARM APKs contain the required native libraries.
- No Hotspot service/UI/tether routing behavior is implemented or verified by this build fix.

- Follow-up validation run [50356033798](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50356033798) was triggered by workflow fix commit `8451fccf2bc12c0078a53c238f55fc2a01a50923`; latest check: run is `in_progress`, no artifacts yet.


## Gomobile linker flag scope correction (2026-12-18)

- Run [50356033798](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50356033798) completed with failure at the combined Xray + Shizzi AAR bind step. Exact linker error remained: `link: github.com/wlynxg/anet: invalid reference to net.zoneCache`.
- Root cause in the workflow was a shell assignment that did not export `GOFLAGS` to the subsequent `gomobile bind` process. The comment was also attached to the assignment line, obscuring the intended Android API explanation.
- Corrected the step to explicitly `export GOFLAGS="-ldflags=-checklinkname=0"` before invoking gomobile, and separated the comments. This applies the compatibility flag to gomobile's child Go build processes; it does not modify or remove Xray.
- Fix commit: `983f962a98b1c45e784c0e54ddefa5f7f5149d60`. Push-triggered validation should be checked for a new run. No AAR, APK, or artifact was produced by failed run 50356033798.
- Validation still required: confirm the combined AAR step passes, then Gradle assembly, native-library ZIP verification, and artifact upload. The build remains packaging-only; Shizuku service, Hotspot UI, tether-to-VPN routing, leak prevention, and device tests remain incomplete.


## Shizzi Android service architecture audit (2026-12-18)

- Inspected current upstream `SessionService.kt`, `TetherService.kt`, `TetherSession.kt`, `ShizukuGate.kt`, upstream manifest, and this repository's copied `ITetherService.aidl`.
- Upstream separates the app-process foreground `SessionService` (owns user-visible session state/notification and invokes the helper client) from the Shizuku UserService `TetherService` (owns privileged tethering/session operations). The AIDL interface in this repository is only the IPC contract; no implementation or Shizuku bind client is registered in the target manifest yet.
- Upstream's privileged implementation depends on multiple session/resource/watchdog/network-inspection classes, not only `TetherService.kt`. A partial copy would leave unresolved lifecycle and cleanup behavior.
- Upstream manifest requests protected `MANAGE_TEST_NETWORKS` and `TETHER_PRIVILEGED` permissions for the privileged helper context, and registers an app foreground service. These permissions and service declarations must be applied to the correct process/context and API guards; adding them to the normal app manifest alone does not grant them.
- Upstream `TetherSession.kt` currently constructs IPv4 and IPv6 TUN addressing and DNS behavior. The user explicitly excluded IPv6; the Android session layer must be deliberately reduced to IPv4-only as well as the Go datapath before any service port is accepted.
- Integration decision: port the minimal Wi-Fi hotspot path and required lifecycle/dependencies only; do not copy unrelated wired/USB/Ethernet, automation, tile, diagnostics, or settings features as though they were requested. Preserve Shizuku as the helper dependency and retain v2rayNG/Xray as the app/core.
- This was a source audit only. No Kotlin service, AIDL implementation, manifest service, or Hotspot UI was added in this step.


## Validation run 50357188268 progress snapshot (2026-12-18)

- Run: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50357188268
- Head commit: `983f962a98b1c45e784c0e54ddefa5f7f5149d60`.
- Latest observed run state: `in_progress`; Android SDK setup and NDK installation completed successfully; `Build HEV native libraries` was in progress. Java, Go, gomobile, combined AAR, Gradle APK assembly, ZIP verification, and artifact upload had not started yet. No artifacts existed at this snapshot.
- The UI directory instruction file `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` is absent (404) even though root AGENTS references it; do not make UI changes until the repository instruction gap is resolved or the applicable instruction is obtained.
- Current app module already declares Shizuku API/provider and HiddenApiBypass dependencies, and compiles AIDL. The copied `ITetherService.aidl` is still only a contract, not an implementation.


## Validation run 50357188268 latest progress (2026-12-18)

- Confirmed successful steps: checkout/submodules, Android SDK setup, both NDK installations, HEV native-library build, Java setup, Go 1.27 setup, and pinned gomobile installation.
- The combined Xray + Shizzi AAR bind is currently running; Gradle APK assembly, native ZIP verification, and artifact upload remain pending. Run status remains `in_progress`; no artifact is published yet.
- This confirms the prior workflow environment/linker-flag fix has advanced beyond the previous Go/HEV setup blockers, but it does not yet confirm that gomobile bind succeeds.


## Combined AAR success — run 50357188268 (2026-12-18)

- The pinned gomobile setup completed successfully.
- `Build a single combined Xray + Shizzi AAR` completed with conclusion `success`. This confirms the combined gomobile bind now passes with the exported Go 1.27 linkname compatibility flag and Android API 24 manifest target.
- Run state at this update: `in_progress`; APK assembly step: `in_progress`; native ZIP verification: `pending`; artifact upload: `pending`.
- Artifacts currently listed: 0. No installable APK is declared available until artifact upload and archive inspection succeed.


## APK build guardrail update (2026-12-18)

- Run `50357188268` remained marked `in_progress` after the combined AAR step succeeded; APK assembly had not reported completion, no artifacts were listed, and the job-log endpoint returned BlobNotFound. This is a stale/inaccessible build observation, not evidence of success or failure.
- Added `timeout-minutes: 45` to the packaging job to prevent indefinite runner hangs. Commit: `7c8c558fe08e11444349ecca16f9bd18505a76ca`.
- A new push-triggered workflow run was requested by that workflow change; monitor its actual status before claiming APK availability.
- The six work phases remain: (1) native packaging validation, (2) APK build/ZIP inspection, (3) Shizuku helper service and lifecycle, (4) Hotspot UI, (5) VPN traffic routing and leak prevention, (6) device validation on POCO X4 GT/MIUI. Only the combined AAR portion of phase 1 is currently successful; none of phases 2-6 is complete.


## Fresh bounded packaging run 50358431553 (2026-12-18)

- Workflow change commit: `7c8c558fe08e11444349ecca16f9bd18505a76ca`; added a 45-minute job timeout.
- Fresh run: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50358431553
- Latest observed state: `in_progress`; setup, checkout, Android SDK, and NDK installation succeeded. HEV native-library compilation is `in_progress`. AAR, APK assembly, ZIP inspection, and artifact upload are pending. No APK artifact exists yet.
- The previous run `50357188268` remained stale/inaccessible at APK assembly and its job-log download returned BlobNotFound; it is not counted as a successful APK build.
- Current six-phase tracker: phase 1 combined AAR build passed on the prior run; phase 2 is being retried on this fresh run; phases 3-6 remain unimplemented/unverified.


## Phase 2 — APK packaging and archive inspection COMPLETE (2026-12-18)

- Successful GitHub Actions run: `50357188268` (head `983f962a98b1c45e784c0e54ddefa5f7f5149d60`). Every step passed: HEV native build, combined Xray + Shizzi gomobile AAR, Gradle Play Store debug APK assembly, native-library verification, and artifact upload.
- Artifact: `hotspot-playstore-debug-apks`, ID `17253889815`, 87,725,496 bytes, SHA-256 `452c5b87c4dbfe738aaba1a2369a28afbfbbce30b746ce0ed8929e50e654d05d`. Expires 2027-01-01. Run URL: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50357188268
- Downloaded and extracted the artifact, then inspected both APK ZIP archives directly:
  - `v2rayNG_2.4.5_arm64-v8a.apk` — 44,514,957 bytes; SHA-256 `5abcfcb8c7999733ccef21ebe0620cadc823a25f89c2545f2ded579539d3cf38`.
  - `v2rayNG_2.4.5_armeabi-v7a.apk` — 45,237,119 bytes; SHA-256 `f42556c754525884a18aab2afffd0ef6a733533121a2653977caccd60d5d72a9`.
- Both APKs contain exactly their respective ABI native-library directory and include `libgojni.so`, `libhev-socks5-tunnel.so`, and `libhevsockstun.so`, plus the other app JNI libraries. Each contains 21 DEX files; DEX inspection confirms Shizuku AIDL / `dev.shizzi` symbols are packaged.
- Parsed each binary Android manifest: package `com.v2ray.ang.eco`, version `2.4.5`, minSdk `24`, targetSdk `37`. Both archives are structurally readable and include the expected classes and native libraries.
- Phase 2 is complete for **debug APK packaging and artifact inspection**. This does not certify physical-device installation, app runtime, Shizuku helper operation, Hotspot UI, or VPN tether routing; those remain in phases 3-6. No physical POCO X4 GT test was performed.
- Follow-up CI hardening commits: HEV ABI override `81c26f3ec9c91544e16107bd3a3620dab85e80fd`; stricter AAR/APK ABI and minSdk verification `12efaa4cce8e37c26991415a70df9cd9a2da5cdb`. These trigger additional validation runs; the successful artifact above remains the inspected build.


## Current six-task status (2026-12-18)

1. Combined Xray + Shizzi native AAR: built successfully.
2. ARM debug APK packaging and archive inspection: complete for arm64-v8a and armeabi-v7a; see artifact `17253889815` and the phase-2 inspection record in PROJECT_STATUS.md.
3. Shizuku UserService/AIDL lifecycle implementation: pending.
4. In-app Hotspot UI: pending.
5. VPN routing for tethered clients and leak protection: pending.
6. POCO X4 GT/MIUI physical-device validation: pending.

The produced APKs are debug artifacts, not a release-signed or device-tested build. The current packaging hardening workflow runs are still in progress; the already-published successful artifact was separately downloaded and inspected.


## Task 3 — Shizuku UserService / AIDL / binding implementation (2026-12-18)

### Implemented and committed

- Replaced the oversized Shizzi AIDL surface with the Wi-Fi-hotspot contract required by this project: start, stop, status, logging, orphan-release, contract version, and destroy. USB/Ethernet/APEX install/reboot/probe controls are deliberately excluded.
- Added `dev.shizzi.TetherService`, a no-argument Shizuku UserService binder implementation, with a versioned contract and explicit JSON status.
- Added `TetherClient` to own the app-side Shizuku UserService binding, permission preflight, bind timeout, contract-version validation, binder-death recipient, serialized operations, and stop/unbind cleanup.
- Added `ShizukuGate` to distinguish Shizuku not installed, not running, permission required, and authorized shell/root UID states, plus an explicit permission request entry point.
- Added `ShizukuStateObserver` to publish binder-received and permission-result state changes with a lifecycle-bound listener.
- Added deterministic tests for fail-closed start/stop behavior and Shizuku availability/permission classification.
- Existing manifest already contains the Shizuku provider and API permission; no duplicate manifest entry was added. Existing Shizuku API/provider dependencies were reused.
- The helper deliberately reports ERROR and refuses to start while the VPN-protected TUN/tethering engine is not wired. It never reports ACTIVE or pretends hotspot routing works. Actual engine integration belongs to task 5.

### Commits

- AIDL contract: `da04d9ee98bf444e72824de7fc0d0b901508b0da`
- helper policy: `5e8b504e9c516e1f51c053a1d5c178f43be0e48e`
- UserService: `5de542aada16560d0f6469c28fab063eddecc109`, signature correction `6c0cbef27f588a691494355b24f3b7ef5a2b8c3e`
- Shizuku gate: `2220f195bd7a8c235106b946ed1bfba2a4c9249b`, testable classifier `450607e949cb0e07aa6710dd1510b10eab58ca34`
- binding client: `d4171a6c1df69b5cb6ddf8b3825893b44e9e92ff`, binder cleanup `6207151a1d86355b80e398fb8207548f99506c3d`, serialized lifecycle `a2f104d4a01eefad954cbc8513c0dcc4c23d40a9`, callback synchronization `cdc2a4e4637bddc6f90f1b2f7fda04e41cc164f1`
- tests: `ab29c5edeaaab6e5f27412029ea167895fa027f9`, `7762050d8a41b4384bb9a3c027e8ef363f26b624`
- Shizuku state observer: `3a7ed1dfb6694298e8e7b3b0414d806bbab6ecac`
- CI validation command now includes `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`; concurrency hardening commit `ed12249fa6379d56ca0ee19f713ecdc9da5876f2`, lint addition `0a87e519cbbe10441c7eeb1cbed793f9a44b055c`.

### Verification status

- **Not yet verified on branch HEAD:** workflow run `50360693568` for the latest service implementation is still in progress (HEV native build step). Earlier run `50360098835` reached Gradle but failed resolving the Kotlin Compose plugin `2.5.0`; treat this as a failed validation attempt, not a pass. The current run must complete the unit tests, Kotlin compile, lint, and APK assembly before claiming CI success.
- **Not run:** emulator/physical-device Shizuku permission grant, shell UserService binding, binder death/rebind, repeated start/stop, and helper teardown. This requires an Android device/emulator with Shizuku running; no device session is available here.
- Task 3 source implementation is committed, but mark it fully complete only after CI passes and the required device lifecycle scenarios pass. Task 5 still owns the actual protected tethering engine.


## Task 5 protected-routing audit — 2026-12-18

### Current target implementation is fail-closed only

The target branch currently has these Shizuku integration files under `V2rayNG/app/src/main/java/dev/shizzi/`:

- `ShizukuGate.kt`: Shizuku install/binder/permission classification.
- `ShizukuStateObserver.kt`: lifecycle-bound binder and permission-result observer.
- `TetherClient.kt`: app-side UserService binding, binder death observation, contract-version validation, operation serialization, and unbind.
- `TetherService.kt`: UserService binder stub.
- `HotspotServicePolicy.kt`: pure fail-closed start/stop status policy.

The current `TetherService.start()` always calls `HotspotServicePolicy.start(engineReady = false)`. This is intentional safety behavior while no VPN-protected engine is attached. It does not create a TUN or datapath and does not start Wi-Fi tethering.

### Required data path

1. Shizuku UserService obtains the shell-attributed context and required privileged tethering/TestNetwork access.
2. Create an IPv4-only TestNetwork TUN and retain ownership of the TUN fd, TestNetwork, and keep-alive callback.
3. Start the already-built combined gomobile datapath on that TUN fd.
4. Discover the currently active VPN Network and bind the datapath to that Network handle; do not bind to the physical underlay.
5. Set the platform tethering preference to prefer test networks, restart/select only the Wi-Fi downstream, and verify that the only live tethering upstream is the owned TestNetwork interface.
6. Only after all previous checks pass, report ACTIVE.
7. Watch the VPN binding and tethering upstream continuously. On VPN loss, replacement failure, upstream mismatch, Shizuku binder death, or helper shutdown: stop Wi-Fi tethering first, release datapath, release TestNetwork, close the TUN descriptor, clear preference, and report ERROR/IDLE. No direct-network fallback.

### Mandatory IPv4-only changes when importing upstream code

- Replace the dual-stack address list in `TetherSession.tunAddresses()` with the single IPv4 TUN address.
- Replace upstream `SessionDns` default DNS and parser with IPv4-only values; reject IPv6 literals rather than silently accepting them.
- Confirm the Go datapath's production protocol factory registers IPv4 only and has no IPv6 route or ICMPv6 registration; preserve the existing IPv4 regression test.
- Audit every copied Kotlin helper and test for IPv6 address creation, DNS defaults, routes, or fallback behavior before integration.

### Fail-closed acceptance tests

- VPN absent at start: reject before starting downstream tethering.
- VPN appears after start: bind only after an active VPN handle is observed and verify the resulting upstream.
- VPN lost: watchdog must stop downstream sharing and release TestNetwork/datapath; no packets may continue over the physical network.
- VPN replaced: rebind to the new active VPN only after confirming the prior binding is gone; if rebinding fails, stop sharing.
- Start/stop races and repeated stop: exactly one session/resource set; cleanup idempotent and complete.
- Shizuku binder death or permission loss: fail closed and clean up any downstream that may remain.
- Wi-Fi hotspot only; do not claim USB/Bluetooth/Ethernet support.

### Current blockers

The actual session engine is absent from the target branch. The upstream implementation is a multi-class dependency chain, not a single `TetherService.kt` copy. Its source currently includes dual-stack TUN/DNS behavior and optional modes that can run without a VPN; those must be removed or constrained before reuse. No code change in this audit claims to implement task 5.

The most recent target app packaging run `50360693568` completed gomobile binding but failed at lint because `routing_settings_enable_rule` is missing from Pashto resources. APK assembly and artifact upload were skipped.


## Additional Go datapath fail-closed guard (2026-12-18)

The embedded datapath previously treated network handle 0 as permission to use the process default network. That is unsafe for this product: hotspot forwarding is required to use the active VPN, never the physical underlay. The target datapath now rejects every new socket dial while its VPN network handle is unbound, including after an explicit reset to 0. Existing sockets are not retroactively rerouted by this guard; the Android watchdog must still stop Wi-Fi tethering first and tear down the session on VPN loss.

Regression tests were added for both initial unbound state and reset-after-binding. Commits: `40f43865fe8bb50055bec38c7ce3af28f8217260`, `5a0380e5d0be49f44be113da87e2c9b1bdd26e0e`.

CI runs triggered: Go datapath run `50365348415` and Android packaging run `50365348468`; both were queued at the last observation. Do not mark the change verified until Actions reports success. This guard alone does not implement the Android TestNetwork/TUN session, VPN locator/watchdog, Wi-Fi tethering selection, or upstream verification.


### Regression test compile correction

Go run `50365348457` exposed a compile error in the test double: `syscall.RawConn.Control` takes `func(uintptr)`, not `func(uintptr) error`. Corrected in `7bea9a77173e2af1b4c3319d78cf933649ff85d8`. The corrected regression test remains unverified until a Go CI run on that commit passes. The earlier successful run predates this test.


### Go guard regression tests now pass

Go workflow run `50365451132` completed successfully on `7bea9a77173e2af1b4c3319d78cf933649ff85d8`: `go test ./... -count=1` and `go vet ./...` both passed, including the new unbound-network and reset-to-unbound tests. The Android AAR and APK workflows on that same commit were still running at the last check.

The earlier Android lint failure was traced to the missing Pashto translation for `routing_settings_enable_rule`; added `قاعده فعاله کړئ` to `values-ps/strings.xml` in commit `00b4e25d5e15d79fb050834555e3fe451ac59572`. Re-run Android lint/assembly and artifact inspection on this resource-fix commit before treating packaging as green. This translation change does not add Hotspot runtime behavior.


## Protected Wi-Fi VPN routing engine — implementation update (2026-12-18)

The formerly fail-closed-only `TetherService` now delegates to `VpnHotspotEngine`. The implementation is Wi-Fi only and refuses any VPN mode other than `ALWAYS`; wired tethering and IPv6 remain excluded.

Data path: Shizuku shell-attributed context -> IPv4-only TestNetwork TUN (`192.0.2.2/24`) -> combined gomobile Go netstack -> TCP/UDP sockets pinned with `android_setsocknetwork` to the active VPN's `Network.networkHandle`. The TestNetwork is accepted only after its interface name matches the created TUN and its capabilities include `TRANSPORT_TEST`. IPv4 DNS comes from custom IPv4 literals or the active VPN's IPv4 DNS; when the VPN publishes no IPv4 DNS, the configured fallback address is `1.1.1.1`, but all DNS sockets still use the VPN-bound datapath.

Before starting Wi-Fi, the helper enables `setPreferTestNetworks(true)`, stops any existing Wi-Fi downstream, starts the saved hotspot through the shell-context Wi-Fi system API, and waits for `dumpsys tethering` to report exactly the owned TestNetwork interface as upstream. It only reports ACTIVE after that exact-upstream check.

A 1-second watchdog checks the active VPN handle. Loss or replacement clears the Go network binding (zero means refuse new dials), stops Wi-Fi downstream, then releases the datapath, TestNetwork, keep-alive callback, and TUN fd. If downstream shutdown cannot be confirmed, the engine keeps the protected TestNetwork and preference alive and retries; it does not tear down the upstream in a way that could cause physical-network fallback. Normal stop uses the same downstream-first ordering.

The platform path requires Android 12+ and presence of the hidden TestNetwork/tethering/Wi-Fi APIs. Unsupported devices/OEM builds fail closed. These APIs and the shell context are runtime-sensitive and have not yet been validated on the target POCO X4 GT/MIUI device.

Pure JVM tests now cover VPN-required start mode, Wi-Fi-only mode, IPv4-only DNS parsing, and exact upstream selection. Go `go test ./... -count=1` and `go vet ./...` passed on branch HEAD `5555a0007527860f902d97640baeff29b8ff8a8a` (run `50370876673`). Android AAR run `50370876745` and packaging run `50370876671` were still in progress at the last observation. Physical-device validation remains **Not run**; do not mark this phase complete or claim a usable APK until CI and device tests pass.


## Shizuku authorization guard follow-up (2026-12-18)

The app-side Shizuku gate now refuses to report an authorized helper when the binder is live and permission appears granted but UID lookup fails. An unknown negative UID is classified as `PermissionRequired`, not `Ready`. Regression coverage was added. Commits: `8c0138baa43341aafaae45b62bd44bf5b220ea09` and `394705b5799877d09e6a66237f59f2d99b0626f3`. Play Store debug CI run `50371315489` on branch HEAD `394705b5799877d09e6a66237f59f2d99b0626f3` was in progress at the time of this note. Device-level Shizuku lifecycle tests remain outstanding.


## Android compile correction — 2026-12-18

The first protected-engine packaging attempt (run `50371315489`) stopped at Kotlin compilation because `LinkProperties.addDnsServer` is hidden from the public compile SDK. The call was changed to a reflective lookup on `LinkProperties`, preserving IPv4 DNS configuration without adding a compile-time hidden-API reference (commit `9b7a48406875789a2ea4800e4fc210b961f7f8af`). This does not establish that the method is accessible on every OEM runtime; the subsequent Android build and POCO/MIUI device check are still required.


### Follow-up CI progress — run 50373406742

The new build for commit `9b7a48406875789a2ea4800e4fc210b961f7f8af` passed SDK/NDK setup, HEV native compilation, Go/gomobile setup, and combined Xray + Shizzi AAR generation. The Gradle test/compile/lint/assemble step was still running at the latest check; APK archive verification and artifact upload had not started. Do not treat this as a successful APK build until those steps finish.


## Shizuku binder publication race fix (2026-12-18)

The UserService connection callback now calls a synchronized `attachRemote` operation. The operation installs the binder death recipient and publishes the service proxy while holding the same `TetherClient` monitor used by the death callback. This closes the interleaving where death could clear `remote == null` after recipient registration and the connection callback could subsequently publish a dead proxy. Commit: `467de6933ccd382ed3279c0c0e015ee9ed75560a`.

Not yet verified by a new Play Store debug Gradle run or on a device. Timeout/unbind stale-callback ordering remains a separate open lifecycle issue.


## Shizuku binding-attempt lifecycle hardening (2026-12-18)

Commit `38b06ebc226c47c47b23f2eff70b6aa00dcbb8c0` gives each Shizuku bind attempt its own `ServiceConnection` and deferred result. All connection/disconnection callbacks validate object identity against the active attempt. Timeout and explicit unbind invalidate the attempt before unbinding its exact connection; a service returned after the await is accepted only if the attempt is still current and the binder is alive. This prevents a stale callback from a previous bind attempt from republishing an obsolete helper binder.

The change has not yet passed a dedicated lifecycle regression test or the current Play Store debug CI run (`50375753091`, pending at last observation). Physical-device checks for delayed callback after timeout, unbind racing connection, binder death, and reconnect remain Not run. Treat this as source-level hardening only, not verified lifecycle behavior.


## Deterministic bind-attempt registry and regression coverage (2026-12-18)

Introduced `BindAttemptRegistry<T>` and integrated it into `TetherClient`. The registry allows callbacks to act only while their exact bind token is current. Added JVM tests covering timeout invalidation, an old attempt failing to invalidate a newer attempt, and explicit unbind idempotency. Commits: registry `3b5a5f40f9d8125c2ea56ccd8c0ab9f9b1774a3f`, tests `4b9bc5bab56bb6aba55d5ec77529ab2348d02547`, integration `4f5a33f990efc2b27f6485ad42d61413d096494a`. CI for the test commit was cancelled by later pushes; no successful Gradle result for the integrated HEAD is available yet. Do not mark the lifecycle fix verified until the exact HEAD passes unit tests and Kotlin compilation. Device-level checks remain outstanding.


## Tethering state parser correction (2026-12-18)

A source review found that raw Kotlin regex strings in the engine used doubled backslashes for whitespace and word boundaries. That meant the parser could fail to recognize actual downstream/upstream records. The parsing logic was moved to pure `HotspotServicePolicy` helpers, the regex patterns were corrected, and JVM tests were added for active/inactive Wi-Fi tethering lines and TestNetwork versus physical upstream extraction. Commits: `790703605b2e4cc1379ef70f102a82b2936ead13`, `90b561acdb61bcfd3b37ae21682794ef87921edd`, `a3244d40578439fec1835860eaad62559c95f31c`, `254574662732c47783e0572759b6fa2d0cd958c9`, `9d70cc400fdcdb09956a7b65677cdb11f4cdc17c`. CI run `50376636470` was pending on an earlier commit and does not include the final regex correction. Current HEAD remains unverified; device tests are still required.


## Shizuku disconnect/rebind lifecycle correction (2026-12-18)

A follow-up review found that `onServiceDisconnected` previously cleared the remote proxy but kept the old bind-attempt token active. A delayed reconnect callback could therefore publish a proxy from an attempt whose deferred had already failed. The callback now invalidates that exact attempt and unbinds its connection, requiring a fresh bind on the next operation. Added a registry regression test for invalidated-disconnected versus replacement attempts. Commits: `944f794d65705c84dac29ddd95cd0fe7fd50b211` and `018f8c7d4eabf2cef7892eeab01448e468bca935`.

Not verified yet: JVM test suite and Kotlin compile on exact HEAD `018f8c7d4eabf2cef7892eeab01448e468bca935`, plus physical Shizuku disconnect/rebind testing on POCO X4 GT/MIUI. Packaging run `50377051642` targets the earlier regex-only commit `2a91b6a6800bdb85aa0d1a3bcac7648ce50cbb9c` and cannot validate this later lifecycle change.


## Consolidated reliability audit — one task (2026-12-18)

The audit is intentionally tracked as one task across the app, native datapath, DNS, lifecycle, battery behavior, and modified Compose surfaces.

Confirmed code changes:
- Network handover uses the CoreServiceManager-owned connectionTestScope; stale onLost events from an old network cannot clear the current upstream, and pending handover work is canceled/guarded on unregister.
- Shizuku disconnect invalidates its active attempt and rejects late callbacks; Binder death registration now produces a Boolean result.
- Tethering state parsing uses corrected raw regex escapes.
- ICMP ping sockets fail closed when no VPN network handle is bound; no unbound ping may use the physical default network.
- Invalid VPN DNS preferences fall back to the known IPv4 resolver 1.1.1.1.
- Targeted HiddenApiBypass exemptions are initialized in the Shizuku helper before hidden framework reflection.
- Removed the unused DNS provider-catalog implementation and its tests; the remaining GINGER_DNS_AUTO.md is only a future design specification, not an active auto-DNS feature.

Power/UI review:
- The branch has removed periodic notification traffic-stat polling.
- Low-battery automatic subscription refresh and parallel-DNS throttling are present.
- Reviewed changed theme/group-tab/connection-bar Compose code; no confirmed UI regression in static review. No Hotspot-specific UI screen exists yet because the previous UI task was skipped.

Validation:
- go test ./... -count=1 and go vet ./... passed in workflow 50379074700.
- Shizzi datapath AAR built successfully in workflow 50379074735.
- Exact audit HEAD 6eaf1dec58f84718ad2d681c2c5d6be02a63a1ac is under Android app packaging workflow 50379495562; do not treat it as verified until unit tests, Kotlin compile, lint, APK assembly, and ABI/native-library checks all pass.
- Physical POCO X4 GT/MIUI validation is still Not run. Hidden API access, TestNetwork permissions, tethering start/stop, client traffic, VPN-loss teardown, and measured battery behavior require the actual device.


### NetworkMonitor unregister lock ordering (2026-12-18)

Unregister now marks the monitor inactive and cancels pending handover work while holding the monitor lock, then calls ConnectivityManager.unregisterNetworkCallback after releasing that lock. Queued framework callbacks observe the inactive state and no-op. This avoids callback/unregister lock inversion. Commit: 44064c1f4250556b43727934c618b32f6ebb1d2c. Exact-HEAD Android validation is pending in workflow 50379838958; physical-device handover/stop races remain Not run.


## Reliability audit continuation — 2026-12-18

- A dedicated monitor coroutine scope prevents connection-delay checks from canceling network-handover monitoring. Monitor registration failure is surfaced to the owner, which clears the failed instance and can retry later.
- Hotspot resource cleanup is now retryable and ownership-preserving: failed datapath stop, TestNetwork teardown, keep-alive unregister, TUN close, or test-network preference reset must not silently discard the resource handle. Cleanup continues until the downstream is confirmed down and the owned resources are released.
- DNS provider catalog placeholder removal does not remove active DNS functionality. Active DNS settings/parsing remain in the existing settings/configuration path; the app's remote, domestic, and VPN DNS preferences were not removed.
- The complete reliability audit is still in progress. Latest Android build run 50380443735 targets commit aab027f670d3dca281538ce7e5d63b4dd1826cf7; no success should be inferred while it is pending. Device-level checks remain required for MIUI hidden APIs, actual DNS, battery, tethering, and VPN handover behavior.


### Android lint correction — 2026-12-18

- Workflow `50380443735` reached Gradle unit tests, Kotlin compilation, and APK assembly, but failed at `:app:lintPlaystoreDebug` because `LinkProperties()` is API 29+ while minSdk is 24.
- Added `@RequiresApi(Build.VERSION_CODES.Q)` to the hidden TestNetwork setup helper. The runtime engine gate requires Android 12+, so the method is not reached on unsupported releases.
- Fix commit: `fe672feca6432d2e5bc4a840bb2864c6c9a2460c`.
- Revalidation workflow: `50382416114`; currently running. APK ABI verification and artifact upload are not yet confirmed.
- Physical-device verification on MIUI remains outstanding.


### ARM64-only build scope — 2026-12-18

- Per user request, 32-bit ARM (`armeabi-v7a`) packaging was removed.
- HEV native build, gomobile AAR target, Gradle ABI filters, and APK verification now target `arm64-v8a` only.
- Workflow change commit: `fffa81154f96e5844bea13b330e3af6fad470f05`.
- The earlier in-progress run used the prior two-ABI workflow and is not final validation. Await the fresh ARM64-only workflow for test, lint, assembly, native-library verification, and artifact upload results.


## ARM64-only build and Lint follow-up (2026-12-18)

- The user explicitly requested dropping ARM32. The app-build workflow was changed to produce/verify only `arm64-v8a`; the Xray core remains included.
- CI run `50382714737` confirmed native HEV compilation, combined Xray + Shizzi AAR creation, Kotlin compilation, unit tests, and APK assembly all ran successfully. The job then failed at Lint, so APK ABI/native-library verification and artifact upload did not run.
- Lint's unique failure was the API-29 `setupTestNetwork` call in `VpnHotspotEngine.start()`. A helper-level `@RequiresApi(Q)` annotation did not satisfy Lint because the API gate was hidden inside `isPlatformSupported()`.
- Added a direct SDK guard at the call site in commit `4e6539dbbe5f402fb5e556fcdf3a063efe39559a`. This is a lint/API-safety correction, not proof of runtime support; rerun CI before marking it verified.


## Lint guard retry — 2026-12-18

- Run `50384886425` built the ARM64 combined AAR, compiled Kotlin, passed unit tests, and assembled the APK, but failed Lint at the `setupTestNetwork` call. Lint did not treat Kotlin `check(Build.VERSION.SDK_INT >= Q)` as a guard.
- Changed the guard to an explicit `if (Build.VERSION.SDK_INT < Q) error(...)` before invoking the API-29 helper. Commit: `eeafa9031e02cea1fcf9ab7adca1743fd456506e`.
- Awaiting a new CI run; no verified APK artifact is available yet.


### API 30 guard for TestNetwork keep-alive — 2026-12-18

- Run `50386246917` passed native HEV/AAR creation, Kotlin compilation, unit tests, and APK assembly, but Lint failed because `NetworkRequest.Builder.clearCapabilities()` requires API 30.
- Added an explicit `SDK_INT < R` early-exit guard directly inside `requestTestNetworkKeepAlive()` before calling the API. Commit: `51cce13b748c0ac9cb55151e8996e6af853bacdb`.
- Awaiting exact-commit Lint, APK verification, and artifact upload.


## Embedded Hotspot UI and service wiring — 2026-12-19

- Added `HotspotActivity` as an in-app control screen and a primary drawer entry. It requests Shizuku authorization, observes permission/binder state, binds to the helper, displays JSON status, accepts optional IPv4 DNS servers, and provides start/stop/refresh controls.
- `TetherClient` now binds the helper as a Shizuku daemon so navigating away from the screen does not tear down an active hotspot. The helper's contract version is 2 to force Shizuku to refresh its loaded implementation after app update.
- The helper's reserved destroy method attempts engine shutdown and exits only if the resulting state is IDLE. If cleanup is not confirmed, it deliberately remains alive so the engine's protected cleanup retry can continue.
- The feature remains VPN-required; the helper refuses to start without an active VPN and the existing watchdog shuts down the downstream if the VPN network changes.
- Verification status: source wiring and existing JVM policy tests are present, but no current-HEAD Android CI run or physical-device test has completed. The build workflow is currently only on `hotspot-shizzi`, not `master`, so a new workflow run has not been triggered by the branch commits. Do not distribute an APK until exact-HEAD CI and device tests pass.
