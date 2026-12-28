# Weekly copy of the server's database on this PC.
# First time:  powershell -ExecutionPolicy Bypass -File scripts\backup.ps1 -Setup
# By hand:     powershell -ExecutionPolicy Bypass -File scripts\backup.ps1
param(
    [switch]$Setup,
    # Not Documents (OneDrive copies that to the cloud) and not the project (its code is public).
    [string]$dir = "$HOME\.stencilla"
)
$ErrorActionPreference = "Stop"
$address = "$dir\database-address.txt"
$python = "$dir\venv\Scripts\python.exe"

if ($Setup) {
    New-Item -ItemType Directory -Force $dir | Out-Null
    # Encrypted by Windows: only this Windows account on this PC can read it.
    Read-Host "Paste the database address (DATABASE_URL on Render) and press Enter" -AsSecureString |
        ConvertFrom-SecureString | Set-Content $address
    if (-not (Test-Path $python)) { python -m venv "$dir\venv" }
    & $python -m pip install --quiet --disable-pip-version-check "psycopg2-binary>=2.9.9"
    if ($LASTEXITCODE) { throw "The database library could not be installed." }
}
if (-not (Test-Path $address)) { throw "Run this once with -Setup first." }

$env:DATABASE_URL = [Net.NetworkCredential]::new("", (Get-Content $address | ConvertTo-SecureString)).Password
& $python "$PSScriptRoot\backup_database.py" save "$dir\backups"
$result = $LASTEXITCODE
Remove-Item Env:DATABASE_URL
if ($result) { throw "The backup failed." }

if ($Setup) {
    $action = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$PSCommandPath`""
    $when = New-ScheduledTaskTrigger -Weekly -DaysOfWeek Sunday -At 11am
    $how = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
    Register-ScheduledTask -TaskName "Stencilla database backup" -Action $action -Trigger $when -Settings $how -Force | Out-Null
    Write-Host "Done. A copy is saved every Sunday at 11:00, or as soon as the PC is on after that."
}
