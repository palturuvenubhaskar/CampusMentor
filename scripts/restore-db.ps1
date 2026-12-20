<#
.SYNOPSIS
Restores a PostgreSQL backup created by backup-db.ps1 (D-15).

.DESCRIPTION
Verifies optional .sha256 checksum sidecar before restoring cleanly with
pg_restore (--clean --if-exists --no-owner --no-privileges). Intended for
verified target databases (never point casually at a live production DB
without taking a fresh pre-restore snapshot first).
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile,
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { 'localhost' }),
    [int]$Port = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
    [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { 'mentor' }),
    [string]$Username = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'mentor' }),
    [string]$Password = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { 'mentor_dev_password' })
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path $BackupFile)) {
    throw "Backup file not found: $BackupFile"
}

$shaFile = "$BackupFile.sha256"
if (Test-Path $shaFile) {
    $expected = ((Get-Content -Path $shaFile -Raw).Trim() -split '\s+')[0].ToLowerInvariant()
    $actual = (Get-FileHash -Path $BackupFile -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($expected -ne $actual) {
        throw "Checksum mismatch for ${BackupFile}: expected $expected, got $actual."
    }
}

$pgRestore = (Get-Command pg_restore -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1)
if (-not $pgRestore) {
    $fallback = 'C:\Program Files\PostgreSQL\16\bin\pg_restore.exe'
    if (Test-Path $fallback) { $pgRestore = $fallback }
    else { throw 'pg_restore not found in PATH or C:\Program Files\PostgreSQL\16\bin.' }
}

$psql = (Get-Command psql -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -First 1)
if (-not $psql) {
    $fallbackPsql = 'C:\Program Files\PostgreSQL\16\bin\psql.exe'
    if (Test-Path $fallbackPsql) { $psql = $fallbackPsql }
    else { throw 'psql not found in PATH or C:\Program Files\PostgreSQL\16\bin.' }
}

$prevPgPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $Password
    & $psql -h $DbHost -p $Port -U $Username -d $Database -v ON_ERROR_STOP=1 -c 'DROP OWNED BY CURRENT_USER CASCADE;' | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "psql pre-restore cleanup failed with exit code $LASTEXITCODE."
    }
    & $pgRestore -h $DbHost -p $Port -U $Username -d $Database --no-owner --no-privileges --exit-on-error $BackupFile
    if ($LASTEXITCODE -ne 0) {
        throw "pg_restore failed with exit code $LASTEXITCODE."
    }
} finally {
    $env:PGPASSWORD = $prevPgPassword
}

Write-Host "Restore completed cleanly into database '$Database'."
