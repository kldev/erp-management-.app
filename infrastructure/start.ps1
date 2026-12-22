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
.EXAMPLE
./start.ps1 -Perf
#>
[CmdletBinding(DefaultParameterSetName = 'Up')]
param(
    # Create .env from .env.example. An existing file is not overwritten.
    [Parameter(ParameterSetName = 'InitEnv')][switch]$InitEnv,
    # Start the database, the API, the made-up outside services and the front end, which reloads after each change.
    [Parameter(ParameterSetName = 'Dev')][switch]$Dev,
    # Add sample people, customers, suppliers, products with their stock, orders, invoices, and purchases, when -Dev has already run once. Data that is already there does not change.
    [Parameter(ParameterSetName = 'Seed')][switch]$Seed,
    # REPLACE the whole database with a large made-up one for measuring performance, when -Dev has already run once. All data in it is lost. The administrator stays the same. For a small one again: -Clean, -Dev, -Seed.
    [Parameter(ParameterSetName = 'Perf')][switch]$Perf,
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

# The old database works until the new one is ready, so a failure changes nothing.
function Update-DatabaseWithPerf {
    $name = $env:DB_NAME
    if (-not $name) {
        $name = Get-Content $envFile | Where-Object { $_ -match '^DB_NAME=' } |
            ForEach-Object { ($_ -replace '^DB_NAME=').Trim() } | Select-Object -Last 1
    }
    if (-not $name) { $name = 'erp' }
    $new = "${name}_new"
    $perf = Join-Path (Split-Path $PSScriptRoot) 'erp.perf'

    Invoke-Compose @('up', '-d', '--wait', 'postgres')
    Invoke-Compose @('exec', '-T', 'postgres', 'dropdb', '-U', 'postgres', '--if-exists', '--force', $new)
    Invoke-Compose @('run', '--rm', '-e', "DB_NAME=$new", 'db-roles')
    # In the container of the API, so Java is not needed here. The program is built outside the sources.
    Invoke-Compose @('run', '--rm', '--no-deps', '-e', "PERF_DB_NAME=$new", '-w', '/erp/erp.perf',
        '-v', "${perf}:/erp/erp.perf", '-v', '/erp/erp.perf/target', '-v', "${envFile}:/erp/infrastructure/.env:ro",
        'api', 'sh', '-c', 'sh mvnw --batch-mode -q -DskipTests package && exec java -jar target/erp-perf.jar')

    Invoke-Compose @('stop', 'api')
    Invoke-Compose @('exec', '-T', 'postgres', 'dropdb', '-U', 'postgres', '--if-exists', '--force', $name)
    Invoke-Compose @('exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-v', 'ON_ERROR_STOP=1',
        '-c', "alter database $new rename to $name")
    Invoke-Compose @('restart', 'web', 'fakes')
    Invoke-Compose @('up', '-d', '--wait', 'api', 'web', 'fakes')
    Write-Host "The database $name is now the large one. The application: http://localhost:3000"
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
    'Perf' { Update-DatabaseWithPerf }
    'Seed' { Invoke-Compose @('run', '--rm', 'seed') }
}
exit 0
