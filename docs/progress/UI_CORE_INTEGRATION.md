# UI and Core Integration: Slices 0-12 Evidence

**Status:** slices 0-12 complete in code; slice 12 committed as `121a301` and
`38b8401` on `origin/feat/29-provider-search-ui`; PR #46 open and gate rerun
**Branch:** `feat/29-provider-search-ui`, PR targets `main`
**Last updated:** 2026-12-06

Stage 20 closed the repository roadmap. It did not connect the packaged UI to
the Rust core: the screens rendered demo data and the shells never created a
`NexusCore`. This document tracks the follow-up integration work.

Slices 0-9 record the state at the time they shipped. Slice 10 enables the
core's networking layer in both shells, so earlier statements that networking
is disabled describe those earlier builds, not the current one.

## 1. Slice plan

| Slice | Scope | Status |
|---|---|---|
| 0 | Core facade, lifecycle, and sealed local secret in both shells | Complete |
| 1 | Real identity creation and onboarding | Complete |
| 2 | File import and library list | Complete |
| 3 | Publish and file details | Complete |
| 4 | Explore from real published records | Complete |
| 5 | Download start, pause, resume, cancel, and progress | Complete |
| 6 | Hosting controls | Complete |
| 7 | Search against real results | Complete |
| 8 | Network status and settings from core state | Complete |
| 9 | Packaged end-to-end flow on Windows, then Android | Complete |
| 10 | Real networking, live network events, and honest fallback copy in both shells | Complete |
| 11 | Two-node publish, lookup by ID, download, and library listing | Complete |
| 12 | Search provider fan-out, final coverage, cancellation, and download from a provider result | Complete in code (commit `121a301`, pushed to origin); gate pending |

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
- Networking stayed disabled in both shells through slice 9; slice 10 enables it.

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
- Networking was disabled in both shells for this slice. A publish therefore
  reported `announced = false` while still storing the record and serving it
  locally. The screen said this plainly; it never claimed that a peer could
  discover or fetch the file. Slice 10 enables networking, so the announcement
  path can now be attempted.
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

## 6. Slice 4: explore from real published records

| Change | Location |
|---|---|
| Typed Explore mode, source, category count, item, coverage, page, and gateway contract | `shared/core-api/.../Explore.kt` |
| `unknown` availability so Explore rows can report no observation | `shared/core-api/.../Publication.kt` |
| Core-host `discovery.explore` (0x0701) with page, item, category, and coverage decoders | `shared/core-client/.../CoreHost.kt` |
| Explore state, ordering, category filter, seed, cursor, and paging actions | `shared/ui/.../NexusAppController.kt` |
| Real Explore screen with local-only notice, filters, availability groups, and recovery states | `shared/ui/.../screens/ExploreScreen.kt` |
| Known-availability label and definition for core rows | `shared/ui/.../screens/PublishScreen.kt`, `resources/NexusStrings.kt` |
| Loading Explore on core ready and after publish or unpublish | `shared/ui/.../NexusApp.kt`, `NexusAppController.kt` |
| Both shells pass the Explore gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- Explore calls `discovery.explore` against the local verified index. The core
  did not contact a provider, index service, or peer, because networking was
  disabled in both shells for this slice. The screen states this in a persistent
  notice and never presents a local record as remotely discovered.
- Category counts and records come from the core. Selecting a category or a
  different order sends a new first-page query rather than filtering a cached
  page, so the counts and rows describe the same query.
- Ordering is newest first or a seeded shuffle. The seed returned by the first
  page is passed back unchanged, so later pages keep the same shuffle.
- Each page asks for 50 rows, the core's maximum, and the controller stops after
  500 collected rows. A "Load more" action appears only while the core reports
  another page.
- Rows are grouped by the availability the core reported: on this device,
  available now, seen recently, and record only or no known source. Unknown
  availability has its own label and sits in the last group instead of being
  guessed.
- Rows open the real publication details surface using the record ID, which is
  a publication ID. The sample catalogue is no longer used for Explore, so no
  Explore row carries a demo badge.
- An unavailable core, an empty local index, a filtered empty result, and a
  failed read each have their own state with an honest explanation and a retry
  or publish action. No sample record is shown as a fallback.

## 7. Slice 5: downloads from stored core state

| Change | Location |
|---|---|
| Typed download state, safety, record, page, result, event, and gateway contract | `shared/core-api/.../Download.kt` |
| Core-host `download.start` (0x0801), `list` (0x0802), `pause` (0x0803), `resume` (0x0804), `cancel` (0x0805), and `remove` (0x0806) with CBOR record and page decoders | `shared/core-client/.../CoreHost.kt` |
| Core-host `download.*` event collection into a shared event flow | `shared/core-client/.../CoreHost.kt` |
| Download rows, paging, command guard, error mapping, and live event application | `shared/ui/.../NexusAppController.kt` |
| Real Downloads screen with sections, verified-progress bars, safety warning, and recovery states | `shared/ui/.../screens/DownloadsScreen.kt` |
| Loading downloads on core ready and on terminal events; library refresh after completion | `shared/ui/.../NexusApp.kt`, `NexusAppController.kt` |
| Download copy and accurate global demo banner | `shared/ui/.../resources/NexusStrings.kt` |
| Both shells pass the download gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The screen reads stored rows through `download.list`; it does not own transfer
  state. Each page asks for 50 rows and the controller stops after 500 collected
  rows. Rows are grouped as active, paused, and stopped.
- Progress uses the core's `verified_prefix` against `expected_size`, so it
  reports verified bytes only, never claimed or buffered bytes. A completed row
  leaves the list because the core promotes the file into the library; the
  controller refreshes the library when it sees `download.completed`.
- Live `download.*` events update a visible row. Progress never moves a row
  backwards, and terminal failures keep the last verified byte count and stable
  reason code.
- Pause, resume, cancel, and remove are wired to the core. Cancel and remove ask
  for confirmation and describe exactly what is deleted locally. The core
  requires `confirmation = true` for removal.
- Start, resume, and every new transfer need a running network and a connected
  source peer. At this slice both shells kept networking disabled, so the screen
  carried a persistent notice: a new transfer could not start, and a stored
  paused or failed transfer could not resume. No bytes moved and no UI action
  pretended otherwise. Slice 10 turns networking on, but the screen still has no
  source peer to offer.
- There is deliberately no start button yet. The gateway and controller support
  `start`, but no screen entry point exists until a later discovery slice can
  produce a real source peer.
- The safety block from the core is shown as an inert warning. Nothing is
  auto-executed; opening a completed file remains a user action.

## 8. Slice 6: hosting controls from core replica state

| Change | Location |
|---|---|
| Typed replica state, blocked reason, hosting limits, hosting status, usage, record, page, result, event, and gateway contract | `shared/core-api/.../Replica.kt` |
| Core-host `replica.add` (0x0901), `replica.list` (0x0902), `pause` (0x0903), `resume` (0x0904), `remove` (0x0905), `verify` (0x0906), `hosting.limits_get` (0x0907), `hosting.limits_set` (0x0908) with CBOR decoders | `shared/core-client/.../CoreHost.kt` |
| Core-host `replica.*` and `hosting.limits_changed` event collection into a shared event flow | `shared/core-client/.../CoreHost.kt` |
| Replica rows, usage, hosting policy, command guard, error mapping, and live event application | `shared/ui/.../NexusAppController.kt` |
| Real Hosting screen with policy presets, usage summary, replica sections, and add-from-publications | `shared/ui/.../screens/HostedFilesScreen.kt` |
| Loading replicas on core ready and applying `replicaEvents` live | `shared/ui/.../NexusApp.kt` |
| Hosting copy and accurate global demo banner | `shared/ui/.../resources/NexusStrings.kt` |
| Both shells pass the replica gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The screen reads the core's replica rows through `replica.list`; it keeps no
  replica state of its own. Each page asks for 50 rows and the controller stops
  after 500 collected rows, following the text cursor the core returns.
- Usage counts and verified storage come from the core's `usage` map. When a
  local event changes a row before the next listing, the controller recomputes
  the counts from the visible rows so the summary never contradicts the cards.
- The hosting card shows the core's `serving_allowed` decision, the blocked
  reason when serving is refused, and the persisted limits. Upload presets are
  0, 1, 5, and 10 MiB/s; an unlisted stored value is shown as the current custom
  limit instead of being silently rewritten.
- Metered and battery controls persist a policy. The screen states plainly that
  this build neither detects the network type nor reports a battery level, so
  those two gates cannot trigger yet. The core still evaluates and reports them.
- Rows are grouped as active, paused, and failed. Pause, resume, verify again,
  and stop hosting call the core. Stopping asks for confirmation and explains
  that the signed record and other peers' copies are unchanged. The core
  requires `confirmation = true` for add and remove, which the gateway sends.
- Hosting is always an explicit action: the "Available to host" section lists
  local publications that are not hosted yet, excluding tombstoned records, and
  each entry runs the core's full local verification before a replica becomes
  active.
- At this slice networking was disabled in both shells. A replica added offline
  was verified and stored locally with `announced = false`; the core could still
  report `serving = true` because its serving policy ignores networking. The
  screen never claimed that a peer was told about a replica or could fetch it,
  and the status badge read "Verified, not announced" in that case.
- Live `replica.*` and `hosting.limits_changed` events update the visible rows
  and the policy immediately; the next listing replaces them with authoritative
  counts.

## 9. Slice 7: search against real core state

| Change | Location |
|---|---|
| Typed search kind, order, source, conflict, item, coverage, request, page, cancel, and gateway contract | `shared/core-api/.../Search.kt` |
| Core-host `search.query` (0x0702) and `search.cancel` (0x0703) with request filters, pagination, and CBOR decoders | `shared/core-client/.../CoreHost.kt` |
| Query, sort, category, paging, coverage, loading, and error state plus the search command | `shared/ui/.../NexusAppController.kt` |
| Real Search screen with local-index banner, filters, result cards, coverage, and paging | `shared/ui/.../screens/SearchScreen.kt` |
| Search route wired to controller state and core-ready availability | `shared/ui/.../NexusApp.kt` |
| Real search copy and corrected global demo banner | `shared/ui/.../resources/NexusStrings.kt` |
| Both shells pass the search gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The screen sends the submitted text unchanged to `search.query`. The core
  trims, validates, and tokenizes it; an empty or control-character query is
  refused by the core and a blank field never reaches it.
- Results come from the core's verified local index. The controller keeps the
  query, ordering, category, and coverage together, so a filter change reruns
  the query from the first page instead of mixing pages.
- Pages request 20 rows, the core's maximum, and follow the opaque cursor until
  the controller reaches 500 rows. The cursor is passed back unchanged because
  it is bound to the normalized query and index generation.
- Ordering exposes only the three signals the core implements: relevance,
  recency, and locally observed availability. There is no popularity or
  engagement signal.
- Result cards show verified title, summary, owner, category, tags, revision,
  availability, source, conflict count, and duplicate-content count. Profile
  results are visible but not clickable because no profile-page route exists
  yet; publication results open the real file-details screen.
- The coverage banner repeats the core's label and states that no provider
  contributed rows at this slice, while networking was disabled. It also says
  the local candidate set is bounded, so results may be incomplete. Slice 12
  consumes the provider fan-out, so the banner now reflects final provider
  coverage instead of the slice 7 local-only state.
- `search.cancel` is implemented and tested in the gateway. Slice 12 exposes a
  stop control while providers are still being queried; at this slice local
  searches finished synchronously, so no control was offered.

## 10. Slice 8: network status and settings from core state

| Change | Location |
|---|---|
| Typed network state, connectivity, NAT, peer, DHT, relay, relay-server, status, diagnosis, peer-page, operation, and gateway contract | `shared/core-api/.../Network.kt` |
| Core-host `network.status` (0x0601), `network.peers` (0x0602), bootstrap list/add/remove (0x0603-0x0605), `network.reconnect` (0x0606), relay list/add/remove (0x060A-0x060C), and `network.connectivity` (0x060D) with bounded params and CBOR decoders | `shared/core-client/.../CoreHost.kt` |
| Network snapshot, peer paging, bootstrap/relay commands, reconnect, loading, and error state | `shared/ui/.../NexusAppController.kt` |
| Real Network screen with node state, path, peers, entry points, DHT, relay client, and relay-server counters | `shared/ui/.../screens/NetworkStatusScreen.kt` |
| Core state, bootstrap count, and relay count in the Settings network section | `shared/ui/.../screens/SettingsScreen.kt` |
| Network route wired to controller state, core-ready availability, and a core-ready refresh | `shared/ui/.../NexusApp.kt` |
| Shared network pill and labels now read the core's `NetworkState` instead of the preview state | `shared/ui/.../components/Status.kt`, `components/StateLabels.kt`, `components/Navigation.kt` |
| Real network copy and corrected global demo banner | `shared/ui/.../resources/NexusStrings.kt` |
| Both shells pass the network gateway | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../MainActivity.kt` |

Behaviour:

- The screen reads `network.status` and `network.connectivity` from the core,
  then lists peers, bootstrap entries, and relays. Nothing on the screen is
  simulated; the previous demo state switch is gone.
- At this slice both shells still built the core with `networkEnabled = false`,
  so the reachable state was the core's own `disabled` status. The screen stated
  this in a banner and the summary reported no listener, no peer, and no
  transfer. Slice 10 enables networking.
- The global network pill and the Settings network section read the same core
  status, so the chrome cannot disagree with the screen.
- Peers are requested 64 at a time and the controller follows the opaque cursor
  to at most 512 rows. Reconnect is offered per peer and for the node, but the
  core refuses both while disabled; the controller reports a refusal instead of
  implying a connection.
- Bootstrap and relay entries could be added and removed because the core stored
  them even while networking was disabled. The core validates the multiaddr
  length and shape; the controller only rejects a blank field before the call.
- DHT, relay client, and relay-server sections are counters and negotiated
  limits the core reports. A relay data or time limit is shown as "not reported"
  when the relay advertises none.
- `network.state` and `network.peer_event` events exist in the core, but this
  slice does not subscribe to them. The screen refreshes on demand and after the
  core becomes ready; live event streaming is not surfaced yet.
- Bandwidth limits and the storage quota stay as clearly labelled demo values;
  they are not part of the core contract surface yet.

## 11. Slice 9: packaged end-to-end flow

| Change | Location |
|---|---|
| DPAPI `LocalFree` moved from the crypt32 library to kernel32, so the first secret can be written | `shared/core-client/.../DpapiSecretStore.kt` |
| Windows-only DPAPI round-trip regression test | `shared/core-client/src/jvmTest/.../DpapiSecretStoreTest.kt` |
| Core-backed panels no longer show the sample-data note | `shared/ui/.../components/StatePanel.kt`, `screens/DownloadsScreen.kt`, `screens/HostedFilesScreen.kt`, `screens/FileDetailsScreen.kt` |
| Network entry points are read-only while the core reports `disabled`; command failures have their own banner title | `shared/ui/.../screens/NetworkStatusScreen.kt` |
| Corrected Settings, Library, and network copy | `shared/ui/.../resources/NexusStrings.kt` |

Evidence:

| Flow | Windows 10 Pro 22H2, packaged build | Android emulator |
|---|---|---|
| Identity created | "DesktopSlice9" through the real core | "SliceNine" through the real core |
| Import | `ember-desktop-e2e.txt`, 189 B, native picker | `ember-e2e-note.txt`, 106 B, system picker |
| Publish | Signature verified, serving on this device, not announced | Signed, stored, not announced |
| Explore | 1 record from the local index | 1 record from the local index |
| Search "ember" | 1 of 1 results | 1 of 1 results |
| Host and verify | 1 active replica, 189 B verified, not announced | 1 active replica, 106 B verified, not announced |
| Downloads | Empty, no stored transfers | Empty, no stored transfers |
| Network status | Core `disabled`: 0 peers, 0 connections, NAT disabled, relay fallback off, DHT `disabled` | Same core `disabled` state |

- The packaged desktop build is `Ember 0.1.0 - Prototype build` from
  `:apps:desktopApp:createDistributable`, using `%LOCALAPPDATA%\Ember\data`.
- The Android run used the MuMuPlayerGlobal (MuMuNx) emulator image, Android 15
  on x86_64, at `127.0.0.1:16384`, with the debug APK for `io.nexus.android`.
- The first packaged Windows run could not create an identity: the core stayed
  unavailable and the data root stayed empty. The DPAPI store called
  `crypt32.LocalFree`, but `LocalFree` is exported by kernel32, so the binding
  threw `UnsatisfiedLinkError` before the first secret was written. The store
  now loads a separate kernel32 interface. A standalone probe reproduced the old
  failure and the fixed round trip, and `DpapiSecretStoreTest` keeps the Windows
  path covered.
- The run exposed copy that read like live networking or like sample data. The
  network entry-point editor is now read-only while the core reports `disabled`,
  with a hint that the core refuses topology changes; command failures use a
  "network change was refused" title instead of a state title; core-backed empty
  states no longer carry the sample-data note; and the Library copy now says a
  file leaves the list once it is published.
- Every screen above read the running core. Networking stayed disabled in both
  shells throughout, so no record was announced, discovered, or fetched.

## 12. Slice 10: real networking in both shells

| Change | Location |
|---|---|
| `NetworkEvent` sealed interface and `networkEvents` flow on the gateway | `shared/core-api/.../Network.kt` |
| Core-host collection of `network.state` and `network.peer_event` with a bounded buffer, cancelled on close | `shared/core-client/.../CoreHost.kt` |
| Network state application and peer-triggered refresh in the controller | `shared/ui/.../NexusAppController.kt` |
| Live event collection wired in the app and refreshed on core ready | `shared/ui/.../NexusApp.kt` |
| `degraded` rendered as "Listening" with a neutral tone and globe icon | `shared/ui/.../components/StateLabels.kt` |
| Networking enabled in both shells | `apps/desktopApp/.../Main.kt`, `apps/androidApp/.../EmberApplication.kt` |
| Honest fallback copy and editable entry points while the core runs | `shared/ui/.../resources/NexusStrings.kt`, `screens/NetworkStatusScreen.kt` |
| `no_peers` hint branch for zero bootstrap peers and zero relays | `crates/nexus-core/src/network.rs` |
| Android JNI load hook registers `JavaVM` and application context for `ndk-context` | `crates/nexus-ffi/src/jni_bridge.rs`, `crates/nexus-ffi/Cargo.toml` |
| A dead driver thread maps to `DriverFailed` instead of a start timeout | `crates/nexus-net/src/lib.rs` |
| `snow` raised to 0.10.3 for RUSTSEC-2026-0626; stale RUSTSEC-2026-0620 exception retired | `Cargo.lock`, `deny.toml`, `.cargo/audit.toml` |

Behaviour:

- Both shells start the core with `networkEnabled = true`. A fresh node binds
  listeners, reports its real peer ID, transports, and listen addresses, and
  stays `degraded` ("Listening") until a peer connects. The build ships no
  bootstrap peer or relay, so the first run honestly reports 0 peers and tells
  the operator to add an entry point.
- `degraded` is not an error. The pill, Settings, and the Network screen read the
  same core status. `networkDegraded` remains only for the demo preview state
  switch.
- `network.state` and `network.peer_event` are collected by `CoreHost` and
  exposed as one flow. A state event updates the snapshot; a peer event re-reads
  the peer table instead of reconstructing it from individual events. Collection
  stops with the core and the buffer is bounded.
- Entry points stay editable while the core runs its networking layer. The core
  validates each multiaddr; the screen reports a refusal instead of implying a
  connection.
- Slice 10 still did not consume the search provider fan-out. Provider rows,
  remote coverage, and provider failures stayed unrendered, and the coverage
  banner described the local candidate set. Slice 12 adds that consumption;
  this section records the slice 10 state.
- On Android, `libp2p-dns` resolves names through `hickory-resolver`, which asks
  `ndk-context` for the platform `ConnectivityManager`. Without a registered
  context the driver thread panicked with "android context was not initialized",
  and the start surfaced as a timeout. `JNI_OnLoad` now registers the process
  `JavaVM` and application `Context` before any resolver is built. The
  `RecvTimeoutError` split keeps a dead driver visible as `driver_failed` rather
  than a misleading timeout.

Evidence:

| Flow | Windows 10 Pro 22H2, packaged build | Android 15 emulator |
|---|---|---|
| Network state | "Listening" pill in Explore and Settings | "Listening" pill in Explore and Settings |
| Peer ID | `12D3KooWBYGLN9L6zchQXv2Dyn42tcwW5CjffoD6Tqck6Zc4oazD` | `12D3KooWGh6ecB8DMmAVV28fB4TDZkon6ze1EyDhs4Eo6RA4N9GD` |
| Transports | `quic, tcp, relay` | `quic, tcp, relay` |
| Listeners | `/ip4/<interface>/tcp/7301` (interface address omitted) | `/ip4/10.0.2.15/tcp/41689`, `/ip4/127.0.0.1/tcp/41689`, `/ip4/10.0.2.15/udp/51628/quic-v1`, `/ip4/127.0.0.1/udp/51628/quic-v1` |
| Bootstrap / relays | 0 / 0 | 0 / 0 |
| Peers | 0, not bootstrapped, DHT `client` | 0, not bootstrapped |
| Entry point edit | Added a local multiaddr by keyboard; it appeared in the list, persisted to `bootstrap.list`, and the state stayed "Listening" | Not exercised |

- The Windows run used the packaged distributable from
  `:apps:desktopApp:createDistributable` at `%LOCALAPPDATA%\Ember\data`.
- The Android run used the debug APK on the MuMuPlayerGlobal emulator image,
  cleared app data, created the identity "Tester", and restarted the process.
  The restarted process reported a listener again.
- The entry-point test data was removed afterwards (`bootstrap.list` and its
  backup); the data directory was left as found.
- No bootstrap peer or relay was available, so no connection, DHT bootstrap,
  relay reservation, announcement, discovery, or transfer was observed.

## 13. Slice 11: the two-node loop

| Change | Location |
|---|---|
| `PublicationLookup` and `PublicationProvider`, plus the `local` flag on a decoded publication | `shared/core-api/.../Publication.kt` |
| `CoreHost.lookup` over `publication.lookup` (0x0505, 30 s timeout), provider peers and `local` decoded from the record | `shared/core-client/.../CoreHost.kt` |
| Remote publication details, lookup fallback, provider-aware download, and cached remote state in the controller | `shared/ui/.../NexusAppController.kt` |
| "Open a shared file" card with 64-hex validation on Downloads | `shared/ui/.../screens/DownloadsScreen.kt` |
| Remote mode on the details screen: network banner, providers, Download action | `shared/ui/.../screens/FileDetailsScreen.kt` |
| `Enter`/`Space` keyboard activation helper applied to nav, status, and action rows | `shared/ui/.../components/Focus.kt`, `Navigation.kt`, `Status.kt`, `Surfaces.kt`, `NexusApp.kt` |
| `dhtMode` native config serialised as `dht_mode` | `shared/core-client/.../NativeConfig.kt` |
| A completed download now also appears in the library: `complete_download` adds a `local_import` ref and display name | `crates/nexus-store/src/store.rs`, `tests/storage.rs` |
| Local two-node test hooks: `EMBER_DATA_ROOT`, `EMBER_STATUS_FILE`, `EMBER_COMMAND_FILE`, `EMBER_DHT_MODE` | `apps/desktopApp/.../Main.kt` |

Behaviour:

- Downloads accepts a publication ID and resolves it with `publication.lookup`.
  The details screen then shows the signed title, size, and provider count, and
  the Download action passes the known provider peer IDs to `download.start`.
  Opening a record that is already local keeps the existing local-details view.
- At this slice distributed discovery was not surfaced: manual ID entry was the
  only way to open a publication from another device, and the screen said so.
- `publication.lookup` returns the signed record and the provider set the DHT
  knows. Both nodes must run with DHT `server`; a client-only node can resolve
  records but cannot store the provider record that publishing creates.
- A completed download previously kept the verified bytes but left them out of
  the library, contradicting the screen copy. `complete_download` now records a
  `local_import` ref and a display name in the same transaction that retains the
  bytes, so the Library lists the file after verification.
- Keyboard activation was added for the flow: Compose Desktop exposes no UI
  Automation tree, so the packaged app was driven with Tab/Enter and verified by
  screenshot and by the core database.
- Two packaged instances keep separate data roots through `EMBER_DATA_ROOT`, so
  node A and node B have independent identities, stores, and databases. The
  status and command file hooks are test-only and are not used by the product.

Evidence (packaged distributable, two instances on one Windows 10 host):

| Step | Result |
|---|---|
| Node A peer ID | `12D3KooWM41mG8So3rzMdoLSFutAjaZzUUWUmNjoHAK7sk8fmmaH` |
| Node B peer ID | `12D3KooWE1Bxkt7SAmRZ7RhUuTBvS9fiNq6ib6mALzn8vxH7NjF8` |
| Connected peers | 1 on each node, one TCP connection, both DHT `server` |
| Identity | Created on both nodes before publishing (`identity.handle` reported `READY`) |
| File | `ember-proof-002640.txt`, 104 bytes, imported on A |
| Content ID | `62dc91a8ca7b4bf956afbe2bc8d0f06a2a430cabdb0b9d19c1de0b80ecde7c14` |
| Publish on A | `dbe049db…93ec75|announced=true|serving=true` |
| Lookup on B | `found:Library proof note|12D3KooWM41…fmmaH` |
| Download on B | Bytes stored and `contents.state=verified`; `retained_download` and `local_import` refs present |
| Library on B | "1 imported file" with "Library proof note", 104 B, "Bytes verified", "Not published" |

- The run used the distributable from `:apps:desktopApp:createDistributable`.
  The UI was driven with Tab/Enter: Downloads → publication ID field → Open →
  remote details ("Available now", 1 known provider) → Download. The UI returned
  to Downloads with no stored transfers, and the Library listed the verified
  file.
- The native core had to be rebuilt for this run: the Gradle app task stages an
  existing `nexus_core.dll` and does not compile Rust, so a stale DLL silently
  omitted the library fix until `.\scripts\build-native.ps1 -Target Windows` was
  run first.
- Idle connections close after about 60 s and reconnect with backoff up to 60 s.
  The lookup must run while the connection is up; this is existing network
  behaviour, not new to this slice.

## 14. Slice 12: distributed search results and a download path

| Change | Location |
|---|---|
| `SearchEvent` (`ResultPage`, `Completed`), `SearchConflictUpdate`, and `SearchGateway.searchEvents` | `shared/core-api/.../Search.kt` |
| Core-host collection of `search.result_page` and `search.completed`, plus conflict, item, and coverage decoding | `shared/core-client/.../CoreHost.kt` |
| `search_provider` in the native config map | `shared/core-client/.../NativeConfig.kt` |
| Provider-row merge, final coverage, deferred early events, operation guard, and cancel action | `shared/ui/.../NexusAppController.kt` |
| Provider coverage card, per-provider state rows, pending body, and stop control | `shared/ui/.../screens/SearchScreen.kt` |
| Live `searchEvents` collection in the app | `shared/ui/.../NexusApp.kt` |
| Provider, pending, and cancellation copy | `shared/ui/.../resources/NexusStrings.kt` |
| `EMBER_SEARCH_PROVIDER` test hook and `search`/`search_cancel` debug commands | `apps/desktopApp/.../Main.kt`, `DevHooks.kt` |
| Real profile gateway (`localProfile`, `publish`, `lookupProfile`) and record/lookup decoding | `shared/core-api/.../Profile.kt`, `shared/core-client/.../CoreHost.kt` |
| Signed profile editor, conflict/collision notices, and remote profile route | `shared/ui/.../screens/ProfileScreen.kt`, `screens/RemoteProfileScreen.kt`, `NexusApp.kt`, `NexusStrings.kt` |

Behaviour:

- The first page is still the verified local page and returns before any
  provider work starts. Local rows are shown immediately with coverage marked
  pending.
- Each provider that answers with verified records streams one
  `search.result_page`. The controller merges rows by kind and record ID, so a
  provider cannot duplicate a local row, and applies conflict updates to rows
  that were already visible. Verified rows from a provider carry the
  "From provider" badge.
- Exactly one `search.completed` ends the operation. Its coverage is final and
  includes every provider that was queried, so the coverage card stops pending
  and shows the succeeded/queried counts plus per-provider state and redacted
  detail.
- An event that arrives before the first page records the operation ID is held
  in a bounded queue and replayed after the page returns. Events for another
  operation or query hash are ignored.
- A stop control is offered while providers are pending. It calls
  `search.cancel`; cancellation is best effort, already received rows stay, and
  the terminal event reports whether the search was cancelled.
- When local rows are empty and providers are still pending, the screen says it
  is checking providers instead of claiming there are no matching records.
- A provider result is a normal publication row: opening it runs
  `publication.lookup`, and the details screen offers Download when the lookup
  reports providers. That is the normal download entry point; the manual
  publication-ID card on Downloads remains the fallback when the ID is already
  known.
- The provider role stays opt-in. The shipped build does not set
  `search_provider`, so a default node searches and downloads but does not
  answer other peers' index requests. The desktop `EMBER_SEARCH_PROVIDER` hook
  exists for a local two-node proof.
- Explore remains local-only by the core contract (`discovery.explore` is a
  synchronous local query). This slice does not change that contract; remote
  discovery is the Search provider path.
- The Profile screen reads and writes the core's signed local record instead of
  demo fields. A draft stays local, and a publish reports whether the
  announcement reached a peer, was deferred, or was cancelled. A remote identity
  ID resolves through `lookupProfile`; verified, missing, and failed results are
  rendered separately, and same-revision conflicts and username-label collisions
  stay visible for review.
- Publish, hosting, and the two-node lookup/download loop from slice 11 are
  unchanged.

Verification status:

- Kotlin unit coverage was added for provider-row merge, final coverage,
  conflict updates, stale-event rejection, early-event replay, cancellation
  targeting, and the provider-only pending state.
- The full local gate was not rerun in the environment that prepared this
  entry: the pinned JDK, Rust toolchain, and Android SDK were absent. On
  2026-12-06 the Gradle portion was rerun with JDK 21: `spotlessCheck` and
  `detekt` passed, the five shared JVM suites passed (185 tests), and
  `:apps:androidApp:assembleDebug` and `:apps:desktopApp:createDistributable`
  both built. That run also fixed the slice 12 CI failures: formatting,
  detekt return-count/magic-number/line-length findings, and the `lookup`
  overload that conflicted with `PublicationGateway.lookup` (renamed to
  `lookupProfile`). `.\scripts\build-native.ps1 -Target Windows -Configuration Release`
  and `.\scripts\build.ps1 -SkipNative -WithDependencyScan` were not rerun
  locally; CI covers the native and supply-chain jobs.
- A live provider run was not performed. No bootstrap peer, relay, or index
  provider was available, so the distributed path is exercised by fakes and
  decoding tests only.

## 15. Verification

Slice 12 was not gated initially in the environment that prepared the entry.
On 2026-12-06 its Gradle portion ran on a prepared Windows machine with JDK 21
and the cached Gradle/Android SDK state; the native and supply-chain commands
still rely on CI. The tables below keep the slice 11 full-gate record.

Slice 12 Gradle verification on 2026-12-06:

| Check | Result |
|---|---|
| `spotlessCheck` and `detekt` | Passed after fixes |
| Shared JVM tests (`model`, `core-api`, `core-client`, `presentation`, `ui`) | 185 passed, 0 failed |
| `:apps:androidApp:assembleDebug` | Passed |
| `:apps:desktopApp:createDistributable` | Passed |
| `build-native.ps1` / `build.ps1 -WithDependencyScan` | Not rerun locally |

Local gate on 2026-12-04 (slice 11):

| Check | Result |
|---|---|
| `.\scripts\build-native.ps1 -Target Windows -Configuration Release` | Passed: Windows DLL and C harness |
| `.\scripts\build.ps1 -SkipNative -WithDependencyScan` | Passed |
| Rust tests | 397 passed, 0 failed |
| `cargo fmt`, `cargo clippy -D warnings`, `cargo deny`, `cargo audit` | Passed |
| `spotlessCheck` and `detekt` | Passed |
| `:apps:androidApp:assembleDebug` | Passed |
| `:apps:desktopApp:createDistributable` | Passed |
| New Rust tests | None; `data_005_partial_downloads_count_from_the_first_allocated_byte` now asserts the library ref and display name |
| Kotlin JVM tests | 179 passed, 0 failed across `model` 3, `core-api` 1, `core-client` 50, `presentation` 46, and `ui` 79 |
| New Kotlin tests | 6: lookup fallback, missing lookup, failed lookup, cached remote record (twice), and provider-aware download |
| CycloneDX SBOM | 1,159 components (382 Rust, 777 Maven) |
| Repository hygiene | Passed (406 files scanned) |

The first gate run failed at `detekt` with `LongMethod` and
`CyclomaticComplexMethod` for `main`, the command dispatcher, and
`CoreHost.lookup`. The desktop test hooks moved to `DevHooks.kt`, the command
dispatch was split out of the poll loop, and `lookup` was split into an
await/outcome pair. The same gate then passed with no behaviour change.

The second run failed at `:apps:desktopApp:compileKotlin` because the extracted
file imported `PathImportSource`, which is an internal class in the desktop
module, not a core-client type, and because `CoreHost.list` was ambiguous
between the download and replica gateways. Removing the import and casting to
`DownloadGateway` fixed both.

Local gate on 2026-12-02 (slice 10):

| Check | Result |
|---|---|
| `.\scripts\build-native.ps1 -Target All -Configuration Release` | Passed: Windows DLL, C harness, Android arm64-v8a and x86_64 |
| `.\scripts\build.ps1 -SkipNative -WithDependencyScan` | Passed |
| Rust tests | 397 passed, 0 failed |
| `cargo fmt`, `cargo clippy -D warnings`, `cargo deny`, `cargo audit` | Passed |
| `spotlessCheck` and `detekt` | Passed |
| `:apps:androidApp:assembleDebug` | Passed |
| `:apps:desktopApp:createDistributable` | Passed |
| New Rust tests | None |
| Kotlin JVM tests | 173 passed, 0 failed across `model` 3, `core-api` 1, `core-client` 50, `presentation` 46, and `ui` 73 |
| New Kotlin tests | 4: `CoreHostTest.networkStateAndPeerEventsAreCollected`, `NexusAppControllerTest.aPushedNetworkStateUpdatesTheLoadedSnapshot`, `aPeerEventRefreshesStatusAndTheFirstPeerPage`, and `aPushedStateIsIgnoredBeforeTheFirstSnapshot` |
| CycloneDX SBOM | 1,159 components (382 Rust, 777 Maven) |
| Repository hygiene | Passed (405 files scanned) |

The gate first failed at `:spotlessKotlinCheck` because one new test constant was
misindented, then at `cargo deny` because RustSec published RUSTSEC-2026-0626
for `snow 0.10.0` and crates.io yanked `pin-project-lite 0.2.17`. After the
dependency updates and the indentation fix the same gate passed with no other
code change.

### Slice 9 gate (2026-12-01)

| Check | Result |
|---|---|
| `.\scripts\build.ps1 -SkipNative -WithDependencyScan` | Passed |
| Rust tests | 397 passed, 0 failed |
| `cargo fmt`, `cargo clippy -D warnings`, `cargo deny`, `cargo audit` | Passed |
| Native builds | Not rebuilt in this gate (`-SkipNative`); this slice changes no Rust, FFI, or native surface |
| `spotlessCheck` and `detekt` | Passed |
| `:apps:androidApp:assembleDebug` | Passed (up to date) |
| `:apps:desktopApp:createDistributable` | Passed |
| New Rust tests | None |
| Kotlin JVM tests | 169 passed, 0 failed across `model`, `core-api`, `core-client`, `presentation`, and `ui` |
| New Kotlin tests | `DpapiSecretStoreTest` 1 test, Windows-only, `@TempDir` |
| CycloneDX SBOM | 1,176 components (399 Rust, 777 Maven) |
| Repository hygiene | Passed (405 files scanned) |

The first gate run failed at `:apps:desktopApp:createDistributable` because the
packaged app from the end-to-end run still held files in the output directory.
Closing the app and rerunning the same command passed; no code changed between
the two runs.

Slice 8 notes still apply: seven `CoreHostTest` methods were expression-bodied
and JUnit discovered none of them until they declared `runBlocking<Unit>`, and a
concurrent `cargo test --workspace` once failed the timing-sensitive `nexus-ffi`
C-ABI event-ordering test, which passed in isolation and in the gate rerun.

Lockfile note (slice 8): crates.io yanked `sha2 0.11.2`, which turned `cargo
deny`'s `yanked = "deny"` policy into a hard failure with no code change
involved. The lock was moved back to the cached `sha2 0.11.1` with
`cargo update -p sha2@0.11.2 --precise 0.11.1 --offline`; the policy was not
relaxed.

Dependency notes (slice 10): RustSec published RUSTSEC-2026-0626 for `snow`'s
handshake rollback. `snow` was raised from 0.10.0 to 0.10.3, which also dropped
the `curve25519-dalek` 4.1.3 copy from the graph, so the earlier
RUSTSEC-2026-0620 exception was removed from `deny.toml` and
`.cargo/audit.toml`. crates.io then yanked `pin-project-lite 0.2.17`, which the
gate's `yanked = "deny"` policy rejected; the lock moved to 0.2.19. Neither
change required a code edit or a relaxed policy.

## 16. Not verified

- The DPAPI path ran only on Windows 10 Pro 22H2, and the Android Keystore path
  only on an emulator image. Neither was exercised on Windows 11, a physical
  Android device, or an upgraded install.
- No physical Android device, OS upgrade, Doze, sleep-wake, low-memory, or soak
  evidence. The Android run used one emulator image on one host.
- No poor-network, mobile, IPv6, or network-change testing. Both shells ran on a
  local machine or emulator with no bootstrap peer.
- Identity backup, restore, reset, and profile editing are not implemented.
- The identity status label reports only local availability. It does not imply
  that any network, publication, or transfer feature works.
- The library does not test multi-gigabyte files, very large page counts, disk
  exhaustion during import, or files changing size while they are streamed.
- No publication was announced, discovered, or fetched by a peer. Networking is
  enabled, but the build ships no bootstrap peer or relay, so the
  `announced = false` path is still the only one observed; the announced and
  provider-announced paths are not exercised.
- The Android publication flow ran only on the emulator; activity recreation,
  process death, and Keystore upgrades were not tested.
- Very large descriptions, exactly-10 and over-limit tags, 32-byte tag
  boundaries, and non-ASCII file names were not exercised through the UI.
- Publishing a file, then unpublishing it, then re-importing the same bytes was
  not run end to end on a packaged build.
- No peer, bootstrap connection, relay reservation, relay circuit, or reconnect
  was observed against a running core. Both shells now report a live listener,
  but with no bootstrap peer or relay configured the reachable status is
  `degraded` ("Listening") with 0 peers and no transfer.
- `network.state` and `network.peer_event` are collected and applied, but no
  real peer ever connected, so a peer event was never rendered from a live
  connection. Peer churn, reconnect, and disconnect were exercised by fakes and
  controller tests only.
- Adding a bootstrap entry was exercised on the packaged Windows build and
  persisted to `bootstrap.list`. Removing an entry, adding a relay, and
  persistence across a restart were exercised by fakes and core tests only.
- DHT queries, NAT probing, hole punching, direct upgrades, and relay fallback
  never ran, because no bootstrap peer or relay was available to reach.
- Large peer lists near the 512-row controller cap, stale cursors while a peer
  disconnects, and a core that changes its peer count mid-listing were not
  exercised.
- Bandwidth limits and the storage quota remain labelled demo values; they are
  not connected to the core and were not treated as real settings.
- Only the initial verify-and-host action ran against a packaged core. Pausing,
  resuming, re-verifying, and removing a replica were not exercised through the
  UI. With no peer available, the reachable outcome is still a locally verified,
  unannounced replica.
- The metered-network and low-battery serving gates are covered by fakes and core
  tests. This build reports neither network type nor battery level, so neither
  gate can trigger through the UI.
- Announcement, peer serving, and peer fetch were not exercised, because no peer
  was reachable.
- The hosting screen was not tested through activity recreation, process death,
  or an app restart.
- Large replica counts (near the 500-row controller cap), stale cursors while a
  replica is removed, and a replica failing verification mid-listing were not
  exercised against a populated local index.
- No real transfer was started, paused, resumed, cancelled, or removed. The core
  has no source peer, so a start still fails with `network_unavailable` and
  there is nothing to resume from. Progress events were exercised by unit-level
  fakes, not by a live transfer.
- Multi-gigabyte downloads, disk exhaustion, corrupt chunks, source churn
  mid-transfer, and resume after process death were not exercised.
- Explore is local-only by the core contract, so remote discovery and cross-peer
  Explore results are not implemented. Provider failures and partial remote
  coverage belong to Search and were not exercised live there either.
- Seeded shuffle across many pages, the 500-row cap, and large category counts
  were not exercised against a populated local index.
- Very large summaries and tags, non-ASCII titles, and tombstoned records were
  not rendered in Explore on a packaged build.
- Search provider fan-out is consumed and covered by decoding and controller
  tests, but no live provider was reachable. Provider rows, remote coverage,
  provider failures, partial remote results, provider churn, and a provider going
  offline between search and download were not exercised on a packaged build.
- The optional index-provider role was enabled only through the desktop
  `EMBER_SEARCH_PROVIDER` test hook. The product exposes no setting for it, so a
  packaged node never answered another node's index requests.
- Large local indexes near the 20-row page size and 500-row controller cap,
  cursor behaviour while the index changes mid-listing, and ranking ties were
  not exercised against populated data.
- Blank, over-long, control-character, and non-ASCII queries were checked by
  unit tests and core validation only, not typed into a packaged build.
- The category and ordering filters, the "load more" boundary, and the empty
  and error states were not exercised on a packaged build.
- `search.cancel` is covered at the gateway, core, and controller level. The
  screen exposes the stop control, but cancellation was not exercised against a
  live provider, so the visible "stopped" state was not observed on a packaged
  build.
- Production signing was not available: the Android APK was a debug build and
  the Windows executable was unsigned, so nothing was released or distributed.
- Windows evidence is Windows 10 Pro 22H2 only. Windows 11 was not run, and the
  Windows run used one 1600x900 display at 125% scaling.
- The Compose Desktop main window exposes no UI Automation tree, so the desktop
  build cannot be driven through accessibility APIs or a headless driver.
  Slice 11 used Tab/Enter keyboard activation and screenshots instead; the
  pointers-at-screen-coordinates route used in earlier slices was retired.
- Closed alpha or beta distribution, independent interoperability testing,
  public infrastructure, legal review, and owner approvals were not available.
- The RUSTSEC-2026-0626 fix was verified by the advisory database and the
  workspace gate only. No interoperability or fuzz run exercised the new `snow`
  release against a live peer.
- Android networking was observed only on the MuMuPlayerGlobal emulator. The
  first run failed because the DNS resolver had no `ndk-context`; after the fix
  the same APK reported a listener and a real peer ID, including after a process
  restart. A physical device, Doze/sleep-wake, and network change were not
  tested.
- The packaged Windows app does not exit after its window closes: the JVM stays
  in `ApplicationShutdownHooks` waiting on AWT `ToolkitShutdown`, with no
  `io.nexus` frames left and the core already closed. It reproduced with
  networking both on and off, so it is not a networking regression. The cause is
  unverified, and automation-only or environment-specific behaviour is not ruled
  out.
- The two-node loop ran on one Windows 10 host over loopback TCP: both nodes were
  on the same machine, on the same LAN-less setup, and the entry point was added
  by the test command hook instead of the UI. A second physical device, a WAN
  path, NAT traversal, relay reservation, and discovery without a manual ID were
  not exercised.
- The loop required DHT `server` on both nodes. A client-only network was not
  exercised, and the product does not yet expose the DHT role.
- The remote details screen showed one provider. Provider churn, a provider going
  offline between lookup and download, partial provider sets, and source failure
  mid-transfer were not exercised from the UI.
- The open-by-ID field accepts a 64-hex publication ID only. Case variants,
  whitespace, over-long input, and records that resolve to a tombstone were
  checked by validation and unit tests only.
- The keyboard flow was verified by screenshots and the core database on one
  display at 125% scaling. Focus order is not covered by a UI test, so a layout
  change that reorders Tab stops would not be caught automatically.
- The library fix was verified with one small text file. Large files, a download
  that completes after process restart, and a download whose verification fails
  were not exercised through the new library path.

## 17. Next slice

Slice 10 turned on the core's networking layer in both shells and wired its
state and peer events into the UI. Both platforms reported a real listener,
peer ID, transports, and listen addresses, and the copy told the operator when
no entry point was configured. The Android run exposed a real start failure
(missing `ndk-context`) that the previous timeout hid; it is fixed and the same
APK now listens.

Slice 11 closed the loop across two independent packaged nodes: a publication
created on one node was resolved by ID on the other, downloaded, verified, and
listed in its library. The run also fixed a real store gap, because a completed
download previously kept its bytes but never entered the library.

Slice 12 consumes the search provider fan-out that already existed in the core.
Provider rows merge into the visible results, final coverage and per-provider
state replace the pending banner, an early-event queue keeps the first page and
the completion event ordered, and a stop control cancels provider work. A
provider result is a normal publication row, so opening it and downloading it
from the details screen is now the normal download path; the manual ID card is
the fallback. Explore stays local-only by the core contract, and the index
provider role stays opt-in.

The remaining work is the honest list in section 16: run the slice 12 gate on a
prepared machine, perform a live provider run (ideally two packaged nodes with
one opted into the provider role), then close the launch gate items that need
humans: production signing, real devices, Windows 11, poor networks, Doze and
sleep-wake, soak and low-memory runs, closed alpha or beta, independent
interoperability, public bootstrap and relay infrastructure, and a decision on
the packaged close hang.
