# Local / CI check script for CCMMS.
# Runs backend tests (against local mentor_test), then frontend typecheck, lint, and build.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Write-Host '==> Backend tests'
Push-Location (Join-Path $root 'backend')
try {
    & .\mvnw.cmd -q test
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

Write-Host '==> Frontend typecheck'
Push-Location (Join-Path $root 'frontend')
try {
    npm run typecheck
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host '==> Frontend lint'
    npm run lint
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host '==> Frontend build'
    npm run build
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}

Write-Host 'All checks passed.'
