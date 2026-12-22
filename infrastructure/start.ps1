#!/usr/bin/env pwsh
#Requires -Version 7
<#
.SYNOPSIS
Runs the local database, with -Dev also the API and the front end. Keep the commands in line with start.sh.
.EXAMPLE
./start.ps1 -InitEnv
.EXAMPLE
./start.ps1
.EXAMPLE
./start.ps1 -Dev
.EXAMPLE
./start.ps1 -Seed
#>
[CmdletBinding(DefaultParameterSetName = 'Up')]
param(
    # Create .env from .env.example. An existing file is not overwritten.
    [Parameter(ParameterSetName = 'InitEnv')][switch]$InitEnv,
    # Start the database, the API, the made-up outside services and the front end, which reloads after each change.
    [Parameter(ParameterSetName = 'Dev')][switch]$Dev,
    # Add sample people, customers, suppliers, products with their stock, orders, invoices, and purchases, when -Dev has already run once. Data that is already there does not change.
    [Parameter(ParameterSetName = 'Seed')][switch]$Seed,
    # Show the containers.
    [Parameter(ParameterSetName = 'Status')][switch]$Status,
    # Follow the logs.
    [Parameter(ParameterSetName = 'Logs')][switch]$Logs,
    # Stop everything. The data stays.
    [Parameter(ParameterSetName = 'Stop')][switch]$Stop,
    # Remove the containers together with ALL data.
    [Parameter(ParameterSetName = 'Clean')][switch]$Clean
)

$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '.env'

function Invoke-Compose {
    param([Parameter(Mandatory)][string[]]$Arguments)
    & docker compose --project-directory $PSScriptRoot --profile dev @Arguments
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

if ($InitEnv) {
    if (Test-Path $envFile) {
        Write-Host '.env already exists, not overwriting.'
    }
    else {
        Copy-Item (Join-Path $PSScriptRoot '.env.example') $envFile
        Write-Host '.env created from .env.example.'
    }
    exit 0
}

if (-not (Test-Path $envFile)) {
    [Console]::Error.WriteLine('Missing .env. Run: ./start.ps1 -InitEnv')
    exit 1
}

switch ($PSCmdlet.ParameterSetName) {
    'Status' { Invoke-Compose @('ps', '-a') }
    'Logs' { Invoke-Compose @('logs', '-f') }
    'Stop' { Invoke-Compose @('down') }
    'Clean' { Invoke-Compose @('down', '-v', '--remove-orphans') }
    'Up' {
        Invoke-Compose @('up', '-d', '--wait', 'postgres')
        Invoke-Compose @('run', '--rm', 'db-roles')
        Invoke-Compose @('ps')
    }
    'Dev' {
        Invoke-Compose @('up', '-d', '--wait', 'api', 'web', 'fakes')
        Write-Host 'The application: http://localhost:3000'
    }
    'Seed' { Invoke-Compose @('run', '--rm', 'seed') }
}
exit 0
