# Puts the dashboard and the "server is slow" alert into Grafana Cloud. Running it again updates them.
#   powershell -ExecutionPolicy Bypass -File scripts\grafana-setup.ps1 -Address https://NAME.grafana.net
param([Parameter(Mandatory)][string]$Address, [string]$Email, [Security.SecureString]$Token)
$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = "Tls12"
if (-not $Token) { $Token = Read-Host "Paste the service account token (it stays hidden) and press Enter" -AsSecureString }
if (-not $Email) { $Email = Read-Host "Email address for the alert" }
$headers = @{ Authorization = "Bearer " + [Net.NetworkCredential]::new("", $Token).Password.Trim(); "X-Disable-Provenance" = "true" }

function Invoke-Grafana($method, $path, $body) {
    $ask = @{ Method = $method; Uri = $Address.TrimEnd("/") + $path; Headers = $headers; UseBasicParsing = $true }
    if ($body) {
        if ($body -isnot [string]) { $body = $body | ConvertTo-Json -Depth 20 }
        $ask.Body = [Text.Encoding]::UTF8.GetBytes($body); $ask.ContentType = "application/json"
    }
    Invoke-RestMethod @ask
}

# Changes what is there, or makes it.
function Save-Grafana($path, $body) {
    try { Invoke-Grafana PUT "$path/$($body.uid)" $body | Out-Null }
    catch {
        if ([int]$_.Exception.Response.StatusCode -ne 404) { throw }
        Invoke-Grafana POST $path $body | Out-Null
    }
}

$sources = Invoke-Grafana GET "/api/datasources"
$prometheus = ($sources | Where-Object { $_.type -eq "prometheus" -and $_.name -like "*-prom" } | Select-Object -First 1).uid
$loki = ($sources | Where-Object { $_.type -eq "loki" -and $_.name -like "*-logs" -and $_.name -notlike "*usage*" } | Select-Object -First 1).uid
if (-not $prometheus -or -not $loki) { throw "The metrics or logs source was not found. Found: $(($sources | ForEach-Object name) -join ', ')" }

$board = (Get-Content "$PSScriptRoot\grafana-dashboard.json" -Raw).Replace("PROMETHEUS_UID", $prometheus).Replace("LOKI_UID", $loki)
$saved = Invoke-Grafana POST "/api/dashboards/db" ('{"overwrite": true, "dashboard": ' + $board + '}')
Write-Host "Dashboard: $($Address.TrimEnd('/'))$($saved.url)"

try { Invoke-Grafana GET "/api/folders/stencilla-alerts" | Out-Null }
catch {
    if ([int]$_.Exception.Response.StatusCode -ne 404) { throw }
    Invoke-Grafana POST "/api/folders" @{ uid = "stencilla-alerts"; title = "Stencilla alerts" } | Out-Null
}
Save-Grafana "/api/v1/provisioning/contact-points" @{
    uid = "stencilla-email"; name = "Stencilla email"; type = "email"; settings = @{ addresses = $Email }
}

# The same requests as the first panel, and only when there were enough of them to mean something.
$normal = 'job="stencilla",http_route!~"/wardrobe/pieces|/wardrobe/tag|/wardrobe/analytics|/outfits/.*|/verifier/.*"'
$p95 = "histogram_quantile(0.95, sum by (le) (rate(http_server_request_duration_seconds_bucket{$normal}[10m])))" +
    " and sum(increase(http_server_request_duration_seconds_count{$normal}[10m])) > 10"
Save-Grafana "/api/v1/provisioning/alert-rules" @{
    uid = "stencilla-slow"; title = "Stencilla server is slow"; orgID = 1; folderUID = "stencilla-alerts"; ruleGroup = "stencilla"
    condition = "B"; for = "5m"; noDataState = "OK"; execErrState = "OK"
    annotations = @{ summary = "For 5 minutes, more than 5 of 100 normal requests took longer than 2 seconds." }
    notification_settings = @{ receiver = "Stencilla email" }
    data = @(
        @{ refId = "A"; datasourceUid = $prometheus; relativeTimeRange = @{ from = 600; to = 0 }
           model = @{ refId = "A"; expr = $p95; instant = $true; range = $false } },
        @{ refId = "B"; datasourceUid = "__expr__"; relativeTimeRange = @{ from = 600; to = 0 }
           model = @{ refId = "B"; type = "threshold"; expression = "A"
                      conditions = @(@{ evaluator = @{ type = "gt"; params = @(2) } }) } }
    )
}
Write-Host "Alert: an email goes to $Email when the server is slow for 5 minutes."
