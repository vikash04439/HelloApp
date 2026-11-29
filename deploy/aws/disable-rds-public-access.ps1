<#
.SYNOPSIS
    Reverts the temporary local access granted by enable-rds-public-access.ps1, returning the
    HelloApp RDS MySQL instance to its private (production) state.

.DESCRIPTION
    Reads rds-public-state.json (written by enable-rds-public-access.ps1) and:
      1. Makes the instance private again (--no-publicly-accessible --apply-immediately).
      2. Removes the ingress rule that allowed 3306 from your IP.
      3. Deletes rds-public-state.json.

    If rds-public-state.json is missing, pass -DbInstanceId (and optionally -Cidr) to revert
    manually; without -Cidr only public accessibility is disabled.

.NOTES
    Requires: AWS CLI v2 configured (RDS + EC2 permissions).
    Author: vikash.k.prasad
#>

[CmdletBinding()]
param(
    [string]$Region       = "us-east-1",
    [string]$DbInstanceId = "helloapp-prod-db",
    [string]$Cidr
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

$here         = Split-Path -Parent $MyInvocation.MyCommand.Path
$pubStateFile = Join-Path $here "rds-public-state.json"

$rdsSgId = $null
if (Test-Path $pubStateFile) {
    $pub = Get-Content $pubStateFile -Raw | ConvertFrom-Json
    $Region       = $pub.region
    $DbInstanceId = $pub.dbInstanceId
    $rdsSgId      = $pub.rdsSgId
    $Cidr         = $pub.openedCidr
    Write-Host "Reverting changes recorded in rds-public-state.json for '$DbInstanceId'."
} else {
    Write-Host "rds-public-state.json not found; reverting '$DbInstanceId' in region '$Region'."
}

# --- Credentials ---
$who = Invoke-Aws sts get-caller-identity --region $Region --output json
if ($AwsExit -ne 0) { throw "AWS credentials not configured/invalid. Run 'aws configure' first.`n$who" }

# --- Make the instance private again ---
Write-Host "== Disabling public accessibility on $DbInstanceId ==" -ForegroundColor Cyan
$mod = Invoke-Aws rds modify-db-instance --db-instance-identifier $DbInstanceId --no-publicly-accessible --apply-immediately --region $Region --query "DBInstance.DBInstanceIdentifier" --output text
if ($AwsExit -ne 0) { throw "Failed to modify the RDS instance.`n$mod" }

# --- Remove the ingress rule (if we know the SG + CIDR) ---
if (-not $rdsSgId) {
    $rdsSgId = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region `
        --query "DBInstances[0].VpcSecurityGroups[0].VpcSecurityGroupId" --output text
}
if ($rdsSgId -and $rdsSgId -ne "None" -and $Cidr) {
    Write-Host "== Removing ingress 3306 from $Cidr on $rdsSgId ==" -ForegroundColor Cyan
    $res = Invoke-Aws ec2 revoke-security-group-ingress --group-id $rdsSgId --protocol tcp --port 3306 --cidr $Cidr --region $Region
    if ($AwsExit -eq 0) {
        Write-Host "Ingress rule removed."
    } elseif ($res -match "InvalidPermission.NotFound") {
        Write-Host "Ingress rule already absent."
    } else {
        Write-Warning "Could not remove ingress rule; remove it manually.`n$res"
    }
} else {
    Write-Warning "No CIDR known to revoke. If you opened a rule, remove 3306 from the RDS SG manually."
}

Write-Host "Waiting for the instance to finish applying the change..." -ForegroundColor Cyan
$null = Invoke-Aws rds wait db-instance-available --db-instance-identifier $DbInstanceId --region $Region

if (Test-Path $pubStateFile) { Remove-Item $pubStateFile -Force }

Write-Host ""
Write-Host "RDS is private again. Local access revoked." -ForegroundColor Green
