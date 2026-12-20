<#
.SYNOPSIS
Starts the local backend once with credentials for the initial administrator.

.DESCRIPTION
Prompts for the initial username, display name, and password. Credentials are
passed only to this backend process and are not written to disk.
#>
$ErrorActionPreference = 'Stop'

$listener = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
    Select-Object -First 1
if ($listener) {
    throw "Port 8080 is already in use by process $($listener.OwningProcess). Stop the existing backend before creating the first administrator."
}

$usernameInput = Read-Host 'Initial administrator username'
if ([string]::IsNullOrWhiteSpace($usernameInput)) {
    throw 'Run this script from an interactive PowerShell terminal so it can prompt for the administrator credentials.'
}
$username = $usernameInput.Trim()
if ([string]::IsNullOrWhiteSpace($username)) {
    throw 'Username is required.'
}

$fullName = (Read-Host 'Administrator display name [CCMMS Administrator]').Trim()
if ([string]::IsNullOrWhiteSpace($fullName)) {
    $fullName = 'CCMMS Administrator'
}

$securePassword = Read-Host 'Initial administrator password (10-100 characters, letters and digits)' -AsSecureString
$secureConfirmation = Read-Host 'Confirm password' -AsSecureString
if ($null -eq $securePassword -or $null -eq $secureConfirmation) {
    throw 'Run this script from an interactive PowerShell terminal so it can prompt for the administrator password.'
}
$passwordPtr = [IntPtr]::Zero
$confirmationPtr = [IntPtr]::Zero

try {
    $passwordPtr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    $confirmationPtr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureConfirmation)
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPtr)
    $confirmation = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($confirmationPtr)
    if ($password -cne $confirmation) {
        throw 'Passwords do not match.'
    }

    $env:BOOTSTRAP_ADMIN_USERNAME = $username
    $env:BOOTSTRAP_ADMIN_PASSWORD = $password
    $env:BOOTSTRAP_ADMIN_FULL_NAME = $fullName

    Push-Location (Join-Path $PSScriptRoot '..\backend')
    try {
        & .\mvnw.cmd spring-boot:run
        if ($LASTEXITCODE -ne 0) {
            throw "Backend exited with code $LASTEXITCODE."
        }
    }
    finally {
        Pop-Location
    }
}
finally {
    Remove-Item Env:BOOTSTRAP_ADMIN_USERNAME -ErrorAction SilentlyContinue
    Remove-Item Env:BOOTSTRAP_ADMIN_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:BOOTSTRAP_ADMIN_FULL_NAME -ErrorAction SilentlyContinue
    if ($passwordPtr -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPtr)
    }
    if ($confirmationPtr -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($confirmationPtr)
    }
    if ($securePassword) { $securePassword.Dispose() }
    if ($secureConfirmation) { $secureConfirmation.Dispose() }
    Remove-Variable password, confirmation -ErrorAction SilentlyContinue
}
