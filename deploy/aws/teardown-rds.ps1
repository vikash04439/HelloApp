<#
.SYNOPSIS
    Tears down the Amazon RDS for MySQL resources created for HelloApp production.

.DESCRIPTION
    Deletes the RDS instance and the RDS security group recorded in rds-state.json,
    then removes the local rds-state.json file. By default no final snapshot is taken
    (fastest, no lingering snapshot storage). Pass -FinalSnapshot to keep one.

.NOTES
    Run teardown-ec2.ps1 separately to remove the EC2 instance/SG/key pair.
    Author: vikash.k.prasad
#>

[CmdletBinding()]
param(
    [switch]$FinalSnapshot
)

$ErrorActionPreference = "Continue"

# Force a valid output format so an invalid ~/.aws/config default can't break teardown.
$env:AWS_DEFAULT_OUTPUT = "json"

function Invoke-Aws {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$CliArgs)
    $out = & aws @CliArgs 2>&1
    $script:AwsExit = $LASTEXITCODE
    return ($out | Out-String).Trim()
}

$here         = Split-Path -Parent $MyInvocation.MyCommand.Path
$rdsStateFile = Join-Path $here "rds-state.json"

if (-not (Test-Path $rdsStateFile)) { throw "No rds-state.json found; nothing to tear down." }
$state  = Get-Content $rdsStateFile -Raw | ConvertFrom-Json
$region = $state.region

Write-Host "== Deleting RDS instance $($state.dbInstanceId) ==" -ForegroundColor Cyan
if ($FinalSnapshot) {
    $snapId = "$($state.dbInstanceId)-final-$((Get-Date).ToString('yyyyMMddHHmmss'))"
    $null = Invoke-Aws rds delete-db-instance --db-instance-identifier $state.dbInstanceId `
        --final-db-snapshot-identifier $snapId --region $region
    Write-Host "Delete requested with final snapshot '$snapId'."
} else {
    $null = Invoke-Aws rds delete-db-instance --db-instance-identifier $state.dbInstanceId `
        --skip-final-snapshot --delete-automated-backups --region $region
    Write-Host "Delete requested (no final snapshot)."
}

Write-Host "Waiting for the RDS instance to be deleted (this may take several minutes)..." -ForegroundColor Cyan
$null = Invoke-Aws rds wait db-instance-deleted --db-instance-identifier $state.dbInstanceId --region $region
Write-Host "RDS instance deleted."

Write-Host "== Deleting RDS security group $($state.rdsSgId) ==" -ForegroundColor Cyan
# Retry: the DB ENI can take a moment to detach after deletion.
for ($i = 1; $i -le 6; $i++) {
    $null = Invoke-Aws ec2 delete-security-group --group-id $state.rdsSgId --region $region
    if ($AwsExit -eq 0) { Write-Host "RDS security group deleted."; break }
    Start-Sleep -Seconds 10
}

Remove-Item $rdsStateFile -Force
Write-Host "RDS teardown complete." -ForegroundColor Green
