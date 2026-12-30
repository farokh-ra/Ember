# Signing, checksums, and reproducible builds

**Applies to:** Ember 0.1.0 release artifacts

## 1. Artifacts

`scripts/package-release.ps1` produces one directory per version:

| File | Kind | Signature |
|---|---|---|
| `Ember-<version>-android.apk` | Android package | APK Signature Scheme v2 (and JAR signing when enabled by the signer) |
| `Ember-<version>-android.aab` | Android App Bundle | JAR signature |
| `Ember-<version>-windows.msi` | Per-user Windows installer | Authenticode |
| `Ember-<version>-windows-portable.zip` | Portable application image | No container signature; `Ember.exe` inside is Authenticode signed |
| `SHA256SUMS` | Checksums | Plain text |
| `release-manifest.json` | Build metadata and per-artifact digests | Plain JSON |

`verify-release.ps1` re-hashes every artifact, compares the manifest with
`SHA256SUMS`, verifies the APK and AAB signatures, checks the MSI signer is
present, and confirms that the APK and portable ZIP contain the native core.

## 2. Android signing

Release signing reads Gradle properties, environment variables, or an untracked
`signing.properties` file at the repository root. The environment variables are:

| Variable | Meaning |
|---|---|
| `EMBER_ANDROID_KEYSTORE` | Absolute path to the JKS/PKCS12 keystore |
| `EMBER_ANDROID_STORE_PASSWORD` | Keystore password |
| `EMBER_ANDROID_KEY_ALIAS` | Key alias |
| `EMBER_ANDROID_KEY_PASSWORD` | Key password |

The matching Gradle properties are `emberKeystore`, `emberStorePassword`,
`emberKeyAlias`, and `emberKeyPassword`. A Gradle property takes precedence over
the environment, which takes precedence over the file.

If they are absent, `assembleRelease` still produces an unsigned APK for local
inspection. `package-release.ps1` refuses to build a release without them unless
`-AllowUnsigned` is passed for a dry run.

The debug key is never a release key. The keystore, passwords, and
`signing.properties` are gitignored and must not be attached to a release.

## 3. Windows signing

The script accepts either:

- `EMBER_WINDOWS_PFX` and `EMBER_WINDOWS_PFX_PASSWORD` with `signtool.exe` on
  `PATH`, or
- `EMBER_WINDOWS_CERT_THUMBPRINT` pointing at a code-signing certificate already
  imported into `Cert:\CurrentUser\My` or `Cert:\LocalMachine\My`.

`EMBER_TIMESTAMP_URL` is optional. When set, the signature is timestamped; the
release workflow defaults to `http://timestamp.digicert.com`.

The MSI is signed after jpackage produces it. The executable inside the app image
is signed before the portable ZIP is created, so the ZIP payload is signed even
though the ZIP container is not.

## 4. Preview signing for `0.1.0`

The `0.1.0` artifacts are signed with project key material generated on
2026-12-09. The keys live outside the repository and the release workflow
mounts them from repository secrets; no key, password, or PFX is committed.

Android:

| Item | Value |
|---|---|
| Keystore | PKCS#12, 4096-bit RSA, alias `ember` |
| Certificate | `CN=Ember Release, O=Ember`, SHA-384 with RSA, valid 2026-12-09 to 2054-04-26 |
| Keystore SHA-256 | `E80655C88BA7209708AC71E2BE3934BCAD2805C1AA5118C655D96F5C666F7993` |
| Certificate SHA-256 | `80:87:27:21:C4:1B:30:77:FD:39:6D:C3:04:94:A6:EC:0D:AC:DE:09:AF:65:83:0F:BB:89:DB:A2:08:08:93:30` |

The keystore must be reused for every later APK; losing it makes updates
impossible for installed users. It is backed up outside the repository, with the
passwords stored separately from the backup.

Windows:

| Item | Value |
|---|---|
| Certificate | `CN=Ember Preview (self-signed), O=Ember`, valid 2026-12-09 to 2028-12-09 |
| Thumbprint | `DFB766792C58DD693E701418A7ED7447F96BC560` |
| Purpose | Code signing extended key usage, private key present in the PFX |

What the set proves:

- The Android build consumes an external keystore and produces a v2-signed APK
  and a signed AAB.
- The Windows build signs `Ember.exe` and the MSI, and the signer certificate is
  present on both.
- `verify-release.ps1 -RequireSigned` detects a missing or invalid signature and
  passes on the real artifact set.

What it does not prove:

- Public trust. The Windows certificate is self-signed, so
  `Get-AuthenticodeSignature` reports `UnknownError` and Windows shows an
  unknown-publisher prompt. The Android certificate is also self-signed; nothing
  in the release claims it is a verified identity.
- Key custody, hardware-token use, or certificate revocation procedures. Both
  keys are files on one machine, not in an HSM.
- That the same key will sign the next release on another machine unless the
  backup is restored.

A public launch must be signed with organization-owned certificates in the
release environment. See [SECURITY_RELEASE_CHECKLIST.md](../security/SECURITY_RELEASE_CHECKLIST.md).

## 5. Verification commands

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
. .\scripts\dev-env.ps1
.\scripts\verify-release.ps1 -Directory .\dist\0.1.0 -RequireSigned
```

Individual checks:

```powershell
# APK
& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs `
    .\dist\0.1.0\Ember-0.1.0-android.apk

# AAB
& "$env:JAVA_HOME\bin\jarsigner.exe" -verify .\dist\0.1.0\Ember-0.1.0-android.aab

# MSI
Get-AuthenticodeSignature .\dist\0.1.0\Ember-0.1.0-windows.msi

# Checksums
$manifest = Get-Content .\dist\0.1.0\release-manifest.json -Raw | ConvertFrom-Json
$manifest.artifacts | ForEach-Object {
    $path = Join-Path .\dist\0.1.0 $_.name
    "$($_.sha256)  $((Get-FileHash $path -Algorithm SHA256).Hash.ToLowerInvariant())  $($_.name)"
}
```

`jarsigner` exits non-zero for a self-signed certificate even when the JAR is
verified. Read its `jar verified` line and the warnings; the verification script
does exactly that and records the trust gap instead of hiding it.

## 6. WiX

jpackage needs WiX 3 to produce an MSI. `scripts/fetch-wix.ps1` downloads the
pinned archive and refuses a hash mismatch:

| Item | Value |
|---|---|
| Version | 3.14.1.8722 |
| Archive | `wix314-binaries.zip` |
| SHA-256 | `6AC824E1642D6F7277D0ED7EA09411A508F6116BA6FAE0AA5F2C7DAA2FF43D31` |
| Location | `NeededToolsHere/wix314` (gitignored) |

WiX is a build-only dependency and is not distributed.

## 7. Reproducibility

What is fixed:

- Rust toolchain, Gradle wrapper, JDK, Android SDK/build tools/NDK, and WiX are
  pinned.
- Release Rust builds use `cargo build --locked`; `Cargo.lock` is committed.
- Gradle dependency locking is enabled for every project, and SHA-256
  verification metadata covers the resolved Maven graph. Lockfiles and
  `gradle/verification-metadata.xml` are committed.
- A deterministic CycloneDX 1.5 SBOM and a generated third-party notice bundle
  are produced by `scripts/generate_sbom.py` and included in the release
  directory. See [SBOM_AND_NOTICES.md](SBOM_AND_NOTICES.md).
- `release-manifest.json` records the source commit, branch, toolchain versions,
  build time, platform, artifact sizes, SHA-256 digests, and supply-chain flags.
- The artifact set and checksums are generated by one script, so the manifest
  always describes the bytes that were produced.

Known limits:

- Verification metadata was first generated on Windows; CI later resolved
  Linux-only artifacts and those checksums were added. CI now verifies the
  metadata on Windows and Linux for its own task set. A runner that resolves a
  different artifact still fails closed instead of silently accepting it;
  regenerate the metadata on that platform when the artifact set changes.
- Gradle locking pins module versions, not every artifact byte. Verification
  metadata supplies artifact checksums, but it is not a hermetic build.
- jpackage output can vary with the build JDK patch, locale, and runner image.
  Builds are reproducible in inputs and content policy, not guaranteed
  bit-identical.
- The SBOM describes the build graph from lock data, including build and test
  dependencies. It is not only the runtime closure.
- The notice bundle is best-effort. Some build-only archives contain no licence
  file; the generator reports the count. The `0.1.0` preview ships the reviewed
  bundle, and later releases must reproduce it with no unexplained component.
- Windows builds on different hosts may embed different timestamps.

Release artifacts are **verifiable** in inputs, checksums, and signatures. They
are not claimed **reproducible** in the bit-identical sense.

## 8. Release workflow

[`.github/workflows/release.yml`](../../.github/workflows/release.yml) runs on a
`v*` tag or manual dispatch. It:

1. Installs JDK 21, Android SDK packages, the NDK, Rust with Android targets, and
   Gradle.
2. Restores the Android keystore and Windows PFX from repository secrets.
3. Downloads WiX with hash verification.
4. Runs `package-release.ps1`, which builds, signs, checksums, manifests, and
   verifies.
5. Uploads the release directory and, for a tag, creates a GitHub release.

Required secrets:

| Secret | Required |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Yes |
| `ANDROID_STORE_PASSWORD` | Yes |
| `ANDROID_KEY_ALIAS` | Yes |
| `ANDROID_KEY_PASSWORD` | Yes |
| `WINDOWS_PFX_BASE64` | Yes |
| `WINDOWS_PFX_PASSWORD` | Yes |

Optional repository variable: `EMBER_TIMESTAMP_URL`.

The workflow fails closed when a signing secret is absent.

All six secrets are configured. The first full signed run was `48331772308` on
2026-12-09; it produced the `0.1.0` artifact set as workflow artifacts, and
`verify-release.ps1 -RequireSigned` passed on the downloaded files. The tag
triggered run [`52737482513`](https://github.com/farokh-ra/Ember/actions/runs/52737482513),
which rebuilt and published the preview at
<https://github.com/farokh-ra/Ember/releases/tag/v0.1.0> from the release
notes. Its detached-tag checkout initially hit a packaging bug that skipped
`release-manifest.json`; `package-release.ps1` now fails closed and records the
tag name, and the manifest for the published bytes was attached and re-verified.
The Windows signature is present but its chain is untrusted, which is the
preview-signing limit described in section 4.
