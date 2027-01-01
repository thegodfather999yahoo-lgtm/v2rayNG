# Project Control File — v2rayNG + Tunnel-style UI + Hotspot

> **This is the single source of truth for project scope, user requirements, completed work, pending work, and verification.**
> Update this file whenever the user gives a new requirement or any project work is performed. Do not rely on chat history alone.

- Repository: https://github.com/thegodfather999yahoo-lgtm/v2rayNG
- Working branch: `hotspot-shizzi`
- Current recorded branch HEAD before this log update: `0a57c93a15595459595f6ab74a3505009a50012a`
- Status: **Source integration is active on `hotspot-shizzi`: Shizuku-backed VPN-only Hotspot, dual-stack datapath, lifecycle hardening, selected-server home summary, first-run import state, and a redesigned Hotspot screen are committed. Regression tests were added for helper lifetime decisions. Exact-HEAD Android build/lint/CI and POCO device validation remain pending; no current APK is verified.**
- Last updated: 2027-01-01
- Latest continuation: the home screen now shows the selected profile's protocol/endpoint/connection state and a tappable first-run import state; the Hotspot screen has a card-based Material 3 layout. Hotspot helper removal now requires a successful terminal status with no pending cleanup, with regression cases for idle/error/active/transitional states. The underlying engine binds TCP/UDP dials to the active VPN Network, rejects unbound dials, monitors VPN loss, and keeps IPv4/IPv6 paths. These are source-reviewed changes only; new Gradle test/build/lint and exact-HEAD Actions results are not available, and no APK/device behavior is verified.

---



## Six-task progress summary

| # | Task | Status |
|---|---|---|
| 1 | Build combined Xray + Shizzi native AAR | Passed in an earlier CI run; rebuild against the latest Go datapath changes is still required |
| 2 | Assemble, inspect, and publish ARM debug APKs | Partial: unit tests, Kotlin compilation, and APK assembly passed in run `50387427318`; lint failed on the then-current API-26 `Process.waitFor(timeout)` call, so APK verification and artifact upload were skipped. The API-24-compatible process polling fix is committed as `5e3d0558cd9dff1e1967c651606213147caff5fd`; exact-HEAD validation remains pending |
| 3 | Implement Shizuku UserService/AIDL binding and lifecycle | Implementation is present (`TetherService`, `TetherClient`, `ShizukuGate`, and `ShizukuStateObserver`); exact-HEAD Android build and device lifecycle checks remain pending |
| 4 | Implement in-app Hotspot interface | Basic Hotspot screen, manifest registration, drawer entry, state display, and localized strings are present. The complete main home-screen redesign and device UI checks remain pending |
| 5 | Route hotspot client traffic through active VPN with leak protection | VPN-bound engine and IPv4 datapath implementation are present, including upstream checks, watchdog, and fail-closed cleanup; exact-HEAD CI and end-to-end device verification remain pending |
| 6 | Device installation and runtime tests on POCO X4 GT/MIUI | Pending; no physical-device test has been recorded |

## 1. Product definition

Keep **v2rayNG as the actual application and technical foundation**. Build an original dark VPN interface inspired by the general visual style of Dark Tunnel; do not copy its branding, assets, exact layout, or proprietary implementation.

The existing V2Ray/Xray core, profile management, subscriptions, protocols, DNS, routing, import/export, and existing settings must remain the foundation. The new UI must call the existing v2rayNG actions and state rather than replacing them with a different VPN engine.

Integrate the **internet-sharing / hotspot capability from Shizzi** into v2rayNG as an in-app feature named **Hotspot**. Do not require installing the Shizzi app as the user-facing app. Shizuku remains an external helper/dependency where required by Shizzi.

## 2. User requirements — acceptance checklist

### Application foundation and compatibility
- [x] Keep v2rayNG as the base application.
- [x] Keep Xray; do not remove or replace the core.
- [ ] Preserve and regression-test all existing server profiles, subscriptions, protocols, DNS, routing, import/export, and settings after UI work.
- [ ] Produce a buildable application and a tested release APK.

### Interface
- [x] Create an original interface inspired by Dark Tunnel rather than copying it.
- [x] Use a dark midnight/navy visual direction with cyan/teal accents.
- [ ] Redesign the complete home screen, not only the theme colors.
- [ ] Add a clear connection state and prominent connect/disconnect control.
- [ ] Present selected server/profile and useful connection information.
- [ ] Keep server selection, subscription management, settings, logs, and existing functions accessible.
- [ ] Make all visible text accessible and localized according to project locale requirements.
- [ ] Check layout on the user's Android phone and different screen sizes.

### Hotspot / Shizzi integration
- [ ] Integrate Shizzi's actual Kotlin/Android service and lifecycle.
- [ ] Integrate its required Go datapath/native build outputs and packaging.
- [ ] Integrate Shizuku UserService/AIDL and permission/state handling.
- [ ] Add an in-app **Hotspot** screen/control and status/errors.
- [ ] Route tethered client traffic through the active VPN tunnel.
- [ ] Stop or safely disable tether routing when the VPN is unavailable; prevent unintended direct-network leakage.
- [ ] Implement robust start/stop, cleanup, reconnect, and watchdog behavior.
- [ ] Test on physical devices, including MIUI/POCO compatibility.

### Traffic and network scope
- [x] Configure the VPN path as full-tunnel for IPv4 by default, with v2rayNG itself excluded from its own VPN to avoid a routing loop.
- [ ] Verify all intended phone applications use the VPN path and no unwanted bypass remains.
- [ ] Verify hotspot clients use the same tunnel.
- [ ] IPv6 work is explicitly **out of scope** per the user's instruction: “اترك مسار ipv6”. Do not add IPv6 work unless the user changes this requirement.

### Project recordkeeping
- [x] Keep this project control file in the GitHub repository.
- [ ] Update this file after every new user requirement, code change, commit, test, build, or discovered blocker.
- [ ] Record exact commit hashes and test results; never mark a task complete based only on code being written.
- [ ] At the beginning of each continuation, read this file and continue from its pending checklist.

---

## 3. Work completed and committed

Only items listed here have been committed to the branch. A commit does not by itself prove runtime behavior.

| Work | Evidence | Verification |
|---|---|---|
| Created/used working branch `hotspot-shizzi` for this integration work | Branch name | Branch exists in repository history |
| Added third-party notice for Shizzi (MIT notice recorded in earlier project work) | Commit `dd2a3b84cce0a3a383ddb6cfb96d62a91a4e7922` | File commit recorded; legal/source review still required before release |
| Changed VPN per-app configuration to full-tunnel behavior, retaining the app's own-package exclusion to avoid VPN self-routing | [Commit 3a3d46c](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/3a3d46ce81590cdfccbf9d05e06f56d72e2d1e1e) | Source change committed; runtime/network behavior not verified |
| Added Shizuku-related dependency/manifest/AIDL groundwork and Shizzi service contract file(s) | [Commit 5ddaa07](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/5ddaa0775fef3c0748a4d8ba21e1744aa4c6b805) | Integration groundwork only; not a working Shizzi engine |
| Vendored Shizzi userspace Go datapath sources, including upstream MIT license, and adapted production netstack setup to IPv4-only (no IPv6 network protocol, ICMPv6, or IPv6 default route) | [Commit 97ad5aa](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/97ad5aaf753c0019e62e4da268c5faa1d8abca58) | Source committed; Go tests not yet run; gomobile AAR not built or wired into Gradle |
| Added an IPv4-only Go protocol-family regression test | [Commit 97ad5aa](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/97ad5aaf753c0019e62e4da268c5faa1d8abca58) | Test source committed; pending CI execution |
| Added a dedicated GitHub Actions workflow for Go tests/vet on the hotspot branch | [Commit 5153438](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/51534380231e79fec748a8e1ea58d62f20ecda2f) | Workflow committed; no run was returned when queried immediately after push |
| Updated dark theme palette toward midnight navy with cyan/teal accents | [Commit a259067](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/a259067f6a964c39d49d16e6ebb6b61b82bc9f3d) | Source committed; build/UI not verified |
| Restyled connection bar/button with rounded tunnel-inspired controls | [Commit a23e4fb](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/a23e4fb9bbb9a775fb428ec05381882df9376045) | Source committed; build/UI not verified |
| Restyled subscription group selector with a raised navy surface and filled cyan selected state | [Commit e8a9efa](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/e8a9efa2fb28279e28564524cbbdefe0dbf36778) | Source committed; build/UI not verified |
| Corrected remaining dark theme secondary and surface tint colors to cyan/teal | [Commit fc6a310](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/fc6a3106a527c0ec84ebba9e55d08c0dc06154e5) | Source committed; build/UI not verified |

### Current branch change summary

Compared with commit `5ddaa0775fef3c0748a4d8ba21e1744aa4c6b805`, the latest recorded UI work changes:
- `V2rayNG/app/src/main/java/com/v2ray/ang/ui/mobile/compose/Theme.kt`
- `V2rayNG/app/src/main/java/com/v2ray/ang/ui/mobile/main/component/MainBottomBar.kt`

The current recorded UI head before this continuation was `a23e4fb9bbb9a775fb428ec05381882df9376045`; latest source commits are recorded above.

---

## 4. Latest upstream integration findings

- Inspected the actual Shizzi upstream engine/service, AIDL, session resources, VPN upstream tracking, and Go module. Full technical findings and safe integration sequence are in [HOTSPOT_INTEGRATION_NOTES.md](HOTSPOT_INTEGRATION_NOTES.md).
- Confirmed the target AIDL method signatures/transaction IDs match the inspected upstream interface. This is only an interface contract; the target still lacks the UserService implementation, session engine, Go datapath AAR, and Shizuku binding client.
- Upstream Go module requires Go 1.26.3 + gomobile and a gomobile AAR; target CI does not currently provision this toolchain.
- Upstream requires Android API 30+ and Shizuku 13.6.0+. The target app's lower minSdk means explicit API gating is mandatory.
- Upstream source includes dual-stack IPv4/IPv6 behavior; user has excluded IPv6 from scope. Do not copy upstream network setup wholesale without isolating the requested IPv4-only behavior.
- Shizzi warns split tunneling/per-app proxy can prevent correct VPN detection. Hotspot cannot be marked active until the actual VPN-backed test-network upstream is verified.
- New source-level finding: upstream Go datapath explicitly registers IPv4 and IPv6, installs ICMPv4/ICMPv6 and both default routes; Kotlin also provisions an IPv6 TUN address. Omitting only the Kotlin address is not enough to satisfy the user's IPv6 exclusion. The Go datapath must be adapted and tested IPv4-only before integration.
- New build finding: upstream gomobile AAR targets arm64 and arm only, while v2rayNG defaults to arm64, armeabi-v7a, x86_64, and x86. Native ABI packaging must be reconciled to avoid broken x86 outputs.
- New toolchain finding: Shizzi's workflow uses Go 1.26.3, gomobile, and NDK 27.0.12077973; target v2rayNG build uses NDK 30.0.16248370 and does not provision Go/gomobile. Compatibility must be proven rather than copying the upstream task blindly.
- Scope decision retained: initially integrate Wi-Fi hotspot only; do not expose USB/Bluetooth/NCM/Ethernet as working features.

| Added a Hotspot app packaging validation workflow that builds HEV + combined Xray/Shizzi gomobile AAR, assembles ARM-only Play Store debug APKs, and checks all required native libraries in each APK | [Commit b6870f5](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/b6870f5201ed32a960b875bb5d2ee36be2ae6b3a) | Previous run `50350251453` failed on duplicate `go.Seq` runtime classes from two separate AARs. Updated run `50351591000` is queued to validate the single-AAR workspace binding |

## 4. Validation log

- No GitHub Actions workflow run was associated with code commit `fc6a3106a527c0ec84ebba9e55d08c0dc06154e5`; combined commit status returned no checks. This is not a successful build.
- Continued source inspection of Shizzi `datapath/datapath.go`, `datapath/bind.go`, `app/build.gradle.kts`, `TetherSession.kt`, `TetherService.kt`, and its `.github/workflows/build.yml`; documented concrete IPv6, ABI, toolchain, and tethering-scope blockers in `HOTSPOT_INTEGRATION_NOTES.md` commit `7bdaacc92d6919348226f11083af4b3a8ff31c08`.
- Added the upstream Go datapath source files under `V2rayNG/datapath/`; modified `datapath.go` so the production stack registers IPv4 only, installs ICMPv4 only, and has only the IPv4 default route. The remaining datapath files retain the upstream MIT license notice in `SHIZZI-LICENSE`.
- Added `ipv4_only_test.go`, which exercises the shared production protocol-stack factory and asserts IPv4 routing exists while IPv6 routing is unavailable.
- Added `.github/workflows/hotspot-datapath.yml` to run `go test ./... -count=1` and `go vet ./...` with Go 1.26.3. GitHub Actions run `50323425055` completed successfully on commit `e06c52d7099bf7debed791f151a973813e22af28`; both the test and vet steps reported `success`.
- Added `.github/workflows/hotspot-aar.yml` to compile the vendored datapath into a gomobile AAR for `android/arm64` and `android/arm`, then upload it as a 14-day Actions artifact. Workflow commit: `f8f34f04f8d0e5d8c4d96f9a2b95ad5159189cb4`. Run `50349713911` is in progress; NDK installation is running, and gomobile/AAR steps are pending. Do not claim the AAR has built until the run completes successfully.
- Still not implemented: normal local Gradle integration of the combined gomobile AAR, Kotlin Shizuku UserService/session lifecycle, Hotspot UI, or end-to-end VPN tether routing. The CI workflow temporarily generates the combined AAR and places it in `app/libs` for an ARM-only debug packaging check; this is not yet the permanent local build integration. Go unit tests and `go vet` are confirmed passing; gomobile AAR generation is now confirmed passing. No Gradle build, APK build, or physical-device test has been confirmed.
- Updated `HOTSPOT_INTEGRATION_NOTES.md` to reflect the new source-level datapath work and avoid stale statements that no Go datapath source exists.
- The UI-scoped `AGENTS.md` referenced by the root guide is absent from the current branch tree; root `AGENTS.md` was read and followed.
- **Not run:** `./gradlew :app:testPlaystoreDebugUnitTest` — no Gradle checkout/runtime is available through the connected GitHub file operations.
- **Not run:** `./gradlew :app:compilePlaystoreDebugKotlin` — same blocker.
- **Not run:** `./gradlew :app:assemblePlaystoreDebug` — same blocker.
- **Not run:** physical-device/emulator UI and VPN tests — no device execution channel is available here.

## 4. Not completed — do not claim otherwise

- The complete home screen has **not** been redesigned yet.
- Shizzi's real Go datapath has **not** been integrated and built.
- Hotspot start/stop service and tether routing have **not** been implemented end-to-end.
- No in-app Hotspot screen is confirmed complete.
- No physical-device validation has been performed.
- No successful Gradle build or release APK is recorded.
- No end-to-end verification of VPN traffic, hotspot traffic, kill/leak protection, or MIUI compatibility is recorded.
- The theme and connection-bar commits are not proof of a working or installable application.

---

## 5. Next implementation order

1. Read applicable `AGENTS.md` instructions, including the UI-scoped guide, before editing UI code.
2. Inspect the full Shizzi repository tree and source/build requirements. Identify exact Kotlin, AIDL, Shizuku, Go module, native ABI, and Android API requirements.
3. Design the complete v2rayNG home screen using existing Compose state/actions. Preserve existing server pager, subscription flows, settings, and dialogs.
4. Build the Shizzi integration as a complete dependency chain (not selected Kotlin files without the datapath). Pin compatible versions and wire native build/packaging into CI.
5. Add the Hotspot UI and connect it to the real service state, permission flow, VPN upstream detection, cleanup, and safety behavior.
6. Add deterministic tests for changed logic; run the repository-required unit tests, Kotlin compile, and Play Store debug assembly.
7. Run physical-device tests for service lifecycle, Shizuku permissions, VPN loss/reconnect, hotspot client routing, and MIUI behavior.
8. Update this file with commit hashes and exact validation outcomes. Only then consider a release APK.

## 6. Mandatory project update protocol

For every continuation:
1. Read `PROJECT_STATUS.md` first.
2. Read the relevant source and scoped `AGENTS.md` before editing.
3. Make a focused change on `hotspot-shizzi`.
4. Run the required checks where the environment permits.
5. Commit the code change.
6. Update this file with:
   - new requirement(s) from the user;
   - files changed and why;
   - commit SHA;
   - checks actually run and their exact outcomes;
   - checks not run and the reason;
   - remaining work and blockers.
7. Commit the updated project record.
8. In the chat, report only what was actually changed and verified.

**Never** say “done”, “built”, “tested”, “integrated”, or “ready to install” unless the corresponding implementation and evidence exist.

---

## 7. Key technical constraints

- Android project root: `V2rayNG/`.
- App package/namespace: `com.v2ray.ang`.
- UI: Jetpack Compose / Material 3.
- Settings persistence: use the existing MMKV/SettingsManager ownership; do not introduce a parallel preferences store for existing app settings.
- Keep VPN, proxy-only, and root-mode branches intact unless a requirement explicitly scopes a change.
- Do not modify generated `libv2ray.aar` or HEV libraries as a shortcut.
- Preserve all existing profile/configuration formats; any migration must be backward compatible and tested.
- All user-visible strings must follow repository localization rules.
- Shizuku is a helper; the app remains v2rayNG.
- Do not implement IPv6 in this project scope unless the user explicitly reopens it.

## 8. Reference links

- Main repository: https://github.com/thegodfather999yahoo-lgtm/v2rayNG
- Working branch: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/tree/hotspot-shizzi
- Shizzi source: https://github.com/carlelieser/shizzi
- Full-tunnel change: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/3a3d46ce81590cdfccbf9d05e06f56d72e2d1e1e
- Shizuku/AIDL groundwork: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/5ddaa0775fef3c0748a4d8ba21e1744aa4c6b805
- Latest recorded UI commit: https://github.com/thegodfather999yahoo-lgtm/v2rayNG/commit/a23e4fb9bbb9a775fb428ec05381882df9376045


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


## Task 5 continuation audit — 2026-12-18

- User explicitly directed to bypass task 4 and move directly to task 5. Task 4 remains skipped/pending; do not infer its UI exists.
- Re-read root `AGENTS.md` and service-scoped `V2rayNG/app/src/main/java/com/v2ray/ang/service/AGENTS.md`. Both files exist on this branch. The service guide requires lifecycle ownership, fail-closed teardown, bounded waits, pure lifecycle tests, and physical-device scenarios; no service code was changed in this audit.
- Current branch HEAD at audit start: `fc180091953b45b7f83bf5baf329131f6e824258`.
- Confirmed current target `dev.shizzi.TetherService` is only a fail-closed IPC stub: `start()` calls `HotspotServicePolicy.start(engineReady = false)`, returns ERROR, and explicitly states the protected TUN/tethering engine is not installed. It does not create a TestNetwork TUN, start the Go datapath, bind it to the active VPN Network, select it as tethering upstream, start Wi-Fi tethering, verify upstream, or run a VPN-loss watchdog.
- Confirmed `TetherClient` binds a Shizuku UserService and serializes calls, but that is not evidence that a datapath exists or that tethered packets enter the VPN.
- Inspected Shizzi upstream `TetherService`, `TetherSession`, `SessionResources`, `VpnUpstream`, `VpnWatchdog`, `SessionDns`, `HiddenApi`, `DownstreamControl`, and the AIDL. The minimum protected path needs TestNetwork TUN creation, Go datapath attachment, active VPN network-handle binding, tethering test-network preference, Wi-Fi downstream control, upstream verification, resource teardown, and VPN-loss stop behavior.
- IPv4-only adaptation is mandatory across both Go and Kotlin: upstream `TetherSession` currently adds an IPv6 TUN address; upstream `SessionDns` accepts IPv6 literals and defaults to an IPv6 DNS server; upstream datapath source is dual-stack before the already-committed IPv4 adaptation. Do not copy upstream session/network code unchanged.
- Security constraint: the integrated session must hard-code VPN-required behavior (equivalent to `VpnMode.ALWAYS`), not expose upstream `AUTO/NEVER` modes, and must stop downstream tethering and release the TestNetwork if the active VPN disappears or cannot be verified. No fallback to the physical network is acceptable.
- Upstream Shizzi currently declares a larger AIDL contract than this target's copied interface. Keep the target contract intentionally minimal only if the integrated service and client use exactly matching transaction IDs/signatures; otherwise update both together and add contract tests.
- Latest observed packaging workflow run `50360693568` failed at `:app:lintPlaystoreDebug`, not at gomobile binding. Exact lint error: `strings.xml:416`, `routing_settings_enable_rule` missing from Pashto (`ps`). APK assembly, native-library verification, and artifact upload were skipped in that run. This is a pre-existing resource lint blocker and is not evidence about task 5 runtime.
- **Task 5 status: NOT IMPLEMENTED.** The current service remains fail-closed and therefore cannot provide hotspot sharing. No task-5 code, engine integration, or runtime test was completed in this audit. Do not mark task 5 complete until the full protected path is implemented and validated.
- **Not run:** Gradle unit tests, Kotlin compile, lint after a fix, APK assembly after a fix, emulator/physical-device VPN handover and loss tests, Wi-Fi hotspot client traffic verification, leak tests, and POCO X4 GT/MIUI validation. No Android device execution channel is available in this session.


## VPN datapath default-network leak guard (2026-12-18)

- Changed `V2rayNG/datapath/network.go` so an unbound network handle now returns an explicit dial error instead of allowing the process default network. This datapath is dedicated to VPN-required hotspot sessions; an unset VPN binding must never mean “use the physical network”.
- This protects the startup window before a VPN handle is adopted and the post-unbind state. The Kotlin session/watchdog still must stop Wi-Fi tethering and release the session when VPN loss is detected; this Go guard is an additional fail-closed layer, not a replacement for that teardown.
- Added `V2rayNG/datapath/network_test.go` tests asserting an unbound handle and a handle reset to zero reject socket dials before invoking `RawConn.Control`.
- Commits: `40f43865fe8bb50055bec38c7ce3af28f8217260` (guard), `5a0380e5d0be49f44be113da87e2c9b1bdd26e0e` (tests).
- CI triggered on the test commit: Go datapath workflow run `50365348415` (queued at last check); Android packaging workflow run `50365348468` (queued at last check). These are not test/build passes yet.
- **Not run:** local `go test ./...` and `go vet ./...` because this session has GitHub repository access but no checked-out project runtime; wait for Actions results. **Not run:** Android emulator/physical-device VPN loss and hotspot traffic tests.
- Task 5 remains **in progress**. The target still lacks the Android TestNetwork TUN/session implementation and tethering upstream preference/verification. No Hotspot runtime or APK is claimed.


### Follow-up: test-double compile error and correction

- The first Go CI attempt for the new regression test, run `50365348457`, failed at compile time because the fake `syscall.RawConn.Control` method used the wrong callback signature. This was a test-only interface mismatch; it did not reach test execution.
- Corrected the fake method signature in commit `7bea9a77173e2af1b4c3319d78cf933649ff85d8`.
- **Not yet verified:** the corrected test commit has not yet produced a reported green Go Actions run. The earlier successful Go run `50365332012` tested the previous commit without this new regression test and does not validate the correction.


### Corrected Go validation and Android lint blocker

- Go datapath workflow run `50365451132` on commit `7bea9a77173e2af1b4c3319d78cf933649ff85d8` completed successfully. Both `go test ./... -count=1` and `go vet ./...` passed, including the new unbound-network regression tests.
- The combined Android AAR run `50365451134` and app packaging run `50365451096` on the same code commit were still in progress at the last check; they do not include the later Pashto resource fix.
- Fixed the previously observed Play Store lint blocker by adding the missing Pashto translation for `routing_settings_enable_rule` in `values-ps/strings.xml`. Commit: `00b4e25d5e15d79fb050834555e3fe451ac59572`.
- **Not yet verified:** lint, Gradle assembly, native-library ZIP inspection, and APK artifact upload on the resource-fix commit. The translation is only a validation unblock; it does not implement Hotspot.


## Phase 5 / user-requested phase 2 — protected Wi-Fi hotspot routing implementation (2026-12-18)

### Source implementation committed

- Added `dev.shizzi.VpnHotspotEngine` and connected `TetherService` to it. The previous service stub that always refused start is replaced by a Wi-Fi-only protected routing path.
- Start is VPN-required: `vpnMode` must be `ALWAYS`, wired mode must be `OFF`, Wi-Fi sharing must be selected, and an active default Network with `TRANSPORT_VPN` and a nonzero network handle must exist before the TUN is created.
- Creates one IPv4-only TestNetwork TUN (`192.0.2.2/24`), configures IPv4 DNS only (custom IPv4 literals or active-VPN IPv4 DNS; `1.1.1.1` only when the VPN advertises no IPv4 DNS), waits for a network whose interface matches the TUN and whose capabilities include `TRANSPORT_TEST`, and holds a TestNetwork keep-alive request.
- Starts the combined gomobile datapath on the TUN fd and binds its TCP/UDP socket dialer to the active VPN's `Network.networkHandle`. The Go datapath refuses new dials while unbound; `SetNetwork(0)` is fail-closed and there is no direct-network mode.
- Sets `TetheringManager.setPreferTestNetworks(true)`, restarts only Wi-Fi downstream through the shell-context `WifiManager.startTetheredHotspot` path, and waits until `dumpsys tethering` reports exactly the owned `testtunN` as upstream. It does not report ACTIVE before this check passes.
- A 1-second VPN watchdog detects VPN loss or replacement. It clears the datapath binding and stops Wi-Fi sharing. If downstream shutdown cannot be positively confirmed, it deliberately retains the TestNetwork/TUN and test-network preference and retries cleanup rather than releasing the protected upstream and allowing physical-network fallback.
- Normal teardown order is downstream stop/confirmation, clear test-network preference, stop datapath, tear down TestNetwork, unregister keep-alive callback, and close TUN fd. UserService destroy also requests teardown.
- Platform support is explicitly gated to Android 12+ with the required TestNetwork/tethering/Wi-Fi APIs present. Unsupported OEM/API surfaces fail closed.
- The copied Shizzi path is intentionally Wi-Fi only; USB/Ethernet/Bluetooth, IPv6, and VPN-optional modes are not included.

### Regression tests and validation

- Expanded `HotspotServicePolicyTest` to cover VPN-required-only start modes, Wi-Fi-only restriction, IPv4 DNS parsing (including IPv6 rejection), and exact sole-upstream verification.
- Latest branch HEAD: `5555a0007527860f902d97640baeff29b8ff8a8a`.
- Go datapath checks run `50370876673` on this HEAD: `go test ./... -count=1` and `go vet ./...` passed.
- Android combined AAR run `50370876745` and app packaging run `50370876671` were in progress at the last observation. Do not treat AAR/Gradle compile/lint/assembly/APK ZIP inspection as passed until their runs complete successfully.
- Relevant source commits: engine `3b733964261052a53cb4160549c04246fda335f9`; service connection `2ca9b73ea42d6633808212bc154df15e01cb2227`; policy/tests `54f9d04be4e14ee250c60123de1f24c5d6063e67`, `e9c62a4cadf4461dc9ef415e258bb281cebf940a`; final hardening `5d56529715eb7c04854ea052be199c2788b82cb2`, `29cd75d0ff8f0e969beece5f0036ae8ece41973e`, `3c3209cca44ba042d632f6242ed7cc93995b34f3`; Go comment correction `5555a0007527860f902d97640baeff29b8ff8a8a`.
- **Not run:** Android emulator/physical-device validation. Specifically not tested on POCO X4 GT/MIUI: shell UserService context attribution, TestNetworkManager availability, hidden tethering API access, actual Wi-Fi upstream selection, real client TCP/UDP/DNS traffic, VPN disconnect/replacement, and stop failure cleanup. A green build cannot replace these runtime checks.
- **Phase status:** protected routing code is implemented and Go tests pass, but phase 2 is **not yet verified complete** until Android AAR/Gradle validation and physical-device traffic/leak tests pass. No working Hotspot session or user-ready APK is claimed yet.


## Task 3 follow-up — Shizuku authorization hardening (2026-12-18)

- Hardened `resolveShizukuState`: a live Shizuku binder and permission-granted response are no longer sufficient to report `Ready` when `Shizuku.getUid()` fails and returns an unknown negative UID. Unknown identity now remains `PermissionRequired` (fail closed).
- Added JVM regression test `unknownUidNeverCountsAsAuthorized` in `ShizukuGateTest.kt`.
- Commits: implementation `8c0138baa43341aafaae45b62bd44bf5b220ea09`; regression test `394705b5799877d09e6a66237f59f2d99b0626f3`.
- Validation: Play Store debug validation workflow run `50371315489` was started on exact branch HEAD `394705b5799877d09e6a66237f59f2d99b0626f3`; at this record it is in progress. Do not mark the test/build as passing until the workflow reports success.
- Task 3 remains **implemented, verification pending**. The binder binding, contract version, death recipient, serialized operations, and permission observer are in source; emulator/physical-device checks for grant, binding, binder death, rebind, repeated start/stop, and helper teardown have not run. No Android device session is available through the current workflow.


## Build blocker correction — 2026-12-18

- Packaging run [50371315489](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50371315489) successfully built the combined Xray + Shizzi AAR, then failed at `:app:compilePlaystoreDebugKotlin` with `Unresolved reference 'addDnsServer'` in `VpnHotspotEngine.kt:215`. Unit tests, lint, APK assembly, archive verification, and artifact upload did not complete.
- Fixed the compile-time SDK visibility issue by invoking the hidden `LinkProperties.addDnsServer(InetAddress)` method reflectively while retaining the explicit IPv4 DNS list. Commit: `9b7a48406875789a2ea4800e4fc210b961f7f8af`.
- This is a source-level compile fix only. It has **not yet been verified by a new Gradle/CI run**, and reflection availability on POCO/MIUI remains unverified. Do not mark task 3, task 5, or APK packaging complete on this basis.
- Not run: `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` on commit `9b7a48406875789a2ea4800e4fc210b961f7f8af`; no workflow run was returned by the commit-run query at this update.


### Follow-up CI progress — run 50373406742

- A new packaging run was triggered for compile-fix commit `9b7a48406875789a2ea4800e4fc210b961f7f8af`: [run 50373406742](https://github.com/thegodfather999yahoo-lgtm/v2rayNG/actions/runs/50373406742).
- Confirmed successful steps: Android SDK setup, NDK installation, HEV native-library build, Java/Go setup, pinned gomobile installation, and combined Xray + Shizzi AAR build.
- At the latest check, `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` are running together in the Gradle step; archive verification and APK artifact upload are pending. No APK artifact is available yet.
- Task 3 and task 5 remain unverified. No physical-device/POCO MIUI Shizuku or hotspot routing tests have been run.


## Task 3 lifecycle hardening — binder publication race (2026-12-18)

- Fixed a real race in `TetherClient`: previously the death recipient was linked under the client monitor, but `remote` was published after leaving that monitor. Binder death in that gap could clear an empty remote and then allow the dead binder to be published.
- Replaced the split observe/publish sequence with synchronized `attachRemote`, which links the death recipient and publishes `remote` under the same monitor used by the death callback. If death races with attachment, the callback runs after publication and clears the remote.
- Commit: `467de6933ccd382ed3279c0c0e015ee9ed75560a`.
- Validation: source change committed; no new Android CI result has yet been confirmed for this commit. Required Kotlin unit tests, compile, and physical-device binder-death/rebind checks remain pending.
- This addresses the publication race only. The separate stale callback / timeout / unbind serialization concern remains open and must not be considered fixed.


## Shizuku binding-attempt lifecycle hardening (2026-12-18)

- Replaced the shared singleton `ServiceConnection` with a distinct connection object per bind attempt. Each callback now checks attempt identity before publishing a service proxy, so a late callback from a timed-out or explicitly unbound attempt cannot resurrect stale state.
- Timeout and unbind invalidate the active attempt, complete its pending deferred exceptionally, clear the published binder, and unbind that exact connection. After awaiting connection, the caller rechecks that the same attempt is still current and the binder is alive.
- Code commit: `38b06ebc226c47c47b23f2eff70b6aa00dcbb8c0`.
- Branch HEAD verified as `38b06ebc226c47c47b23f2eff70b6aa00dcbb8c0` at this update. Play Store debug workflow run `50375753091` was queued/pending; no job result or artifact was available at the time of this note.
- **Not run:** targeted lifecycle JVM regression test (no dedicated test exists yet); `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, and `:app:assemblePlaystoreDebug` pending CI. **Not run:** Shizuku bind/timeout/unbind/device scenarios on POCO X4 GT/MIUI.
- Task 3 remains partially complete. The attempt-identity race is addressed in source, but this is not runtime-verified. Add deterministic tests for stale callbacks, timeout invalidation, explicit unbind, and disconnect; then validate on a device.


## Deterministic bind-attempt registry and regression coverage (2026-12-18)

- Added `BindAttemptRegistry<T>` to isolate the active-attempt identity rule from Android/Shizuku framework callbacks.
- Added JVM regression tests for: a callback token invalidated by timeout, invalidation of an old attempt after a newer attempt is active, and explicit unbind idempotency.
- Integrated the registry into `TetherClient`: callback publication and post-await validation check the active token; timeout and unbind invalidate the exact token before unbinding its ServiceConnection.
- Commits: registry `3b5a5f40f9d8125c2ea56ccd8c0ab9f9b1774a3f`; tests `4b9bc5bab56bb6aba55d5ec77529ab2348d02547`; client integration `4f5a33f990efc2b27f6485ad42d61413d096494a`.
- **Verification pending:** the workflow triggered on the test-file commit (`50376498534`) was cancelled by subsequent pushes; the previous build (`50375753091`) was still in progress at last observation and does not include this integration. No passing JVM/Gradle result for this exact HEAD is available yet. Physical Shizuku lifecycle validation remains Not run.


## Tethering state parser correction (2026-12-18)

- Found a fail-closed but blocking defect in the protected engine's tethering output checks: Kotlin raw-string regexes had doubled backslashes, so whitespace/word-boundary patterns would be interpreted literally and could not reliably recognize Wi-Fi downstream or upstream interfaces.
- Moved parsing into pure `HotspotServicePolicy` functions and corrected the raw regex patterns. The engine now delegates downstream-state and upstream-interface parsing to these functions.
- Added JVM regression tests for Wi-Fi `TetheredState` detection, inactive state rejection, TestNetwork upstream extraction, and physical `rmnet` upstream extraction.
- Commits: policy/parser `790703605b2e4cc1379ef70f102a82b2936ead13`, regex correction `90b561acdb61bcfd3b37ae21682794ef87921edd`, engine integration `a3244d40578439fec1835860eaad62559c95f31c`, tests `254574662732c47783e0572759b6fa2d0cd958c9`, final raw-regex correction `9d70cc400fdcdb09956a7b65677cdb11f4cdc17c`.
- CI run `50376636470` was pending on test commit `2545746...` at last check; it does not include the later raw-regex correction commit. No successful test/build result for current HEAD is available yet. Physical MIUI verification remains Not run.


## Task 3 follow-up — invalidate disconnected Shizuku binding (2026-12-18)

- Found a lifecycle edge case in `TetherClient.onServiceDisconnected`: it cleared the published remote but left the bind-attempt token active. A later `onServiceConnected` callback from that same disconnected attempt could publish a remote after the original deferred had already failed, leaving the caller and client state inconsistent.
- Changed the disconnect callback to invalidate the exact active attempt, clear the remote/death recipient, complete any pending deferred exceptionally, and unbind that exact UserService connection. Future operations must establish a fresh bind attempt.
- Added deterministic registry coverage that an invalidated disconnected attempt cannot invalidate or supersede a replacement attempt.
- Commits: implementation `944f794d65705c84dac29ddd95cd0fe7fd50b211`; regression test `018f8c7d4eabf2cef7892eeab01448e468bca935`.
- Branch HEAD at this update: `018f8c7d4eabf2cef7892eeab01448e468bca935`.
- **Not run:** `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, and the Android service lifecycle device scenarios on this exact HEAD. The in-progress packaging run `50377051642` was started on earlier commit `2a91b6a6800bdb85aa0d1a3bcac7648ce50cbb9c`, so it does not validate these latest lifecycle changes.
- Task 3 remains source-hardened but not verified. Do not mark the lifecycle implementation complete until the exact HEAD passes unit tests/compile and Shizuku disconnect/rebind is exercised on an Android device.


## Single-task comprehensive reliability audit (2026-12-18) — IN PROGRESS

This is one consolidated audit task covering battery use, VPN/tether continuity, DNS correctness, dead code, and the changed Compose UI. Do not split it into separate user-facing tasks.

### Confirmed fixes committed
- NetworkMonitor now uses the manager-owned coroutine scope instead of creating an unmanaged scope for each handover. A late onLost event from the previous network no longer clears the newly active upstream. Handover callbacks verify the monitor instance and core state.
- TetherClient now invalidates the exact bind attempt on Shizuku disconnect; late callbacks cannot republish a stale helper binder. Binder-death registration now returns an explicit Boolean so Kotlin does not infer Any.
- Fixed tethering-output regex escaping so Wi-Fi downstream and TestNetwork/physical upstream parsing can recognize actual lines.
- ping_socket.go now rejects an unbound VPN network before creating an ICMP socket. This closes a physical-network fallback that TCP/UDP already rejected. Regression test added.
- Invalid/blank VPN DNS preferences now fall back to 1.1.1.1 instead of leaving the VPN interface with no DNS servers. Regression tests added.
- The Shizuku helper now initializes targeted hidden-API exemptions for only the framework classes it reflects on (ActivityThread/ContextImpl/AttributionSource, TestNetworkManager, LinkProperties/LinkAddress, TetheringManager, WifiManager). Runtime permission/API behavior remains device-dependent.
- Removed the unused GingerDnsAuto.kt provider catalog and its tests: it had no runtime call sites and never probed or changed live DNS. GINGER_DNS_AUTO.md remains a design note, not an active feature.

### Battery and UI review
- Confirmed that the branch's notification manager no longer runs the old 3-second traffic-stat polling loop.
- Confirmed that automatic subscription refresh is deferred at or below 30% battery and parallel DNS queries are disabled during low-battery or severe-thermal conditions when the user has enabled that optional behavior.
- Reviewed the changed Compose theme, group tabs, and connection bar for bounded animation/recomposition behavior. No new UI-specific defect was confirmed in that pass. The Hotspot-specific screen is still not implemented because the earlier UI task was explicitly skipped.

### Verification
- Go datapath workflow 50379074700 passed go test ./... -count=1 and go vet ./... on code commit d4f77eca2f2e6b60d7f41a2dcf972a7f05a03fd1.
- Android AAR workflow 50379074735 passed on the same datapath commit.
- Current Android app packaging workflow 50379495562 targets audit HEAD 6eaf1dec58f84718ad2d681c2c5d6be02a63a1ac and is pending/in progress. No APK artifact is claimed until this run passes and verifies both ABIs.
- Not run: physical-device checks on POCO X4 GT/MIUI for Shizuku hidden APIs, TestNetwork setup, Wi-Fi tethering permission, client traffic, VPN loss/reconnect, and battery drain. These cannot be certified by JVM/CI tests.

### Remaining before audit closure
- Wait for exact-HEAD Android unit tests, Kotlin compilation, lint, APK assembly, and native-library verification.
- Resolve any failures on exact HEAD, then record final artifact and run IDs.
- Complete physical-device validation before claiming Hotspot routing or leak-prevention behavior works on MIUI.


### Audit follow-up — NetworkMonitor unregister ordering (2026-12-18)

- Changed unregister to mark the monitor inactive and cancel pending handover work under the monitor lock, then call ConnectivityManager.unregisterNetworkCallback outside the lock. Queued callbacks observe the inactive state and no-op; this avoids lock inversion between framework callback dispatch and unregister.
- Code commit: 44064c1f4250556b43727934c618b32f6ebb1d2c.
- Current code HEAD: 44064c1f4250556b43727934c618b32f6ebb1d2c. Exact-HEAD Android packaging workflow 50379838958 is pending; previous run 50379495562 targets the prior code commit and must not be used to claim this final change passed.


## Reliability audit continuation — 2026-12-18 (single consolidated task)

The user explicitly requested one comprehensive audit task, not a split task list. Keep all remaining inspection, fixes, and verification under this single audit heading.

### Additional source-level fixes

- CoreServiceManager now owns a dedicated networkMonitorScope, separate from connectionTestScope. Delay/ping checks cancel children of the latter; they must not cancel the network handover observer. The monitor scope is canceled during core stop after unregistering the monitor. Commit: aa7782864715458d89b7c6844214451f6faaea02.
- NetworkMonitor.register() now returns an explicit success result. If Android rejects the network callback registration, CoreServiceManager clears the failed monitor reference so a later start can retry instead of retaining a permanently inactive monitor. Commits: 38c883f9d2d9dcc65ace013f9e76f36322f5e3ba, babb9b1a8d359734f08deeb433e5ceab45fba06e.
- VpnHotspotEngine.releaseResources() now preserves references to datapath, TestNetwork, keep-alive callback, TUN descriptor, and the test-network preference whenever cleanup fails. A retry worker keeps trying until downstream is down and all owned resources/preferences are released; it no longer discards ownership handles after a failed teardown. Commit: 06e6a3ce58dc403a0837ce6e5bf26525330c4e52.
- Added a pure cleanup-retry policy and JVM coverage for the states where downstream is still up, protected resources remain, or cleanup has completed. Commits: 51f34868a6dfb8c55ff365ba56248841465d13e3, db257df7e3475f0e30ed5e16a2b27f7620c8a307, aab027f670d3dca281538ce7e5d63b4dd1826cf7.
- Removed the unintegrated GingerDnsAuto.kt provider-catalog placeholder. This was not the app's active DNS engine; normal remote/domestic/VPN DNS parsing and settings remain in SettingsManager and CoreConfigManager. Commit: f80d0cc751933cc59c4e55cdbc01d5cd39b0ff24.

### DNS, battery, and UI review notes

- Existing DNS parsing trims comma-separated values, drops invalid entries, and falls back to the configured default when a saved VPN DNS value is blank or invalid. Parallel DNS is enabled only when the user opted in and battery/thermal saving are inactive.
- Automatic subscription refresh is deferred at or below 30% battery; manually requested refresh is not blocked by that policy.
- Existing app UI changes reviewed in this pass: Theme.kt, MainScreen.kt, and MainBottomBar.kt. Static review did not establish runtime smoothness, accessibility, or screen-size behavior. No Hotspot-specific screen was added because the user previously asked to skip that UI task.
- No DNS provider feature or existing server/profile setting was intentionally removed in this pass.

### Verification and remaining scope

- Go datapath tests and go vet passed in run 50379074700 on commit d4f77eca2f2e6b60d7f41a2dcf972a7f05a03fd1; the gomobile AAR workflow also passed in run 50379074735 on that commit. These runs predate the latest Kotlin audit changes.
- Latest Android app workflow run 50380443735 targets audit code commit aab027f670d3dca281538ce7e5d63b4dd1826cf7 and is pending. Do not mark the audit build-verified until Gradle unit tests, Kotlin compilation, lint, APK assembly, and ABI/native-library inspection pass on the current HEAD.
- Not run: physical POCO X4 GT/MIUI checks for battery drain, DNS resolution over the VPN, network handover under real Wi-Fi/mobile transitions, Shizuku binder reconnect, TestNetwork/tethering APIs, client hotspot traffic, VPN-loss teardown, and UI interaction/animation smoothness. These require a physical Android device.
- This is a continuing whole-project reliability audit. The source-level review and fixes recorded above are not proof that every repository file or every runtime path has been inspected or verified.


### Build failure diagnosis and API-level correction — 2026-12-18

- Android workflow `50380443735` completed with failure on code commit `aab027f670d3dca281538ce7e5d63b4dd1826cf7`.
- The build log confirms `:app:testPlaystoreDebugUnitTest`, Kotlin compilation, and APK assembly task execution completed before lint stopped the workflow. Lint reported five NewApi errors associated with the `LinkProperties()` constructor in `VpnHotspotEngine.setupTestNetwork`, which requires API 29 while the app minSdk is 24. APK verification and artifact upload did not run.
- Corrected the API contract by annotating `setupTestNetwork` with `@RequiresApi(Build.VERSION_CODES.Q)`. The engine's supported-platform gate already requires Android 12+ before reaching this call.
- Fix commit: `fe672feca6432d2e5bc4a840bb2864c6c9a2460c`.
- Fresh exact-commit validation is running as workflow `50382416114`. It must pass unit tests, Kotlin compilation, lint, APK assembly, and native-library ABI checks before this build is considered complete.
- This correction addresses the confirmed lint blocker; it does not certify hidden API behavior, Shizuku permissions, actual hotspot routing, DNS, or battery performance on MIUI. Physical POCO X4 GT validation remains required.


### ARM64-only packaging request — 2026-12-18

- User explicitly requested dropping 32-bit ARM support from this packaging task.
- Workflow `.github/workflows/hotspot-app-build.yml` now builds HEV for `arm64-v8a` only, binds the combined Xray + Shizzi AAR for `android/arm64` only, sets Gradle `PABI_FILTERS=arm64-v8a`, and verifies exactly one ARM64 APK split with required native libraries and minSdk 24.
- Workflow change commit: `fffa81154f96e5844bea13b330e3af6fad470f05`.
- The earlier validation run `50382416114` was for the pre-ARM64-only workflow and must not be used as evidence for the requested final package. A fresh workflow run triggered by the workflow change is required.
- ARM32 is intentionally out of scope now. This does not prove runtime functionality on the user's MIUI device.


## Reliability audit continuation — 2026-12-18 (ARM64 build/Lint follow-up)

- ARM32 support was removed from the hotspot app-build workflow at the user's request; the workflow now targets `arm64-v8a` only.
- CI run `50382714737` completed with failure. Native HEV libraries and the combined Xray + Shizzi AAR built successfully; Kotlin compilation and `:app:testPlaystoreDebugUnitTest` also completed successfully. `:app:assemblePlaystoreDebug` completed before Lint, but native-library verification and artifact upload were skipped because `:app:lintPlaystoreDebug` failed.
- The unique actionable Lint failure was `NewApi` at `VpnHotspotEngine.kt:83`: the API 29+ `setupTestNetwork` call was behind a custom capability predicate that Lint could not infer. The helper already has `@RequiresApi(Q)`, but that annotation alone did not satisfy the call-site analysis.
- Fixed this by adding an explicit `Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q` check immediately before the call. Commit: `4e6539dbbe5f402fb5e556fcdf3a063efe39559a`.
- A new CI run for this commit is required to verify the fix. No successful ARM64 APK artifact is claimed yet; device-level Hotspot routing and UI checks remain unverified.


## CI retry follow-up — 2026-12-18

- ARM64 workflow run `50384886425` confirmed that the combined AAR, Kotlin compilation, unit tests, and `assemblePlaystoreDebug` completed. Lint still failed on the `setupTestNetwork` API-29 helper call because a Kotlin `check(Build.VERSION.SDK_INT >= Q)` assertion was not recognized as a version guard. APK verification and artifact upload were skipped; no APK artifact exists.
- Replaced the assertion with an explicit early-exit `if (Build.VERSION.SDK_INT < Q) error(...)` immediately before the call. Commit: `eeafa9031e02cea1fcf9ab7adca1743fd456506e`.
- A fresh CI run must pass Lint and native APK verification before this build can be called successful. Device-level routing, Shizuku permissions, and UI checks remain unrun.


### API 30 keep-alive request guard — 2026-12-18

- ARM64 workflow `50386246917` built HEV and the combined Xray + Shizzi AAR, passed Kotlin compilation and unit tests, and assembled the APK. Lint then failed on `NetworkRequest.Builder.clearCapabilities()` because that method requires API 30 while the app minSdk is 24. APK verification/upload were skipped.
- Added an explicit Android 11 (API 30) early-exit guard inside `requestTestNetworkKeepAlive()` before the call. The engine is already gated to Android 12+ for hotspot start. Commit: `51cce13b748c0ac9cb55151e8996e6af853bacdb`.
- A fresh workflow run is required. No verified APK artifact exists yet.


### Android API 24 process-timeout lint correction — 2026-12-19

- Previous ARM64 packaging run 50387427318 passed HEV native compilation, combined Xray + Shizzi AAR generation, Kotlin compilation, unit tests, and APK assembly, but failed at lint because `Process.waitFor(timeout, unit)` requires API 26 while minSdk is 24.
- Replaced the timed wait with a bounded monotonic-time polling loop using `exitValue()`, followed by the API-24-compatible no-argument `waitFor()` only after forcibly destroying a timed-out process. This retains a bounded timeout and avoids the API-26 method.
- Fix commit: 5e3d0558cd9dff1e1967c651606213147caff5fd.
- A fresh exact-HEAD Android workflow must pass unit tests, Kotlin compilation, lint, APK assembly, and ARM64 native-library verification before an APK can be claimed. No physical POCO X4 GT/MIUI routing test has been performed.


### Embedded Hotspot tasks 2–4 implementation pass — 2026-12-19

- Task 2 (Shizuku permission/service connection): added the embedded screen's Shizuku state observer, permission request action, binder-loss feedback, and TetherClient start/status/stop operations. The Shizuku UserService now uses daemon mode so leaving the screen does not automatically end an active hotspot. Helper contract version advanced to 2; its destroy transaction exits only after the engine confirms a safe IDLE cleanup, preserving retry cleanup if the downstream cannot be confirmed down.
- Task 3 (in-app UI): added HotspotActivity, registered it in AndroidManifest, added a primary navigation drawer entry, and added English/Arabic UI strings. The UI exposes Shizuku state, optional IPv4 DNS input, live helper status, start/stop, and refresh. The engine remains VPN-required and fails closed if no active VPN is present.
- Task 4 (test/build): source-level test coverage already exists for the pure routing policy, IPv4-only DNS parsing, single TestNetwork upstream, downstream detection, and cleanup retry decisions. No fresh Android workflow run is visible for the current branch HEAD. The app-build workflow exists on `hotspot-shizzi` but not on the repository default branch `master`; GitHub Actions has therefore not produced a new run for these commits. No APK artifact is claimed.
- Still required: run the Android unit tests, Kotlin compilation, lint, ARM64 APK assembly and native-library verification on the exact current HEAD; then test Shizuku authorization, VPN-routed client traffic, stop behavior, VPN-loss teardown, and MIUI hidden-API compatibility on the physical POCO X4 GT.
- Current branch head at this note: pending final verification after documentation commit.


## Continuation audit — 2026-12-19 (supersedes stale checklist above)

The earlier six-task table and the earlier statement that the UI/service were still pending are historical and are no longer the current status. The current branch HEAD inspected for this audit is `63837185cbbba83df4c62790d171c099f2283d75`.

### Current source state verified
- Shizuku gate/state observer, UserService AIDL implementation, binding client, HotspotActivity, VPN/TestNetwork engine, Go datapath, and JVM unit tests are present on `hotspot-shizzi`.
- The Go datapath's production stack registers IPv4, TCP, UDP, and ICMPv4 only. IPv6 remains out of scope.
- The app build workflow is enabled and has a `workflow_dispatch` trigger. It targets Play Store debug, minSdk 24, and ARM64-only (`arm64-v8a`), and checks for the Go JNI and HEV native libraries before uploading an APK.
- The latest branch HEAD has no associated push workflow run. The most recent app packaging run visible in Actions is older (run `50387427318`, commit `51cce13b748c0ac9cb55151e8996e6af853bacdb`) and failed. Its API 24 `Process.waitFor(timeout, unit)` issue was corrected in the later source, but that correction has not yet been validated by a new run on current HEAD.
- Historical APK/AAR artifacts exist, but none proves that the current HEAD builds successfully.

### Remaining blockers — do not mark complete
1. Trigger and pass the app packaging workflow on the current HEAD; confirm the uploaded APK artifact belongs to that exact commit.
2. Run and record the full Go tests/vet and Android unit tests, Kotlin compilation, lint, and APK packaging on current HEAD.
3. Install on the POCO X4 GT / MIUI and test Shizuku permission, start/stop, Wi-Fi downstream selection, client internet, DNS, VPN replacement/loss, app/process death, and cleanup retry.
4. Verify from a connected client that traffic is carried by the VPN and that loss of VPN does not fall back to the physical network.
5. Regression-test existing v2rayNG Xray profiles, subscriptions, DNS, routing, import/export, and settings. Do not remove Xray or the existing DNS feature.

### Audit caution
The implementation is source-present, not device-verified. A source-level inspection is not proof of safe tethering on MIUI. In particular, the Android engine relies on hidden/system APIs and `dumpsys tethering` output parsing; OEM differences can prevent startup or reliable state detection. Keep fail-closed behavior and do not claim release readiness until the checks above pass.


### CI log clarification
Inspection of failed run `50387427318` confirms the native HEV build, combined Xray + Shizzi AAR build, unit-test task, and `:app:assemblePlaystoreDebug` all completed successfully on its older commit. The job then failed at `:app:lintPlaystoreDebug` because the older source called the API-26 timed `Process.waitFor` while minSdk is 24. This is a historical result only; it does not certify the newer source. The current source uses a bounded polling implementation, but still needs a fresh CI run to validate that fix.

## Authoritative continuation audit — 2026-12-19 (latest inspected HEAD)

- Re-read the live branch reference: `hotspot-shizzi` points to `5efd0e51070dc05abd262f6bef0322a952db3737`. No newer commit was present at the start of this continuation.
- Re-read the repository tree and the current source for `HotspotActivity.kt`, `dev/shizzi/VpnHotspotEngine.kt`, `dev/shizzi/TetherService.kt`, `dev/shizzi/TetherClient.kt`, and the app packaging workflow. The service/UI/engine/client are present; the Kotlin Shizzi package is `dev.shizzi` (not `com.v2ray.ang.service`).
- The workflow file `.github/workflows/hotspot-app-build.yml` does contain both `workflow_dispatch` and a push trigger for relevant paths on `hotspot-shizzi`. However, the available GitHub connection in this session exposes read/fetch and rerun operations but no workflow-dispatch action. Do not claim a new run was triggered.
- Current Actions history still has no run for HEAD `5efd0e51070dc05abd262f6bef0322a952db3737`. The latest visible app packaging run is `50387427318` on older commit `51cce13b748c0ac9cb55151e8996e6af853bacdb`, conclusion `failure`. It built HEV, the combined Xray + Shizzi AAR, passed unit tests and APK assembly, then failed lint on the old API-26 timed `Process.waitFor(timeout, unit)` call. The API-24 polling correction exists on current HEAD but has not been validated by a fresh run.
- Workflow configuration inspected: Go `1.27.0`, gomobile pinned to `v0.0.0-20261117202452-47699113848a`, combined ARM64 AAR, Gradle unit tests/Kotlin compile/lint/assemble, APK native-library and minSdk checks. Configuration inspection is not a build result.
- No current-HEAD APK artifact, physical POCO X4 GT/MIUI test, tethered-client traffic capture, DNS validation, VPN-loss no-leak test, or full regression test of existing v2rayNG features is established by this audit.
- Preserve Xray and the existing DNS feature. IPv6 remains explicitly out of scope. ARM32 remains excluded from the current ARM64-only packaging workflow per the user's prior instruction.
- Next work: obtain a fresh CI run on this exact HEAD (workflow dispatch through GitHub UI if connector dispatch remains unavailable), inspect any failures and fix them; then perform device-level Shizuku/hotspot/VPN-loss testing and existing-feature regression checks. Until then the project is source-integrated but not release-verified.

### CI trigger coverage improvement — 2026-12-19

- Updated `.github/workflows/hotspot-app-build.yml` so changes to `PROJECT_STATUS.md` and `HOTSPOT_INTEGRATION_NOTES.md` also trigger the existing ARM64 packaging workflow. This makes future documented project-state changes automatically request a fresh validation run instead of silently leaving the build untested.
- Workflow change commit: `de4b19938a353031790ae33fd694ae09e917f611`.
- The branch ref was verified at this commit. An immediate exact-commit Actions query returned no run yet; do not treat the workflow as executed until GitHub reports a run and its result.
- No source behavior, Xray, DNS, IPv6 scope, or ABI policy was changed by this CI trigger update.


### Tethering parser regression coverage — 2026-12-19

- Expanded `HotspotServicePolicyTest` with additional parser cases for indented tethering-state lines, case-insensitive/indented upstream hints, and unrelated interface mentions.
- The new tests assert that an unrelated `wlan0` mention or a non-Wi-Fi tethered interface cannot be mistaken for an active Wi-Fi downstream, and that only interfaces on recognized upstream-hint lines are returned.
- Test source change commit: `3437f89641ef7004e24e601207ddba963e9a9e08`.
- These are source-level regression tests only. They have not yet been executed on the current HEAD because the Android CI workflow has not produced a run for the current branch head. No build, lint, or device-test success is claimed.


### Exact-HEAD continuation checkpoint — 2026-12-19

- Re-read the live `hotspot-shizzi` branch ref. The current source HEAD at the start of this checkpoint is `4e0eef4ad1d4f4dc33d0d417bbb9223f0e67026f`.
- The latest parser regression tests are present in `HotspotServicePolicyTest.kt`, committed as `3437f89641ef7004e24e601207ddba963e9a9e08`; the project-status documentation update is `4e0eef4ad1d4f4dc33d0d417bbb9223f0e67026f`.
- Queried GitHub Actions history after confirming the branch ref. No workflow run is associated with the current HEAD. The latest visible packaging run remains the older failed run `50387427318` on `51cce13b748c0ac9cb55151e8996e6af853bacdb`; its failure was the API-26 timed `Process.waitFor` call, which was corrected later but not yet validated by a fresh exact-HEAD run.
- The workflow `.github/workflows/hotspot-app-build.yml` has `workflow_dispatch` and a push trigger for relevant paths, including this project status file. The connected GitHub actions exposed in this session do not include a workflow-dispatch operation. This checkpoint commit is therefore intended to use the configured push trigger to request fresh validation; the run must still be observed before any success claim.
- No current-HEAD APK, physical-device test, connected-client VPN routing proof, DNS proof, or VPN-loss no-leak proof is established. Source presence and historical build steps are not release evidence.
- Preserve Xray and DNS, keep IPv6 out of scope, and keep the current ARM64-only packaging policy. Do not merge to the default branch or open a pull request.

## Continuation reliability fix — 2026-12-21

- Re-read the live `hotspot-shizzi` branch and current Hotspot implementation before editing. The branch was at `ae3231c5960cea46ab5493a3ed9b23dc6fbe7537` at the start of this continuation.
- Found a readiness-reporting inconsistency: `TetherService.errorStatus()` reported `engineReady=true` on Android 10/11 (API 29/30), while the actual protected TestNetwork/tethering engine requires Android 12+ (API 31). This could mislead callers inspecting the helper status after an error.
- Added the single source of truth `HotspotServicePolicy.MINIMUM_ENGINE_API = 31` and `isEngineApiSupported(sdkInt)`; reused it in both `TetherService.errorStatus()` and `VpnHotspotEngine.isPlatformSupported()`. This aligns the status contract with the real engine gate without changing minSdk 24 or the unsupported-device fail-closed behavior.
- Added JVM regression coverage asserting API 30 is unsupported and API 31/36 are supported.
- Commits: policy + tests + service status updates are on the branch; the final shared-gate refactor is `9c2deafc7756c1fe1346367b62903245bd475d52`. Earlier commits in this fix sequence: `eb7f30059798a2e6163ac1c0fcd7af66a3ea28b9`, `c0e9cf1e5b36c60842284d5f652269dcbc328b0e`, and `b45182d9eb8046ba2eb6c3488be869866d003272`.
- Queried GitHub Actions for the exact current code commit; no push workflow run is visible yet. The JVM test, Android Kotlin compile, lint, ARM64 APK assembly, and native-library verification are therefore **not yet verified** on this HEAD.
- Not run: `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` — no Gradle execution environment is available through the connected GitHub file operations. Not run: physical POCO X4 GT/MIUI validation — no device execution channel is available.
- Existing UI scoped guide `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` is absent from the branch (GitHub returned 404); no UI files were changed in this continuation.
- Preserve Xray and DNS, keep IPv6 out of scope, retain ARM64-only packaging, and do not merge to the default branch or open a pull request.


### UDP resource-bound hardening — 2026-12-24

- The UDP mapper previously had no hard ceiling for concurrent client bindings or UDP peer flows. A misbehaving hotspot client could therefore grow the helper's socket, goroutine, and flow-map usage without a defined limit.
- Added a maximum of 256 active client bindings and 2,048 live UDP peer flows across the mapper. Existing peer mappings can still be refreshed without consuming an extra slot; new flows beyond the cap are rejected through the existing fail-closed/unhandled path.
- Flow accounting is protected by the mapper lock and decremented only when the exact active flow is removed. Added boundary tests for both limits.
- This is a source change, not a completed CI result. A fresh exact-HEAD Android build and Go test run must pass; real hotspot, VPN-loss, and device battery tests remain pending.
- No changes were made to Xray, the app's DNS feature, IPv6 behavior outside the IPv4-only Hotspot datapath, or the ARM64-only packaging policy.


### UDP memory budget refinement — 2026-12-24

- Tightened the UDP resource limits after reviewing the actual per-flow and per-binding allocations: each active UDP flow retains a 65,535-byte send buffer and each client binding retains a 65,535-byte receive buffer.
- Limits are now 128 concurrent client bindings and 384 live peer flows. The combined worst-case payload buffers are bounded at 512 × 65,535 bytes, just under 32 MiB, excluding Go/runtime metadata and socket/kernel buffers.
- Added a regression test that enforces the 32 MiB buffer budget so future limit changes cannot silently exceed it.
- This remains source-level hardening until the Go and Android CI workflows pass on the exact branch head; no APK or device validation is claimed.


### UDP flow-accounting regression coverage — 2026-12-24

- Added a focused Go test for the replacement race: an older UDP sender can finish after a newer flow has already replaced the same peer entry. The test verifies stale cleanup neither removes nor decrements the replacement.
- The same test verifies the active flow decrements exactly once, an idle binding is removed, its upstream socket is closed once, and repeated cleanup cannot underflow the global flow count.
- Test source is committed but not executed here; Go CI remains required on the exact branch HEAD.


### UDP replacement-worker accounting correction — 2026-12-24

- Tightened the UDP cap accounting to count every active send worker and its 65,535-byte buffer, not only the current map entry for a peer.
- When a peer mapping is replaced, the old and new workers now both consume a slot until the old worker's cleanup actually completes. Stale cleanup removes the map entry only when it still owns that entry, but decrements its own reservation exactly once.
- This closes a short-lived overlap gap in the 32 MiB buffer budget during concurrent UDP flow replacement. The accounting test now models both workers as live and verifies the old worker's exit leaves exactly one reservation for the replacement.
- Source-only correction; Go CI and the Android build remain unverified.


### UDP receive-worker reservation hardening — 2026-12-24

- The 32 MiB UDP buffer budget now reserves capacity for live receive workers until their goroutines actually exit, including workers whose binding was already removed from the active map during network replacement or teardown.
- New bindings reserve a slot before their receive goroutine starts; the worker releases that reservation exactly once on exit. Capacity checks use live worker reservations rather than only the current binding-map length.
- Added a regression test for exactly-once receive-worker reservation release and updated the memory-budget test comment to cover retired workers.
- Source-only update; Go and Android CI results remain pending.


### UDP binding-capacity race correction — 2026-12-24

- Corrected the second admission check in binding installation to use the live receive-worker reservation count as well. The pre-socket check and post-socket race check now enforce the same cap, including retired workers that have not exited yet.
- This prevents concurrent socket creation from bypassing the 128-worker limit after a prior binding has been removed from the map but its reader goroutine still owns a buffer.
- Exact-HEAD Go tests and Android packaging are still pending.


### Shizuku binding lifecycle hardening — 2026-12-24

- Extended the Shizuku ServiceConnection handling to cover Android terminal onBindingDied and onNullBinding callbacks, in addition to the existing onServiceDisconnected path.
- All terminal callbacks now use one idempotent invalidation path. A stale callback cannot invalidate a newer binding attempt, and an established lost helper notifies the Hotspot screen so the user can reconnect.
- API-level annotations preserve compatibility with minSdk 24 while handling the newer framework callbacks where available.
- Source is committed; Android Kotlin compilation and lint must verify the exact signatures and API guards.


### Shizuku binder-death state observation — 2026-12-24

- Added the Shizuku OnBinderDeadListener to the lifecycle-bound state observer. The Hotspot screen now republishes Shizuku state when its system binder dies, instead of relying on the next manual refresh.
- The listener uses the existing main-thread handler and is removed with the other listeners on stop, preserving lifecycle cleanup.
- API names and listener overloads were checked against Shizuku's Java API source. This does not substitute for Android compilation.


### Hotspot start-state guard — 2026-12-24

- The Hotspot screen now permits Start only from IDLE. An ERROR/STARTING/STOPPING session must be refreshed or explicitly stopped before another start is attempted.
- This matches the engine's existing refusal to start while prior TUN/TestNetwork resources are still owned, avoiding repeated start attempts that could never succeed.
- No change to connection routing or VPN behavior.


### Hotspot daemon cleanup lifecycle — 2026-12-24

- Added an explicit cleanupPending field to the helper status. It is true while the engine still owns TUN/TestNetwork/datapath resources or the Wi-Fi downstream may still be active.
- The generic TetherService error status conservatively reports cleanupPending=true because it cannot prove the engine released its resources.
- HotspotActivity now retains the daemon only when cleanupPending is true. An ERROR state with confirmed cleanup can be removed safely; a lost binder or uncertain cleanup remains retained for recovery.
- This reduces unnecessary background helper lifetime without sacrificing the fail-closed cleanup retry path.
- Source is committed; Android compilation and lifecycle/device checks remain necessary.


### UDP worker shutdown barrier — 2026-12-24

- Added a WaitGroup for UDP receive and send workers. Worker reservations are made while the mapper lock is held, before goroutines start, so shutdown cannot race with a late WaitGroup.Add.
- Session.Stop now closes UDP upstream sockets, closes the gVisor stack to unblock client-side flow workers, and waits for every UDP worker to exit before returning. This ensures per-worker 65,535-byte buffers and sockets are no longer retained after Stop reports completion.
- Added a regression test that shuts down a mapper with active send/receive workers and verifies their resource counters and binding map are empty after the wait barrier.
- Go tests have not been executed in this environment; exact-HEAD CI and runtime validation remain required.


## Full source audit and hardening — 2026-12-24

### Confirmed permission-path issue and correction
- The original Hotspot start path called `WifiManager.startTetheredHotspot(SoftApConfiguration)`, whose framework implementation enforces the signature-only `NETWORK_STACK` permission. AOSP's `com.android.shell` manifest requests `TETHER_PRIVILEGED`, `NETWORK_SETTINGS`, and `MANAGE_TEST_NETWORKS`, but does not request `NETWORK_STACK`; a normal Shizuku ADB-shell helper therefore cannot rely on that Wi-Fi-manager start call.
- Replaced it with `TetheringManager.startTethering(TetheringRequest, Executor, StartTetheringCallback)`, which is guarded by `TETHER_PRIVILEGED`; wait for the framework callback and fail closed on rejection/timeout. Kept TestNetwork preference, sole-upstream verification, and the existing downstream cleanup fence.
- Removed the now-unneeded WifiManager hidden-API exemption and updated capability detection to verify the TetheringRequest builder and exact callback overload.

### TCP resource cap
- The prior `maxInFlightTCP=512` limited only half-open connections; established TCP flows were not bounded. Added a per-session non-blocking limiter capped at 256 active TCP flows, including their upstream sockets and relay goroutines.
- Failed dials and endpoint creation release the reserved slot; active relays release it on completion. Added a boundary test.

### Application/CI audit fixes
- HotspotActivity now treats an RPC failure as unknown cleanup state and conservatively retains the Shizuku daemon until a successful status/stop proves resources released.
- The Android packaging workflow now runs Go formatting validation, race-enabled datapath tests, and `go vet` before AAR/APK assembly.
- Updated the standalone datapath workflow to Go 1.27 and race-enabled tests.
- Changed the standalone AAR workflow to ARM64-only and aligned its Go/gomobile pins and minSdk 24 with the main Hotspot packaging path. No ARM32 AAR is produced by that workflow.
- Xray and the app's DNS feature remain intact. The original v2rayNG IPv6 settings/routes remain in the app; the separate Shizzi forwarding datapath remains IPv4-only as previously scoped.

### Verification status
- Changes are source-reviewed and committed on `hotspot-shizzi`; no local Go 1.27/Android SDK build environment is available here, and GitHub Actions has not reported an exact-HEAD run. Do not claim tests, lint, APK assembly, or POCO X4 GT runtime tests until their actual results are present.


## Cross-module review — 2026-12-24

### Network handover concurrency
- Found external callbacks running while holding the NetworkMonitor state monitor. The handover callback can restart the core and re-enter service lifecycle code, so invoking it under that lock could block network callbacks and teardown.
- Moved underlying-network publication and core handover work outside the state monitor. Added a generation fence for underlying-network updates, plus separate reentrant callback locks so unregister marks the monitor inactive first and waits for already-running external work without holding the state lock.
- Added tests for stale capabilities, stale handovers, and callbacks arriving after unregister.

### Full-tunnel routing compatibility note
- The current CoreVpnService deliberately routes every application except v2rayNG itself through the VPN, matching the requirement that all apps use the VPN.
- The existing Per-app Proxy drawer destination still exists, but its selections are currently bypassed by this full-tunnel policy. This is a visible feature/UI mismatch that must be resolved before release: either make full-tunnel conditional on Hotspot activity or hide/disable per-app selection while full-tunnel is mandatory. No silent reversal was made during this audit.

### Latest build verification
- The latest branch head after this review is expected to contain the NetworkMonitor source and policy tests. GitHub Actions has not reported a run for the recent code commits; a manually dispatched build is not exposed by the current GitHub connection.
- Local environment has Java 21 but only Go 1.23.2, with no Gradle or Android SDK and no direct GitHub network connectivity. The configured build requires Go 1.27.0 plus Android SDK/NDK, so no local APK build or test run is claimed.
- The workflow now labels validation runs with the exact commit SHA and executes Go formatting, race tests, vet, Android unit tests, Kotlin compilation, lint, ARM64 APK assembly, and native ABI/minSdk checks. Actual execution remains pending.


### NetworkMonitor callback-lock correction — 2026-12-24

- Underlying-network publication now runs outside the state monitor and is fenced by a monotonically increasing generation, so a delayed capabilities/loss event cannot overwrite a newer upstream.
- Handover-triggered core reload now runs outside the state monitor under a separate reentrant handover lock. Unregister marks the monitor inactive first, then waits for in-flight publication/handover callbacks without holding the state lock.
- Added four JVM policy tests covering stale capabilities, stale handovers, and callbacks after unregister.
- Source and tests are committed; Android unit tests and runtime handover tests have not run because no exact-head CI run has been produced.


### TCP worker shutdown barrier — 2026-12-24

- Extended the per-session TCP flow limiter with a close gate, cancellable dial context, and WaitGroup. The limiter rejects new flows and cancels in-progress handshakes as soon as Session.Stop begins.
- The Session now closes the gVisor stack before waiting for active TCP relays. Each relay closes both endpoints and waits for both copy goroutines before releasing its slot.
- Added a test verifying close cancels the dial context, rejects new flows, and Wait returns only after the active flow releases its reservation.
- This remains source/test code until the exact branch-head Go race suite and Android build run successfully.


### Shizuku client permission correction — 2026-12-24

- Corrected the app manifest permission from the manager's activity permission name `moe.shizuku.manager.permission.API` to the client authorization permission `moe.shizuku.manager.permission.API_V23` required by ShizukuProvider/client integration.
- Shizuku's provider library also contributes the V3-support manifest metadata. The provider authority and Shell-only provider access permission remain unchanged.
- This was a manifest-level integration defect; Android manifest merge, permission grant, and Shizuku authorization still require the exact-head Android build and device validation.


## Continued source hardening — 2026-12-24

### Custom Xray traffic-counter cleanup
- Found that `stripTrafficStatisticsFromCustomConfig` removed the top-level `stats` object and outbound system counters, but left `statsInboundUplink` and `statsInboundDownlink` in custom profiles.
- Updated the cleanup to remove all four inbound/outbound system traffic counters. It still preserves unrelated policy data, including `levels` and `statsUserUplink`; empty `system` and `policy` objects are removed only when empty.
- Expanded `CoreConfigManagerTrafficStatsTest` to assert both inbound and outbound counters are stripped and unrelated policy values remain.
- Commit: `e61d29dcdb23a3a03d252d420368882ab5125806`.

### Validation
- Source and test files were fetched again from the branch after the commit and the four removal statements plus corresponding assertions were confirmed present.
- **Not run:** `:app:testPlaystoreDebugUnitTest` and the focused `CoreConfigManagerTrafficStatsTest`; the connected workspace does not provide a checked-out Gradle project/Android SDK execution environment.
- **Not run:** `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` for the same environment limitation.
- **Not run:** Go race tests, `go vet`, and physical-device Hotspot scenarios; no matching exact-HEAD Actions result or Android device execution is available at this point.
- The existing full-tunnel vs Per-app Proxy drawer mismatch remains an open release issue. The full-tunnel policy was not weakened.


## Additional fail-closed and shutdown hardening — 2026-12-24

### Asynchronous Android tether-start timeout
- Found a cleanup race in `VpnHotspotEngine.startWifiTethering`: after the 15-second callback wait timed out, a later `onTetheringStarted` callback could still bring Wi-Fi up after an earlier "down" observation. Releasing the TestNetwork and its preference before that late callback could expose the downstream to the physical underlay.
- Added `TetherStartGate`. A timeout marks the start request pending rather than treating it as failed; the gate clears only after the framework reports a terminal started/failed result or synchronous invocation failure.
- A late success publishes `downstreamMayBeUp=true` before the pending gate is cleared. Resource-release permission reads that downstream state while holding the same gate lock, avoiding a stale-state snapshot race.
- The pending gate is counted as an owned resource, so the Shizuku helper remains alive and cleanup retries continue while the framework result is unresolved. If the callback never arrives, protected resources are intentionally retained (fail-closed) rather than being released on an ambiguous state.
- Added four JVM regression cases for timeout retention, late success ordering, on-time success, and synchronous failure.
- Commits: `ef193ab453fa28f9066f22490bf7b0be64569703`, `f0aad2dff31f00b73b90014f4dedda2a1978ce85`, and `d31ca3f7fb35f237943fe3ef2bc865e26817d7a6`.

### ICMP worker shutdown barrier
- The ping forwarder previously prevented writes to a closed/reused TUN fd, but `Session.Stop` did not wait for in-flight ICMP echo goroutines and their sockets to finish.
- Added a WaitGroup reservation under the same mutex used by `close()`, so no ping worker can be added after shutdown closes the forwarder.
- `Session.Stop` now closes the ping forwarder, closes the gVisor stack, and waits for ping workers before the owner tears down the TestNetwork/TUN resources. Echo waits retain their existing bounded three-second timeout.
- Added tests that wait for an active echo to exit and verify new work is rejected after close.
- Commits: `380c107ef9585bd2ca86db971c42b5044895e4bb` and follow-up signature correction `fee43c787312ad91e9c4583d3c604955f5b57aa4`.

### Verification and remaining blockers
- A standalone Kotlin compile/runtime harness was run with the available Kotlin compiler and Java 21 for the `TetherStartGate` logic. It passed checks for unresolved timeout retention, late success ordering, late failure completion, and the cleanup gate. This is not the Android Gradle/JUnit test suite.
- **Not run:** `TetherStartGateTest` and the complete `:app:testPlaystoreDebugUnitTest`; Gradle and the Android SDK are not installed in the current execution environment.
- **Not run:** `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`; same environment blocker.
- **Not run:** `go test -race ./... -count=1`, `go vet ./...`, and Go formatting validation. The available Go toolchain is 1.23.2, while the branch workflow pins Go 1.27.0.
- **Not run:** physical Hotspot start/stop, VPN-loss, late-callback, ICMP, and MIUI/POCO X4 GT scenarios. No Android device execution channel is available.
- GitHub Actions query for exact code HEAD `fee43c787312ad91e9c4583d3c604955f5b57aa4` returned zero runs and zero combined status checks. No workflow-dispatch action is exposed by the linked GitHub connection.
- The UI-scoped `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` does not exist on this branch or upstream master; therefore the full-tunnel vs Per-app Proxy drawer mismatch remains unmodified pending the required UI instruction file.
- No changes were made to `master`. No APK is claimed or published.


## Hotspot localization and test-harness hardening — 2026-12-24

### Localized Hotspot screen states
- Moved the Hotspot screen's static state labels and Shizuku status labels out of Kotlin string literals and into Android resources.
- The UI now maps protocol states `IDLE`, `STARTING`, `ACTIVE`, `STOPPING`, and `ERROR` to localized labels; unknown values use a localized fallback. The protocol values used by the start/stop logic were not changed.
- Localized the initial VPN-required detail, Shizuku helper-disconnected detail, permission-request fallback, Shizuku install/running/permission/root/ADB labels, and missing-status fallback.
- Added 15 status/helper resource keys and completed the 12 pre-existing Hotspot screen keys in all 13 configured locales: default English, Arabic, Azerbaijani, Bengali, Bakhtiari, Persian, Pashto, Brazilian Portuguese, European Portuguese, Russian, Vietnamese, Simplified Chinese, and Traditional Chinese.
- Verified through the GitHub file API that every new key occurs exactly once in each of the 13 locale resource files and that each file retains its closing `</resources>` tag.
- Feature/source commit: `ccc324f3691869c755920c1b80fad1628bbe8b3f`. Locale files were committed as individual locale-scoped commits immediately before it.

### ICMP test wait bound
- Added a one-second timeout for the ping worker's startup signal in `ping_worker_test.go`, so a regression that prevents dispatch fails the test instead of hanging indefinitely.
- Test change commit: `f8d8e2aadf794606611d38616dd9c7ae43c76513`.

### Validation
- **Passed:** standalone Kotlin compiler/runtime harness against the committed `TetherStartGate.kt` with Java 21. It covered timeout retention, late successful start ordering, on-time success, synchronous failure, and 2,000 concurrent callback-vs-cleanup race iterations.
- **Passed:** resource consistency check across all 13 locale files: all 27 Hotspot screen/status keys present once, no missing keys, no duplicate keys, and both `%1$s` format placeholders preserved.
- **Not run:** `:app:testPlaystoreDebugUnitTest`, focused `TetherStartGateTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`; Gradle and the Android SDK are not installed in the current execution environment.
- **Not run:** `go test -race ./... -count=1`, `go vet ./...`, and Go formatting checks against a full checkout; only Go 1.23.2 is available and the project workflow pins Go 1.27.0.
- **Not run:** physical Hotspot, late TetheringManager callback, VPN-loss, and POCO X4 GT/MIUI validation.
- GitHub Actions query for source commit `ccc324f3691869c755920c1b80fad1628bbe8b3f` returned no associated run. The available GitHub connection exposes read and rerun operations but no workflow-dispatch action.
- The required UI-scoped `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` is absent from both this branch and upstream master. The Activity localization edit follows the repository-root resource/localization rule, but a review against that missing scoped guide remains a release-process limitation.
- Full-tunnel vs Per-app Proxy drawer mismatch remains unresolved. It was not changed in this continuation.
- No changes were made to `master`. No APK is claimed or published.


### Complete Hotspot screen resource coverage and coroutine cancellation
- Found that 11 of the 13 configured locales lacked the original Hotspot title, description, permission, VPN-required, DNS, action, status, and safety-note resources. Added translations for all 12 pre-existing Hotspot screen keys to Azerbaijani, Bengali, Bakhtiari, Persian, Pashto, Brazilian Portuguese, European Portuguese, Russian, Vietnamese, Simplified Chinese, and Traditional Chinese. English and Arabic already contained those keys.
- Rechecked all 27 Hotspot screen/status keys in every configured locale. Each key exists exactly once in all 13 files; no keys are missing or duplicated, both existing `%1$s` placeholders are preserved, and all resource files retain their closing resource tag.
- Updated HotspotActivity.runOperation to rethrow CancellationException before handling ordinary failures. Lifecycle cancellation is no longer swallowed and misreported as an RPC error.
- Cancellation fix commit: `22bdee649b07cf01107fed7464a88f4252e061a2`. Full-screen translations were committed as locale-specific updates, ending with `76cfb19ea7b2fa017c4e4bd8b4620176ca06ccad`.


### Final continuation verification — 2026-12-24
- Re-ran an isolated Kotlin/JVM compile and runtime harness using the committed `TetherStartGate` implementation and Java 21. **Passed:** timeout retention, late-start publication ordering, on-time completion, synchronous failure completion, and 2,000 concurrent callback-vs-cleanup race iterations.
- Re-verified all 27 Hotspot screen/status resource keys across the 13 configured locales: every key appears exactly once, no key is missing or duplicated, both `%1$s` placeholders are present, and all resource files close with `</resources>`.
- Re-fetched `HotspotActivity.kt` after the cancellation fix and confirmed `CancellationException` is rethrown before generic RPC failures are converted into ERROR state.
- **Not run:** Android Gradle/JUnit tests, Kotlin Android compilation, Android lint, ARM64 APK assembly, Go race tests, Go vet/gofmt, and physical-device Hotspot testing. The current environment does not contain Gradle or Android SDK; installed Go is 1.23.2 while the workflow pins 1.27.0; no device runner is available.
- GitHub Actions currently has no run associated with the latest branch code/resource commits. The linked GitHub connection does not expose a workflow-dispatch action. This remains an external CI execution blocker, not a passing build.
- No changes were made to `master`; no APK was generated or published.


## Exact-branch audit and validation gates — 2026-12-24

### Implementation confirmed in the current branch tree
- `V2rayNG/app/src/main/java/com/v2ray/ang/ui/mobile/HotspotActivity.kt` exists and is declared in `AndroidManifest.xml`.
- `MainDrawer.kt` contains a `Hotspot` destination, and `MainActivity.navigateTo` opens `HotspotActivity`. The basic screen is therefore reachable from the app; the earlier table entry “Pending” was stale.
- `dev/shizzi/TetherClient.kt`, `TetherService.kt`, `ShizukuGate.kt`, and `ShizukuStateObserver.kt` implement the app-side binder, helper lifecycle, permission/state observation, and service contract.
- `dev/shizzi/VpnHotspotEngine.kt` and `V2rayNG/datapath/` implement the protected TestNetwork-to-active-VPN path and IPv4-only datapath. The current source also includes watchdog, upstream verification, retryable cleanup, and the delayed tether-start gate.
- The standalone Kotlin/JVM harness for `TetherStartGate` passed timeout, late-success ordering, on-time completion, synchronous failure, and 2,000 callback-vs-cleanup race iterations. Resource validation passed for 27 Hotspot strings across all 13 configured locales.

### Last recorded Android CI result — not current HEAD
- GitHub Actions run `50387427318` ran on commit `51cce13b748c0ac9cb55151e8996e6af853bacdb` on 2026-12-18.
- The combined Xray + Shizzi AAR build passed. `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, and `:app:assemblePlaystoreDebug` completed successfully in that run.
- The workflow failed at `:app:lintPlaystoreDebug` because the then-current `VpnHotspotEngine.kt` used `Process.waitFor(timeout)`, which requires API 26 while the app declares `minSdk 24`. APK native-library verification and artifact upload were skipped.
- The API-24-compatible process polling change was committed later as `5e3d0558cd9dff1e1967c651606213147caff5fd`; the current file no longer uses the timed `waitFor` overload. This does not substitute for a new build.
- The current branch HEAD `ce0f19dd9bc4c9131a9752630b9844bb6f685dd2` has no associated current-head Actions run or combined status check. New datapath, lifecycle, gate, and localization commits after 2026-12-18 still need exact-HEAD CI validation.

### Current execution limitations and unrun checks
- **Not run:** `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` on the current HEAD. This execution environment has no Gradle installation or Android SDK.
- **Not run:** `go test -race ./... -count=1`, `go vet ./...`, and `gofmt` against the current datapath revision. The locally available Go version is 1.23.2; the workflow pins Go 1.27.0.
- **Not run:** physical Hotspot start/stop, VPN-loss/reconnect, tethered-client traffic/leak tests, Shizuku ADB/root permission flows, and POCO X4 GT/MIUI validation.
- The UI-scoped `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` is absent from the branch and upstream master. Do not edit the existing Compose UI until that required scoped guide is available; this remains a limitation for the complete home-screen redesign.

### Remaining completion gates
1. Run Go tests/vet and the complete Play Store debug Android CI suite on the exact current branch HEAD; fix any newly surfaced failures.
2. Finish the full main home-screen redesign and verify it preserves profiles, subscriptions, protocols, DNS, routing, import/export, and existing settings. Keep the existing Hotspot drawer destination and basic Hotspot screen.
3. Perform physical-device tests on the POCO X4 GT/MIUI: Shizuku permission and binder loss, Hotspot start/stop, VPN loss/reconnect, delayed tether callbacks, client traffic through VPN, and confirmation that no direct-network fallback occurs.
4. Produce and inspect the final installable APK only after the above checks pass; do not describe an earlier debug assembly as a verified release.


## Exact branch continuation — 2026-12-24

- Re-read this project record and the repository-root `AGENTS.md`. The UI-scoped guide referenced by the root guide is absent; no Compose UI files were changed.
- Queried `hotspot-shizzi` directly: exact branch HEAD is `ba8062c577b949e30a6710cf8ee2ac05f850a139`. The prior recorded HEAD `ce0f19dd9bc4c9131a9752630b9844bb6f685dd2` was stale.
- Reconfirmed the app build configuration declares `minSdk = 24`; the dedicated `.github/workflows/hotspot-app-build.yml` builds a single combined Xray + Shizzi AAR, tests Go with race detection and vet, runs Android unit tests/Kotlin compilation/lint, assembles one ARM64 Play Store debug APK, and checks native libraries plus the APK minSdk.
- Queried GitHub Actions for the exact HEAD using push-event workflow runs and combined commit status. **No runs and no status checks were returned.** This is not a successful build.
- Confirmed the packaging workflow is active and includes `PROJECT_STATUS.md` in its push path filter. The status-only commit `d917d9142d3778507a4e668d97790f08d678f1a4` did not create an Actions run; the connected GitHub integration exposes no workflow-dispatch operation, so exact-HEAD CI cannot be started from this session.
- No production source, Xray, DNS, IPv6 path, ABI defaults, or UI files were changed in this continuation. No physical device is connected through the available tools.
- **Not run:** Go formatting, `go test -race ./... -count=1`, `go vet ./...`, Gradle unit tests, Kotlin compilation, lint, ARM64 APK assembly, APK native-library inspection, and POCO X4 GT/MIUI runtime scenarios. The connected environment provides GitHub file operations but no checked-out Android/Go build runner or device session.
- Remaining gates: obtain exact-HEAD CI results; fix any reproducible failures; then run Shizuku permission/binder-loss, hotspot start/stop, VPN-loss/reconnect, client-routing/no-leak, and MIUI device tests. Do not publish or describe an APK as install-ready before those checks pass.


### CI trigger follow-up — 2026-12-24
- Confirmed `.github/workflows/hotspot-app-build.yml` is active. Its path filter includes `PROJECT_STATUS.md`, but commit `d917d9142d3778507a4e668d97790f08d678f1a4` produced no workflow run and no combined status checks.
- The connected GitHub toolset has no workflow-dispatch or arbitrary Actions API write operation. The workflow run therefore cannot be manually started from this session. A push-trigger assumption was not treated as a build result.
- No code or test source was changed. No APK artifact exists for this exact HEAD in the Actions results queried.


## Continuation audit — 2026-12-27

### Exact branch and implementation review
- Current `hotspot-shizzi` HEAD before this status update: `875a2c2678fb184fe1767debcc5263067f4456b4`.
- The Hotspot screen, Shizuku client/helper, protected TestNetwork TUN, IPv4 datapath, VPN network pinning, tethering upstream verification, VPN watchdog, and retryable resource cleanup are present in source.
- `V2rayNG/app/build.gradle.kts` declares `minSdk = 24`; the Hotspot policy explicitly requires Android API 31+ and also checks that the hidden TestNetwork/tethering methods exist. Unsupported devices/builds fail closed.
- The original app VPN configuration still supports its IPv6 address/routes and DNS preferences. The Shizzi forwarding datapath remains IPv4-only; Xray and the app DNS configuration were not removed.

### Release blockers found by source inspection
- `CoreVpnService.configurePerAppProxy()` always configures full-tunnel routing (excluding only the app package). The existing Per-app Proxy drawer destination/settings remain visible, so their apparent controls do not match the active routing policy. Do not silently weaken full-tunnel behavior because Hotspot clients require the VPN path. Resolve this UI/policy mismatch before release. The required `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` is absent, so Compose UI files were not edited.
- On Shizuku binder loss, `TetherClient` invalidates the binding and reports the loss to the screen. The current `TetherService.releaseOrphanedDownstream()` validates the requested Wi-Fi type and then calls the current engine instance's ordinary `stop()`; it does not independently discover/stop an orphaned system downstream when that engine instance has no in-memory ownership handles. The Hotspot screen does not invoke this recovery method. This leaves helper-death/orphan recovery unproven and requires an explicit ownership/recovery design plus POCO X4 GT/MIUI validation. Do not issue an unconditional Wi-Fi stop that might terminate a user-owned hotspot.
- The UI-scoped guide needed for the planned home-screen redesign remains missing. Do not modify Compose UI until the guide is available or its repository rule is resolved.

### Exact-HEAD validation
- GitHub Actions query for the pre-update exact HEAD `875a2c2678fb184fe1767debcc5263067f4456b4` returned zero workflow runs and zero check runs.
- The latest recorded Hotspot Android packaging run is `50387427318` on older commit `51cce13b748c0ac9cb55151e8996e6af853bacdb`; it failed at Android lint. It is not evidence for the current branch.
- **Not run:** exact-HEAD Go formatting, `go test -race ./... -count=1`, `go vet ./...`, Android unit tests, Kotlin compilation, lint, ARM64 APK assembly, APK native-library/minSdk inspection, and physical-device Hotspot scenarios.
- Current execution environment has Java 21, Kotlin 1.9, and Go 1.23.2, but no Gradle installation or Android SDK. The connected GitHub tools expose no workflow-dispatch operation; no Android device/emulator is attached.
- No application source was changed in this audit. No APK is generated or published. Do not describe the current branch as build-verified or install-ready.


## Continuation — preserve user-owned Wi-Fi hotspot (2026-12-27)

- Removed the unconditional pre-start `stopTethering(WIFI)` call from `VpnHotspotEngine.start()`. Starting VPN Hotspot must not deliberately shut down a pre-existing Wi-Fi hotspot.
- Added fail-closed tethering-state checks before acquiring protected resources and again immediately before requesting the new downstream. If `dumpsys tethering` cannot be read, start is rejected rather than assuming the device is idle.
- Added the pure `HotspotServicePolicy.canStartWifiDownstream()` decision and JVM test coverage for active/inactive downstream cases, plus sole-upstream regression coverage.
- Changed files: `VpnHotspotEngine.kt`, `HotspotServicePolicy.kt`, new `HotspotServicePolicyTest.kt`.
- Commits: engine `bb02f8c155bb5e128a1907f19f2c0292b5ef4444`; policy `6ff775b912edb5384d9371c4e9f7e08ba0710346`; tests `41635db5ea2afc6fc8fe58e16e5a93be48184f66`.
- **Remaining safety edge case:** a user/OEM can change tethering state in the narrow interval after the second state check and while the asynchronous platform start request is being processed. The current callback/timeout ownership model still needs device-level verification and may conservatively retain protected resources on an ambiguous start result. Do not claim all pre-existing/racing hotspot cases are proven safe until this is addressed.
- **Not run:** `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, `:app:assemblePlaystoreDebug`, and physical-device tests. GitHub Actions returned zero push workflow runs and zero status checks for exact HEAD `41635db5ea2afc6fc8fe58e16e5a93be48184f66`; no build result is available.
- No Xray, DNS, IPv6, protocol, or existing VPN routing configuration was removed or changed in this task. No APK is claimed as generated or verified.


## Continuation — late tether callback race regression (2026-12-28)

- Exact branch HEAD before this status update: `583e73f746b6ee90c554ccdaa82c5f469e435051`.
- Re-read the repository-root `AGENTS.md`, the current Hotspot activity, Shizuku service/client, VPN hotspot engine, tether-start gate, and its JVM tests.
- Added a concurrent regression test to `TetherStartGateTest.kt`: 500 synchronized-start races between cleanup and a late successful framework callback. The assertion verifies cleanup never releases protected resources, the late callback publishes the downstream-up state before clearing the pending gate, and the gate remains non-releasable afterward.
- Test source commit: `583e73f746b6ee90c554ccdaa82c5f469e435051`.
- **Not run:** `./gradlew :app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`. No Gradle/Android SDK build runner is available through this connected session.
- **Not run:** the 500-iteration JUnit race test itself; source was committed but no test execution result is available.
- **Not run:** exact-HEAD GitHub Actions validation and physical POCO X4 GT/MIUI scenarios. The connected GitHub integration exposes no workflow-dispatch action; prior exact-HEAD queries returned no Actions runs or combined checks.
- UI-scoped guide `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md` remains absent. Per repository rules, no Compose UI files were changed.
- Existing open risks remain: Shizuku helper-death/orphaned downstream recovery is not proven; the main home-screen redesign is incomplete; current full-tunnel policy and the visible Per-app Proxy controls need reconciliation; no APK is verified or install-ready.
- No Xray, DNS, IPv6 configuration, profile formats, or existing VPN protocol code was changed.


## Continuation — exact-HEAD audit and CI revalidation request (2026-12-28)

- Audited branch `hotspot-shizzi` at HEAD `8fc31d7d02103f8176d6b38ba4faf496a4710acc`. Its source/test ancestor is `583e73f746b6ee90c554ccdaa82c5f469e435051`; the two later commits only update this project-control record.
- Re-read the current root and service-scoped `AGENTS.md` guides and compared them with the canonical `2dust/v2rayNG` upstream master versions; the available root and service guides match. The UI-scoped guide referenced by the root guide is absent in both the working branch and the inspected target path; no Compose UI files were changed.
- Exact-HEAD GitHub combined status is empty and the branch Actions history contains no run for the current source or documentation HEAD. The latest Android packaging attempt remains failed on the older commit `51cce13b748c0ac9cb55151e8996e6af853bacdb` (run `50387427318`); earlier Go datapath checks passed only on the older commit `d4f77eca2f2e6b60d7f41a2dcf972a7f05a03fd1`. Neither result verifies current HEAD.
- Static review reconfirmed three release blockers: (1) Shizuku helper-death/orphaned Wi-Fi downstream recovery has no proven ownership-safe recovery path; (2) full-tunnel routing is enforced while visible Per-app Proxy controls remain, creating a UI/policy mismatch; (3) the complete home-screen redesign is unfinished. Do not stop a user-owned hotspot as a workaround.
- The latest tether callback race regression test is present, including 500 synchronized cleanup/callback races, but it has not been executed. The Android project has not been built on the exact source HEAD.
- This documentation-only commit intentionally touches `PROJECT_STATUS.md`, which is a configured path for `.github/workflows/hotspot-app-build.yml`; it is intended to request a fresh exact-HEAD ARM64 Play Store debug validation run. A workflow run and artifact must be observed before reporting build success.
- **Not run:** exact-HEAD `go test -race ./... -count=1`, `go vet ./...`, `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, `:app:assemblePlaystoreDebug`, APK ZIP/native-library/minSdk inspection, and POCO X4 GT/MIUI runtime scenarios. No physical device or emulator is connected in this session.
- No Xray, DNS, IPv6 configuration, VPN profiles, protocols, or existing VPN routing code was modified during this audit. No APK is yet verified.

## Phase 1 — Shizuku helper-loss and orphaned Hotspot recovery (2026-12-28)

- User requested completing Phase 1 in one pass. Audited the current Shizuku binder lifecycle, helper service, tethering engine, status policy, and JVM tests before editing.
- Fixed a concrete recovery defect: the old orphan cleanup method delegated to stop() on a newly created engine. That engine had no old in-memory resource handles and could return IDLE without inspecting or stopping an orphaned downstream.
- Added an ownership gate: recovery may stop Wi-Fi only when dumpsys tethering simultaneously reports a Wi-Fi downstream and a testtunN upstream. A Wi-Fi hotspot routed through a cellular/ordinary upstream, an unreadable diagnostic, or any ambiguous state is left untouched. Ambiguous active Wi-Fi is surfaced as ERROR rather than reported as a successful cleanup.
- Added engine-level recovery that verifies ownership, requests Wi-Fi tether shutdown, confirms the downstream is actually gone, and then releases only resources held by the new helper. If shutdown or cleanup cannot be confirmed, it reports ERROR and keeps retrying the safe cleanup path.
- Replaced the no-op orphan cleanup behavior in TetherService with the ownership-aware engine recovery method.
- Updated TetherClient: binder death/disconnection marks recovery as required; successful Hotspot start first persists an ownership/recovery marker using the existing MMKV settings store; the marker survives app-process restarts. On reconnect/status refresh, a still-ACTIVE helper is preserved, while an idle replacement helper attempts the ownership-checked orphan recovery. The marker is cleared only after an IDLE status with cleanupPending=false is confirmed.
- Added JVM policy tests covering a project-owned TestNetwork upstream, a user-owned Wi-Fi hotspot on a normal upstream, missing Wi-Fi downstream, and unreadable/ambiguous state.
- Source commits:
  - Policy ownership gate: 5f4acc12b33845c0b21629e8f7c5df27127068f7; regex correction: f6a5b73fa7522ea3c311bbfb6e6ec1ee6424a5ec.
  - Policy tests: b0f781e48c2122e7e9f8c25a26168c866f1ece5b; fixture corrections: 98dd2faf1baa651b46ab56655f9bed16cfc58d0b, 2c34c536b5b96406525cb38cfe41d47ac878338a.
  - Engine recovery: 46242ed83c89bdccd3f67fb94ea72fface083477; ambiguous-state reporting: 4894f50668fee058550fa4749bd6ceea242e0e40.
  - Service delegation: de246bc2d4cac81ff041f8b9e560a07c46d8c3f1.
  - Client binder recovery: 5b5960956765906367875abf13fc68976da7b9fa; persistent MMKV recovery marker: 69dee29b15813b1eb65b42c7afdad200f65f16d6.
- Not run: ./gradlew :app:testPlaystoreDebugUnitTest, :app:compilePlaystoreDebugKotlin, :app:lintPlaystoreDebug, and :app:assemblePlaystoreDebug. No Gradle/Android SDK runner is available through the connected GitHub file tools.
- Not run: the new JVM policy test itself, the existing 500-iteration tether-start race test, exact-HEAD CI, and physical-device Shizuku helper-death/rebind/recovery scenarios on POCO X4 GT/MIUI. Source review is not test execution.
- Residual limitation: if the helper dies and Android has already replaced/removed the TestNetwork upstream so the live tethering report no longer contains testtunN, ownership cannot be proven from current system diagnostics. Recovery deliberately refuses to stop that Wi-Fi hotspot to avoid shutting down a user-owned hotspot. A persistent marker records the previous app session, but it does not override this live ownership check.
- No Xray, DNS, IPv6 configuration, VPN profiles, protocols, or existing VPN routing configuration was removed or changed in this phase. No APK is generated or verified.


## Phase 1 safety audit follow-up (2026-12-28)

- Re-reviewed the ownership predicate used by orphaned Wi-Fi downstream recovery.
- Tightened the predicate: recovery now requires exactly one parsed upstream and that upstream must match `testtunN`. Mixed upstream reports (for example `testtun0` plus `rmnet_data0`) are treated as ambiguous and left untouched.
- Added a regression fixture asserting mixed upstreams are not classified as an app-owned orphan.
- Commits: policy `2de8e11b41793f9922f3f3de28e2d216ccab636d`; regression test `8ea0095861c775817ad8015d e0272b3eaecb90a`.replace(" ","")
- **Not run:** JVM/Android tests, Kotlin compilation, lint, Go race tests/vet, ARM64 APK assembly, and POCO X4 GT/MIUI runtime recovery scenarios. The connected GitHub integration provides read and rerun operations but no workflow-dispatch operation; no exact-HEAD Actions run or check result is available.
- The implementation remains source-complete but not build- or runtime-verified. No APK is verified.


## Phase 3 continuation — Shizuku state and binder lifecycle tests (2026-12-28)

- Added `V2rayNG/app/src/test/java/dev/shizzi/ShizukuGateTest.kt` on `hotspot-shizzi` to cover the pure Shizuku state resolver across absent/not-running/permission-required/invalid-UID/root/non-root cases, and to cover stale bind-attempt rejection and active-attempt invalidation in `BindAttemptRegistry`.
- Test commit: `816f3ea5b46462e4cf94cf507cec569cadc20c17`.
- Existing production implementation inspected at this continuation: `TetherService`, `TetherClient`, `ShizukuGate`, `ShizukuStateObserver`, and `BindAttemptRegistry` are present on the branch. The client serializes remote operations, checks the helper contract, handles binder death/disconnect/binding death/null binding, persists recovery intent, and unbinds/removes the helper during teardown. The helper owns start/stop and ownership-checked orphan cleanup.
- Existing deterministic tests also cover Hotspot service policy and delayed tether-start cleanup races.
- **Not run:** `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` in this environment. A push-triggered workflow is expected for app/test source changes, but no successful run has yet been observed.
- **Not run:** Shizuku permission grant/revoke, helper process death/rebind, Wi-Fi tether start/stop, VPN loss/reconnect, and MIUI/POCO X4 GT physical-device scenarios. These require an emulator or the user's device.
- Phase 3 source implementation is present; its full completion remains conditional on the exact-HEAD Android checks and real-device lifecycle verification. Do not mark the feature runtime-verified or release-ready yet.


## Phase 2 continuation — late callback failure gate regression (2026-12-28)

- Continued the Hotspot safety audit on `hotspot-shizzi` and reviewed `TetherStartGate.kt`, `TetherStartGateTest.kt`, and the framework callback path in `VpnHotspotEngine.kt`.
- Added a regression test proving that if publishing a late successful tether-start callback throws, the gate remains pending and protected resources cannot be released. This covers the fail-closed behavior of the callback publication boundary; it does not prove Android framework behavior.
- Changed file: `V2rayNG/app/src/test/java/dev/shizzi/TetherStartGateTest.kt`.
- Test commit: `e8f21391dd887de46e6e10da6c49cb0ddfebea61`.
- Queried exact-commit push workflow runs and combined status after the commit: no workflow runs and no status checks were returned.
- **Not run:** the new JUnit test, `:app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`. No Gradle/Android SDK runner or workflow-dispatch action is available in this session.
- **Not run:** POCO X4 GT/MIUI validation for delayed framework callbacks, Shizuku helper loss/rebind, VPN loss/reconnect, and hotspot client traffic/no-leak behavior.
- Phase 2 is **not complete**: the full home-screen redesign and resolution of the full-tunnel/Per-app Proxy UI mismatch remain outstanding; exact-HEAD Android/Go CI and physical-device validation are still required. No APK is verified or install-ready.
- No Xray, DNS, IPv6 configuration, profiles, protocols, or existing VPN routing behavior was changed in this continuation.


## Phase 1 strict upstream ownership audit (2026-12-28)

- Tightened orphan-recovery ownership proof: the live tethering report must contain a Wi-Fi downstream and exactly one parsed upstream, and that sole upstream must be a `testtunN` interface. Mixed/ambiguous upstreams are never stopped.
- Added a regression fixture for `testtun0 + rmnet_data0`, which must be rejected as ambiguous.
- Commits: policy `2de8e11b41793f9922f3f3de28e2d216ccab636d`; test `8ea0095861c775817ad801d15e0272b3eaecb90a`.
- **Not run:** JVM/Android tests, Kotlin compilation, lint, Go race tests/vet, ARM64 APK assembly, and POCO X4 GT/MIUI runtime recovery scenarios. The connected GitHub integration has no workflow-dispatch action, and no exact-HEAD Actions run or check result is available.
- Source is updated; Phase 1 is not build- or runtime-verified. No APK is verified.


## Phase 3 validation audit update (2026-12-28)

- Retrieved the historical GitHub Actions run `50387427318` and inspected its job log. At that run's commit, `:app:testPlaystoreDebugUnitTest`, Kotlin compilation, and `:app:assemblePlaystoreDebug` completed successfully; the overall job failed at lint.
- The lint failure was a minSdk 24 incompatibility: timed `Process.waitFor(timeout, unit)` requires API 26. The current `hotspot-shizzi` version of `VpnHotspotEngine.runDumpsysTethering()` no longer calls that API; it polls `exitValue()` against a monotonic deadline and uses the un-timed `waitFor()` only after forcibly destroying the process. This is a source-level correction, **not yet confirmed by a newer CI run**.
- Current app module declares `minSdk = 24`; the workflow assembles the Play Store ARM64 debug APK and checks native libraries and manifest minSdk.
- The newly added `dev.shizzi.ShizukuGateTest` extends the existing Shizuku gate tests with registry stale-token and invalidation cases. The new test source has not yet been compiled or executed by CI.
- GitHub Actions workflow is active, but no workflow run associated with the latest commits was returned by the available read endpoints. The connected GitHub tools expose workflow read/log/rerun operations but no workflow-dispatch operation. Do not claim a new build or APK artifact.
- Remaining Phase 3 exit criteria: obtain a CI run for the current branch head; confirm unit tests, Kotlin compilation, lint, and APK assembly all pass; then test Shizuku permission/revocation, helper death/rebind, Wi-Fi tether start/stop, VPN upstream pinning, and cleanup on a supported physical Android device. The implementation is not certified runtime-ready until these pass.

## Phase 3 full validation trigger (2026-12-28)

- Reviewed the previous Actions failure log: native HEV build, combined Xray + Shizzi AAR, Kotlin compilation, unit-test task, and APK assembly passed at that historical revision; lint then failed on an API-26 timed Process.waitFor call while minSdk is 24.
- Reviewed the current source: the timed wait call is absent; the implementation uses deadline polling and an API-24-compatible waitFor() after destroyForcibly().
- Reviewed the current Shizuku gate and bind-attempt tests for consistency with their production helper signatures.
- This commit intentionally touches the workflow's configured PROJECT_STATUS.md push path to request a fresh end-to-end validation of the current branch head. The outcome must be recorded only after Actions reports it.


## Phase 3 execution attempt result (2026-12-28)

- Pushed validation-trigger commit `75071c091781030d904850bcb7313b65e7fe5cd3` on `hotspot-shizzi`; the workflow's path filter explicitly includes `PROJECT_STATUS.md`.
- Queried GitHub Actions for that exact commit and the branch's latest runs after the push. No new run was created; the latest available run remains the older failed run `50387427318` from 2026-12-18, on a different commit.
- The connected GitHub integration provides run/job inspection and failed-job rerun, but does not expose workflow dispatch or a general Actions write/trigger operation. Re-running the old failed job would validate the old commit, not the current branch, so it was not misrepresented as current validation.
- Current source-level review found the previous timed `Process.waitFor(timeout, unit)` lint violation absent. Historical CI did complete Kotlin compilation, unit-test task, and APK assembly before lint failed, but those results predate the latest Shizuku test additions and current branch head.
- Phase 3 remains OPEN. No current-head CI pass, current APK artifact, or physical-device runtime test has been obtained. Do not distribute or call this build release-ready until those checks are completed.


## Phase 4 — automated development, test, and APK pipeline (2026-12-28)

- Phase scope: automatically validate the Hotspot branch and produce a verifiable ARM64 Play Store debug APK artifact; do not treat a workflow definition or source commit as a successful build.
- Audited `.github/workflows/hotspot-app-build.yml` at branch HEAD `f2587251080dab7597a8ab2334eb80c75d5bef74`. The workflow is configured for pushes to `hotspot-shizzi` when app/datapath/build inputs or this control file change, and also supports manual dispatch.
- Pipeline stages present: recursive submodule checkout; Android SDK and pinned NDK setup; HEV native build; Go formatting, race-enabled datapath tests and vet; combined Xray + Shizzi gomobile AAR build; Play Store debug unit tests; Kotlin compilation; lint; ARM64 APK assembly; ZIP/native-library/minSdk=24 inspection; and 14-day APK artifact upload.
- The workflow currently packages ARM64 only because the combined Shizzi gomobile AAR is built for ARM64; do not claim x86/x86_64/armeabi-v7a coverage from this workflow.
- The current branch HEAD `f2587251080dab7597a8ab2334eb80c75d5bef74` has no GitHub check runs. The latest recorded Android packaging run is an older failed run `50387427318`; it does not validate current HEAD.
- This status update is intentionally committed to the workflow's configured trigger path to request a fresh exact-HEAD push validation. Record the resulting run ID, conclusion, artifact, and any failing job in the next update only after observing them.
- **Not run at task start:** local Gradle/Android SDK commands; physical POCO X4 GT/MIUI validation. This connected session has GitHub repository read/write operations but no local Android build runner or workflow-dispatch action.
- Exit criteria: exact-HEAD workflow success; required test/compile/lint/APK/native/minSdk checks all green; artifact actually present and downloadable; device runtime checks separately completed. Until then Phase 4 remains in progress and no APK is certified release-ready.


### Phase 4 execution follow-up — exact HEAD `98479d065613e1e53284739db22e9533bb9fcc70`

- Confirmed the branch now points to `98479d065613e1e53284739db22e9533bb9fcc70` (commit message: `ci: request exact-head phase 4 APK validation`). The Phase 4 pipeline definition is active in GitHub Actions.
- Queried the exact commit's push workflow runs and GitHub check-runs after the commit: zero workflow runs and zero check-runs were returned. The repository's workflow remains active, but no current-head execution was observed.
- The available GitHub connection exposes workflow/run reads and reruns, but no `workflow_dispatch` action. Re-running the historical failed job would validate its old commit, not this HEAD, so it was deliberately not presented as Phase 4 validation.
- Phase 4 is **pipeline-configured but not execution-verified**. No current-head test, lint, APK build, artifact upload, or APK inspection result is available. Do not mark Phase 4 complete until an exact-HEAD Actions run and artifact are observed.



## Phase 2 continuation — UI scope and callback gate review (2026-12-29)

- Re-read this project control file and confirmed the working branch is `hotspot-shizzi`, repository `thegodfather999yahoo-lgtm/v2rayNG`, current branch HEAD before this record: `ec7c02e66c9482a0ebb974da4a92c7071da58882`.
- Re-inspected the current UI entry points: `MainScreen.kt`, `MainDrawer.kt`, `MainTopBar.kt`, `MainBottomBar.kt`, and `SettingsActivity.kt`. The current home screen still uses the existing server pager, top app bar, drawer, and floating connection bar; the full home-screen redesign remains outstanding. The drawer still exposes Per-app Proxy while the project status records full-tunnel routing, so the UI/policy mismatch remains unresolved.
- Confirmed the repository tree contains the root `AGENTS.md` and service-scoped `AGENTS.md`, but no UI-scoped `V2rayNG/app/src/main/java/com/v2ray/ang/ui/AGENTS.md`. The upstream `2dust/v2rayNG` master tree also has no UI-scoped guide. The root guide requires that scoped guide to be read before changing UI files; therefore no UI source was edited in this continuation rather than bypassing the repository's instruction boundary.
- Compared the branch root `AGENTS.md` with the canonical upstream master copy through GitHub; the visible contents match. A local Git worktree, remote fetch, and required instruction-file diff commands are unavailable through the connected GitHub API session.
- Re-reviewed `TetherStartGate.kt`, `TetherStartGateTest.kt`, and the framework callback path in `VpnHotspotEngine.kt`. The existing test covers timeout, late success, callback publication failure, and a 500-iteration cleanup/callback race. No additional source change was justified by this read-only review.
- **Not run:** `./gradlew :app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug`; this session has no checked-out Gradle worktree or Android SDK runner.
- **Not run:** exact-HEAD GitHub Actions validation or POCO X4 GT/MIUI runtime validation. The available GitHub Actions tools expose run inspection and rerun operations, but no workflow-dispatch operation; rerunning a historical failed job would not validate the current source.
- No Kotlin source, resources, manifest, Xray, DNS, IPv6 configuration, profiles, protocols, or VPN routing behavior changed in this continuation. No APK was built or verified.
- Phase 2 remains OPEN: complete home-screen redesign, resolution of the Per-app Proxy/full-tunnel UI mismatch under a valid UI instruction guide, exact-HEAD Android/Go validation, and physical-device verification remain required.


## Phase 4 — Part 3: APK pipeline execution and artifact verification audit (2026-12-29)

- Re-read this control file and inspected `.github/workflows/hotspot-app-build.yml` on `hotspot-shizzi`.
- Confirmed the workflow definition includes: recursive submodule checkout; Android SDK + pinned NDK setup; HEV ARM64 native build; Go formatting, race-enabled datapath tests and vet; combined Xray + Shizzi gomobile AAR build; Play Store debug unit tests; Kotlin compilation; lint; ARM64 APK assembly; APK ZIP/native-library checks; manifest `minSdk=24` check; and 14-day artifact upload.
- Confirmed the workflow is configured for pushes to `hotspot-shizzi` on relevant app/datapath/build/control-file paths and has a `workflow_dispatch` trigger.
- Queried push-event workflow runs for exact source HEAD `ec7c02e66c9482a0ebb974da4a92c7071da58882`: zero runs returned. Therefore no exact-HEAD CI execution or APK artifact can be verified in this session.
- The connected GitHub tool surface exposes workflow-run inspection, job/log/artifact reads, and reruns, but no workflow-dispatch operation. A rerun of an older failed run would validate an older commit, not the current source, so it was not used as a substitute.
- Workflow source review only; **not run**: Go race tests/vet, Gradle unit tests, Kotlin compilation, lint, APK assembly, APK manifest/native-library inspection, artifact upload/download, or physical POCO X4 GT/MIUI runtime tests.
- Result: Phase 4 Part 3 remains BLOCKED on obtaining a push-triggered or manually dispatched run for the current branch HEAD. No APK is built, verified, or ready to install based on evidence available here. Preserve Xray, DNS, IPv6 scope decision, existing VPN features, Android 14 compatibility, and `minSdk 24`.


## Phase 4 continuation audit (2026-12-29)

- Re-read the phase 4 build pipeline and repository instructions from branch `hotspot-shizzi` before making any change.
- Confirmed the configured workflow `.github/workflows/hotspot-app-build.yml` is enabled and has a push trigger for `PROJECT_STATUS.md`, plus a manual `workflow_dispatch` trigger. It provisions Android SDK/NDKs, HEV, Go race tests/vet, a combined Xray + Shizzi gomobile AAR, Play Store debug unit tests, Kotlin compilation, lint, ARM64 APK assembly, native-library/minSdk inspection, and a 14-day artifact upload.
- Verified commit `ec7c02e66c9482a0ebb974da4a92c7071da58882` is the recorded phase 4 exact-head blocker commit (parent `98479d065613e1e53284739db22e9533bb9fcc70`). GitHub returned zero push workflow runs for that exact SHA. This does not establish a workflow pass or APK artifact.
- The connected GitHub actions expose run inspection and rerun of historical failed jobs, but no workflow-dispatch operation. Re-running an older failed run would not validate current HEAD; no stale run was misrepresented as current validation.
- No application source or build workflow was changed in this audit. No Xray, DNS, IPv6, profiles, protocols, or VPN routing behavior was changed.
- **Not run:** exact-HEAD Go race tests/vet, Play Store debug unit tests, Kotlin compilation, lint, APK assembly, APK ZIP/native/minSdk inspection, artifact upload, and POCO X4 GT/MIUI runtime tests. The connected session has no local Gradle/Android SDK runner and no Actions dispatch operation; no exact-HEAD Actions run was returned.
- Phase 4 remains **not execution-verified**. No current-head APK is built, inspected, or available for installation. Continue only when a push-triggered run is observed or an Actions-capable runner is available.


## Phase 3 continuation — serialize Shizuku observer shutdown (2026-12-31)

- Re-read the current branch control file and root `AGENTS.md`; the UI-scoped guide remains absent, so no Compose UI files were changed. The work stayed within the `dev.shizzi` observer lifecycle.
- Found a lifecycle race in `ShizukuStateObserver.publish()`: it previously copied the `observing` flag under synchronization and invoked the callback after releasing the monitor. A concurrent `stop()` could return before that already-queued callback was delivered, allowing a stopped screen/service owner to receive a stale state update.
- Added `ObserverCallbackGate` to serialize callback dispatch with activation/deactivation. Deactivation now waits for an in-flight callback to finish, and callbacks queued after deactivation are ignored. Start/stop remain idempotent.
- Changed files:
  - `V2rayNG/app/src/main/java/dev/shizzi/ShizukuStateObserver.kt` — use the lifecycle gate for listener activation, deactivation, and state delivery.
  - `V2rayNG/app/src/test/java/dev/shizzi/ObserverCallbackGateTest.kt` — cover inactive/active delivery, idempotent transitions, stop-vs-callback ordering, and suppression of queued callbacks.
- Commits: implementation `7ca68e58937605399b598ecc5a5be35c0314aa26`; regression test initial commit `91fead6be9cd938f08f75922fa60fd220e948efa`; assertion cleanup `342cdfed8f4087a6909433aaf2cc959706a4a993`; deterministic race-test synchronization `5aae30e44496a2ff82add1f2566dcb53be25919b`.
- Queried GitHub Actions for push runs on exact test commit `5aae30e44496a2ff82add1f2566dcb53be25919b`: zero runs returned. This is not a passing CI result.
- **Not run:** `./gradlew :app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` — no local Gradle/Android SDK worktree is available in this connected session.
- **Not run:** physical Shizuku binder-death/rebind and screen-stop callback scenarios on POCO X4 GT/MIUI — no device/emulator execution channel is connected.
- No Xray, DNS, IPv6 scope, VPN profiles, protocols, or existing routing configuration was changed. No APK was built or verified. Phase 3 remains open until exact-HEAD Android checks and device lifecycle scenarios pass.


### Phase 3 lifecycle-gate refinement (2026-12-31)

- Follow-up review removed a possible lock-order hazard from the first gate revision: listener registration/removal and callback dispatch are now serialized by the same gate, without nesting an observer monitor around the callback. This also closes the start-vs-stop race where stop could remove listeners before a concurrent start finished registering them.
- Registration failure rolls the gate back to inactive. Added a regression test for that rollback.
- Final implementation commit at this update: `08179e89e5a66703a943f4334687c14c34e92932`.
- Final test commit at this update: `0970d5eb30518422b2703fcdd1c7a552541b0e2a`.
- The earlier callback-gate implementation/test commits remain in branch history; the two commits above are the final refinement and test coverage. Exact-HEAD Actions status is still pending; no build/test result is inferred from source commits.


- Additional failure-path hardening: listener registration now rolls back already-added Shizuku listeners if a later registration step throws; the regression test asserts rollback executes and the gate returns to inactive. Commits: implementation `08179e89e5a66703a943f4334687c14c34e92932`; test `0970d5eb30518422b2703fcdd1c7a552541b0e2a`.


- Final source review caught and corrected a Kotlin call-site syntax issue in the named registration/rollback arguments. Correction commit: `fc0fda182db2c172fe25f58515dea939ef555435`. This is a source review correction only; Kotlin compilation remains **Not run**.


## Phase 3 continuation — align Shizuku UserService bind timeout (2026-12-31)

- Re-read this control file, root `AGENTS.md`, current Shizuku client/service implementation, and the upstream `carlelieser/shizzi` README/build/client sources.
- Upstream Shizzi requires Shizuku 13.6.0+ and its current Gradle project also uses `dev.rikka.shizuku:api:13.1.5` and `provider:13.1.5`; therefore the target app's matching 13.1.5 client-library dependency was not changed. The manager/runtime requirement is separate from the compile-time API artifact.
- Found a real bind reliability gap: target `TetherClient` waited only 20 seconds for `bindUserService`, while Shizuku's UserService startup window is 30 seconds. Upstream Shizzi issue #14 documents this timeout class and the maintainer's follow-up uses a 35-second client wait. See https://github.com/carlelieser/shizzi/issues/14 and https://github.com/carlelieser/shizzi.
- Changed `V2rayNG/app/src/main/java/dev/shizzi/TetherClient.kt` to use a shared 35,000 ms deadline and provide a more actionable timeout message pointing to `adb logcat -s ShizukuServiceStarter:*`.
- Added `V2rayNG/app/src/main/java/dev/shizzi/ShizukuBindPolicy.kt` with the 30,000 ms Shizuku startup window and 35,000 ms client deadline.
- Added `V2rayNG/app/src/test/java/dev/shizzi/ShizukuBindPolicyTest.kt` to assert that the client wait exceeds the server startup window.
- Commits: client timeout fix `e328a01dd8fb68cc31eb29e9b19cfeb59fe00f4c`; policy `403ee6c590f415f2df84a93ef9b9433b2fb05887`; regression test `b780412dfeb49e13a55ca3452ae7e0647f2c656e`.
- Source re-fetch confirmed the client uses `ShizukuBindPolicy.BIND_TIMEOUT_MS`, the old 20-second constant is absent, and both new policy/test files are present.
- **Not run:** `./gradlew :app:testPlaystoreDebugUnitTest`, `:app:compilePlaystoreDebugKotlin`, `:app:lintPlaystoreDebug`, and `:app:assemblePlaystoreDebug` — no local Gradle/Android SDK worktree is available through this connected GitHub session.
- **Not run:** exact-commit GitHub Actions validation — GitHub returned zero push workflow runs for commits `e328a01dd8fb68cc31eb29e9b19cfeb59fe00f4c`, `403ee6c590f415f2df84a93ef9b9433b2fb05887`, and `b780412dfeb49e13a55ca3452ae7e0647f2c656e`.
- **Not run:** POCO X4 GT/MIUI Shizuku startup, delayed binder callback, permission, hotspot continuity, and VPN-loss cleanup scenarios — no connected physical-device execution channel.
- No Xray, DNS, IPv6 scope, profile formats, or existing VPN routing configuration changed. No APK was built or verified.

 
## Phase 3 continuation — restore dual-stack Shizuku Hotspot routing (2026-12-31)

- Source audit found the embedded Hotspot datapath had been intentionally constrained to IPv4: gVisor registered only IPv4, exposed only an IPv4 default route, the TestNetwork TUN had one IPv4 address, and custom/VPN DNS handling discarded IPv6. The prior `ipv4_only_test.go` explicitly asserted that IPv6 routes were unavailable.
- Compared the relevant implementation with the upstream `carlelieser/shizzi` project, whose current implementation carries IPv4 and IPv6 addresses on the TUN and registers IPv4, IPv6, ICMPv4, and ICMPv6 protocols.
- Restored dual-stack routing in `V2rayNG/datapath/datapath.go`: register both gVisor IP families, add both default routes, and register ICMPv6 while retaining the existing TCP/UDP forwarding, VPN-bound socket policy, IPv4 echo handler, TCP flow limiter, and cleanup lifecycle.
- Replaced the IPv4-only Go regression test with `V2rayNG/datapath/dual_stack_test.go`, which constructs both protocol addresses and asserts route resolution for each family.
- Updated `V2rayNG/app/src/main/java/dev/shizzi/VpnHotspotEngine.kt` to configure the TestNetwork TUN with `192.0.2.2/24` and `2001:db8::2/64`; preserve both IPv4 and IPv6 DNS servers supplied by the active VPN; and accept only numeric IPv4/IPv6 literals for custom DNS. The previous IPv4-only parser remains available for its existing regression contract.
- Added a Kotlin regression test confirming numeric IPv4 and IPv6 DNS literals are accepted while hostnames, malformed addresses, and scoped literals are rejected. Renamed the CI datapath test step to dual-stack.
- Source commits: policy `72c9251ac41c5aca74e3acbda9b273eef39848c1`; Go datapath `232304080f019bdf8d35bfe784129edb9b2849ec`; dual-stack test `010a73608679b931353dea76cf3aa7595f45a3b8` (obsolete test removed in `157d9f208d0de111be5ae570008162902365b3d8`); workflow label `423ae2581c9272e8f47ba1f3c13168b8398c750e`; Kotlin DNS test `8a2003873f53434c8133b828ccd6bcd821fd73fc`; final engine comment/source refinement `05c78664c5121316bc7f1a6477845be8dad5b3df`.
- Reviewed the diff from the preceding branch HEAD `d296ed990741b18faba08a65302fd38ee3b16b1c`: only the Hotspot policy/engine, datapath, focused tests, CI step label, and this status file are in scope. No Xray code/AAR, global DNS settings/service, v2rayNG proxy protocol handlers or profile formats, VPN mode policy, or existing service modes were changed; only the embedded Hotspot engine's TUN DNS and IP-family routing were adjusted. App `minSdk=24` remains unchanged; the protected Hotspot engine continues to require API 31+.
- The root `AGENTS.md` on this branch was compared byte-for-byte with current upstream `2dust/v2rayNG` master and matched. No instruction files were modified.
- **Not run:** `cd V2rayNG/datapath && gofmt -l . && go test -race ./... -count=1 && go vet ./...` — no local Go worktree/runner is available in this connected GitHub session.
- **Not run:** `cd V2rayNG && ./gradlew :app:testPlaystoreDebugUnitTest :app:compilePlaystoreDebugKotlin :app:lintPlaystoreDebug :app:assemblePlaystoreDebug` — no local Gradle/Android SDK runner is available.
- **Not run:** exact-HEAD GitHub Actions validation — no push run or commit status was returned for source HEAD `05c78664c5121316bc7f1a6477845be8dad5b3df` when checked. The workflow is configured to run on relevant source pushes, but configuration is not evidence of execution.
- **Not run:** POCO X4 GT / Android 14 runtime checks for Shizuku 13.6.0+, IPv4/IPv6 client traffic, VPN disconnect fail-closed behavior, binder death/recovery, and hotspot cleanup. No physical device or emulator is connected.
- This is a source-level implementation update, not a verified APK. Phase 3 remains open until the exact-HEAD Go/Android CI and physical-device tests pass.


## Phase 3 continuation — retain active Shizuku daemon when Hotspot screen closes (2027-01-01)

- Re-reviewed the exact branch HEAD and the Shizuku helper lifetime across `HotspotActivity.onDestroy()`, `TetherClient.unbind()`, and `TetherService.destroy()`.
- Found a service-lifecycle defect: the activity passed `remove = !cleanupPending` when unbinding. A normal active session has `cleanupPending=false`, so leaving the screen requested removal of the daemon UserService and could stop an otherwise active hotspot. This contradicted the documented requirement that the helper survive navigation while it owns a live session.
- Added `HotspotServicePolicy.shouldRemoveHelperOnExit()`: remove the helper only after a successful status response confirms `IDLE` and `cleanupPending=false`.
- Updated `HotspotActivity` to mark status as unknown before each RPC and after binder loss, mark it known only after a valid status JSON response, and keep the daemon on exit for active, transitional, error, unknown, or cleanup-pending states.
- Added JUnit regression cases covering unknown status, ACTIVE/STARTING/STOPPING/ERROR, IDLE with pending cleanup, and confirmed IDLE without pending cleanup.
- Commits: policy `c72861528ce53436e822ef7e00a8a73cb9f62e2b`; tests `d25c3fb1ddc6ff1210b7fe97de9e94d83c877904`; activity integration `670f0b909f9d0b5c30376b5da6a42a2ce0fbc7ff`.
- Exact source re-fetch confirmed the new predicate and tests are present and that the activity no longer removes the helper solely because cleanup is not pending.
- The configured `hotspot-app-build.yml` push trigger watches `PROJECT_STATUS.md`; this control-file update is intended to request exact-HEAD Go/Android CI, including unit tests, Kotlin compilation, lint, ARM64 APK assembly, and archive/minSdk inspection. A triggered run is not a pass; record its actual result separately.
- **Not run:** local `./gradlew :app:testPlaystoreDebugUnitTest :app:compilePlaystoreDebugKotlin :app:lintPlaystoreDebug :app:assemblePlaystoreDebug` — this connected session has no checked-out Gradle worktree or Android SDK runner.
- **Not run:** physical POCO X4 GT/Android 14 Shizuku tests for leaving the screen during an active hotspot, stopping after returning, binder loss, VPN loss, and cleanup retry — no device/emulator execution channel is connected.
- No Xray code, global DNS behavior, VPN profile formats, existing protocol handlers, or Hotspot IPv4/IPv6 datapath code was changed. No APK is yet verified.


## Main screen visual pass — selected server and empty state (2027-01-01)

- Added `MainSelectedServerCard.kt` to display the selected profile name, protocol, endpoint, and current connection status using the existing tunnel color scheme.
- Connected the card to `MainViewModel.serversForGroup(selectedGroupId)`; the selected profile is resolved by its stable server GUID. Existing group tabs, profile pager, reorder behavior, and floating connect/test bar remain in place. The pager now takes the remaining vertical space below the summary card.
- Added `MainEmptyState.kt`: when loading has finished and no profile groups exist, the tappable empty-state surface opens the existing local configuration import flow.
- Reused existing localized resources (`acc_selected_server`, `connection_connected_tv`, `connection_not_connected`, and `app_tile_first_use`). No new resource keys or locale-filter changes were needed.
- Relevant commits: selected-server card `fa89cf6b4244591db87f2f78cd8a8ba11ada2d9d`; main-screen card integration `89b9f5bf67e96a34853592dcad99b004c7f71efe`; empty-state component `7c35c4b57a8014dd0e229be0a4b8b83d88ed1008`; empty-state integration `1d5f23db0e42faf074170fed84371898f36e5318`.
- Supporting lifecycle fix: the Hotspot helper exit decision is now based on confirmed idle status, with a volatile status-known fence on binder loss. Commits `c72861528ce53436e822ef7e00a8a73cb9f62e2b`, `d25c3fb1ddc6ff1210b7fe97de9e94d83c877904`, `670f0b909f9d0b5c30376b5da6a42a2ce0fbc7ff`, and `16d85b6c4acf963ba95fd0f7db9cef976717532b`.
- Import ordering was kept consistent in the touched Kotlin files; no agent instruction files were modified.
- **Not run:** `cd V2rayNG && ./gradlew :app:testPlaystoreDebugUnitTest :app:compilePlaystoreDebugKotlin :app:lintPlaystoreDebug :app:assemblePlaystoreDebug` — no local Gradle/Android SDK runner is connected.
- **Not run:** visual checks on POCO X4 GT / Android 14 for narrow screens, large font scale, RTL layout, empty-profile flow, profile selection, and status updates — no physical device or emulator is connected.
- **CI status:** `.github/workflows/hotspot-app-build.yml` is active and includes a `workflow_dispatch` trigger, but the latest exact-HEAD push query returned no run or commit status. A prior `PROJECT_STATUS.md` push commit `04c3227f560ece3678f67b117491ff3434b2d6b6` also had no associated run. Treat all current source changes as unverified until the workflow is manually dispatched or an exact-HEAD run appears and passes.
- No Xray code, global DNS behavior, VPN profile formats, existing protocol handlers, or Hotspot IPv4/IPv6 datapath code was changed. No APK is built or verified by this update.


## Hotspot terminal-state cleanup refinement (2027-01-01)

- Rechecked the engine's `cleanupPending` definition against its terminal states. The helper can end in `ERROR` after a failed start or after VPN-loss cleanup has completed; when `cleanupPending=false`, the engine reports that no downstream or owned protected resource remains.
- Refined `HotspotServicePolicy.shouldRemoveHelperOnExit()` to allow daemon removal only after a successful status response reports terminal `IDLE` or terminal `ERROR`, with no cleanup pending. Active and transitional states, unknown status, and any pending cleanup keep the daemon.
- Added regression coverage for ACTIVE/STARTING/STOPPING, ERROR with pending cleanup, ERROR after cleanup completion, IDLE with pending cleanup, IDLE fully clean, and unknown status.
- Commits: policy refinement `287bc23bdc7bdd4fa2d4ce4bffb131fdecbb3dc5`; tests `7689910a401f9dacddff45027276f08abfd6e9cf`.
- This avoids both failure modes: accidentally removing a helper that still owns the live hotspot, and leaving a daemon running after an error whose cleanup has fully completed.
- **Not run:** targeted JUnit tests, full Play Store unit tests, Kotlin compilation, lint, or ARM64 APK assembly — no Gradle/Android SDK runner is connected.
- **Not run:** physical Android 14 checks for VPN loss, terminal cleanup, app-screen exit, daemon retention, and re-entry/recovery.
- Exact-HEAD validation remains **Not run**. GitHub Actions reports the workflow as active, but the prior control-file push and source commits have no associated run/status in the available Actions queries. The repository owner must manually use the workflow's `Run workflow` action to obtain build evidence.


## Hotspot screen visual pass (2027-01-01)

- Reworked `HotspotActivity.ScreenContent()` from a plain vertical stack into Material 3 surfaces using the existing dark color scheme: title/description, live session status and state indicator, Shizuku readiness/permission card, DNS configuration card, paired Start/Stop actions, refresh control, and safety note.
- The screen continues to use the existing localized string resources; no new string keys or locale-filter changes were introduced.
- Removed unused layout imports after source re-fetch review.
- Commits: screen restyle `acd787dce65a96becec153ccda42fe187f697594`; import cleanup `a9e0caa04821e9d9a5c07d519d62ac44785b5379`.
- The earlier selected-server card and empty-profile state remain in `MainScreen`; they use existing strings and the existing import action.
- **Not run:** Gradle unit tests, Kotlin compilation, lint, or ARM64 APK assembly on this HEAD — no local Gradle/Android SDK runner is connected, and there is no Actions run attached to the latest source commit.
- **Not run:** POCO X4 GT / Android 14 visual validation (RTL, narrow width, font scaling), Shizuku permission flow, and active hotspot exit/re-entry behavior — no physical device or emulator execution is connected.
- This is a source/UI update only. No APK is built or verified; no Xray, global DNS, existing VPN protocols, or dual-stack Hotspot datapath code was changed.


## API connectivity verification setup — 2027-01-01

- Added `.github/workflows/api-connectivity-check.yml` to test a real Gemini text-generation request using the repository Actions secret `GEMINI_API_KEY`; the workflow discovers a currently listed model supporting `generateContent` instead of hard-coding a retired model ID.
- The same workflow optionally tests Anthropic/Claude API access when `ANTHROPIC_API_KEY` is configured. It never prints either secret.
- Workflow commit on `collab/api-connectivity-check`: `32ab1eb70e6105bbee1439e46d456ba370aa468f`. Workflow also added to default branch `master` in commit `9e3fa883d7ec932e7e568d6eee7b6c01c099bcec` so Actions can run from the default branch.
- Verification: GitHub's commit-workflow-runs query returned no run for the push commit at check time. Therefore neither Gemini nor Claude API credentials are yet confirmed working. Secret existence/values cannot be inspected through this connector. Next step is to run **Actions → API connectivity check → Run workflow** and inspect the summary.
- No Android build, app behavior, or Hotspot runtime validation was performed by this API-check setup.
