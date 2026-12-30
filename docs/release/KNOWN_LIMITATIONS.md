# Known Limitations

**Status:** Applies to the `0.1.0` public preview
**Applies to:** Ember `0.1.x`
**Last updated:** 2026-12-30

Ember `0.1.0` is published as a labelled preview, and its users are the beta
testers. This document lists product limits and missing release evidence so
users, reviewers, and operators can judge the project without relying on
marketing claims. The approved scope, and what the preview does not claim, is in
[PREVIEW_SCOPE.md](PREVIEW_SCOPE.md).

## 1. Product limits

- **Public by design.** Published files and metadata are public. Ember does not
  provide private-file sharing, private groups, or access control after
  publication.
- **No global deletion.** A tombstone withdraws the uploader's record. It does
  not delete copies held by other peers, and the original signed record remains
  valid.
- **No anonymity claim.** Peer IDs, network addresses, timing, and content
  interests may be observable to other participants and to a local network
  observer.
- **Local moderation only.** Blocking and abuse reports stay on the device. A
  blocked peer can return under a new identity.
- **No central account or recovery service.** Losing the identity key is
  permanent unless the user has an encrypted backup. v1 has no automatic key
  rotation or central revocation.
- **No guaranteed availability.** A publisher can stop serving at any time.
  Replication is voluntary and never automatic.
- **No central search.** Distributed search is partial. Index providers are
  optional peers, not authorities, and search never claims complete network
  coverage.
- **Extension-based safety classification.** File-safety notices are advisory,
  not malware detection. Downloaded files are never executed automatically;
  previews are delegated.
- **No telemetry or crash reporting.** The project has no remote visibility into
  crashes or failures. Diagnostics are local unless a user chooses to share
  them.
- **UI integration status.** The Kotlin screens are wired to the Rust core for
  lifecycle, identity, library, publish, Explore, downloads, hosting, search,
  network status, and the two-node lookup/download loop. Demo data, sample
  records, preview controls, and placeholder settings are removed; unavailable
  features are shown as unavailable. Explore remains local-only, index providers
  are optional, and real-device and real-network evidence is still missing.
- **English-only UI.** Locale-aware formatting and translated resources are not
  complete.
- **No private transfer mode.** All published content is intended to be
  discoverable by peers.

## 2. Platform and runtime evidence gaps

| Area | Status |
|---|---|
| Windows 10 runtime | Exercised on Windows 10 19045: MSI install, launch, close, uninstall, and the portable image |
| Windows 11 runtime | Not exercised |
| Windows installer upgrade | Not exercised; `0.1.0` is the first package |
| Android runtime networking | Not exercised: no physical device, and the build host cannot run an accelerated emulator |
| Android low-memory and battery behavior | Not measured |
| Android Doze and sleep/wake | Not measured |
| Poor Wi-Fi, mobile, IPv6, and network changes | Not measured |
| Screen readers, 200% text, localization | Not fully exercised |
| Long-running soak on Android | Not measured |
| Android APK install and upgrade | Built and signature-verified; not installed on a device |

Windows 10 evidence is real but narrow. It does not prove Windows 11 behaviour,
upgrades, global-network behaviour, difficult NAT combinations, or mobile
reliability.

## 3. Release and supply-chain gaps

- Android artifacts are signed with the project's persistent upload key, which
  must be reused for every update; losing it blocks upgrades for installed users.
  Windows artifacts are signed with a self-signed preview certificate, so Windows
  reports an unknown publisher and the signature chain does not validate. Only a
  CA-issued Authenticode certificate provides public trust.
- Gradle dependency locking and SHA-256 verification metadata are enabled and
  committed. The metadata was first generated on Windows and then extended with
  the Linux-only artifacts that CI resolved; CI verifies it on both platforms for
  its task set. A runner that resolves a different artifact still fails closed
  until the metadata is regenerated there.
- A CycloneDX SBOM and a generated third-party notice bundle ship with `0.1.0`.
  The bundle was reviewed for the Kotlin 2.5.0 graph and accepted; the three
  parent-only POMs without a licence stay listed in
  [SBOM_REVIEW.md](SBOM_REVIEW.md). Maven licences come from
  `gradle/maven-licenses.json`.
- The bundled JDK licence and source-availability files are collected from
  `JAVA_HOME/legal`; this has not been reviewed by counsel.
- Reproducibility is claimed for inputs and checksums, not bit-identical output.
- No independent security review has been commissioned.
- No closed alpha or beta was run. Public users of the preview are the first
  testers, and no real-user run has been recorded yet.
- The Windows MSI does not offer an uninstall keep/remove choice for user data.
  Uninstall removes the install directory and leaves `%LOCALAPPDATA%\Ember\data`
  in place.
- `0.1.0` is the first signed public package. It has no earlier version to
  upgrade from, so upgrade behaviour is untested until the next release.

These are gaps for a public launch, not cosmetic issues.

## 4. Network and interoperability gaps

- No independent client implementation has been tested.
- No independent bootstrap, relay, or index operator has been verified.
- No public infrastructure directory is published.
- No real-network discovery, transfer, or replication evidence exists outside
  loopback.
- Sybil resistance is partial. Many colluding peers can influence which records
  are reachable.
- DHT records are in-memory hints. A restart loses the local store; records are
  rebuilt by republication and lookup.
- There is no automatic global bootstrap-list update service.
- UPnP and NAT-PMP port mapping are not enabled.
- A relay is a bounded control path, not a file-transfer transport of last
  resort.

## 5. Privacy and operations gaps

- There is no per-report deletion control. Reports are local and capped, but
  removing one requires clearing the local store.
- No network-health reporting exists. A future opt-in design is documented but
  not implemented.
- No public moderation log or transparency report exists.
- No public governance body or named maintainer list exists.
- No public security advisory process has been exercised.
- No operator support commitment or service-level agreement exists.

## 6. What is not claimed

Ember does not claim:

- that it is anonymous, untraceable, or immune to network observation;
- that publishing is reversible network-wide;
- that search covers the whole network;
- that a local block removes content;
- that file-safety notices detect malware;
- that the preview-signed Windows artifacts are publicly trusted;
- that the network is globally available or independently operated;
- that the protocol is independently implemented;
- that the product is ready for public launch.

## 7. Launch blockers

Item-by-item status, owners, and required evidence are tracked in
[LAUNCH_READINESS.md](LAUNCH_READINESS.md). Publishing the `0.1.0` preview did not
close the public launch gate; the preview is public and labelled, and the gate
stays closed until:

1. Windows artifacts are signed with a CA-issued Authenticode certificate;
2. Android runtime, device, and difficult-network evidence is collected;
3. Windows 11 install, launch, upgrade, and uninstall evidence is collected;
4. the security release checklist has no open high-severity item;
5. real-user feedback from the preview is recorded with the failures and fixes;
6. at least one independent client or operator interoperability result exists;
7. a public infrastructure directory is published if the project endorses
   operators;
8. the project owner re-approves the public launch scope.

Items 1-7 are evidence or engineering gaps. Item 8 is a decision that cannot be
made by a coding agent.

## 8. References

- [Stage 20 evidence](../progress/STAGE_20.md)
- [Compatibility matrix](COMPATIBILITY_MATRIX.md)
- [Signing and reproducibility](SIGNING_AND_REPRODUCIBILITY.md)
- [Performance report](PERFORMANCE_REPORT.md)
- [Release notes 0.1.0](RELEASE_NOTES_0.1.0.md)
- [Security checklist](../security/SECURITY_RELEASE_CHECKLIST.md)
