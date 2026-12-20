@echo off
setlocal

set "PWSH=%ProgramFiles%\PowerShell\7\pwsh.exe"
if not exist "%PWSH%" set "PWSH=pwsh.exe"

"%PWSH%" -NoExit -File "%~dp0start-with-bootstrap-admin.ps1"
if errorlevel 1 pause
