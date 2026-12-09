# Launch Readiness Tracker

**Status:** Public launch not approved. The L4 SBOM and notice review for the
Kotlin 2.5.0 graph is complete and approved with notes, pending owner acceptance;
the rest need signing material, prepared hardware, external participants, or
owner decisions
**Applies to:** Ember `0.1.x`
**Last updated:** 2026-12-09

This file is the single source of truth for the public launch gate. It replaces
the scattered blocker lists in [HANDOFF.md](../HANDOFF.md),
[STAGE_20.md](../progress/STAGE_20.md), and
[KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md); those documents keep their
narrative and link here for status.

No roadmap stage remains. Every remaining item is launch readiness.

## 1. Gate items

| ID | Gate item | Status | Owner | Required evidence |
|---|---|---|---|---|
| L1 | Production release signing | Open | Project owner | Android keystore and Windows Authenticode certificate; `verify-release.ps1 -RequireSigned` passes on real artifacts |
| L2 | Android runtime evidence | Open | Device tester | Install on arm64 and x86_64; startup, import, publish, profile, provider search and cancellation, download; Doze, low-memory, battery, and poor-network runs recorded |
| L3 | Windows 11 runtime evidence | Open | Windows 11 tester | MSI install, upgrade from the previous version, launch, uninstall; portable ZIP launch; startup and working-set numbers from a Windows 11 machine |
| L4 | SBOM and notice review | Review complete — owner acceptance pending | Maintainer and owner | SBOM and notice bundle for the Kotlin 2.5.0 graph reviewed with no unexplained component; sign-off recorded in [SBOM_REVIEW.md](SBOM_REVIEW.md) and accepted by the owner when the review pull request is merged |
| L5 | Independent interoperability | Open | External implementer or operator | At least one independent client or operator result, or an explicitly scoped limited preview without an interoperability claim |
| L6 | Public infrastructure directory | Open | Owner and operators | A directory of independent operators with contact and policy information |
| L7 | Closed alpha or beta | Open | Maintainer and testers | Recorded runs on real devices and networks, with failures and fixes |
| L8 | Governance, support, and launch policy approval | Open | Project owner | Written approval of the support policy, disclosure process, directory policy, and launch scope |
| L9 | Final release gate | Open | Maintainer | Clean tag; `build-native.ps1`, `build.ps1 -WithDependencyScan`, signed `package-release.ps1`, and `verify-release.ps1 -RequireSigned` all pass |

L1, L5, L6, and L8 need the project owner or external people. L2 and L3 need
prepared hardware. L7 needs real users. A coding agent can advance L4 and the
repository side of L9.

## 2. Repository-side evidence completed

| Area | Evidence |
|---|---|
| Build and tests | `scripts/build.ps1 -WithDependencyScan` passed for Stage 20; 380 Rust tests and 185 shared JVM tests pass |
| CI | All seven jobs pass on `main`; the Android job builds debug plus unsigned release APK and AAB |
| Dependency locks | Gradle locking and SHA-256 verification metadata committed; CI rejects drift; the release lint toolchain (`32.5.3`) is now covered |
| SBOM | Deterministic CycloneDX 1.5 generator; CI uploads the artifact; the committed Maven licence map leaves 3 parent-only POMs without a licence |
| Notices | Generated bundle plus a stable summary shipped in the Windows app resources |
| Packaging | Per-user MSI, portable ZIP, signed (test) APK and AAB, checksums, manifest, verification script |
| Documentation | Protocol, operations, security, governance, release, performance, compatibility, and known-limitations documents |

## 3. Review: SBOM and notice bundle

**Status:** complete for the Kotlin 2.5.0 graph. CI run `47872330348`
(`a2cae6d`) produced a 1,118-component artifact with the expected counts, and the
locally generated notice bundle was reviewed. The sign-off is in
[SBOM_REVIEW.md](SBOM_REVIEW.md); owner acceptance is recorded by merging the
review pull request.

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

## 4. Environment limits on the current build machine

- Windows 10 (19045), so it cannot produce Windows 11 evidence.
- No Android emulator binary and no attached device, so it cannot produce
  runtime evidence.
- Rust 1.99.1, Python 3.11.9, JDK 21, and the Gradle cache were installed locally
  for the L4 review. They are not the pinned NEXUS toolchain and do not change
  the Windows 11 or device-runtime limits.

CI covers the Rust, Android, Windows desktop, and SBOM jobs, but CI is not
runtime evidence.

## 5. Next actions

1. Obtain production signing material and run signed packaging plus verification
   (L1, L9), keeping the reviewed SBOM and notice-bundle exception counts visible.
2. Collect Android and Windows 11 runtime evidence on prepared hardware (L2, L3).
3. Recruit an independent implementer or operator, and publish the operator
   directory (L5, L6).
4. Run a closed alpha or beta and record failures and fixes (L7).
5. Obtain owner approval of launch, support, governance, and infrastructure
   policy (L8).

## 6. References

- [SBOM and notices](SBOM_AND_NOTICES.md)
- [Signing and reproducibility](SIGNING_AND_REPRODUCIBILITY.md)
- [Known limitations](KNOWN_LIMITATIONS.md)
- [Compatibility matrix](COMPATIBILITY_MATRIX.md)
- [Stage 20 evidence](../progress/STAGE_20.md)
- [UI and core integration](../progress/UI_CORE_INTEGRATION.md)
