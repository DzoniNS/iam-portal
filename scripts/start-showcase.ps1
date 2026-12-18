# Lokalna, trajna i potpuno odvojena demonstracija. Ne pristupa iam_db.
[CmdletBinding()]
param([string]$PostgresBin='C:\Program Files\PostgreSQL\19\bin', [int]$DatabasePort=55433,
      [int]$HttpPort=8081, [string]$ClusterName='.showcase-postgres', [string]$JarPath='')
$ErrorActionPreference='Stop'
$projectPath=Split-Path -Parent $PSScriptRoot
if ($env:IAM_SHOWCASE_ENABLED -ne 'true') { throw 'Potrebno je eksplicitno IAM_SHOWCASE_ENABLED=true.' }
if ($DatabasePort -lt 55433 -or $HttpPort -eq 8080) { throw 'Demonstracija zahteva odvojene portove.' }
if ($ClusterName -notmatch '^\.showcase-postgres(-verification)?$') { throw 'Nepoznat demonstracioni direktorijum.' }
if (-not $env:IAM_DEMO_PASSWORD) {
    $env:IAM_DEMO_PASSWORD=[Environment]::GetEnvironmentVariable('IAM_DEMO_PASSWORD','User')
}
if (-not $env:IAM_DEMO_PASSWORD) { throw 'Postavite IAM_DEMO_PASSWORD u okruženju pre pokretanja.' }
$cluster=Join-Path $projectPath $ClusterName
$pgArgs=@('-X','-w','-h','127.0.0.1','-p',"$DatabasePort",'-U','showcase_admin','-d','iam_showcase','-v','ON_ERROR_STOP=1')
function Check([string]$message) { if ($LASTEXITCODE -ne 0) { throw $message } }
Push-Location $projectPath
try {
    if (Get-NetTCPConnection -LocalPort $HttpPort -State Listen -ErrorAction SilentlyContinue) { throw 'HTTP port je zauzet.' }
    if (-not (Test-Path "$cluster\PG_VERSION")) {
        # Samo izolovani lokalni klaster: ne menja autentifikaciju instaliranog PostgreSQL servera.
        & "$PostgresBin\initdb.exe" -D $cluster -U showcase_admin -A trust --no-locale -E UTF8 | Out-Null
        Check 'Inicijalizacija demonstracionog klastera nije uspela.'
    }
    & "$PostgresBin\pg_ctl.exe" -D $cluster status *> $null
    if ($LASTEXITCODE -ne 0) {
        if (Get-NetTCPConnection -LocalPort $DatabasePort -State Listen -ErrorAction SilentlyContinue) { throw 'Port baze je zauzet drugim procesom.' }
        & "$PostgresBin\pg_ctl.exe" -D $cluster -l "$cluster\server.log" -o "-h 127.0.0.1 -p $DatabasePort" -w start
        Check 'Demonstracioni PostgreSQL nije pokrenut.'
    }
    $exists=& "$PostgresBin\psql.exe" -X -w -h 127.0.0.1 -p $DatabasePort -U showcase_admin -d postgres -tAc "select 1 from pg_database where datname='iam_showcase'"
    Check 'Provera demonstracione baze nije uspela.'
    if ($exists -ne '1') {
        & "$PostgresBin\createdb.exe" -w -h 127.0.0.1 -p $DatabasePort -U showcase_admin iam_showcase
        Check 'Kreiranje demonstracione baze nije uspelo.'
    }
    $count=& "$PostgresBin\psql.exe" @pgArgs -tAc "select count(*) from pg_tables where schemaname='public'"
    Check 'Provera šeme nije uspela.'
    if ([int]$count -eq 0) {
        & "$PostgresBin\psql.exe" @pgArgs -1 -f docs/database/schema.sql | Out-Null
        Check 'Instalacija prazne šeme nije uspela.'
        & "$PostgresBin\psql.exe" @pgArgs -c 'CREATE ROLE iam_user LOGIN;' | Out-Null
        Check 'Kreiranje aplikacionog naloga nije uspelo.'
        & "$PostgresBin\psql.exe" @pgArgs -f docs/database/006_application_privileges.sql | Out-Null
        Check 'Postavljanje vlasništva i privilegija nije uspelo.'
    } elseif ([int]$count -ne 7) { throw 'Nepotpuna šema: potrebna je ručna provera, podaci nisu menjani.' }
    $jar=if($JarPath){[IO.Path]::GetFullPath($JarPath)}else{Join-Path $projectPath 'target\iam-portal-0.0.1-SNAPSHOT.jar'}
    if (-not (Test-Path $jar)) { throw 'Prvo izvršite scripts/test.ps1 da nastane provereni JAR.' }
    # Kopija oslobađa target JAR za budući clean verify.
    Copy-Item -LiteralPath $jar -Destination "$cluster\iam-showcase.jar" -Force
    $java=if($env:JAVA_HOME){Join-Path $env:JAVA_HOME 'bin\java.exe'}else{(Get-Command java.exe).Source}
    $process=Start-Process $java -ArgumentList @('-jar',('"'+$cluster+'\iam-showcase.jar"'),"--server.port=$HttpPort",'--server.address=127.0.0.1','--spring.profiles.active=dev','--iam.demo.enabled=false','--iam.showcase.enabled=true',"--spring.datasource.url=jdbc:postgresql://127.0.0.1:$DatabasePort/iam_showcase",'--spring.datasource.username=iam_user','--spring.datasource.password=','--spring.jpa.hibernate.ddl-auto=validate','--server.servlet.session.cookie.secure=false') -WindowStyle Hidden -PassThru -RedirectStandardOutput "$cluster\application.log" -RedirectStandardError "$cluster\application-error.log"
    $process.Id | Set-Content "$cluster\application.pid"
    $ready=$false
    for($i=0;$i -lt 90;$i++) {
        $process.Refresh(); if($process.HasExited){throw 'Aplikacija se ugasila; proverite lokalni application.log.'}
        try {
            $response=Invoke-WebRequest "http://127.0.0.1:$HttpPort/login" -UseBasicParsing -TimeoutSec 2
            if($response.StatusCode -eq 200 -and (Select-String -LiteralPath "$cluster\application.log" -SimpleMatch 'Started IamPortalApplication' -Quiet)) {$ready=$true;break}
        } catch { }
        Start-Sleep -Seconds 1
    }
    if(-not $ready){throw 'Demonstracija nije spremna u predviđenom roku.'}
    Write-Host "Demonstracija: http://127.0.0.1:$HttpPort/login; PID $($process.Id). Baza iam_db nije menjana."
} finally { Pop-Location }
