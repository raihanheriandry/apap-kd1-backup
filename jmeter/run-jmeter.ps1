param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("smoke", "load", "stress")]
    [string]$Plan,

    [string]$HostAddress = "54.161.218.98",
    [int]$Port = 8081,
    [string]$Protocol = "http",
    [string]$Username = "pengurus",
    [string]$Password = "pengurus123",

    # Override opsional untuk smoke / load
    [int]$Threads = 0,
    [int]$RampUp = 0,
    [int]$Duration = 0,
    [int]$Loops = 0,

    # Override opsional untuk stress (default 200 -> +150=350 -> +150=500)
    [int]$Stage1Threads = 0,
    [int]$Stage2Threads = 0,
    [int]$Stage3Threads = 0,

    [string]$JmeterPath = "",
    [switch]$UseDocker,
    [string]$DockerImage = "alpine/jmeter:5.6.3"
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$jmxFile = "$Plan-test.jmx"
$jmxFullPath = Join-Path $scriptDir $jmxFile

if (-not (Test-Path $jmxFullPath)) {
    throw "File test plan tidak ditemukan: $jmxFullPath"
}

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$runName = "$Plan-$timestamp"
$resultsRoot = Join-Path $scriptDir "results"
$runDir = Join-Path $resultsRoot $runName
$reportDir = Join-Path $runDir "report"
New-Item -ItemType Directory -Force -Path $runDir | Out-Null

$jmeterProps = @(
    "-JPROTOCOL=$Protocol",
    "-JHOST=$HostAddress",
    "-JPORT=$Port",
    "-JUSERNAME=$Username",
    "-JPASSWORD=$Password"
)

if ($Threads -gt 0)       { $jmeterProps += "-JTHREADS=$Threads" }
if ($RampUp -gt 0)        { $jmeterProps += "-JRAMP_UP=$RampUp" }
if ($Duration -gt 0)      { $jmeterProps += "-JDURATION=$Duration" }
if ($Loops -gt 0)         { $jmeterProps += "-JLOOPS=$Loops" }
if ($Stage1Threads -gt 0) { $jmeterProps += "-JSTAGE1_THREADS=$Stage1Threads" }
if ($Stage2Threads -gt 0) { $jmeterProps += "-JSTAGE2_THREADS=$Stage2Threads" }
if ($Stage3Threads -gt 0) { $jmeterProps += "-JSTAGE3_THREADS=$Stage3Threads" }

function Resolve-LocalJmeter {
    param([string]$ExplicitPath)

    if (-not [string]::IsNullOrWhiteSpace($ExplicitPath) -and (Test-Path $ExplicitPath)) {
        return (Resolve-Path $ExplicitPath).Path
    }

    $fromPath = Get-Command jmeter -ErrorAction SilentlyContinue
    if ($null -ne $fromPath) {
        return $fromPath.Source
    }

    $candidates = @()
    if (-not [string]::IsNullOrWhiteSpace($env:JMETER_HOME)) {
        $candidates += (Join-Path $env:JMETER_HOME "bin\jmeter.bat")
        $candidates += (Join-Path $env:JMETER_HOME "bin\jmeter")
    }
    $candidates += @(
        "E:\apache-jmeter-*\bin\jmeter.bat",
        "C:\apache-jmeter-*\bin\jmeter.bat",
        "$env:USERPROFILE\Downloads\apache-jmeter-*\bin\jmeter.bat",
        "$env:USERPROFILE\Downloads\apache-jmeter-*\apache-jmeter-*\bin\jmeter.bat"
    )

    foreach ($pattern in $candidates) {
        $found = Get-Item -Path $pattern -ErrorAction SilentlyContinue | Sort-Object FullName -Descending | Select-Object -First 1
        if ($null -ne $found) {
            return $found.FullName
        }
    }

    return $null
}

$localJmeterBin = Resolve-LocalJmeter -ExplicitPath $JmeterPath
$runWithDocker = $UseDocker -or [string]::IsNullOrWhiteSpace($localJmeterBin)

Write-Host "=== Menjalankan JMeter ($($Plan.ToUpper()) Test) ===" -ForegroundColor Cyan
Write-Host "Target   : ${Protocol}://${HostAddress}:${Port}"
Write-Host "TestPlan : $jmxFullPath"
Write-Host "Output   : $runDir"
Write-Host "Mode     : $(if ($runWithDocker) { "Docker ($DockerImage)" } else { "JMeter Lokal ($localJmeterBin)" })"
Write-Host "Grafana  : http://${HostAddress}:13000 (pantau metrik secara real-time)" -ForegroundColor Yellow
Write-Host ""

if (-not $runWithDocker) {
    $jtlPath = Join-Path $runDir "result.jtl"
    $logPath = Join-Path $runDir "jmeter.log"
    $args = @(
        "-n",
        "-t", $jmxFullPath,
        "-l", $jtlPath,
        "-j", $logPath,
        "-e",
        "-o", $reportDir
    ) + $jmeterProps

    & $localJmeterBin @args
    $exitCode = $LASTEXITCODE
}
else {
    $dockerCmd = Get-Command docker -ErrorAction SilentlyContinue
    if ($null -eq $dockerCmd) {
        throw "Baik 'jmeter' maupun 'docker' tidak ditemukan di PATH. Install Apache JMeter atau jalankan Docker Desktop terlebih dahulu."
    }

    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $dockerCmd.Source info *> $null
    $dockerExit = $LASTEXITCODE
    $ErrorActionPreference = $prevPref
    if ($dockerExit -ne 0) {
        Write-Host "ERROR: Docker Desktop belum berjalan (engine mati)." -ForegroundColor Red
        Write-Host "Solusi 1 (Docker): Buka aplikasi 'Docker Desktop', tunggu sampai status 'Engine running', lalu jalankan ulang." -ForegroundColor Yellow
        Write-Host "Solusi 2 (Tanpa Docker): Install Apache JMeter (atau ekstrak zip-nya lalu tambahkan folder bin ke PATH)." -ForegroundColor Yellow
        exit 1
    }

    $mountPath = (Resolve-Path $scriptDir).Path
    $dockerArgs = @(
        "run", "--rm",
        "-v", "${mountPath}:/tests",
        "-w", "/tests",
        $DockerImage,
        "-n",
        "-t", "/tests/$jmxFile",
        "-l", "/tests/results/$runName/result.jtl",
        "-j", "/tests/results/$runName/jmeter.log",
        "-e",
        "-o", "/tests/results/$runName/report"
    ) + $jmeterProps

    & $dockerCmd.Source @dockerArgs
    $exitCode = $LASTEXITCODE
}

if ($exitCode -ne 0) {
    Write-Host "JMeter selesai dengan exit code $exitCode. Cek log di $runDir\jmeter.log" -ForegroundColor Red
    exit $exitCode
}

$indexHtml = Join-Path $reportDir "index.html"
Write-Host ""
Write-Host "Selesai! Laporan HTML tersedia di:" -ForegroundColor Green
Write-Host "  $indexHtml" -ForegroundColor Green
