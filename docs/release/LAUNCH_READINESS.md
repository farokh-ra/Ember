# Launch Readiness Tracker

**Status:** `0.1.0` is released as a labelled preview with L2, most of L3, L7,
and production Windows trust still open. The approved scope is in
[PREVIEW_SCOPE.md](PREVIEW_SCOPE.md)
**Last updated:** 2026-12-30

This file is the single source of truth for the public launch gate. It replaces
the scattered blocker lists in [HANDOFF.md](../HANDOFF.md),
[STAGE_20.md](../progress/STAGE_20.md), and
[KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md); those documents keep their
narrative and link here for status.

No roadmap stage remains. Every remaining item is launch readiness.

## 1. Gate items

| ID | Gate item | Status | Owner | Evidence |
|---|---|---|---|---|
| L1 | Production release signing | Complete for the preview; production trust open | Project owner | A persistent Android upload keystore and a self-signed Windows preview certificate are held outside the repository and mounted from six GitHub Actions secrets. CI run `48331772308` produced the signed artifact set and `verify-release.ps1 -RequireSigned` passed. The Windows chain is untrusted (`UnknownError`), so this is preview signing, not public trust. Only a CA-issued Authenticode certificate closes the remainder |
| L2 | Android runtime evidence | Open — blocked on hardware | Device tester | No physical device was available. The build host is a VMware guest without nested virtualization, and `emulator -accel-check` reports no virtualization support, so an accelerated x86_64 emulator cannot run. The signed APK and AAB verify statically; no arm64 or x86_64 run exists |
| L3 | Windows runtime evidence | Complete for Windows 10; Windows 11 and upgrade open | Windows 11 tester | MSI install, launch, close, and uninstall were exercised on Windows 10 19045 (section 4). Windows 11 is unavailable, and `0.1.0` is the first package, so there is no earlier version to upgrade from |
| L4 | SBOM and notice review | Complete — accepted 2026-12-09 | Maintainer and owner | SBOM and notice bundle for the Kotlin 2.5.0 graph reviewed with no unexplained component; sign-off in [SBOM_REVIEW.md](SBOM_REVIEW.md), accepted by the owner in PR #53 (merged as `da3eea0`) |
| L5 | Independent interoperability | Scoped — limited preview without an interoperability claim | Project owner | Owner decision of 2026-12-09 recorded in [PREVIEW_SCOPE.md](PREVIEW_SCOPE.md) section 2. No independent client or operator result exists, and none is claimed |
| L6 | Public infrastructure directory | Waived for the preview | Owner and operators | No bootstrap, relay, or index directory is published and no third-party operator is endorsed. The policy in [INFRASTRUCTURE_DIRECTORY.md](../operations/INFRASTRUCTURE_DIRECTORY.md) stays unexercised until independent operators exist |
| L7 | Closed alpha or beta | Open — replaced by the public preview | Maintainer and testers | The owner waived a closed cohort on 2026-12-09; public users are the beta testers. No real-user run has been recorded yet, so this stays open until the first reports are logged |
| L8 | Governance, support, and launch policy approval | Complete for the preview scope | Project owner | Owner approved [PREVIEW_SCOPE.md](PREVIEW_SCOPE.md) on 2026-12-09: preview label, no interoperability claim, no directory, best-effort support, and the disclosure process in [SECURITY.md](../../SECURITY.md). The approval is recorded in this repository, not in a separate signed document |
| L9 | Final release gate | Complete for `0.1.0` (see section 5) | Maintainer | Clean `v0.1.0` tag; signed packaging, checksums, manifest, and `verify-release.ps1 -RequireSigned` pass on the published artifacts; Windows 10 install, launch, and uninstall recorded |

L1 (production trust), L2, the rest of L3, and L7 are the open items. They need a
CA-issued certificate, prepared hardware, and real users; a coding agent cannot
produce them on this machine.

## 2. Repository-side evidence completed

| Area | Evidence |
|---|---|
| Build and tests | `scripts/build.ps1 -WithDependencyScan` passed for Stage 20; the shared JVM test suites pass. The no-demo `0.1.0` release branch passed `spotlessCheck`, `detekt`, `test`, Android debug compilation, and `createDistributable` on Windows 10 on 2026-12-30; the built desktop distributable launched and showed the no-demo welcome screen |
| CI | All seven jobs pass on `main`; the release workflow builds, signs, and verifies the artifact set |
| Dependency locks | Gradle locking and SHA-256 verification metadata committed; CI rejects drift; the release lint toolchain (`32.5.3`) is covered |
| SBOM | Deterministic CycloneDX 1.5 generator; the release ships the artifact; the committed Maven licence map leaves 3 parent-only POMs without a licence |
| Notices | Generated bundle plus a stable summary shipped in the Windows app resources |
| Packaging | Per-user MSI, portable ZIP, signed APK and AAB, checksums, manifest, verification script |
| Signing | Six release secrets configured; Android keystore and Windows preview PFX generated once and held outside the repository. See [SIGNING_AND_REPRODUCIBILITY.md](SIGNING_AND_REPRODUCIBILITY.md) section 4 |
| Documentation | Protocol, operations, security, governance, release, performance, compatibility, preview scope, and known-limitations documents |

## 3. Review: SBOM and notice bundle

**Status:** complete for the Kotlin 2.5.0 graph. CI run `47872330348`
(`a2cae6d`) produced a 1,118-component artifact with the expected counts, and the
locally generated notice bundle was reviewed. The sign-off is in
[SBOM_REVIEW.md](SBOM_REVIEW.md); the owner accepted it in PR #53, merged as
`da3eea0` on 2026-12-09.

### 3.1 2026-12-07 review (superseded)

Review date: 2026-12-07. Source artifact: CI run `47707111205`, artifact
`ember-sbom` (`ember-0.1.0.cdx.json`, 763,840 bytes).

Checks that passed:

- valid CycloneDX 1.5 header;
- 1,166 components: 382 Cargo and 784 Maven;
- no duplicate `bom-ref` or purl;
- every component has `type`, `name`, `version`, `bom-ref`, and a `pkg:` purl;
- all 382 Cargo components carry a licence expression.

#### Finding F1: Maven licence coverage (closed 2026-12-07)

972 of 1,166 components carried licence data in the reviewed artifact. 194
Maven components had no `licenses` entry, and 191 of those were
`scope: required`. The affected runtime code included:

| Group | Components | Note |
|---|---|---|
| `io.ktor` | 32 | Networking and HTTP client/server, including `-jvm` artifacts |
| `ch.qos.logback` | 3 | Desktop logging backend |
| `org.bouncycastle` | 4 | Cryptography provider, including `bcprov-jdk18on` |
| `io.modelcontextprotocol` | 4 | Kotlin SDK runtime |

The rest are build and packaging tooling (detekt, ktlint, Spotless, JGit, the
Android lint toolchain, and Gradle plugin markers). The generated notice table
printed `NOASSERTION` for all of them, so a reviewer could not tell distributed
runtime code from build tooling.

Cause: `maven_license()` in `scripts/generate_sbom.py` resolves licences from a
small hardcoded group allowlist. The upstream POMs do declare licences; for
example `ktor-http-cio-jvm-3.4.3.pom` declares Apache-2.0, `bcprov-jdk18on`
declares the Bouncy Castle Licence, and `logback-classic` inherits from
`logback-parent`.

Resolution: `scripts/generate-maven-license-map.ps1` now builds the committed
`gradle/maven-licenses.json` from the cached POMs, following the Maven parent
chain and normalising known names and URLs to SPDX identifiers.
`scripts/generate_sbom.py` reads that map, so the SBOM job stays offline. The map
resolves 729 of the 736 Maven components. Four of the remaining seven are covered
by the generator's allowlist, so the regenerated SBOM reports 3 components
without a licence: `org.sonatype.oss:oss-parent` 5, 7, and 9, which are
parent-only POMs that are not distributed. The other four map gaps are three
Gradle plugin markers and an empty placeholder artifact. `update-dependency-locks.ps1`
regenerates the map with the locks, and the Android CI job runs
`generate-maven-license-map.ps1 -Verify` once the Gradle cache is warm.

The regenerated SBOM records the remaining count in
`ember:maven-components-without-license`, and the notice table now prints real
licences for Ktor, logback, Bouncy Castle, and the MCP Kotlin SDK.

F1 is closed as an engineering gap and stays closed.

The 2026-12-07 artifact was generated before `358819c` refreshed the locks for
Kotlin 2.5.0, Compose 1.13.0, and AGP 9.5.3. That change moved the Maven graph
from 784 to 736 components, so the artifact's counts are history, not current
evidence.

### 3.2 Review of the Kotlin 2.5.0 graph (2026-12-09)

The CI artifact from run `47872330348` for `main` at `a2cae6d` contains 1,118
components: 382 Rust crates and 736 Maven components, with 3 Maven components
unlicensed (the `org.sonatype.oss:oss-parent` 5, 7, and 9 parent-only POMs). Every
count matched the expected state, and a fresh local generation was byte-identical
to the artifact after normalising line endings. Every Cargo component traced to
`Cargo.lock`, and every Maven component traced to
`gradle/verification-metadata.xml`.

The shipped Maven runtime set computed from the eight lockfiles contains 214
components, all Apache-2.0 and all licensed. Ktor, the MCP Kotlin SDK, logback,
and Bouncy Castle appear only in build and development configurations. That
corrects the 2026-12-07 review's assumption that those four groups were runtime
code: the lockfiles resolve them in `composeHotReloadMcp`, `androidLintTool`, and
Gradle plugin resolution, not on a shipped runtime classpath.

The notice bundle was generated from the committed locks with Python 3.11, Rust
1.99.1, JDK 21, and a Gradle cache populated from the verification metadata. It
contains 316 unique licence and notice texts. The 46 Rust and 459 Maven
components without a stored text are classified in
[SBOM_REVIEW.md](SBOM_REVIEW.md) section 5.1; none is an unexplained shipped
component.

The Windows desktop build ships a 2,933-byte summary at
`app/resources/THIRD_PARTY_NOTICES.md`. The full bundle is produced only by the
release script, which needs Python and the Gradle cache.

## 4. Windows runtime evidence (Windows 10 19045)

**Machine:** Windows 10 Education 10.0.19045, VMware `VMware20,1` guest, no
nested virtualization. Only Windows 10 was exercised; Windows 11 was not.

| Check | Result |
|---|---|
| Install | `msiexec /i Ember-0.1.0-windows.msi /qn` exit 0; per-user install in `%LOCALAPPDATA%\Ember`; `Ember.exe` present |
| Launch | First window after 5.95 s (`agent-desktop launch --activate`); UI renders at 1280x641; two processes, about 225 MB combined working set (main process about 226 MB working set / 238 MB private, launcher about 6 MB) |
| Close (before `7d179f8`) | Window closed but both processes stayed alive for more than 60 s with no window. `jstack` showed `main` joining the AWT application scope while the `ToolkitShutdown` thread was stuck in `WToolkit.shutdown`, so `System.exit` never completed |
| Close (after `7d179f8`) | `close-app` reports `delivered_verified` with `process_instance_exited`; every Ember process exits within about half a second. The fix closes the core on a bounded worker and then halts the JVM instead of running the hanging AWT hook |
| Uninstall | `msiexec /x` exit 0; install directory removed; user data under `%LOCALAPPDATA%\Ember\data` left in place, as documented |
| Portable ZIP | The published ZIP contains `nexus_core.dll` and its `Ember.exe` carries the same Authenticode signature; launched on the same machine |

The close hang is a real defect found by this exercise, not an environment
artefact: it reproduced on the installed MSI and on the portable app image, and
stopped reproducing after the fix.

## 5. `0.1.0` release record

- Published on 2026-12-30 from tag `v0.1.0` at commit `a95243d` by Release
  workflow run [`52737482513`](https://github.com/farokh-ra/Ember/actions/runs/52737482513).
- Release page: <https://github.com/farokh-ra/Ember/releases/tag/v0.1.0>.
- Published assets: `Ember-0.1.0-android.apk`, `Ember-0.1.0-android.aab`,
  `Ember-0.1.0-windows.msi`, `Ember-0.1.0-windows-portable.zip`,
  `Ember-0.1.0-sbom.cdx.json`, `Ember-0.1.0-third-party-notices.zip`,
  `SHA256SUMS`, and `release-manifest.json`.
- `scripts/verify-release.ps1 -RequireSigned` passed on the downloaded release
  assets: the SBOM reports 1,118 components, APK and AAB signatures verify,
  the MSI carries the preview signer, and the portable ZIP contains
  `nexus_core.dll`, `Ember.exe`, and `THIRD_PARTY_NOTICES.md`.
- The tag checkout is detached, and the first release run exposed a packaging
  bug: `dev-env.ps1` reset `$ErrorActionPreference`, so the empty detached
  branch name caused a non-terminating error before `release-manifest.json` was
  written. `package-release.ps1` now keeps fail-closed error handling and
  records the exact tag as the branch; the manifest for the published bytes was
  attached to the release and verified. Future tag runs generate it in-step.

### 5.1 Signing state

The Android APK and AAB are signed with the persistent upload key and verify
with `apksigner` and `jarsigner`. The Windows MSI and the `Ember.exe` inside the
portable ZIP are Authenticode signed with the self-signed preview certificate
(thumbprint `DFB766792C58DD693E701418A7ED7447F96BC560`). `Get-AuthenticodeSignature`
reports `UnknownError` because no CA chain exists, and Windows shows an
unknown-publisher prompt. This is expected for preview signing; it is not a
verification failure and it must not be described as trusted.

## 6. Environment limits on the build machine

- Windows 10 (19045) in a VMware guest, so it cannot produce Windows 11
  evidence and cannot expose nested virtualization to the Android emulator.
- `emulator -accel-check` reports that no virtualization extension is available.
  The emulator binary and an x86_64 API 35 image were installed, but the image
  download was aborted and no AVD can boot without acceleration.
- No attached Android device.
- Rust 1.99.1, Python 3.11.9, JDK 21, and the Gradle cache are installed
  locally. They are not the pinned NEXUS toolchain and do not change the Windows
  11 or device-runtime limits.

CI covers the Rust, Android, Windows desktop, and SBOM jobs, but CI is not
runtime evidence.

## 7. Next actions

1. Obtain a CA-issued Windows Authenticode certificate and re-sign (L1).
2. Run the APK on arm64 and x86_64 devices, including Doze, low-memory, battery,
   and poor-network cases, and record the results (L2).
3. Run the Windows 11 install, launch, upgrade, and uninstall matrix (L3).
4. Record the first real-user reports from the public preview (L7).
5. Recruit an independent implementer or operator, and publish the operator
   directory only once operators exist (L5, L6).

## 8. References

- [Preview scope](PREVIEW_SCOPE.md)
- [SBOM and notices](SBOM_AND_NOTICES.md)
- [Signing and reproducibility](SIGNING_AND_REPRODUCIBILITY.md)
- [Known limitations](KNOWN_LIMITATIONS.md)
- [Compatibility matrix](COMPATIBILITY_MATRIX.md)
- [Stage 20 evidence](../progress/STAGE_20.md)
- [UI and core integration](../progress/UI_CORE_INTEGRATION.md)
