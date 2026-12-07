#Requires -Version 5.1
<#
.SYNOPSIS
    Generates or verifies the committed Maven licence map for the SBOM.

.DESCRIPTION
    The CycloneDX generator reads gradle/verification-metadata.xml, which records
    artifact coordinates and checksums but no licences. This script reads the
    cached POM for each component, follows the Maven parent chain when a child
    POM omits <licenses>, and writes a deterministic map at
    gradle/maven-licenses.json. scripts/generate_sbom.py reads that map, so the
    SBOM job stays offline and reproducible instead of depending on a warm
    Gradle cache in CI.

    With -Verify the script resolves what the local cache provides and fails when
    a resolved component disagrees with the committed map. It does not fail for
    components the local cache does not contain, so a Linux CI runner can check
    the map after its Android build without reproducing a Windows-only cache.
    A Gradle plugin marker that the local cache holds but the map omits is
    reported and ignored, because plugin markers are build tooling and their
    resolution differs between platforms; any other unmapped component fails.

.PARAMETER Verify
    Compare resolved licences with the committed map instead of writing it.

.PARAMETER GradleUserHome
    Overrides the Gradle user home used to locate the module cache.

.EXAMPLE
    .\scripts\generate-maven-license-map.ps1

.EXAMPLE
    .\scripts\generate-maven-license-map.ps1 -Verify
#>
[CmdletBinding()]
param(
    [switch]$Verify,
    [string]$GradleUserHome
)

$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$MetadataPath = Join-Path $RepoRoot "gradle/verification-metadata.xml"
$OutputPath = Join-Path $RepoRoot "gradle/maven-licenses.json"

function Find-ModuleCache {
    $homes = @()
    if ($GradleUserHome) {
        $homes += $GradleUserHome
    }
    if ($env:GRADLE_USER_HOME) {
        $homes += $env:GRADLE_USER_HOME
    }
    if ($HOME) {
        $homes += (Join-Path $HOME ".gradle")
    }
    if ($env:USERPROFILE) {
        $homes += (Join-Path $env:USERPROFILE ".gradle")
    }
    foreach ($homePath in $homes) {
        $candidate = Join-Path $homePath "caches/modules-2/files-2.1"
        if (Test-Path -LiteralPath $candidate) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    return $null
}

<#
Maps the licence names and URLs that appear in Maven POMs to SPDX identifiers.
Anything not recognised keeps the POM text and is stored as a licence name, so
an unknown or custom licence is never silently turned into an SPDX claim.
#>
function Get-SpdxId {
    param([string]$Name, [string]$Url)

    $name = if ($Name) { $Name.Trim() } else { "" }
    $url = if ($Url) { $Url.Trim().ToLowerInvariant() } else { "" }
    $compact = ($name -replace "\s+", " ").Trim().ToLowerInvariant()

    if ($url -match "apache\.org/(licenses|license)/license-2\.0|apache\.org/licenses/license-2\.0|opensource\.org/licenses/apache2\.0") {
        return "Apache-2.0"
    }
    if ($url -match "opensource\.org/(licenses|license)/mit|mit-license\.php") {
        return "MIT"
    }
    if ($url -match "eclipse\.org/.*epl-v?2|eclipse\.org/legal/epl-2\.0") {
        return "EPL-2.0"
    }
    if ($url -match "eclipse\.org/.*epl-v?1") {
        return "EPL-1.0"
    }
    if ($url -match "eclipse\.org/.*edl-v10") {
        return "BSD-3-Clause"
    }
    if ($url -match "opensource\.org/licenses/bsd-3-clause") {
        return "BSD-3-Clause"
    }
    if ($url -match "gnu\.org/.*classpath/license") {
        return "GPL-2.0-only WITH Classpath-exception-2.0"
    }
    if ($url -match "mozilla\.org/mpl/mpl-1\.1") {
        return "MPL-1.1"
    }
    if ($url -match "old-licenses/lgpl-2\.1") {
        return "LGPL-2.1-only"
    }

    if ($compact -eq "") {
        return $null
    }
    if ($compact -match "^apache(-| )?(license|software)?(,? version| v\.?)? ?2(\.0)?$" -or
        $compact -eq "the apache software license, version 2.0" -or
        $compact -eq "the apache license, version 2.0" -or
        $compact -eq "apache license, version 2.0" -or
        $compact -eq "apache license v2.0") {
        return "Apache-2.0"
    }
    if ($compact -eq "mit" -or $compact -eq "mit license" -or $compact -eq "the mit license") {
        return "MIT"
    }
    if ($compact -eq "epl-2.0" -or $compact -eq "eclipse public license v2.0" -or
        $compact -eq "eclipse public license v. 2.0" -or
        $compact -eq "eclipse public license - v 2.0") {
        return "EPL-2.0"
    }
    if ($compact -eq "eclipse public license - v 1.0") {
        return "EPL-1.0"
    }
    if ($compact -eq "eclipse distribution license - v 1.0" -or $compact -eq "edl 1.0") {
        return "BSD-3-Clause"
    }
    if ($compact -eq "bsd-3-clause") {
        return "BSD-3-Clause"
    }
    if ($compact -eq "eclipse public license - v 2.0") {
        return "EPL-2.0"
    }
    if ($compact -eq "lgpl-2.1-or-later") {
        return "LGPL-2.1-or-later"
    }
    if ($compact -eq "lgpl, version 2.1" -or $compact -eq "gnu lesser general public license 2.1") {
        return "LGPL-2.1-only"
    }
    if ($compact -eq "mozilla public license 1.1 (mpl 1.1)") {
        return "MPL-1.1"
    }
    if ($compact -eq "gnu general public license, version 2 with the gnu classpath exception") {
        return "GPL-2.0-only WITH Classpath-exception-2.0"
    }
    return $null
}

function Get-PomEntry {
    param([string]$Group, [string]$Name, [string]$Version, [int]$Depth)

    if ($Depth -gt 4) {
        return $null
    }
    $base = Join-Path (Join-Path (Join-Path $script:CacheRoot $Group) $Name) $Version
    if (-not (Test-Path -LiteralPath $base)) {
        return $null
    }
    $pom = Get-ChildItem -LiteralPath $base -Recurse -Filter "*.pom" -File -ErrorAction SilentlyContinue |
        Sort-Object FullName |
        Select-Object -First 1
    if (-not $pom) {
        return $null
    }
    try {
        [xml]$document = Get-Content -LiteralPath $pom.FullName -Raw -ErrorAction Stop
    } catch {
        return $null
    }
    $licences = @($document.project.licenses.license)
    $usable = @($licences | Where-Object {
        ($_.name -and ([string]$_.name).Trim()) -or ($_.url -and ([string]$_.url).Trim())
    })
    if ($usable.Count -gt 0) {
        return $usable
    }
    $parent = $document.project.parent
    if ($parent -and $parent.groupId -and $parent.artifactId -and $parent.version) {
        return (Get-PomEntry -Group $parent.groupId -Name $parent.artifactId -Version $parent.version -Depth ($Depth + 1))
    }
    return $null
}

function Get-LicenceExpression {
    param($Licences)

    $ids = @()
    $names = @()
    foreach ($licence in @($Licences)) {
        if (-not $licence) {
            continue
        }
        $name = if ($licence.name) { [string]$licence.name } else { "" }
        $url = if ($licence.url) { [string]$licence.url } else { "" }
        $id = Get-SpdxId -Name $name -Url $url
        if ($id) {
            $ids += $id
        }
        if ($name -and $name.Trim().ToLowerInvariant() -ne "license") {
            $names += $name.Trim()
        }
    }
    $ids = @($ids | Sort-Object -Unique)
    if ($ids.Count -gt 0) {
        return ($ids -join " OR ")
    }
    $names = @($names | Sort-Object -Unique)
    if ($names.Count -gt 0) {
        return ($names -join ", ")
    }
    return $null
}

if (-not (Test-Path -LiteralPath $MetadataPath)) {
    throw "gradle/verification-metadata.xml is missing."
}
$script:CacheRoot = Find-ModuleCache
if (-not $script:CacheRoot) {
    throw "No Gradle module cache found. Run a Gradle build first or pass -GradleUserHome."
}

[xml]$metadata = Get-Content -LiteralPath $MetadataPath -Raw
$nodes = $metadata.SelectNodes("//*[local-name()='component']")
$seen = @{}
$components = @()
$unversioned = 0
foreach ($node in $nodes) {
    $group = $node.group
    $name = $node.name
    $version = $node.version
    if (-not $group -or -not $name -or -not $version) {
        $unversioned++
        continue
    }
    $key = "$group`:$name`:$version"
    if ($seen.ContainsKey($key)) {
        continue
    }
    $seen[$key] = $true
    $components += [pscustomobject]@{ Group = $group; Name = $name; Version = $version }
}

$map = @{}
$unresolved = New-Object System.Collections.Generic.List[string]
$checked = 0
foreach ($component in $components) {
    $licences = Get-PomEntry -Group $component.Group -Name $component.Name -Version $component.Version -Depth 0
    $expression = Get-LicenceExpression -Licences $licences
    if (-not $expression) {
        $unresolved.Add("$($component.Group):$($component.Name)@$($component.Version)") | Out-Null
        continue
    }
    $checked++
    $key = "$($component.Group):$($component.Name)"
    if (-not $map.ContainsKey($key)) {
        $map[$key] = @()
    }
    $map[$key] = @($map[$key] + $expression | Sort-Object -Unique)
}

$mapObject = [ordered]@{}
foreach ($key in ($map.Keys | Sort-Object)) {
    $mapObject[$key] = ($map[$key] -join " OR ")
}
$sortedUnresolved = @($unresolved | Sort-Object)

function ConvertTo-JsonString {
    param([string]$Value)
    return (ConvertTo-Json -InputObject $Value -Compress)
}

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add("{") | Out-Null
$lines.Add("  `"description`": " + (ConvertTo-JsonString "Maven licence map consumed by scripts/generate_sbom.py. Generated from cached POMs; do not edit by hand.") + ",") | Out-Null
$lines.Add("  `"generatedFrom`": " + (ConvertTo-JsonString "gradle/verification-metadata.xml") + ",") | Out-Null
$lines.Add("  `"components`": {") | Out-Null
$keys = @($mapObject.Keys)
for ($index = 0; $index -lt $keys.Count; $index++) {
    $key = $keys[$index]
    $suffix = if ($index -lt ($keys.Count - 1)) { "," } else { "" }
    $lines.Add("    " + (ConvertTo-JsonString $key) + ": " + (ConvertTo-JsonString $mapObject[$key]) + $suffix) | Out-Null
}
$lines.Add("  },") | Out-Null
$lines.Add("  `"unresolved`": [") | Out-Null
for ($index = 0; $index -lt $sortedUnresolved.Count; $index++) {
    $suffix = if ($index -lt ($sortedUnresolved.Count - 1)) { "," } else { "" }
    $lines.Add("    " + (ConvertTo-JsonString $sortedUnresolved[$index]) + $suffix) | Out-Null
}
$lines.Add("  ]") | Out-Null
$lines.Add("}") | Out-Null
$json = ($lines -join "`n") + "`n"

if ($Verify) {
    if (-not (Test-Path -LiteralPath $OutputPath)) {
        Write-Host "maven licence map is missing: $OutputPath"
        exit 1
    }
    $committed = Get-Content -LiteralPath $OutputPath -Raw | ConvertFrom-Json
    $committedNames = @($committed.components.PSObject.Properties.Name)
    $drift = @()
    $localOnlyMarkers = @()
    foreach ($key in $mapObject.Keys) {
        if ($committedNames -notcontains $key) {
            # Gradle plugin markers exist only to map a plugin id to an artifact.
            # Their POMs resolve in some caches and not others, and they are build
            # tooling rather than shipped code, so a marker that the local cache
            # happens to hold is not treated as map drift.
            if ($key -like "*.gradle.plugin") {
                $localOnlyMarkers += $key
                continue
            }
            $drift += "missing $key = $($mapObject[$key])"
            continue
        }
        if ($committed.components.$key -ne $mapObject[$key]) {
            $drift += "changed ${key}: $($committed.components.$key) -> $($mapObject[$key])"
        }
    }
    if ($drift.Count -gt 0) {
        Write-Host "Maven licence map is stale. Run scripts/generate-maven-license-map.ps1 and commit the result."
        $drift | Select-Object -First 20 | ForEach-Object { Write-Host "  $_" }
        exit 1
    }
    if ($localOnlyMarkers.Count -gt 0) {
        Write-Host "Ignored $($localOnlyMarkers.Count) local-only Gradle plugin markers: $($localOnlyMarkers -join ', ')"
    }
    Write-Host "Maven licence map matches for $($mapObject.Keys.Count) components ($checked resolved, $($unresolved.Count) unresolved in this cache)."
    exit 0
}

[System.IO.File]::WriteAllText($OutputPath, $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote ${OutputPath}: $($mapObject.Keys.Count) components, $checked resolved, $($unresolved.Count) unresolved."
if ($unresolved.Count -gt 0) {
    Write-Host "Unresolved components are recorded in the map and stay NOASSERTION in the SBOM:"
    $unresolved | Select-Object -First 20 | ForEach-Object { Write-Host "  $_" }
}
