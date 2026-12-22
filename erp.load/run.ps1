#Requires -Version 7
<#
.SYNOPSIS
Measures the demo with the large database. Keep the commands in line with run.sh.

.DESCRIPTION
Needs the demo with the large database: ../showcase/start.ps1 -Perf
Every measurement adds orders and invoices. To start again from the same data, remove the demo and fill it again.
Settings, as environment variables: PEOPLE, CROWD (requests a second), and in seconds PAUSE,
WARM_UP and DURATION.

.PARAMETER Scenario
workday: 100 people of every role on an ordinary day (default)
same-goods: 100 sellers want the same five products, more than there are
too-many: 1000 requests a second more join an ordinary day, and then they go away

.PARAMETER Check
Only check that the data is right
#>
[CmdletBinding()]
param(
    [ValidateSet('workday', 'same-goods', 'too-many')]
    [string] $Scenario = 'workday',
    [switch] $Check
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$showcase = Join-Path $PSScriptRoot '../showcase'
$name = 'erp-showcase-load'

# Always the project of the demo, so a measurement never writes to another database.
# Without declared parameters, or PowerShell would take short options like -d for its own.
function Invoke-Compose {
    $input | & docker compose --project-directory $showcase --profile load @args
}

function Test-Data {
    Get-Content -Raw (Join-Path $PSScriptRoot 'check.sql') |
        Invoke-Compose exec -T postgres psql -q -U postgres -d erp
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

# Processor time and the clock of the container in seconds, and memory in MB without the file cache.
function Get-Usage([string] $Service) {
    $usage = @{ Cpu = 0.0; Clock = 0.0; Memory = 0.0 }
    $cache = 0.0
    $lines = Invoke-Compose exec -T $Service cat /sys/fs/cgroup/cpu.stat /sys/fs/cgroup/memory.current /sys/fs/cgroup/memory.stat /proc/uptime
    foreach ($line in $lines) {
        switch -Regex ($line) {
            '^usage_usec (\d+)$' { $usage.Cpu = [double] $Matches[1] / 1e6 }
            '^inactive_file (\d+)$' { $cache = [double] $Matches[1] }
            '^(\d+)$' { $usage.Memory = [double] $Matches[1] }
            # Always with a dot, whatever the language of the system.
            '^(\d+\.\d+) \d+\.\d+$' { $usage.Clock = [double]::Parse($Matches[1], [cultureinfo]::InvariantCulture) }
        }
    }
    $usage.Memory = ($usage.Memory - $cache) / 1MB
    $usage
}

# When each container has started, so another answer after a measurement means a restart.
function Get-Started {
    $containers = foreach ($service in 'api', 'postgres', 'web', 'fakes') { Invoke-Compose ps -q $service }
    (& docker inspect -f '{{.Name}} {{.State.StartedAt}}' @containers) -join "`n"
}

function Assert-LargeDemo {
    $running = (Test-Path (Join-Path $showcase '.env')) -and (Invoke-Compose ps -q --status running api)
    if (-not $running) {
        [Console]::Error.WriteLine('The demo is not running. Start it with: ../showcase/start.ps1 -Perf')
        exit 1
    }
    $large = Invoke-Compose exec -T postgres psql -U postgres -d erp -tAc 'select count(*) > 1000 from (select from app.products limit 1001) product'
    if ($large -ne 't') {
        [Console]::Error.WriteLine('The demo has the sample data, and a measurement needs the large database.')
        [Console]::Error.WriteLine('To remove it and fill the large one: ../showcase/start.ps1 -Clean, then ../showcase/start.ps1 -Perf')
        exit 1
    }
}

function Measure-Demo {
    $warmUp = [int] ($env:WARM_UP ? $env:WARM_UP : 10)
    $duration = [int] ($env:DURATION ? $env:DURATION : 60)
    $services = 'api', 'postgres', 'web', 'fakes'

    & docker rm -f $name *> $null
    $running = Get-Started
    try {
        Invoke-Compose --progress quiet run -d --name $name load run --quiet "/scripts/$Scenario.js" | Out-Null
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

        Write-Host 'Signing in...'
        while (-not ((& docker logs $name 2>&1) -match 'People are signed in')) {
            if ((& docker inspect -f '{{.State.Running}}' $name) -ne 'true') {
                & docker logs $name
                exit 1
            }
            Start-Sleep -Milliseconds 500
        }
        Write-Host "Warming up for $warmUp s, then measuring for $duration s..."
        Start-Sleep -Seconds $warmUp
        $before = @{}
        foreach ($service in $services) { $before[$service] = Get-Usage $service }
        # Two seconds less, so that the second reading still falls into the measured time.
        Start-Sleep -Seconds ($duration - 2)
        $used = foreach ($service in $services) {
            $now = Get-Usage $service
            $processors = ($now.Cpu - $before[$service].Cpu) / ($now.Clock - $before[$service].Clock)
            '{0,-10} {1,6:N2} vCPU {2,6:N0} MB' -f $service, $processors, $now.Memory
        }

        $code = [int] (& docker wait $name)
        & docker logs $name 2>&1 | ForEach-Object { "$_" } | Where-Object { $_ -notmatch 'People are signed in' }
        ''
        $used
        ''
        Test-Data
        if ((Get-Started) -ne $running) {
            [Console]::Error.WriteLine('A container has restarted during the measurement.')
            exit 1
        }
        # Not zero, when a limit of the scenario was exceeded.
        if ($code -ne 0) { exit $code }
    } finally {
        & docker rm -f $name *> $null
    }
}

Assert-LargeDemo
if ($Check) { Test-Data } else { Measure-Demo }
