# Ember 0.1.0 release notes

**Release date:** 2026-12-30 (public preview)
**Version:** 0.1.0 (`versionCode` 100)
**Protocol:** v1 (identify `0.1.0-stage-12`)
**Database schema:** 11
**Status:** Public preview. Users are the beta testers. Android runtime evidence,
Windows 11 evidence, upgrade evidence, and public Windows trust remain open; the
approved scope is in [PREVIEW_SCOPE.md](PREVIEW_SCOPE.md) and the gaps are in
[Known Limitations](KNOWN_LIMITATIONS.md).

## What Ember is

Ember is a decentralized application for discovering people and publicly shared
files. It uses a Rust core for identity, signed records, storage, discovery,
transfer, search, and security policy, with a shared Compose UI for Android and
Windows. There is no account server, central index, or mandatory relay.

## What is included

- Local Ed25519 identities with Bech32m `nx1...` IDs, encrypted key storage, and
  passphrase-encrypted backup.
- Signed profiles and file publications with revisions and tombstones.
- SQLite schema 11 with crash reconciliation, corrupt-file quarantine, download
  state, and local moderation tables.
- Kademlia discovery, signed provider records, QUIC and TCP/Noise connections,
  relay fallback, and hole punching.
- Verified chunked transfer with up to four sources, resume, failover, and
  corrupt-source quarantine.
- Hosting, local and distributed search, and multi-peer resilience.
- Local peer blocking, local abuse reports, advisory file-safety notices, and
  delegated previews. Downloaded files are never executed.
- A shared Compose UI wired to the local core for identity, profile, import,
  library, publishing, hosting, downloads, Explore, search, and network status,
  with demo data and preview controls removed.
- Per-user Windows MSI and portable ZIP.
- Signed Android APK and AAB build pipeline.

## Artifacts

| Artifact | Purpose |
|---|---|
| `Ember-0.1.0-windows.msi` | Per-user Windows installer |
| `Ember-0.1.0-windows-portable.zip` | No-install Windows package |
| `Ember-0.1.0-android.apk` | Direct Android install |
| `Ember-0.1.0-android.aab` | Store delivery |
| `SHA256SUMS` | SHA-256 checksums |
| `release-manifest.json` | Commit, toolchain, sizes, digests, and signing state |

## Windows install

1. Verify the MSI checksum against `SHA256SUMS`.
2. Close any running Ember instance.
3. Open `Ember-0.1.0-windows.msi`.
4. The app installs per user under `%LOCALAPPDATA%\Ember`; no administrator
   rights are required.
5. Start Ember from the Start menu or the install directory.

Requirements: Windows 10 or 11 x64. Java is bundled; do not install a JDK.

To use the portable package, extract the ZIP and run `Ember.exe`. It does not
register an uninstaller or Start menu entry.

## Android install

1. Verify the APK checksum.
2. Allow installation from the file manager or browser used to download it.
3. Open the APK and install.
4. Android 9 (API 28) or later on arm64-v8a or x86_64 is required.

AAB installation is not a user action; the bundle is for store delivery.

## Upgrade

Install the newer MSI or APK over the existing version. Do not change the Windows
upgrade UUID or the Android signing key. See
[UPDATE_AND_ROLLBACK.md](UPDATE_AND_ROLLBACK.md).

## Known limits

- This is a preview, not a finished public launch. The network has no independent
  operators, no interoperability has been tested, and no infrastructure directory
  is published. Peers are whoever runs the app.
- Android runtime behaviour, battery use, and low-memory performance were not
  measured. The APK is signed and statically verified but has not been run on a
  device.
- No real poor-network, mobile, IPv6, or network-change testing was performed.
- No independent security review has been completed.
- The Windows installer is per user. Uninstall removes the install directory and
  leaves `%LOCALAPPDATA%\Ember\data` in place; there is no keep/remove prompt.
- `0.1.0` is the first package, so upgrading from an earlier version is untested.
- Crash reporting and telemetry are not included. There is no automatic upload of
  crash data or diagnostics.
- Windows artifacts are signed with a self-signed preview certificate. Windows
  shows an unknown-publisher prompt, and checksums plus signature verification are
  the only integrity checks you can rely on. Android artifacts use the project's
  persistent upload key and must keep using it for future updates.
- Windows 11 and Android devices were not available for runtime testing. Windows
  runtime checks were made on Windows 10 19045 only.
- The release ships a CycloneDX SBOM and a third-party notice bundle. The bundle
  was reviewed for the shipped dependency graph but not by counsel. The Windows
  application includes `LICENSE.md` and the notice summary.

## Fixed in this build

- The demo catalog, preview-state controls, sample-data screens, and placeholder
  storage/bandwidth settings were removed from the shipped application. Every
  screen now uses the local core or an honest unavailable state.
- Closing the Windows window now exits the process. Earlier builds could leave
  Ember running with no window because the AWT toolkit shutdown hook hung; the
  close path now stops the core with a bounded wait and then halts the JVM.

## Verification

```powershell
.\scripts\verify-release.ps1 -Directory .\dist\0.1.0 -RequireSigned
```

The script checks artifact sizes and digests, `SHA256SUMS`, APK and AAB
signatures, MSI signer presence, native-core payloads, the CycloneDX SBOM, and
the third-party notice bundle.
