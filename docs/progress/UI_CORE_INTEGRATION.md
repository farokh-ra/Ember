# UI and Core Integration: Slice 0 and Slice 1 Evidence

**Status:** slices 0 and 1 complete on `feat/21-core-integration`; slices 2-9
not started
**Branch:** `feat/21-core-integration`, PR targets `main`
**Last updated:** 2026-11-29

Stage 20 closed the repository roadmap. It did not connect the packaged UI to
the Rust core: the screens rendered demo data and the shells never created a
`NexusCore`. This document tracks the follow-up integration work.

## 1. Slice plan

| Slice | Scope | Status |
|---|---|---|
| 0 | Core facade, lifecycle, and sealed local secret in both shells | Complete |
| 1 | Real identity creation and onboarding | Complete |
| 2 | File import and library list | Not started |
| 3 | Publish and file details | Not started |
| 4 | Explore from real published records | Not started |
| 5 | Download start, pause, resume, cancel, and progress | Not started |
| 6 | Hosting controls | Not started |
| 7 | Search against real results | Not started |
| 8 | Network status and settings from core state | Not started |
| 9 | Packaged end-to-end flow on Windows, then Android | Not started |

## 2. Slice 0: core lifecycle

| Change | Location |
|---|---|
| Shell-facing core status model | `shared/core-api/.../CoreStatus.kt` |
| Fallible process-level lifecycle owner | `shared/core-client/.../CoreHost.kt` |
| Platform secret store contract | `shared/core-client/.../LocalSecretStore.kt` |
| Windows DPAPI store | `shared/core-client/.../DpapiSecretStore.kt` |
| Android Keystore store | `shared/core-client/.../AndroidKeystoreSecretStore.kt` |
| Desktop shell creates, starts, and closes the core | `apps/desktopApp/.../Main.kt` |
| Android application owns the core across activity recreation | `apps/androidApp/.../EmberApplication.kt` |
| Settings reports real core availability and protocol version | `shared/ui/.../SettingsScreen.kt`, `LocalCoreStatus.kt` |

- A missing native library, malformed ABI, unavailable secure store, or failed
  start leaves the shell running with an explicit status instead of crashing.
- The 32-byte local secret is sealed by DPAPI on Windows and by a
  non-exportable Android Keystore key on Android. There is no plaintext
  fallback.
- Desktop uses `%LOCALAPPDATA%\Ember\data`; Android uses `filesDir`.
- Networking is disabled in both shells until the discovery and transfer slices
  need real peer state.

## 3. Slice 1: real identity

| Change | Location |
|---|---|
| `identity.create` (0x0201) and `identity.status` (0x0202) handlers | `crates/nexus-core/src/engine.rs` |
| Identity domain-error mapping and `identity.ready` emission | `crates/nexus-core/src/engine.rs` |
| Typed identity availability, status, creation result, and gateway contract | `shared/core-api/.../IdentityStatus.kt` |
| Core-host identity facade, event collection, and status flow | `shared/core-client/.../CoreHost.kt` |
| Identity state, creation progress, and first-launch skip | `shared/ui/.../NexusAppController.kt`, `LocalIdentityStatus.kt` |
| Real welcome and identity setup screens | `shared/ui/.../screens/WelcomeScreen.kt`, `IdentitySetupScreen.kt` |
| Identity state in Settings diagnostics | `shared/ui/.../screens/SettingsScreen.kt` |
| Both shells pass the identity gateway to the controller | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |
| Repaired double-encoded em dashes and middots in the English catalogue | `shared/ui/.../resources/NexusStrings.kt` |

Behaviour:

- First launch opens Welcome. Creating an identity generates the keypair in the
  core, seals it with the platform secret, and lands on Explore.
- The display name is saved only as a local profile draft through the existing
  `profile.publish` path with `publish` = false. Nothing is signed for the
  network, published, announced, or sent to a peer.
- A returning device with a readable identity file skips onboarding and emits
  `identity.ready` at startup. A duplicate create returns `conflict`.
- If the identity file exists but the local secret cannot unlock it, the status
  is `locked` with a stable reason. Welcome shows the locked notice and disables
  the create action; no data is overwritten or deleted.
- The identity form now collects only the display name. The previous optional
  bio field was removed because the draft RPC does not save a bio yet; offering
  it would have silently discarded input.
- Backup export, restore, and reset (0x0203-0x0205) are not implemented and
  return `NEXUS_STATUS_UNSUPPORTED`. Onboarding says there is no recovery path.
- Demo screens keep their labels, and the global banner now says that identity
  and core lifecycle are real while the other screens still use sample data.

## 4. Verification

Local gate on 2026-11-29:

| Check | Result |
|---|---|
| `.\scripts\build.ps1 -WithDependencyScan` | Passed |
| Rust tests | 387 passed, 0 failed |
| `cargo fmt`, `cargo clippy -D warnings`, `cargo deny`, `cargo audit` | Passed |
| Native builds | Windows x64 DLL, Android arm64-v8a and x86_64 `.so`; 19 required exports present |
| `spotlessCheck` and `detekt` | Passed |
| `:apps:androidApp:assembleDebug` | Passed |
| `:apps:desktopApp:createDistributable` | Passed |
| New Rust tests | `identity_rpc` 7 tests: absent, create with draft, create without name, duplicate conflict, wrong-typed name, restart, locked secret |
| New Kotlin tests | `CoreHostTest` 9 tests (4 identity); controller 15 tests (2 identity) |
| CycloneDX SBOM | 1,133 components (no dependency changes) |
| Repository hygiene | Passed (389 files scanned) |

## 5. Not verified

- No packaged desktop or Android run created a real identity in this slice. The
  DPAPI and Android Keystore paths compile but were not exercised at runtime.
- No Android device, emulator, upgrade, Doze, low-memory, or soak evidence.
- No poor-network, mobile, IPv6, or network-change testing; networking stays
  disabled in both shells.
- Identity backup, restore, reset, and profile editing are not implemented.
- The identity status label reports only local availability. It does not imply
  that any network, publication, or transfer feature works.

## 6. Next slice

Slice 2 adds file import and a real library list over the core store, keeping
the sample catalogue only on screens that have no live data source yet.
