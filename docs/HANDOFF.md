# Ember Project Handoff

**Current stage:** none in the roadmap; Stages 1-20 and post-roadmap slices
0-12 are merged to `main`
**Stage status:** Repository deliverables complete; `0.1.0` published as a
labelled public preview, with the public launch gate still closed
**Last updated:** 2026-12-30
**Branch:** `main` tagged `v0.1.0`
**Pull requests:** none open; the preview release records the signed build in
[release/LAUNCH_READINESS.md](release/LAUNCH_READINESS.md) and the approved
scope in [release/PREVIEW_SCOPE.md](release/PREVIEW_SCOPE.md)
**Next stage:** none in the roadmap; close the remaining preview gaps before
calling it a public launch

## Post-roadmap UI/core integration

The roadmap closed at Stage 20 with the Kotlin screens still showing demo data.
The follow-up work is tracked in
[progress/UI_CORE_INTEGRATION.md](progress/UI_CORE_INTEGRATION.md) and has now
reached slice 12:

- Slices 0-9 wired core lifecycle, identity, import, publish, Explore, downloads,
  hosting, search, network status, and the packaged end-to-end flow.
- Slice 10 enabled real networking in both shells and consumed network state and
  peer events.
- Slice 11 closed a two-node loop: publish on one packaged node, look up by ID on
  the other, download, verify, and list the file in the library.
- Slice 12 consumes the core's search provider fan-out. Verified provider rows
  merge into the results, final coverage and per-provider state are shown, a stop
  control cancels provider work, and a provider result can be opened and
  downloaded from the details screen. Explore remains local-only by the core
  contract, and the optional index-provider role remains opt-in.
- Slice 12 replaces the demo Profile screen with the real signed profile editor
  and a remote profile route. Local drafts and publish results come from the
  core, and another identity's record resolves through `lookupProfile`.
- The `0.1.0` release removes the demo catalog, preview-state controls, sample
  data, and placeholder settings from the shipped app. Every screen is driven by
  the local core or an honest unavailable state.

Slice 12 is merged to `main` as PR #46 (`605d640`), and main CI passed all seven
jobs. The Gradle portion of the gate was rerun on 2026-12-06 with JDK 21:
`spotlessCheck` and `detekt` passed, all five shared JVM test suites passed (185
tests), and both `:apps:androidApp:assembleDebug` and
`:apps:desktopApp:createDistributable` built. The full `build-native.ps1` and
`build.ps1 -WithDependencyScan` commands were not rerun locally; CI covers the
native and supply-chain jobs. No live provider or two-node provider run was
performed.

## What Stage 20 adds

Stage 20 publishes the protocol and the operating policy that a decentralized
network needs, without pretending that a public launch has happened:

- A public protocol v1 specification covering identity, canonical CBOR, the
  signed envelope, profile, publication, tombstone, and manifest records, DHT
  keys, `/nexus/file/1`, `/nexus/index/1`, transport expectations, limits,
  error codes, and security properties.
- A versioning and deprecation policy with version vectors, change classes,
  support windows, migration rules, and a review checklist.
- An interoperability document and an eight-test public conformance suite that
  pins the same vectors as the specification. This is self-conformance, not
  independent-client evidence.
- A community infrastructure directory policy for independent bootstrap, relay,
  and index operators. No directory is published.
- A privacy-preserving network-health design. Local diagnostics exist; remote
  opt-in reporting is not implemented.
- Governance, moderation, security disclosure, known-limitations, and
  post-launch maintenance documents. They are drafts for owner approval.

The stage did **not** publish a release, create public infrastructure, or
satisfy the production launch gate. The `0.1.0` preview was published later as a
separate release under [release/PREVIEW_SCOPE.md](release/PREVIEW_SCOPE.md).

## Launch-readiness follow-up

The launch-readiness change on `chore/20-launch-readiness` was merged as PR #28
(`4f913c1`) into `feat/19-release`, then reached `main` with Stage 19/20 through
PR #26. It closes the repository-side supply-chain gap and fills the community
files. It still does not publish a release.

- Gradle dependency locking is enabled for every project; one `gradle.lockfile`
  per project and `settings-gradle.lockfile` are committed.
- `gradle/verification-metadata.xml` records SHA-256 checksums for the resolved
  plugin and Maven graph.
- `scripts/generate_sbom.py` emits a deterministic CycloneDX 1.5 SBOM and an
  optional third-party notice bundle.
- `gradle/maven-licenses.json` records Maven licences resolved from cached POMs;
  `scripts/generate-maven-license-map.ps1` regenerates or verifies it and CI
  rejects drift.
- `scripts/update-dependency-locks.ps1` regenerates the lock, verification, and
  licence-map state after an intentional dependency change.
- `package-release.ps1` emits the SBOM and notice bundle, records both in the
  manifest, and `verify-release.ps1` rejects a missing or malformed bundle.
- The Windows app image includes `LICENSE.md` and `THIRD_PARTY_NOTICES.md`.
- `CODE_OF_CONDUCT.md`, `SUPPORT.md`, `GOVERNANCE.md`, `.github/CODEOWNERS`, and a
  release-readiness issue form are added.
- CI gains a supply-chain job and a lock-drift check.

See [SBOM_AND_NOTICES.md](release/SBOM_AND_NOTICES.md) and
[STAGE_20.md](progress/STAGE_20.md). The launch gate remains closed on signing,
device evidence, independent interoperability, and owner approval.

## Files changed

Protocol and conformance:

- `docs/protocol/PROTOCOL_SPEC.md` (new)
- `docs/protocol/VERSIONING_AND_DEPRECATION.md` (new)
- `docs/protocol/INTEROPERABILITY.md` (new)
- `crates/nexus-protocol/tests/conformance.rs` (new, 8 tests)

Operations:

- `docs/operations/INFRASTRUCTURE_DIRECTORY.md` (new)
- `docs/operations/NETWORK_HEALTH.md` (new)
- `docs/operations/BOOTSTRAP_NODES.md`
- `docs/operations/RELAY_NODES.md`

Governance and security:

- `docs/governance/GOVERNANCE.md` (new)
- `docs/governance/MODERATION_PRINCIPLES.md` (new)
- `docs/security/DISCLOSURE_AND_ADVISORIES.md` (new)
- `docs/decisions/ADR-0011-public-protocol-and-launch-governance.md` (new)
- `SECURITY.md`

Release and project state:

- `docs/release/KNOWN_LIMITATIONS.md` (new)
- `docs/release/POST_LAUNCH_MAINTENANCE.md` (new)
- `docs/release/SBOM_AND_NOTICES.md` (new)
- `docs/release/README.md`
- `docs/architecture/SIGNED_RECORD_FORMATS.md`
- `docs/security/PRIVACY_REVIEW.md`
- `docs/progress/STAGE_20.md` (new)
- `docs/HANDOFF.md`
- `README.md`
- `CHANGELOG.md`

Supply chain and community files:

- `gradle/verification-metadata.xml` (new)
- `gradle.lockfile`, `settings-gradle.lockfile`, and one `gradle.lockfile` per
  project (new)
- `scripts/generate_sbom.py` (new)
- `scripts/update-dependency-locks.ps1` (new)
- `THIRD_PARTY_NOTICES.md` (new)
- `CODE_OF_CONDUCT.md`, `SUPPORT.md`, `GOVERNANCE.md` (new)
- `.github/CODEOWNERS` and `.github/ISSUE_TEMPLATE/release_readiness.yml` (new)
- `.github/workflows/ci.yml`, `.github/pull_request_template.md`,
  `.github/ISSUE_TEMPLATE/config.yml`
- `scripts/package-release.ps1`, `scripts/verify-release.ps1`,
  `scripts/build.ps1`, `build.gradle.kts`, `apps/desktopApp/build.gradle.kts`
- `CONTRIBUTING.md`, `SECURITY.md`

## Commands and results

| Command | Result |
|---|---|
| `cargo test -p nexus-protocol --test conformance` | 8 passed |
| `cargo fmt --all -- --check` | Passed |
| `cargo clippy --workspace --all-targets -- -D warnings` | Passed |
| `cargo test --workspace` | 380 passed, 0 failed, 52 suites |
| `cargo deny check` | Passed |
| `cargo audit` | No vulnerability; one allowed `paste` unmaintained warning |
| `.\scripts\build.ps1 -WithDependencyScan` | Passed; native Windows/Android artifacts, C harness, Gradle checks with committed locks, Rust gates, dependency scan, SBOM, and hygiene |
| CycloneDX SBOM | 1,130 components (399 Cargo, 731 Maven) |
| `package-release.ps1 -AllowUnsigned -AllowDirty` | Passed; SBOM and notice bundle emitted and verified |
| CI on PR #28 | All seven jobs passed on `4c04d33`, including the Linux Android job and the Windows desktop job |
| Android release build | `assembleRelease` and `bundleRelease` passed locally on 2026-12-07 after a lint-toolchain lock refresh; the Android CI job now builds both unsigned artifacts |
| Maven licence map | `generate-maven-license-map.ps1` resolved 729 of 736 Maven components from cached POMs; `-Verify` rejects drift and CI runs it after the Android build |
| Repository hygiene | Passed; 377 files scanned |

The full build finished in 8 minutes 10 seconds with `BUILD SUCCESSFUL`. The
unsigned dry run is local evidence, not a published release.

## Launch blockers

`0.1.0` is published as a labelled public preview. The public launch gate
remains closed and is tracked item by item, with owners and required evidence,
in [release/LAUNCH_READINESS.md](release/LAUNCH_READINESS.md). The open items
are:

1. Windows artifacts signed with a CA-issued Authenticode certificate;
2. Android runtime, device, low-memory, battery, Doze, and poor-network evidence;
3. Windows 11 runtime evidence, plus an upgrade once a second package exists;
4. independent client or operator interoperability evidence;
5. a public infrastructure directory with independent operators;
6. real-user feedback from the preview, recorded with failures and fixes;
7. project-owner re-approval of the public launch scope.

A coding agent cannot supply CA-issued signing material, independent
interoperability evidence, a public infrastructure directory, or real-user
feedback. Windows 11 and Android runtime evidence also need prepared hardware:
this machine is a Windows 10 VMware guest with no nested virtualization, so it
cannot run an accelerated Android emulator.

## Stage 19 summary

Stage 19 built the release pipeline and produced test-signed artifacts:

- per-user Windows MSI with a stable upgrade UUID and no elevation;
- portable Windows ZIP;
- signed Android APK and AAB with environment-driven signing;
- checksums, release manifest, packaging, verification, and performance
  scripts;
- a tag/manual release workflow;
- release, performance, compatibility, signing, reproducibility,
  update/rollback, and accessibility documents.

Verified evidence:

| Item | Result |
|---|---|
| APK | 64,282,841 bytes, SHA-256 `fb020582...df86c` |
| AAB | 23,285,459 bytes, SHA-256 `15b21e02...5c91` |
| MSI | 74,465,280 bytes, SHA-256 `2669b08b...256e63` |
| Portable ZIP | 73,063,852 bytes, SHA-256 `1f52e12a...30655f` |
| MSI install / upgrade / uninstall | Passed |
| Installed launch | 2,887 ms |
| Portable launch | 2,890 ms |
| Median startup | 2,805 ms |
| Working set | 207.1 MiB |
| Idle CPU | 0.021% |
| 180-second growth | 0.9 MiB |

These Stage 19 artifacts were test-signed. The self-signed Windows certificate reports
`UnknownError` trust, and the Android signature is valid but not publicly
trusted. See [STAGE_19.md](progress/STAGE_19.md) for the full record.

## Decisions

- Protocol v1 is documented publicly; the Rust implementation is the reference
  implementation, not the specification by itself.
- The conformance suite is self-conformance and is not described as independent
  interoperability.
- Governance and moderation are local-first. The project claims no global
  content authority and no network-wide ban.
- The infrastructure directory is a reviewed hint list, not an authority. It is
  not published while no independent operator exists.
- Network health remains local-only. Any future reporting needs explicit
  opt-in, preview, aggregation, suppression, and a privacy review.
- Preview-signed artifacts are labelled as a preview and are never described as
  publicly trusted or as a public launch.
- No launch date is promised.

## Exact next action

No roadmap stage remains. `0.1.0` is published as a labelled preview with
`v0.1.0`; the public launch gate is still closed. Work in this order:

1. Collect Android device evidence (startup, import, publish, profile,
   provider search and cancellation, download, Doze, low-memory, battery, and
   poor-network) and Windows 11 install, launch, upgrade, and uninstall evidence
   on prepared hardware.
2. Buy and install a CA-issued Windows Authenticode certificate and re-sign.
   Keep the Android keystore backed up; it cannot be replaced without breaking
   updates.
3. Record real-user reports from the preview, with failures and fixes, so L7 has
   evidence.
4. Recruit an independent client implementer or operator; publish the operator
   directory only once independent operators exist.
5. Re-run the full release gate from a clean tag (`build-native.ps1`,
   `build.ps1 -WithDependencyScan`, signed packaging, and verification) and
   publish only from a green, reviewed build.
