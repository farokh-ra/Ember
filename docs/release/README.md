# Release engineering

This directory records the Stage 19 release engineering, evidence, and policy for
Ember 0.1.0.

| Document | Contents |
|---|---|
| [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md) | Windows startup, memory, idle CPU, artifact sizes, targets, and unmeasured areas. |
| [COMPATIBILITY_MATRIX.md](COMPATIBILITY_MATRIX.md) | Windows, Android, network, storage, and toolchain compatibility with evidence state. |
| [SIGNING_AND_REPRODUCIBILITY.md](SIGNING_AND_REPRODUCIBILITY.md) | Signing inputs, checksums, verification, WiX pin, CI workflow, and reproducibility limits. |
| [UPDATE_AND_ROLLBACK.md](UPDATE_AND_ROLLBACK.md) | Windows and Android upgrade, downgrade, data, and channel policy. |
| [RELEASE_NOTES_0.1.0.md](RELEASE_NOTES_0.1.0.md) | User-facing release notes, install, upgrade, and known limits. |
| [PREVIEW_SCOPE.md](PREVIEW_SCOPE.md) | Owner-approved `0.1.0` preview scope: claims, non-claims, support, disclosure, and the path to a public launch. |
| [ACCESSIBILITY_AND_LOCALIZATION.md](ACCESSIBILITY_AND_LOCALIZATION.md) | What is tested, what is missing, and the review plan. |
| [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) | Product limits, platform evidence gaps, and public-launch blockers. |
| [LAUNCH_READINESS.md](LAUNCH_READINESS.md) | Single source of truth for the launch gate: items, owners, evidence, and the SBOM review status. |
| [POST_LAUNCH_MAINTENANCE.md](POST_LAUNCH_MAINTENANCE.md) | Channels, cadence, security response, rollback, and post-launch review. |
| [SBOM_AND_NOTICES.md](SBOM_AND_NOTICES.md) | Gradle locks, verification metadata, CycloneDX SBOM, and third-party notice bundle. |
| [SBOM_REVIEW.md](SBOM_REVIEW.md) | Launch gate L4: expected SBOM state, review procedure, and sign-off record. |

## Scripts

| Script | Purpose |
|---|---|
| `scripts/fetch-wix.ps1` | Downloads the pinned WiX 3 toolset and verifies its SHA-256. |
| `scripts/package-release.ps1` | Builds, signs, checksums, manifests, and verifies APK, AAB, MSI, and portable ZIP. |
| `scripts/verify-release.ps1` | Re-verifies a release directory without rebuilding. |
| `scripts/measure-performance.ps1` | Measures startup, working set, idle CPU, and package sizes. |
| `scripts/build-native.ps1` | Builds and strips the native cores used by both packages. |
| `scripts/update-dependency-locks.ps1` | Regenerates the Gradle lockfiles, verification metadata, and Maven licence map. |
| `scripts/generate-maven-license-map.ps1` | Generates or verifies `gradle/maven-licenses.json` from cached Maven POMs. |

## Release gates

A release is publishable only when all of these are true:

1. `.\scripts\build.ps1 -WithDependencyScan` passes.
2. `.\scripts\verify-clean-checkout.ps1` passes.
3. `.\scripts\package-release.ps1 -Version <version>` succeeds with production
   signing configured.
4. `.\scripts\verify-release.ps1 -Directory .\dist\<version> -RequireSigned`
   passes.
5. The Windows MSI installs, upgrades from the previous version, launches, and
   uninstalls.
6. The Android APK installs on arm64 and x86_64 test targets; the AAB is accepted
   by the delivery channel.
7. The performance and compatibility reports are updated with current numbers.
8. The security release checklist has no open high-severity item.

Gates 5 and 6 are not satisfied for Android: no device is available and the
build host cannot run an accelerated emulator. The `0.1.0` preview was published
with that gap and with preview signing, under the approved scope in
[PREVIEW_SCOPE.md](PREVIEW_SCOPE.md); gate 5 was exercised on Windows 10 only.

`v0.1.0` is the first signed public package and is labelled as a preview. A
public launch stays blocked on a CA-issued Windows certificate, Android and
Windows 11 runtime evidence, an upgrade run, and real-user feedback. Current
status, owners, and evidence requirements are tracked in
[LAUNCH_READINESS.md](LAUNCH_READINESS.md); the narrative gaps are in
[KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) and
[../progress/STAGE_20.md](../progress/STAGE_20.md).

## Crash reporting

Ember 0.1.0 has no crash reporting, telemetry, analytics, advertising, or remote
logging. A crash reporter must not be added without a separate privacy design
that covers:

- explicit opt-in and a visible off switch,
- exactly what is collected and what is redacted,
- local preview before upload,
- retention and deletion,
- the identity and contact of the operator,
- behaviour when the network is unavailable,
- a build without the reporter for reproducible security builds.

Until that exists, crash evidence is collected by the user manually: the app
does not upload anything.
