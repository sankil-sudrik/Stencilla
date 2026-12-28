# Creates tester accounts on the server and saves the IDs and passwords on this PC only.
# Example: powershell -ExecutionPolicy Bypass -File scripts\make-testers.ps1 -Count 5
param(
    [Parameter(Mandatory)][ValidateRange(1, 50)][int]$Count,
    [int]$Start = 1,
    [string]$Server = "https://stencilla.onrender.com",
    [string]$Out = "$HOME\Downloads\stencilla-testers.csv"  # not Documents: OneDrive copies that to the cloud
)
$ErrorActionPreference = "Stop"
$letters = "abcdefghjkmnpqrstuvwxyz23456789"  # without 0 o 1 l i, which are easy to mix up
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()

foreach ($n in $Start..($Start + $Count - 1)) {
    $id = "tester{0:d2}@stencilla.beta" -f $n
    $bytes = New-Object byte[] 12
    $rng.GetBytes($bytes)
    $password = -join ($bytes | ForEach-Object { $letters[$_ % $letters.Length] })
    try {
        $body = @{ email = $id; password = $password } | ConvertTo-Json
        Invoke-RestMethod "$Server/auth/register" -Method Post -ContentType "application/json" -Body $body -TimeoutSec 120 | Out-Null
    } catch {
        if ([int]$_.Exception.Response.StatusCode -eq 400) { Write-Warning "$id exists already, skipped."; continue }
        throw "Stopped at ${id}: $($_.Exception.Message)"
    }
    # Saved one by one, so nothing is lost if a later one fails
    [pscustomobject]@{ TesterID = $id; Password = $password; GivenTo = "" } | Export-Csv $Out -Append -NoTypeInformation -Encoding UTF8
    Write-Host "$id created"
}
Write-Host "IDs and passwords: $Out"
