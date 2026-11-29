<#
.SYNOPSIS
    Provisions an Amazon RDS for MySQL instance for HelloApp production.

.DESCRIPTION
    Uses the AWS CLI to create:
      * a DB security group ('helloapp-rds-sg') in the default VPC that allows MySQL
        (3306) ONLY from the EC2 instance's security group (read from instance-state.json).
        The database is NOT publicly accessible.
      * a db.t3.micro MySQL RDS instance (Free-Tier eligible) with database 'helloapp_prod'.

    All created resource identifiers are written to deploy\aws\rds-state.json, which
    deploy-app.ps1 consumes to build the .env shipped to the EC2 instance.

    The master password is NEVER stored in rds-state.json or committed. Pass it via
    -MasterPassword (or let the script prompt for it). Keep it safe - deploy-app.ps1
    needs it again to generate the runtime .env.

.NOTES
    Requires: AWS CLI v2 configured with credentials (run `aws configure` first) and
    RDS + EC2 permissions. provision-ec2.ps1 must have been run first (for the EC2 SG).
    Free Tier: db.t3.micro + 20 GB gp2 storage is free for 750 hrs/month for 12 months.
    Author: vikash.k.prasad
#>

[CmdletBinding()]
param(
    [string]$Region         = "us-east-1",
    [string]$DbInstanceId   = "helloapp-prod-db",
    [string]$DbName         = "helloapp_prod",
    [string]$MasterUsername = "helloapp_admin",
    [string]$MasterPassword,
    [string]$DbInstanceClass = "db.t3.micro",
    [int]$AllocatedStorage  = 20,
    [string]$EngineVersion  = "8.0",
    [string]$RdsSgName      = "helloapp-rds-sg"
)

# Native (aws.exe) commands may write to stderr on expected "not found" probes; we
# handle failures explicitly via $LASTEXITCODE instead of letting them terminate.
$ErrorActionPreference = "Continue"

$env:AWS_DEFAULT_OUTPUT = "json"
if (-not $env:AWS_DEFAULT_REGION) { $env:AWS_DEFAULT_REGION = $Region }

function Invoke-Aws {
    <# Runs the AWS CLI, merging stderr into the returned text. Sets $script:AwsExit. #>
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$CliArgs)
    $out = & aws @CliArgs 2>&1
    $script:AwsExit = $LASTEXITCODE
    return ($out | Out-String).Trim()
}

$here           = Split-Path -Parent $MyInvocation.MyCommand.Path
$instanceState  = Join-Path $here "instance-state.json"
$rdsStateFile   = Join-Path $here "rds-state.json"

# --- Credentials ---
Write-Host "== Verifying AWS credentials ==" -ForegroundColor Cyan
$who = Invoke-Aws sts get-caller-identity --region $Region --output json
if ($AwsExit -ne 0) { throw "AWS credentials not configured/invalid. Run 'aws configure' first.`n$who" }
Write-Host $who

# --- Resolve the EC2 security group (the only source allowed to reach RDS) ---
if (-not (Test-Path $instanceState)) {
    throw "instance-state.json not found. Run provision-ec2.ps1 first so the EC2 security group exists."
}
$ec2State = Get-Content $instanceState -Raw | ConvertFrom-Json
$ec2SgId  = $ec2State.sgId
if (-not $ec2SgId) { throw "sgId missing from instance-state.json." }
Write-Host "EC2 security group (DB client): $ec2SgId"

# --- Default VPC ---
$vpcId = Invoke-Aws ec2 describe-vpcs --filters "Name=isDefault,Values=true" --region $Region --query "Vpcs[0].VpcId" --output text
if ($AwsExit -ne 0 -or -not $vpcId -or $vpcId -eq "None") { throw "No default VPC found in $Region.`n$vpcId" }
Write-Host "Using default VPC: $vpcId"

# --- Master password ---
if (-not $MasterPassword) {
    $secure = Read-Host "Enter a master password for the RDS MySQL instance" -AsSecureString
    $MasterPassword = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}
if ($MasterPassword.Length -lt 8) { throw "RDS master password must be at least 8 characters." }

# --- DB security group (3306 from the EC2 SG only) ---
Write-Host "== Ensuring RDS security group '$RdsSgName' ==" -ForegroundColor Cyan
$rdsSgId = Invoke-Aws ec2 describe-security-groups --filters "Name=group-name,Values=$RdsSgName" "Name=vpc-id,Values=$vpcId" --region $Region --query "SecurityGroups[0].GroupId" --output text
if ($AwsExit -ne 0 -or -not $rdsSgId -or $rdsSgId -eq "None") {
    $rdsSgId = Invoke-Aws ec2 create-security-group --group-name $RdsSgName --description "HelloApp RDS MySQL access" --vpc-id $vpcId --region $Region --query "GroupId" --output text
    if ($AwsExit -ne 0) { throw "Failed to create RDS security group.`n$rdsSgId" }
    Write-Host "Created RDS security group: $rdsSgId"
} else {
    Write-Host "RDS security group already exists: $rdsSgId"
}

# Authorize MySQL (3306) from the EC2 SG; duplicates are treated as success.
$res = Invoke-Aws ec2 authorize-security-group-ingress --group-id $rdsSgId --protocol tcp --port 3306 --source-group $ec2SgId --region $Region
if ($AwsExit -eq 0) {
    Write-Host "Authorized MySQL (3306) from EC2 SG $ec2SgId."
} elseif ($res -match "InvalidPermission.Duplicate") {
    Write-Host "MySQL (3306) from EC2 SG $ec2SgId already authorized."
} else {
    throw "Failed to authorize RDS ingress from $ec2SgId.`n$res"
}

# --- Create the RDS instance (idempotent: reuse if it already exists) ---
Write-Host "== Ensuring RDS instance '$DbInstanceId' ==" -ForegroundColor Cyan
$exists = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].DBInstanceStatus" --output text
if ($AwsExit -eq 0 -and $exists -and $exists -ne "None") {
    Write-Host "RDS instance already exists (status: $exists). Reusing it."
} else {
    Write-Host "Creating RDS MySQL instance (this can take several minutes)..." -ForegroundColor Cyan
    $create = Invoke-Aws rds create-db-instance `
        --db-instance-identifier $DbInstanceId `
        --db-instance-class $DbInstanceClass `
        --engine mysql `
        --engine-version $EngineVersion `
        --master-username $MasterUsername `
        --master-user-password $MasterPassword `
        --allocated-storage $AllocatedStorage `
        --db-name $DbName `
        --vpc-security-group-ids $rdsSgId `
        --no-publicly-accessible `
        --backup-retention-period 7 `
        --storage-type gp2 `
        --region $Region `
        --tags "Key=Name,Value=HelloApp-RDS" `
        --query "DBInstance.DBInstanceIdentifier" --output text
    if ($AwsExit -ne 0) { throw "Failed to create RDS instance.`n$create" }
    Write-Host "Create request accepted for: $create"
}

Write-Host "Waiting for the RDS instance to become available (this may take 5-10 min)..." -ForegroundColor Cyan
$null = Invoke-Aws rds wait db-instance-available --db-instance-identifier $DbInstanceId --region $Region
if ($AwsExit -ne 0) { throw "Timed out waiting for the RDS instance to become available." }

# --- Read the endpoint ---
$endpoint = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].Endpoint.Address" --output text
$port     = Invoke-Aws rds describe-db-instances --db-instance-identifier $DbInstanceId --region $Region --query "DBInstances[0].Endpoint.Port" --output text
if (-not $endpoint -or $endpoint -eq "None") { throw "Could not resolve the RDS endpoint." }

$jdbcUrl = "jdbc:mysql://${endpoint}:${port}/${DbName}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"

# --- Persist non-secret state (password is intentionally NOT stored) ---
$state = [ordered]@{
    region         = $Region
    dbInstanceId   = $DbInstanceId
    endpoint       = $endpoint
    port           = $port
    dbName         = $DbName
    masterUsername = $MasterUsername
    jdbcUrl        = $jdbcUrl
    rdsSgId        = $rdsSgId
    ec2SgId        = $ec2SgId
    createdAt      = (Get-Date).ToString("o")
}
$state | ConvertTo-Json | Out-File -Encoding utf8 $rdsStateFile

Write-Host ""
Write-Host "==================== RDS PROVISIONING COMPLETE ====================" -ForegroundColor Green
Write-Host "DB instance : $DbInstanceId"
Write-Host "Endpoint    : ${endpoint}:${port}"
Write-Host "Database    : $DbName"
Write-Host "Username    : $MasterUsername"
Write-Host "JDBC URL    : $jdbcUrl"
Write-Host "RDS SG      : $rdsSgId (3306 from EC2 SG $ec2SgId only)"
Write-Host "State saved : $rdsStateFile (password NOT stored)"
Write-Host ""
Write-Host "Next: run  .\deploy-app.ps1 -DbPassword '<the master password>'" -ForegroundColor Yellow
