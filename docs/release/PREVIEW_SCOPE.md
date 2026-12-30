# Ember 0.1.0 preview scope

**Status:** Approved by the project owner on 2026-12-09; published as `v0.1.0` on 2026-12-30
**Applies to:** the `v0.1.0` GitHub release and any rebuild of it
**Tracking:** [LAUNCH_READINESS.md](LAUNCH_READINESS.md) items L5-L8

Ember `0.1.0` is published as a **labelled preview**, not a finished public
launch. Users are the beta testers: there is no closed alpha or beta cohort, and
the first real-device and real-network reports will come from this release.

This document records the launch scope the owner approved and the claims the
release does and does not make. It is the written approval behind L8 and the
scope decision behind L5 and L6.

## 1. What the release claims

- The Rust core, the shared Compose UI, and the FFI boundary build, test, and
  package together on the pinned toolchain.
- Local identity creation, profile, import, library, publication, hosting,
  download with verification, and local Explore work on one machine.
- A signed two-node lookup and download loop works over loopback with two
  packaged nodes, including provider search fan-out and cancellation.
- The Windows MSI, portable image, Android APK, and AAB are signed with real
  key material held by the project, and their checksums, signatures, SBOM, and
  notice bundle verify. See
  [SIGNING_AND_REPRODUCIBILITY.md](SIGNING_AND_REPRODUCIBILITY.md).

## 2. What the release does not claim

- **No interoperability claim.** No independent client or operator has been
  tested. L5 is closed only as "limited preview without an interoperability
  claim", which is the path the gate allows.
- **No operator directory.** No public bootstrap, relay, or index directory is
  published, and the project does not endorse third-party operators. The policy
  in [INFRASTRUCTURE_DIRECTORY.md](../operations/INFRASTRUCTURE_DIRECTORY.md)
  stays unexercised until independent operators exist (L6 waived for the
  preview).
- **No production Windows trust.** The Windows artifacts carry a self-signed
  preview certificate. Windows shows an unknown-publisher warning and the MSI
  signature chain does not validate. Only a CA-issued Authenticode certificate
  changes that.
- **No Android runtime evidence.** No physical device was available and the
  build machine cannot run an accelerated emulator, so the APK is verified
  statically and not by use (L2 open).
- **No Windows 11 evidence.** Runtime checks were made on Windows 10 19045
  (L3 covers Windows 10 only; Windows 11 is untested).
- **No upgrade evidence.** `0.1.0` is the first package, so no earlier version
  exists to upgrade from.
- **No availability, anonymity, or moderation guarantees.** See
  [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) sections 1 and 4.

## 3. Support and disclosure

- Support is best-effort through the repository issue tracker. There is no SLA
  and no paid support tier; the maintenance plan in
  [POST_LAUNCH_MAINTENANCE.md](POST_LAUNCH_MAINTENANCE.md) describes the
  intended cadence and is a plan, not a commitment.
- Security reports follow [SECURITY.md](../../SECURITY.md) and
  [DISCLOSURE_AND_ADVISORIES.md](../security/DISCLOSURE_AND_ADVISORIES.md).
  There is no bug bounty.
- The project collects no telemetry and receives no crash reports. Diagnostics
  are whatever a user chooses to paste into an issue.

## 4. User data and exit

- The Windows installer is per user under `%LOCALAPPDATA%\Ember`; user data
  lives in `%LOCALAPPDATA%\Ember\data` and is not removed by uninstall.
- The Android key is persistent and must be reused for every later APK; losing
  it makes updates impossible for installed users. The Windows preview
  certificate can be replaced once a CA-issued certificate exists, at the cost
  of one more unknown-publisher transition.
- Published content is public by design and cannot be recalled network-wide.

## 5. What moves the preview to a public launch

1. Android runtime evidence on arm64 and x86_64 devices, including Doze,
   low-memory, battery, and poor-network runs (L2).
2. Windows 11 install, launch, upgrade, and uninstall evidence (L3).
3. An upgrade run from `0.1.0` to the next package (L3, L9).
4. A CA-issued Windows Authenticode certificate (L1).
5. Real-user feedback recorded from this preview (L7).
6. At least one independent client or operator result, or a continued explicit
   no-interoperability scope (L5), plus a published operator directory if the
   project starts endorsing operators (L6).

The owner accepts that `0.1.0` ships with items 1-6 open, because the preview
label, the known-limitations page, and the release notes state each gap.
