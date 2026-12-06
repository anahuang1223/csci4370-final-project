# Member 5 - Recall_UPCs(upc) index benchmark
#
# Run from the repository root while the mysql Docker Compose service is running:
#   powershell -ExecutionPolicy Bypass -File docs\performance\matching\run-upc-benchmark.ps1
#
# 1. Confirms the populated catalog is loaded and idx_recall_upcs_upc does not exist yet.
# 2. Runs upc-benchmark.sql once as a warm-up and five measured times (baseline).
# 3. Creates idx_recall_upcs_upc on Recall_UPCs(upc).
# 4. Repeats the identical warm-up and five measured runs (optimized).
# Raw EXPLAIN ANALYZE output is saved next to this script as
# upc-baseline.txt and upc-optimized.txt. The index stays in place afterwards.

$here = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location (Resolve-Path (Join-Path $here '..\..\..'))

# Runs SQL through stdin so no quotes have to be passed to docker
function Invoke-Mysql([string]$Sql) {
    $result = $Sql | docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u dbuser -N -B dbfinalproject'
    if ($LASTEXITCODE -ne 0) { Pop-Location; throw "MySQL command failed: $Sql" }
    return $result
}

function Invoke-Benchmark([string]$OutputName) {
    $lines = @()
    foreach ($round in 0..5) {
        $label = if ($round -eq 0) { 'WARM-UP' } else { "RUN $round" }
        Write-Host "  $label"
        $lines += "===== $label ====="
        $lines += docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u dbuser dbfinalproject < /tmp/upc-benchmark.sql'
        if ($LASTEXITCODE -ne 0) { Pop-Location; throw 'Benchmark run failed.' }
        $lines += ''
    }
    $path = Join-Path $here $OutputName
    [System.IO.File]::WriteAllLines($path, [string[]]$lines)
    Write-Host "Saved $path"
}

# Preconditions
$upcRows = [int](Invoke-Mysql 'SELECT COUNT(*) FROM Recall_UPCs;')
if ($upcRows -eq 0) { Pop-Location; throw 'Recall_UPCs is empty. Load database/seeds/data.sql first.' }

$hasIndex = [int](Invoke-Mysql "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = 'dbfinalproject' AND table_name = 'Recall_UPCs' AND index_name = 'idx_recall_upcs_upc';")
if ($hasIndex -gt 0) {
    Pop-Location
    throw 'idx_recall_upcs_upc already exists, so a baseline cannot be measured. Nothing was changed.'
}

Write-Host "Recall_UPCs rows: $upcRows. Index not present yet - measuring baseline."
docker compose cp (Join-Path $here 'upc-benchmark.sql') mysql:/tmp/upc-benchmark.sql
if ($LASTEXITCODE -ne 0) { Pop-Location; throw 'Could not copy upc-benchmark.sql into the mysql container.' }

Invoke-Benchmark 'upc-baseline.txt'

Write-Host 'Creating idx_recall_upcs_upc on Recall_UPCs(upc)...'
Invoke-Mysql 'CREATE INDEX idx_recall_upcs_upc ON Recall_UPCs (upc);' | Out-Null
Invoke-Mysql 'SHOW INDEX FROM Recall_UPCs;' | ForEach-Object { Write-Host "  $_" }

Write-Host 'Measuring with the index:'
Invoke-Benchmark 'upc-optimized.txt'

Pop-Location
Write-Host 'Done. Both result files are in docs\performance\matching.'
