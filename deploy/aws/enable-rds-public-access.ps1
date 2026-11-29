<#
.SYNOPSIS
    TEMPORARILY exposes the HelloApp RDS MySQL instance to THIS computer's public IP so you
    can connect with a local tool (Sqlectron, MySQL Workbench, DBeaver, etc.).

.DESCRIPTION
    The production RDS instance is private by design (not publicly accessible; its security
    group only allows 3306 from the EC2 instance). This script, for ad-hoc local access:
      1. Makes the instance publicly accessible (--publicly-accessible --apply-immediately).
      2. Adds an ingress rule to the RDS security group allowing 3306 from YOUR current
         public IP only (/32).
      3. Waits for the change to apply and prints the endpoint + a Sqlectron cheat-sheet.

    What was changed (the IP added and the instance id) is recorded in rds-public-state.json
    so disable-rds-public-access.ps1 can revert exactly these changes.

    SECURITY: This opens your database to the internet (restricted to one IP). Run
    disable-rds-public-access.ps1 as soon as you're done.

.NOTES
    Requires: AWS CLI v2 configured (RDS + EC2 permissions). Resolves connection details from
    rds-state.json when present, otherwise from AWS using -DbInstanceId.
    Author: vikash.k.prasad
#>

[CmdletBinding()]
param(
    [string]$Region       = "us-east-1",
    [string]$DbInstanceId = "helloapp-prod-db"
)

$ErrorActionPreference = "Continue"
$env:AWS_DEFAULT_OUTPUT = "json"
if (-not $env:AWS_DEFAULT_REGION) { $env:AWS_DEFAULT_REGION = $Region }

function Invoke-Aws {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$CliArgs)
    $out = & aws @CliArgs 2>&1
    $script:AwsExit = $LASTEXITCODE
    return ($out | Out-String).Trim()
}

function Get-MyPublicIp {
    foreach ($url in @("https://checkip.amazonaws.com", "https://api.ipify.org", "https://ifconfig.me/ip")) {
        try {
            $ip = (Invoke-RestMethod -Uri $url -TimeoutSec 10 -ErrorAction Stop | Out-String).Trim()
            if ($ip -match '^\d{1,3}(\.\d{1,3}){3}$') { return $ip }
        } catch { }
    }
    throw "Could not auto-detect your public IP from any known endpoint."
}

$here          = Split-Path -Parent $MyInvocation.MyCommand.Path
$rdsStateFile  = Join-Path $here "rds-state.json"
$pubStateFile  = Join-Path $here "rds-public-state.json"

# --- Credentials ---
Write-Host "== Verifying AWS credentials ==" -ForegroundColor Cyan
$who = Invoke-Aws sts get-caller-identity --region $Region --output json
if ($AwsExit -ne 0) { throw "AWS credentials not configured/invalid. Run 'aws configure' first.`n$who" }

# --- Resolve DB instance id / region from rds-state.json when available ---
if (Test-Path $rdsStateFile) {
    $rds = Get-Content $rdsStateFile -Raw | ConvertFrom-Json
    if ($rds.dbInstanceId) { $DbInstanceId = $rds.dbInstanceId }
    if ($rds.region)       { $Region       = $rds.region }
    Write-Host "Using RDS instance '$DbInstanceId' (from rds-state.json)."
} else {
    Write-Host "rds-state.json not found; using -DbInstanceId '$DbInstanceId' in region '$Region'."
}

# --- Resolve the RDS security group + endpoint from AWS ---
$rdsSgId = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region `
    --query "DBInstances[0].VpcSecurityGroups[0].VpcSecurityGroupId" --output text
if ($AwsExit -ne 0 -or -not $rdsSgId -or $rdsSgId -eq "None") {
    throw "Could not resolve the RDS security group for '$DbInstanceId'. Does the instance exist in $Region?`n$rdsSgId"
}
$endpoint = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].Endpoint.Address" --output text
$port     = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].Endpoint.Port" --output text
$dbName   = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].DBName" --output text
$user     = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].MasterUsername" --output text
Write-Host "RDS security group: $rdsSgId"

# --- Add ingress for my IP ---
$myIp = Get-MyPublicIp
Write-Host "Your public IP detected as $myIp (3306 will be opened to it only)."
$res = Invoke-Aws ec2 authorize-security-group-ingress --group-id $rdsSgId --protocol tcp --port 3306 --cidr "$myIp/32" --region $Region
if ($AwsExit -eq 0) {
    Write-Host "Authorized MySQL (3306) from $myIp/32."
} elseif ($res -match "InvalidPermission.Duplicate") {
    Write-Host "MySQL (3306) from $myIp/32 already authorized."
} else {
    throw "Failed to authorize ingress for $myIp/32.`n$res"
}

# --- Make the instance publicly accessible ---
Write-Host "== Enabling public accessibility on $DbInstanceId ==" -ForegroundColor Cyan
$mod = Invoke-Aws rds modify-db-instance --db-instance-identifier $DbInstanceId --publicly-accessible --apply-immediately --region $Region --query "DBInstance.DBInstanceIdentifier" --output text
if ($AwsExit -ne 0) { throw "Failed to modify the RDS instance.`n$mod" }

Write-Host "Waiting for the change to apply (public DNS can take a few minutes)..." -ForegroundColor Cyan
$null = Invoke-Aws rds wait db-instance-available --db-instance-identifier $DbInstanceId --region $Region

# Re-read the endpoint (unchanged, but ensures it's resolvable now).
$endpoint = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].Endpoint.Address" --output text

# --- Record what we changed so revert is exact ---
$pubState = [ordered]@{
    region       = $Region
    dbInstanceId = $DbInstanceId
    rdsSgId      = $rdsSgId
    openedCidr   = "$myIp/32"
    endpoint     = $endpoint
    port         = $port
    enabledAt    = (Get-Date).ToString("o")
}
$pubState | ConvertTo-Json | Out-File -Encoding utf8 $pubStateFile

Write-Host ""
Write-Host "==================== RDS IS NOW REACHABLE FROM THIS PC ====================" -ForegroundColor Green
Write-Host "Host (Server) : $endpoint"
Write-Host "Port          : $port"
Write-Host "Database      : $dbName"
Write-Host "Username      : $user"
Write-Host "Password      : (the RDS master password you set when provisioning)"
Write-Host "SSL           : can be disabled in the client (matches useSSL=false)"
Write-Host ""
Write-Host "Sqlectron: New Connection -> Database: MySQL/MariaDB, fill Host/Port/User/Password above." -ForegroundColor Cyan
Write-Host "State saved: $pubStateFile"
Write-Host ""
Write-Host "!! SECURITY: run  .\disable-rds-public-access.ps1  as soon as you are done. !!" -ForegroundColor Yellow
