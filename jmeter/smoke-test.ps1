param(
    [string]$BackendUrl = "http://54.161.218.98:8081",
    [string]$FrontendUrl = "",
    [string]$PrometheusUrl = "http://54.161.218.98:19090",
    [string]$GrafanaUrl = "http://54.161.218.98:13000",
    [string]$Username = "pengurus",
    [string]$Password = "pengurus123",
    [switch]$SkipInfra
)

$ErrorActionPreference = "Stop"

$results = New-Object System.Collections.Generic.List[object]
$failedCount = 0

function Invoke-SmokeCheck {
    param(
        [string]$Name,
        [string]$Method,
        [string]$Url,
        [hashtable]$Headers = @{},
        [string]$Body = $null,
        [scriptblock]$Validate = $null
    )

    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    try {
        $params = @{
            Uri             = $Url
            Method          = $Method
            Headers         = $Headers
            TimeoutSec      = 15
            UseBasicParsing = $true
        }
        if (-not [string]::IsNullOrEmpty($Body)) {
            $params["Body"] = $Body
            $params["ContentType"] = "application/json"
        }

        $resp = Invoke-WebRequest @params
        $sw.Stop()

        $ok = ($resp.StatusCode -ge 200 -and $resp.StatusCode -lt 300)
        $detail = "HTTP $($resp.StatusCode)"

        if ($ok -and $null -ne $Validate) {
            $valResult = & $Validate $resp
            if ($valResult -is [bool] -and -not $valResult) {
                $ok = $false
                $detail = "Validation failed (HTTP $($resp.StatusCode))"
            }
        }

        if (-not $ok) { $script:failedCount++ }
        $script:results.Add([PSCustomObject]@{
            Check      = $Name
            Status     = if ($ok) { "PASS" } else { "FAIL" }
            DurationMs = $sw.ElapsedMilliseconds
            Detail     = $detail
        })
        return $resp
    }
    catch {
        $sw.Stop()
        $script:failedCount++
        $msg = $_.Exception.Message
        $script:results.Add([PSCustomObject]@{
            Check      = $Name
            Status     = "FAIL"
            DurationMs = $sw.ElapsedMilliseconds
            Detail     = $msg
        })
        return $null
    }
}

Write-Host "=== SIKopDes KD1 End-to-End Smoke Test ===" -ForegroundColor Cyan
Write-Host "Backend    : $BackendUrl"
if (-not [string]::IsNullOrWhiteSpace($FrontendUrl)) {
    Write-Host "Frontend   : $FrontendUrl"
}
if (-not $SkipInfra) {
    Write-Host "Prometheus : $PrometheusUrl"
    Write-Host "Grafana    : $GrafanaUrl"
}
Write-Host ""

# 1. Backend Health & Prometheus Actuator
Invoke-SmokeCheck -Name "BE Health (/actuator/health)" -Method "GET" -Url "$BackendUrl/actuator/health" -Validate {
    param($r)
    $r.Content -match '"status"\s*:\s*"UP"'
} | Out-Null

Invoke-SmokeCheck -Name "BE Metrics (/actuator/prometheus)" -Method "GET" -Url "$BackendUrl/actuator/prometheus" -Validate {
    param($r)
    $r.Content -match 'jvm_memory_used_bytes'
} | Out-Null

# 2. Login & JWT extraction
$loginBody = @{ username = $Username; password = $Password } | ConvertTo-Json -Compress
$loginResp = Invoke-SmokeCheck -Name "BE Auth Login (/api/auth/login)" -Method "POST" -Url "$BackendUrl/api/auth/login" -Body $loginBody -Validate {
    param($r)
    $json = $r.Content | ConvertFrom-Json
    -not [string]::IsNullOrWhiteSpace($json.data.token)
}

$token = $null
if ($null -ne $loginResp) {
    try {
        $token = ($loginResp.Content | ConvertFrom-Json).data.token
    } catch {}
}

# 3. Authenticated Core Endpoints
if (-not [string]::IsNullOrWhiteSpace($token)) {
    $authHeaders = @{
        "Authorization" = "Bearer $token"
        "Accept"        = "application/json"
    }

    Invoke-SmokeCheck -Name "BE Profile (/api/auth/me)" -Method "GET" -Url "$BackendUrl/api/auth/me" -Headers $authHeaders | Out-Null
    Invoke-SmokeCheck -Name "BE Dashboard (/api/dashboard)" -Method "GET" -Url "$BackendUrl/api/dashboard" -Headers $authHeaders | Out-Null
    Invoke-SmokeCheck -Name "BE Anggota (/api/anggota)" -Method "GET" -Url "$BackendUrl/api/anggota" -Headers $authHeaders | Out-Null
    Invoke-SmokeCheck -Name "BE Simpanan (/api/simpanan)" -Method "GET" -Url "$BackendUrl/api/simpanan" -Headers $authHeaders | Out-Null
    Invoke-SmokeCheck -Name "BE Kepatuhan (/api/simpanan/kepatuhan)" -Method "GET" -Url "$BackendUrl/api/simpanan/kepatuhan" -Headers $authHeaders | Out-Null
    Invoke-SmokeCheck -Name "BE Statistik (/api/statistik)" -Method "GET" -Url "$BackendUrl/api/statistik" -Headers $authHeaders | Out-Null
}
else {
    Write-Warning "Melewati endpoint terproteksi karena token JWT gagal diperoleh."
}

# 4. Frontend (opsional) & Monitoring Stack
if (-not [string]::IsNullOrWhiteSpace($FrontendUrl)) {
    Invoke-SmokeCheck -Name "FE Homepage ($FrontendUrl)" -Method "GET" -Url "$FrontendUrl/" | Out-Null
}
if (-not $SkipInfra) {
    Invoke-SmokeCheck -Name "Prometheus Healthy" -Method "GET" -Url "$PrometheusUrl/-/healthy" | Out-Null
    Invoke-SmokeCheck -Name "Grafana Healthy" -Method "GET" -Url "$GrafanaUrl/api/health" -Validate {
        param($r)
        $r.Content -match '"database"\s*:\s*"ok"'
    } | Out-Null
}

$results | Format-Table -AutoSize

if ($failedCount -gt 0) {
    Write-Host "Smoke Test GAGAL ($failedCount check bermasalah)." -ForegroundColor Red
    exit 1
}

Write-Host "Smoke Test LULUS SEMUA ($($results.Count)/$($results.Count) PASS)." -ForegroundColor Green
exit 0
