# UI and Core Integration: Slices 0-2 Evidence

**Status:** slices 0-2 complete on `feat/21-core-integration`; slices 3-9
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
| 2 | File import and library list | Complete |
| 3 | Publish and file details | Complete |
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

## 4. Slice 2: file import and library

| Change | Location |
|---|---|
| `store.list_imports` (0x0405) handler and import summary fields | `crates/nexus-core/src/engine.rs` |
| Pending-import metadata table (schema version 12) | `crates/nexus-store/migrations/0012_local_import_metadata.sql` |
| Record, page, count, and adoption cleanup for local imports | `crates/nexus-store/src/store.rs`, `model.rs`, `lib.rs` |
| Typed library, import source, reader, picker, and gateway contract | `shared/core-api/.../Library.kt` |
| Core-host listing and 1 MiB chunked streaming import | `shared/core-client/.../CoreHost.kt` |
| Library state, paging, and import progress in the controller | `shared/ui/.../NexusAppController.kt` |
| Real library screen and byte formatting | `shared/ui/.../screens/LibraryScreen.kt`, `components/Formatting.kt` |
| Library destination and primary navigation entry | `shared/presentation/.../AppDestination.kt`, `shared/ui/.../components/Navigation.kt` |
| Desktop file chooser and path-backed import source | `apps/desktopApp/.../DesktopImportPicker.kt` |
| Android Storage Access Framework picker and content-URI source | `apps/androidApp/.../AndroidImportPicker.kt` |
| Both shells pass the library gateway and picker | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The Library screen lists only files this device imported and no publication
  has adopted. Bytes stream through `import_begin`/`import_write`/`import_finish`
  in at most 1 MiB chunks; the core receives bytes, never a path or content URI.
- Each row shows the sanitized display name, verified byte size, a shortened
  content ID, a "Not published" tag, and the local blob verification state.
- Importing is local only. The screen states that nothing is published, served,
  or announced, and the import result message reports only what the local core
  did. Duplicate bytes keep one entry and are reported as already present.
- Re-importing the same bytes updates the display name without creating a second
  row. A failed import aborts the stream, keeps the library unchanged, and shows
  an inline error.
- The library loads when the core becomes ready, pages at 50 items up to 500, and
  offers retry when listing fails. With no core it shows an unavailable notice
  instead of sample files.
- Desktop uses a native `FileDialog`; Android uses `OpenDocument` and resolves
  name and size from `OpenableColumns`. Both cancel cleanly without touching the
  core.

## 5. Slice 3: publish and file details

| Change | Location |
|---|---|
| Typed publication category, availability, preview, summary, page, request, result, and gateway contract | `shared/core-api/.../Publication.kt` |
| Core-host `publication.create` (0x0501), `unpublish` (0x0502), `get` (0x0503), and `list_local` (0x0504) | `shared/core-client/.../CoreHost.kt` |
| Terminal-event waits for `publication.published` and `publication.unpublished` | `shared/core-client/.../CoreHost.kt` |
| Publication state, paging, selection, publish, and unpublish actions | `shared/ui/.../NexusAppController.kt` |
| Real publish screen with imported-file selection and metadata form | `shared/ui/.../screens/PublishScreen.kt` |
| Real local-publication details with demo fallback for sample IDs | `shared/ui/.../screens/FileDetailsScreen.kt` |
| Publish action on each unpublished library row | `shared/ui/.../screens/LibraryScreen.kt` |
| Real (non-demo) confirmation dialog path | `shared/ui/.../components/Dialogs.kt` |
| Publication copy and category/availability labels | `shared/ui/.../resources/NexusStrings.kt` |
| Both shells pass the publication gateway; Android also passes the library gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The publish form accepts only a file already imported into the managed store.
  The core receives the content ID, never a path or content URI.
- `publication.create` stores the signed record and adopts the pending local
  import, so a published file leaves the Library list and appears under
  "Published files". The UI waits for `publication.published` only to report the
  terminal announcement state.
- Networking stays disabled in both shells. A publish therefore reports
  `announced = false` while still storing the record and serving it locally. The
  screen says this plainly; it never claims that a peer can discover or fetch
  the file.
- Description is optional and capped by the core at 4,096 UTF-8 bytes. Tags are
  comma-separated, deduplicated, capped at 10, and each tag must be 1–32 bytes.
  Categories are exactly documents, images, audio, video, software, data,
  archives, and other.
- The details screen reads real records through `publication.get` and shows the
  availability, serving state, signature verification, preview rule, size,
  category, revision, content ID, publication ID, tags, and description. Demo
  catalogue IDs still use the labelled sample state machine.
- Unpublishing requires `confirmation = true`, signs a tombstone, stops local
  serving, and retains the local bytes. The UI waits for
  `publication.unpublished` and reports that the withdrawal was not announced.
  It states that unpublishing is not a global delete.
- Preview remains inert: text and raster images only, never auto-executed.

## 6. Verification

Local gate on 2026-11-29:

| Check | Result |
|---|---|
| `.\scripts\build.ps1 -WithDependencyScan` | Passed |
| Rust tests | 397 passed, 0 failed |
| `cargo fmt`, `cargo clippy -D warnings`, `cargo deny`, `cargo audit` | Passed |
| Native builds | Windows x64 DLL, Android arm64-v8a and x86_64 `.so`; 19 required exports present |
| `spotlessCheck` and `detekt` | Passed |
| `:apps:androidApp:assembleDebug` | Passed |
| `:apps:desktopApp:createDistributable` | Passed |
| New Rust tests | No core changes in this slice; `identity_rpc` 7, `library_rpc` 7, and store `local_import` 7 remain |
| Kotlin JVM tests | 118 passed, 0 failed across `core-client`, `ui`, and `presentation` |
| New Kotlin tests | `CoreHostTest` 19 tests (6 publication); controller 30 tests (8 publication); `FormattingTest` 3 tests |
| CycloneDX SBOM | 1,133 components (no dependency changes) |
| Repository hygiene | Passed (398 files scanned) |

## 7. Not verified

- No packaged desktop or Android run created a real identity in this slice. The
  DPAPI and Android Keystore paths compile but were not exercised at runtime.
- No Android device, emulator, upgrade, Doze, low-memory, or soak evidence.
- No poor-network, mobile, IPv6, or network-change testing; networking stays
  disabled in both shells.
- Identity backup, restore, reset, and profile editing are not implemented.
- The identity status label reports only local availability. It does not imply
  that any network, publication, or transfer feature works.
- No packaged desktop or Android run imported a real file in this slice. The
  `FileDialog` and `OpenDocument` pickers compile but were not exercised at
  runtime, and no Android device or emulator was used.
- The library does not test multi-gigabyte files, very large page counts, disk
  exhaustion during import, or files changing size while they are streamed.
- No packaged desktop or Android run published or unpublished a real file in
  this slice. The core publication RPCs and the Kotlin gateway are covered by
  tests, but the screens were not exercised against a running packaged core.
- Networking is disabled in both shells, so no publication was announced,
  discovered, or fetched by a peer. The `announced = false` path is the only one
  observed; the announced and provider-announced paths are not exercised.
- No Android device or emulator was used, and the publication flow was not
  tested with the Android Keystore, activity recreation, or process death.
- Very large descriptions, exactly-10 and over-limit tags, 32-byte tag
  boundaries, and non-ASCII file names were not exercised through the UI.
- Publishing a file, then unpublishing it, then re-importing the same bytes was
  not run end to end on a packaged build.
- Explore, downloads, hosting, search, and network status still use demo data
  and remain labelled as samples.

## 8. Next slice

Slice 4 replaces the Explore screen's demo catalogue with real published records
read from the core, while keeping downloads, hosting, search, and network status
labelled until their own slices land.
