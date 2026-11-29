<#
.SYNOPSIS
    Builds the HelloApp microservice images locally and deploys them to the EC2 instance
    with Docker Compose.

.DESCRIPTION
    Steps:
      1. Reads deploy\aws\instance-state.json (created by provision-ec2.ps1).
      2. Builds BOTH images locally from the repo root:
           - helloapp-api  (helloapp-api/Dockerfile)
           - helloapp-gui  (helloapp-gui/Dockerfile)
      3. Exports both images to a single tar and copies it (plus docker-compose.prod.yml)
         to the instance via scp.
      4. On the instance:
           - ensures the Docker Compose v2 plugin is present,
           - docker load -i helloapp-images.tar,
           - docker compose -f docker-compose.prod.yml up -d
             (gui: host 80 -> container 8080; api: internal only on 8081),
           - prunes dangling images.
      5. Curls the public endpoint to verify.

.NOTES
    Requires: Docker Desktop running locally, and OpenSSH (ssh/scp) on PATH.
    Author: vikash.k.prasad
#>

[CmdletBinding()]
param(
    [string]$ApiTag = "helloapp-api:latest",
    [string]$GuiTag = "helloapp-gui:latest",
    [string]$DbPassword
)

# Native tools (docker, ssh, scp) write progress to stderr; handle failures via exit codes.
$ErrorActionPreference = "Continue"

$here      = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot  = (Resolve-Path (Join-Path $here "..\..")).Path
$stateFile = Join-Path $here "instance-state.json"
$composeFile = Join-Path $here "docker-compose.prod.yml"
$rdsStateFile = Join-Path $here "rds-state.json"

if (-not (Test-Path $stateFile)) { throw "State file not found. Run provision-ec2.ps1 first." }
if (-not (Test-Path $composeFile)) { throw "Compose file not found: $composeFile" }
if (-not (Test-Path $rdsStateFile)) { throw "rds-state.json not found. Run provision-rds.ps1 first." }
$state = Get-Content $stateFile -Raw | ConvertFrom-Json
$ip  = $state.publicIp
$pem = $state.pemFile
Write-Host "Target instance $($state.instanceId) at $ip" -ForegroundColor Cyan

# --- Build the runtime .env from rds-state.json + the supplied DB password ---
$rds = Get-Content $rdsStateFile -Raw | ConvertFrom-Json
if (-not $DbPassword) {
    $secure = Read-Host "Enter the RDS master password for user '$($rds.masterUsername)'" -AsSecureString
    $DbPassword = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}
if (-not $DbPassword) { throw "RDS master password is required to generate the deploy-time .env." }

$envFile = Join-Path $env:TEMP "helloapp.env"
$envLines = @(
    "SPRING_DATASOURCE_URL=$($rds.jdbcUrl)",
    "SPRING_DATASOURCE_USERNAME=$($rds.masterUsername)",
    "SPRING_DATASOURCE_PASSWORD=$DbPassword"
)
# LF line endings so docker compose on Linux parses the file cleanly.
[IO.File]::WriteAllText($envFile, ($envLines -join "`n") + "`n")
Write-Host "Generated runtime .env pointing at RDS endpoint $($rds.endpoint):$($rds.port)/$($rds.dbName)" -ForegroundColor Cyan

if (-not (Test-Path $pem)) { throw "Private key '$pem' not found." }

# Lock down the .pem so Windows OpenSSH accepts it
icacls $pem /inheritance:r | Out-Null
icacls $pem /grant:r "$($env:USERNAME):(R)" | Out-Null

$knownHosts = Join-Path $env:TEMP "helloapp_known_hosts"
$sshOpts = @("-i", $pem, "-o", "StrictHostKeyChecking=accept-new", "-o", "UserKnownHostsFile=$knownHosts")
$remote  = "ec2-user@$ip"

# --- 1. Build both images locally (context = repo root) ---
Push-Location $repoRoot
try {
    Write-Host "== Building API image '$ApiTag' ==" -ForegroundColor Cyan
    docker build -f "helloapp-api/Dockerfile" -t $ApiTag .
    if ($LASTEXITCODE -ne 0) { throw "docker build (api) failed." }

    Write-Host "== Building GUI image '$GuiTag' ==" -ForegroundColor Cyan
    docker build -f "helloapp-gui/Dockerfile" -t $GuiTag .
    if ($LASTEXITCODE -ne 0) { throw "docker build (gui) failed." }
} finally {
    Pop-Location
}

# --- 2. Export both images to one tar ---
$tar = Join-Path $env:TEMP "helloapp-images.tar"
Write-Host "== Exporting images to $tar ==" -ForegroundColor Cyan
docker save $ApiTag $GuiTag -o $tar
if ($LASTEXITCODE -ne 0) { throw "docker save failed." }
$sizeMb = [math]::Round((Get-Item $tar).Length / 1MB, 1)
Write-Host "Image tar size: $sizeMb MB"

# --- 3. Wait for SSH + Docker readiness ---
Write-Host "== Waiting for SSH and Docker on the instance ==" -ForegroundColor Cyan
$ready = $false
for ($i = 1; $i -le 30; $i++) {
    $probe = ssh @sshOpts -o ConnectTimeout=5 $remote "test -f /home/ec2-user/USER_DATA_DONE && docker info >/dev/null 2>&1 && echo READY" 2>&1
    if ($probe -match "READY") { $ready = $true; break }
    Write-Host "  attempt $i/30 - not ready yet, retrying in 10s..."
    Start-Sleep -Seconds 10
}
if (-not $ready) { throw "Instance did not become ready (SSH/Docker). Check the EC2 console." }
Write-Host "Instance is ready."

# --- 4. Copy image tar + compose file ---
Write-Host "== Copying images and compose file to instance (this may take a minute) ==" -ForegroundColor Cyan
scp @sshOpts $tar "${remote}:/home/ec2-user/helloapp-images.tar"
if ($LASTEXITCODE -ne 0) { throw "scp (images) failed." }
scp @sshOpts $composeFile "${remote}:/home/ec2-user/docker-compose.prod.yml"
if ($LASTEXITCODE -ne 0) { throw "scp (compose) failed." }
scp @sshOpts $envFile "${remote}:/home/ec2-user/.env"
if ($LASTEXITCODE -ne 0) { throw "scp (.env) failed." }

$remoteCmd = @'
set -e

# Ensure Docker Compose v2 plugin is available (dnf-installed docker lacks it on AL2023).
if ! docker compose version >/dev/null 2>&1; then
  echo "Installing Docker Compose v2 plugin..."
  ARCH=$(uname -m)
  sudo mkdir -p /usr/libexec/docker/cli-plugins
  sudo curl -sSL "https://github.com/docker/compose/releases/latest/download/docker-compose-linux-${ARCH}" \
    -o /usr/libexec/docker/cli-plugins/docker-compose
  sudo chmod +x /usr/libexec/docker/cli-plugins/docker-compose
fi
docker compose version

# Load the shipped images.
docker load -i /home/ec2-user/helloapp-images.tar

# (Re)start the stack.
cd /home/ec2-user
docker compose -f docker-compose.prod.yml up -d

# Cleanup.
rm -f /home/ec2-user/helloapp-images.tar
docker image prune -f >/dev/null 2>&1 || true
docker compose -f docker-compose.prod.yml ps
'@
# Bash requires LF line endings; strip CRs introduced by the Windows here-string.
$remoteCmd = $remoteCmd -replace "`r", ""

Write-Host "== Loading images and starting the stack ==" -ForegroundColor Cyan
ssh @sshOpts $remote $remoteCmd
if ($LASTEXITCODE -ne 0) { throw "Remote docker compose up failed." }

# --- 5. Verify (GUI on port 80) ---
Write-Host "== Verifying application (allowing ~60s for two JVMs to start) ==" -ForegroundColor Cyan
$ok = $false
for ($i = 1; $i -le 18; $i++) {
    Start-Sleep -Seconds 10
    try {
        $resp = Invoke-WebRequest -Uri "http://$ip/" -TimeoutSec 8 -UseBasicParsing
        if ($resp.StatusCode -eq 200) { $ok = $true; break }
    } catch {
        Write-Host "  waiting for app... ($i/18)"
    }
}

Remove-Item $tar -ErrorAction SilentlyContinue
Remove-Item $envFile -ErrorAction SilentlyContinue

Write-Host ""
if ($ok) {
    Write-Host "==================== DEPLOYMENT SUCCESSFUL ====================" -ForegroundColor Green
    Write-Host "App URL      : http://$ip/"
    Write-Host "Employees UI : http://$ip/employees  (login: partner / partner123)"
    Write-Host "API          : private (internal only on :8081, not exposed)"
} else {
    Write-Host "Stack started but HTTP check did not return 200 yet." -ForegroundColor Yellow
    Write-Host "Check logs:  ssh -i `"$pem`" $remote 'docker compose -f docker-compose.prod.yml logs --tail=50'"
}
Write-Host "SSH access   : ssh -i `"$pem`" $remote"
