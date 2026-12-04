#Requires -Version 5.1
<#
.SYNOPSIS
    Installs or verifies the pinned agent-desktop CLI and MCP server.

.DESCRIPTION
    agent-desktop is optional, developer-only tooling. It exposes native
    accessibility trees to an AI coding agent through the Model Context Protocol
    (MCP) server configured in opencode.json.

    It is not an Ember dependency: the build, tests, Android app, Windows
    installer, and release artifacts do not use it. It is never run in CI because
    it requires an interactive, signed-in desktop session.

    The script installs the pinned version globally with npm, then reports the
    version and platform status. Re-running it is safe; use -Force to reinstall
    the same version.

.PARAMETER Version
    Exact npm version to install. Defaults to the version documented in
    AGENTS.md.

.PARAMETER Force
    Reinstall even when the pinned version is already present.

.EXAMPLE
    .\scripts\setup-agent-desktop.ps1

.EXAMPLE
    .\scripts\setup-agent-desktop.ps1 -Force
#>
[CmdletBinding()]
param(
    [string]$Version = "1.3.1",
    [switch]$Force
)

# npm writes progress and warnings to stderr. Windows PowerShell 5.1 renders
# that as an error record even on success, so check native exit codes instead.
$ErrorActionPreference = "Continue"

if ($env:OS -ne "Windows_NT") {
    throw "agent-desktop automation is supported on Windows only in this repository."
}

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    throw "Version must be an exact semver release such as 1.3.1."
}

function Find-AgentDesktop {
    $command = Get-Command "agent-desktop.cmd" -ErrorAction SilentlyContinue
    if (-not $command) {
        $command = Get-Command "agent-desktop" -ErrorAction SilentlyContinue
    }
    return $command
}

function Read-AgentDesktopVersion {
    param([Parameter(Mandatory = $true)][string]$CommandPath)

    $raw = (& $CommandPath --version 2>&1 | Out-String).Trim()
    if ($raw -match '(\d+\.\d+\.\d+)') {
        return $Matches[1]
    }
    return $null
}

$command = Find-AgentDesktop
$installedVersion = $null
if ($command) {
    $installedVersion = Read-AgentDesktopVersion -CommandPath $command.Source
}

if ($installedVersion -eq $Version -and -not $Force) {
    Write-Host "Using existing agent-desktop $Version"
} else {
    $npm = Get-Command "npm.cmd" -ErrorAction SilentlyContinue
    if (-not $npm) {
        $npm = Get-Command "npm" -ErrorAction SilentlyContinue
    }
    if (-not $npm) {
        throw "npm was not found on PATH. Install Node.js 20 or later, then re-run this script."
    }

    $spec = "agent-desktop@$Version"
    Write-Host "Installing $spec"
    & $npm.Source install --global --allow-scripts=agent-desktop $spec 2>&1 | ForEach-Object { Write-Output "$_" }
    if ($LASTEXITCODE -ne 0) {
        throw "npm install failed for $spec. On older npm versions, retry without --allow-scripts: npm install --global $spec"
    }

    $command = Find-AgentDesktop
    if (-not $command) {
        throw "agent-desktop was installed but is not on PATH. Restart the shell so the npm global bin directory is picked up."
    }

    $installedVersion = Read-AgentDesktopVersion -CommandPath $command.Source
    if ($installedVersion -ne $Version) {
        throw "Expected agent-desktop $Version, found $(if ($installedVersion) { $installedVersion } else { 'an unknown version' })."
    }
    Write-Host "Installed agent-desktop $Version"
}

Write-Host ""
Write-Host "Checking platform support"
$statusOutput = (& $command.Source status 2>&1 | Out-String).Trim()
if ($LASTEXITCODE -ne 0) {
    Write-Warning "agent-desktop status failed. Run it from an interactive, signed-in desktop session."
} else {
    try {
        $status = $statusOutput | ConvertFrom-Json
        if ($status.ok) {
            $accessibility = $status.data.permissions.accessibility.state
            Write-Host "agent-desktop ready: platform=$($status.data.platform), accessibility=$accessibility"
        } else {
            Write-Warning "agent-desktop reported an error: $($status.error)"
        }
    } catch {
        Write-Host $statusOutput
    }
}

Write-Host ""
Write-Host "OpenCode loads the MCP server from opencode.json."
Write-Host "Read AGENTS.md before the first desktop action."
