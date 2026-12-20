<#
.SYNOPSIS
Creates a custom-format PostgreSQL backup for CCMMS (D-15 on-premise deployment).

.DESCRIPTION
Runs pg_dump cleanly against the configured PostgreSQL database using the
custom archive format (-Fc) suitable for pg_restore, plus a SHA-256 checksum
manifest so backups can be verified locally and copied off-site.
#>
param(
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { 'localhost' }),
    [int]$Port = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
    [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { 'mentor' }),
    [string]$Username = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'mentor' }),
    [string]$Password = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { 'mentor_dev_password' }),
    [string]$OutputDir = $(Join-Path (Split-Path -Parent $PSScriptRoot) 'backups')
)

$ErrorActionPreference = 'Stop'

$pgDump = (Get-Command pg_dump -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1)
if (-not $pgDump) {
    $fallback = 'C:\Program Files\PostgreSQL\16\bin\pg_dump.exe'
    if (Test-Path $fallback) { $pgDump = $fallback }
    else { throw 'pg_dump not found in PATH or C:\Program Files\PostgreSQL\16\bin.' }
}

New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$dumpFile = Join-Path $OutputDir "$Database-$timestamp.dump"

$prevPgPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $Password
    & $pgDump -h $DbHost -p $Port -U $Username -F c -f $dumpFile $Database
    if ($LASTEXITCODE -ne 0) {
        throw "pg_dump failed with exit code $LASTEXITCODE."
    }
} finally {
    $env:PGPASSWORD = $prevPgPassword
}

$hash = (Get-FileHash -Path $dumpFile -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  $(Split-Path -Leaf $dumpFile)" | Set-Content -Path "$dumpFile.sha256" -Encoding ASCII
Write-Host "Backup created: $dumpFile"
Write-Host "SHA-256:        $hash"
