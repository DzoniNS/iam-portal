param(
    [string]$PostgresBin = "C:\Program Files\PostgreSQL\19\bin",
    [string]$MavenRepository = ""
)
$ErrorActionPreference = "Stop"
$projectPath = Split-Path -Parent $PSScriptRoot
$clusterPath = Join-Path $projectPath ".test-postgres"
$started = $false
Push-Location $projectPath
try {
    if (Get-NetTCPConnection -LocalPort 55432 -State Listen -ErrorAction SilentlyContinue) {
        throw "Port 55432 is already in use. Stop the existing test instance before running this script."
    }
    if (-not (Test-Path (Join-Path $clusterPath "PG_VERSION"))) {
        # Test-only cluster: trust authentication is restricted to local loopback.
        & (Join-Path $PostgresBin "initdb.exe") -D $clusterPath -U iam_test -A trust --no-locale -E UTF8
        if ($LASTEXITCODE -ne 0) { throw "Test cluster initialization failed." }
    }
    & (Join-Path $PostgresBin "pg_ctl.exe") -D $clusterPath -l (Join-Path $clusterPath "server.log") -o "-h 127.0.0.1 -p 55432" -w start
    if ($LASTEXITCODE -ne 0) { throw "Test cluster did not start." }
    $started = $true
    $databaseExists = & (Join-Path $PostgresBin "psql.exe") -w -h 127.0.0.1 -p 55432 -U iam_test -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='iam_test'"
    if ($LASTEXITCODE -ne 0) { throw "Test cluster check failed." }
    if ($databaseExists -ne "1") {
        & (Join-Path $PostgresBin "createdb.exe") -w -h 127.0.0.1 -p 55432 -U iam_test iam_test
        if ($LASTEXITCODE -ne 0) { throw "Test database creation failed." }
    }
    $mavenArgs = @("-B")
    if ($MavenRepository) { $mavenArgs += "-Dmaven.repo.local=$MavenRepository" }
    $mavenArgs += @("clean", "verify")
    & .\mvnw.cmd @mavenArgs
    $testExit = $LASTEXITCODE
    if ($testExit -ne 0) { throw "Maven verification failed (exit $testExit)." }
    & (Join-Path $PostgresBin "psql.exe") -w -h 127.0.0.1 -p 55432 -U iam_test -d iam_test -c "SELECT tablename FROM pg_tables WHERE schemaname='public' ORDER BY tablename;"
    if ($LASTEXITCODE -ne 0) { throw "Schema check failed." }
} finally {
    if ($started) {
        & (Join-Path $PostgresBin "pg_ctl.exe") -D $clusterPath -m fast -w stop
    }
    Pop-Location
}
