# SBOM and Third-Party Notice Review (L4)

**Status:** Reviewed on 2026-12-09 against the Kotlin 2.5.0 graph and approved
with notes. The owner accepted the result in PR #53, merged as `da3eea0` on
2026-12-09. The sign-off record is in section 5.
**Applies to:** Ember `0.1.x` release candidates
**Last updated:** 2026-12-09
**Gate item:** L4 in [LAUNCH_READINESS.md](LAUNCH_READINESS.md)

This is the working checklist for launch gate L4. The reviewer confirms that no
component in the SBOM or notice bundle is unexplained. It is not a legal opinion,
and a green review does not replace the signing, runtime, or interoperability
evidence in the other gate items.

## 1. Provenance

Every component in the SBOM is derived from committed lock data:

| Input | Supplies |
|---|---|
| `Cargo.lock` | 382 third-party Rust crates |
| `gradle/verification-metadata.xml` | 736 Maven components |
| `gradle/maven-licenses.json` | Maven licence names |

The pins that produced the current graph are Gradle 9.9.3, Kotlin 2.5.0, Compose
Multiplatform 1.13.0, Compose Material3 1.13.0, and AGP 9.5.3, with compile SDK
37.1. The graph was refreshed for those pins in `358819c` (PR #52).

CI job `supply-chain` ("SBOM and dependency locks") regenerates the SBOM on every
push and pull request and uploads it as the `ember-sbom` artifact
(`ember-0.1.0.cdx.json`). CI does not generate the notice bundle: that needs the
Cargo registry and a warm Gradle cache, so it is produced by
`scripts/package-release.ps1` or the release workflow.

## 2. Expected state for `main`

Recomputed on 2026-12-09 from the committed lock data at `a2cae6d`, using the
same rules as `scripts/generate_sbom.py`. The CI artifact from run `47872330348`
matches every value below: 748,912 bytes and 1,118 components. A fresh local
generation was byte-identical to the CI artifact after normalising Windows CRLF
line endings to LF.

| Quantity | Expected | Derivation |
|---|---|---|
| SBOM components | 1,118 | 382 Cargo + 736 Maven |
| Rust third-party components | 382 | `Cargo.lock`: 394 packages minus 12 workspace crates |
| Workspace crates represented by the Ember application component | 12 | no `source` entry in `Cargo.lock` |
| Maven components | 736 | unique `group:name:version` in `verification-metadata.xml` |
| Maven components with a licence | 733 | 730 match a map key; 3 plugin markers use the generator allowlist |
| Maven components without a licence | 3 | `org.sonatype.oss:oss-parent` 5, 7, and 9 |
| Maven test-only components (`scope: excluded`) | 18 | JUnit, OpenTest4J, API Guardian, Mockito, Turbine |
| Maven components without a version | 0 | every component node carries `group`, `name`, and `version` |

The three unlicensed components are parent-only POMs. They are not distributed
and carry no code.

Note on the "seven unresolved" count in `gradle/maven-licenses.json`: the map
tool records 7 unresolved `group:name@version` entries — the three `oss-parent`
POMs, three Gradle plugin markers, and
`com.google.guava:listenablefuture@9999.0-empty-to-avoid-conflict-with-guava`.
The SBOM generator resolves the placeholder from the map's other
`listenablefuture` entry and the three plugin markers from its Apache-2.0 group
allowlist, so the SBOM reports 3 gaps, not 7.

If the artifact's counts differ from this table, the lock data changed after the
review table was written. Regenerate and update the table in the same change;
do not "fix" the artifact by hand.

## 3. Shipped runtime check

The SBOM describes the whole build graph, including build and test tooling, so a
licence expression in the SBOM is not proof that the component ships. To bound
that, the reviewer checks the shipped Maven runtime set: the union of
`runtimeClasspath`, `jvmRuntimeClasspath`, `jvmMainRuntimeClasspath`,
`releaseRuntimeClasspath`, and `androidRuntimeClasspath` across the project
lockfiles.

At `a2cae6d` that set contains 214 Maven components, and every one resolves to
Apache-2.0 under the committed map (including Skiko and JNA under its Apache-2.0
option). The reviewed artifact reproduces that set exactly: all 214 components
carry a declared licence, all are Apache-2.0, and none is unlicensed.

The following components appear only in build and development configurations,
not in the shipped runtime set:

| Component | Licence expression | Configuration |
|---|---|---|
| Ktor 3.4.3, MCP Kotlin SDK 0.13.0 | Apache-2.0, MIT | `composeHotReloadMcp` |
| logback 1.3.16 | EPL-1.0 OR LGPL-2.1-only | Gradle plugin and build tooling |
| Bouncy Castle 1.80.2 | Bouncy Castle Licence | `androidLintTool` |
| trove4j 1.0.20200330 | LGPL-2.1-only | `detekt` |
| jdom2 2.0.6, juniversalchardet 1.0.3, xz 1.9 | Apache-style, MPL-1.1, public domain | Gradle plugin and tool resolution |

The policy summary in
[DEPENDENCY_LICENSE_INVENTORY.md](../architecture/DEPENDENCY_LICENSE_INVENTORY.md)
does not name EPL-1.0, the Bouncy Castle Licence, MPL-1.1, or the jdom2
Apache-style notice. That is acceptable
for build-only tools, which are not distributed, but the reviewer must confirm
the classification above still holds before closing L4. A dependency change that
moves one of these onto a runtime classpath is a policy question, not a
formatting detail.

Rust licences are enforced separately by `cargo deny check` in CI. The reviewer
confirms that every `pkg:cargo/` component in the artifact carries a licence
expression, as all 382 did in the previous artifact.

## 4. Procedure

### Step 1: obtain and hash the artifact

Use the `ember-sbom` artifact from the latest green `main` CI run, or from the
release-candidate build. Record the run ID or URL, the file size, and:

```powershell
Get-FileHash .\ember-0.1.0.cdx.json -Algorithm SHA256
```

### Step 2: structural checks

```powershell
$sbom = Get-Content -Raw .\ember-0.1.0.cdx.json | ConvertFrom-Json
$props = @{}
$sbom.metadata.properties | ForEach-Object { $props[$_.name] = $_.value }
"components={0} rust={1} maven={2} maven-without-licence={3} maven-without-version={4}" -f $sbom.components.Count, $props['ember:rust-components'], $props['ember:maven-components'], $props['ember:maven-components-without-license'], $props['ember:maven-components-without-version']
"duplicate bom-refs={0}" -f (@($sbom.components | Group-Object bom-ref | Where-Object Count -gt 1).Count)
"components missing required fields={0}" -f (@($sbom.components | Where-Object { -not $_.type -or -not $_.name -or -not $_.version -or -not $_.'bom-ref' -or -not $_.purl }).Count)
"non-pkg purls={0}" -f (@($sbom.components | Where-Object { -not $_.purl.StartsWith('pkg:') }).Count)
```

Pass criteria:

- `bomFormat` is `CycloneDX` and `specVersion` is `1.5`;
- printed counts equal the table in section 2;
- zero duplicate `bom-ref` values and zero non-`pkg:` purls;
- every component has `type`, `name`, `version`, `bom-ref`, and `purl`.

### Step 3: licence coverage

```powershell
$sbom.components | Where-Object { -not $_.licenses } |
  ForEach-Object { "{0}:{1}@{2}" -f $_.group, $_.name, $_.version }
```

The output must be exactly the three `org.sonatype.oss:oss-parent` entries at
versions 5, 7, and 9. Any other unlicensed component is unexplained until the
reviewer records a reason.

### Step 4: spot-check runtime licences

Check the shipped groups named in section 3 against the SBOM: AndroidX, Compose,
Skiko, Kotlin, coroutines, JNA, and the Android release runtime. Confirm each
carries a declared licence and that the JNA entry records the Apache-2.0
selection.

### Step 5: traceability

Every `pkg:cargo/` entry must be in `Cargo.lock`, and every `pkg:maven/` entry in
`gradle/verification-metadata.xml`. The generator derives components from only
those two files, so a count match plus the duplicate check in step 2 is
sufficient evidence: a component that is not in the locks cannot appear unless
the generator changed.

### Step 6: notice bundle

Generate the bundle on a machine with Python, Rust, and a warm Gradle cache, or
take it from the release-candidate build. The release script wraps this same
output in a ZIP, so the directory is the reviewable form:

```powershell
python .\scripts\generate_sbom.py --version 0.1.0 `
  --sbom .\dist\review\ember-0.1.0.cdx.json `
  --notices-dir .\dist\review\notices
```

Then inspect the notice directory (or `Ember-<version>-third-party-notices.zip`
from the release build):

- `THIRD_PARTY_NOTICES.md` exists and its summary counts match the SBOM;
- `license-files.json` and `sbom.cdx.json` exist;
- every shipped runtime component from section 3 has a stored licence text, or
  a declared licence that the reviewer accepts;
- the reported "no licence file found" counts contain only build-only archives,
  or each exception is explained.

Bundle generation is best effort. A missing text for a build-only archive is
acceptable; a missing text for a distributed runtime component is not.

### Step 7: record the decision

Fill the sign-off table in section 5. L4 closes only when both the SBOM and the
notice bundle are reviewed and the owner accepts the result.

## 5. Sign-off record

| Date | Reviewer | Artifact | Source | SHA-256 | Decision | Notes |
|---|---|---|---|---|---|---|
| 2026-12-09 | OpenCode (AI-assisted automated review) | `ember-0.1.0.cdx.json` (748,912 bytes) and the locally generated notice bundle | CI run [`47872330348`](https://github.com/farokh-ra/Ember/actions/runs/47872330348), commit `a2cae6d`; bundle generated from the committed locks | `661d7c2e65a6799c7db91e06b8303ceabbdf593a1f4477561ad79d07f63e2947` | approved with notes | SBOM and notice bundle reviewed; 394 build-only Maven gaps, 65 Apache-2.0 runtime gaps, and 46 Rust gaps accepted with reasons in 5.1. Owner acceptance recorded by merging PR #53 (`da3eea0`) on 2026-12-09. |

Allowed decisions: approved, approved with notes, rejected. A rejection names
the unexplained component and the evidence required to clear it. The reviewer
named here is the automated review pass, not a person; the project owner accepts
the result by merging the pull request that contains this record.

### 5.1 Notice bundle result (2026-12-09)

The bundle was generated locally from the committed locks with Python 3.11.9,
Rust 1.99.1, JDK 21.0.13.1, and a Gradle cache populated from
`gradle/verification-metadata.xml`. Every downloaded JAR and AAR matched its
recorded SHA-256. `THIRD_PARTY_NOTICES.md`, `license-files.json`, and
`sbom.cdx.json` are present. The bundled SBOM is byte-identical to the CI
artifact after normalising line endings.

The summary matches the SBOM: 382 Rust components, 736 Maven components, 3 Maven
components without a declared licence, and 316 unique licence and notice texts.
The JDK legal tree contributes 243 files, whose contents are deduplicated into
that same store. 46 Rust and 459 Maven components have no stored text.

- 394 of the 459 Maven gaps are build, test, or Gradle-plugin artifacts that do
  not appear on a shipped runtime classpath.
- 65 are shipped runtime components. Their AAR or JAR archives do not embed a
  separate licence file; all 65 declare Apache-2.0, and the Apache-2.0 text is
  already stored in the bundle. Accepted.
- The 46 Rust gaps are published crates that declare MIT and/or Apache-2.0 but
  omit a licence file from the crate package. Those declared licences are on the
  cargo-deny allowlist that CI enforces with `cargo deny check`. Accepted.
- The 3 Maven components without a declared licence are the
  `org.sonatype.oss:oss-parent` 5, 7, and 9 parent-only POMs, which are not
  distributed.

The release bundle must keep these exception counts visible. A signed release
that changes the lock data is a new review.

## 6. Review history

| Date | Result |
|---|---|
| 2026-12-07 | CI run `47707111205`, artifact `ember-0.1.0.cdx.json`, 763,840 bytes, 1,166 components (382 Cargo, 784 Maven). Structure and duplicate checks passed; finding F1 (Maven licence coverage) was closed by the committed licence map. Superseded by `358819c`, which changed the Maven graph to 736 components. |
| 2026-12-09 | CI run `47872330348`, artifact `ember-0.1.0.cdx.json`, 748,912 bytes, SHA-256 `661d7c2e65a6799c7db91e06b8303ceabbdf593a1f4477561ad79d07f63e2947`, 1,118 components (382 Cargo, 736 Maven, 3 unlicensed parent POMs). Structure, duplicate, licence-coverage, traceability, runtime spot-check, and notice-bundle checks passed; approved with notes. The notice bundle contains 316 unique texts and records 46 Rust and 459 Maven components without a stored text; all exceptions are classified in 5.1. The owner accepted the result in PR #53, merged as `da3eea0` on 2026-12-09. |

## 7. Non-claims

- The SBOM describes the build graph, not the runtime closure. Section 3 narrows
  the shipped Maven set; it is not an exhaustive runtime analysis.
- The SBOM is not signed and carries no in-toto or SLSA provenance.
- Licence names come from upstream POMs and crate metadata. They are not a legal
  review of obligations such as notice placement or source availability.
- The notice bundle is generated best effort; missing texts are reported, not
  silently dropped.
- A green CI run proves the artifact generates from the committed locks. It is
  not runtime, device, or interoperability evidence.

## 8. References

- [Launch readiness](LAUNCH_READINESS.md)
- [SBOM, locks, and notices](SBOM_AND_NOTICES.md)
- [Dependency and licence inventory](../architecture/DEPENDENCY_LICENSE_INVENTORY.md)
- [ADR-0009: build, packaging, and dependency policy](../decisions/ADR-0009-build-packaging-dependency-policy.md)
- [Signing and reproducibility](SIGNING_AND_REPRODUCIBILITY.md)
- [Known limitations](KNOWN_LIMITATIONS.md)
