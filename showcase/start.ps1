#!/usr/bin/env pwsh
#Requires -Version 7
<#
.SYNOPSIS
Runs the demo: the whole system from images, with sample data. Only Docker is needed. Keep the commands in line with start.sh.
.EXAMPLE
./start.ps1
.EXAMPLE
./start.ps1 -Perf
.EXAMPLE
./start.ps1 -Clean
#>
[CmdletBinding(DefaultParameterSetName = 'Up')]
param(
    # Start with a large made-up database instead of the sample one: 100,000 invoices and 500,000 products.
    [Parameter(ParameterSetName = 'Perf')][switch]$Perf,
    # Show the containers.
    [Parameter(ParameterSetName = 'Status')][switch]$Status,
    # Follow the logs.
    [Parameter(ParameterSetName = 'Logs')][switch]$Logs,
    # Stop everything. The data stays.
    [Parameter(ParameterSetName = 'Stop')][switch]$Stop,
    # Remove the containers together with ALL data of the demo.
    [Parameter(ParameterSetName = 'Clean')][switch]$Clean
)

$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '.env'

function Invoke-Compose {
    param([Parameter(Mandatory)][string[]]$Arguments)
    & docker compose --project-directory $PSScriptRoot --profile seed --profile perf --profile load @Arguments
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

function Invoke-Sql {
    param([Parameter(Mandatory)][string]$Query)
    Invoke-Compose @('exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-d', 'erp', '-v', 'ON_ERROR_STOP=1', '-tAc', $Query)
}

# Tells the databases apart: none yet, the sample one, or the large one.
function Get-DemoData {
    if (-not (Invoke-Sql "select to_regclass('app.products')")) { return 'none' }
    Invoke-Sql ("select case count(*) when 0 then 'none' when 1001 then 'large' else 'sample' end " +
        'from (select from app.products limit 1001) product')
}

function Start-Demo {
    param([Parameter(Mandatory)][string]$Wanted)
    Invoke-Compose @('build')
    Invoke-Compose @('up', '-d', '--wait', 'postgres')
    Invoke-Compose @('run', '--rm', 'db-roles')
    $found = Get-DemoData

    if ($Wanted -eq 'large' -and $found -eq 'sample') {
        [Console]::Error.WriteLine('The demo already has the sample data. To remove it and fill the large database: ./start.ps1 -Clean, then ./start.ps1 -Perf')
        exit 1
    }
    # Before the API, which would add the first account, and the program accepts only an empty database.
    if ($Wanted -eq 'large' -and $found -eq 'none') {
        Invoke-Compose @('run', '--rm', 'perf')
        $found = 'large'
    }
    Invoke-Compose @('up', '-d', '--wait', 'api', 'web', 'fakes')
    if ($found -ne 'large') {
        Invoke-Compose @('run', '--rm', 'seed')
        $found = 'sample'
    }

    $email = Get-Content $envFile | Where-Object { $_ -match '^ERP_ADMIN_EMAIL=' } |
        ForEach-Object { ($_ -replace '^ERP_ADMIN_EMAIL=').Trim() } | Select-Object -Last 1
    if (-not $email) { $email = 'admin@local.io' }
    $port = (Invoke-Compose @('port', 'web', '3000')) -replace '.*:'
    Write-Host ''
    Write-Host "The demo is ready, with the $found data: http://localhost:$port"
    Write-Host "Sign in as $email. The password is ERP_ADMIN_PASSWORD in showcase/.env."
}

if (-not (Test-Path $envFile)) {
    Copy-Item (Join-Path $PSScriptRoot '.env.example') $envFile
    Write-Host '.env created from .env.example.'
}

switch ($PSCmdlet.ParameterSetName) {
    'Up' { Start-Demo 'sample' }
    'Perf' { Start-Demo 'large' }
    'Status' { Invoke-Compose @('ps', '-a') }
    'Logs' { Invoke-Compose @('logs', '-f') }
    'Stop' { Invoke-Compose @('down') }
    'Clean' { Invoke-Compose @('down', '-v', '--remove-orphans') }
}
exit 0
