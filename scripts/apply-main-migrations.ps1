# Pokrenuti iz obične PowerShell konzole. Lozinka se unosi skriveno, nikada kao argument.
[CmdletBinding()]
param([string]$PostgresBin = 'C:\Program Files\PostgreSQL\19\bin',
      [string]$BackupDirectory = 'C:\IAM-Backup', [string]$AdminUser = 'postgres')
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$projectPath = Split-Path -Parent $PSScriptRoot
$pgArgs = @('-X','-w','-h','localhost','-p','5432','-U',$AdminUser,'-d','iam_db','-v','ON_ERROR_STOP=1')
$previousPassword = [Environment]::GetEnvironmentVariable('PGPASSWORD','Process')
$previousTimeout = [Environment]::GetEnvironmentVariable('PGCONNECT_TIMEOUT','Process')
$appProcess = $null
function Invoke-Sql([string]$Sql) {
    $result = & "$PostgresBin\psql.exe" @pgArgs -tAc $Sql
    if ($LASTEXITCODE -ne 0) { throw 'SQL provera nije uspela. Izvršavanje je prekinuto.' }
    return ($result -join "`n").Trim()
}
Push-Location $projectPath
try {
    foreach ($tool in @('psql.exe','pg_dump.exe','pg_restore.exe')) {
        if (-not (Test-Path "$PostgresBin\$tool")) { throw "Nedostaje PostgreSQL alat: $tool" }
    }
    foreach ($migration in @('005_session_security_version.sql','006_application_privileges.sql')) {
        if (-not (Test-Path "docs\database\$migration")) { throw "Nedostaje migracija: $migration" }
    }
    $backupPath = [IO.Path]::GetFullPath($BackupDirectory)
    if ($backupPath.TrimEnd('\') -eq $projectPath -or $backupPath.StartsWith($projectPath.TrimEnd('\')+'\',[StringComparison]::OrdinalIgnoreCase)) {
        throw 'Backup mora biti izvan projektnog repozitorijuma.'
    }
    if (-not $env:IAM_DB_PASSWORD) {
        $env:IAM_DB_PASSWORD = [Environment]::GetEnvironmentVariable('IAM_DB_PASSWORD','User')
    }
    if (-not $env:IAM_DB_PASSWORD) { throw 'Nedostaje IAM_DB_PASSWORD za kasnije pokretanje aplikacije.' }
    $env:PGCONNECT_TIMEOUT = '5'
    $securePassword = Read-Host "Lozinka PostgreSQL administratora ($AdminUser)" -AsSecureString
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    try { $env:PGPASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer); $securePassword.Dispose() }
    if ((Invoke-Sql "SELECT rolsuper FROM pg_roles WHERE rolname=current_user") -ne 't') {
        throw 'SQL 006 zahteva PostgreSQL superuser nalog. Baza nije promenjena.'
    }
    $tables = "'users','roles','user_roles','resources','access_requests','access_grants','audit_logs'"
    if ((Invoke-Sql "SELECT count(*)=7 AND bool_and(tablename IN ($tables)) FROM pg_tables WHERE schemaname='public'") -ne 't') {
        throw 'Glavna baza nema očekivanih sedam tabela. Prekinuto radi ručne provere.'
    }
    Write-Host ('Kolona iz migracije 005 postoji: ' + (Invoke-Sql "SELECT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name='users' AND column_name='security_version')"))
    Write-Host ('Vlasnik audit tabele: ' + (Invoke-Sql "SELECT tableowner FROM pg_tables WHERE schemaname='public' AND tablename='audit_logs'"))
    # Zaustavljaju se samo Java procesi prepoznati kao ovaj IAM projekat.
    $iamProcesses = @(Get-CimInstance Win32_Process | Where-Object {
        $_.Name -match '^java(w)?\.exe$' -and $_.CommandLine -and
        $_.CommandLine.Contains($projectPath) -and
        $_.CommandLine -match 'IamPortalApplication|iam-portal.*\.jar|spring-boot:run'
    })
    $listeners = @(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)
    foreach ($listener in $listeners) {
        if ($listener.OwningProcess -notin @($iamProcesses | ForEach-Object ProcessId)) {
            throw 'Port 8080 koristi neprepoznat proces. Zaustavite IAM ručno pa ponovite skriptu.'
        }
    }
    foreach ($process in $iamProcesses) { Stop-Process -Id $process.ProcessId -Force; Wait-Process -Id $process.ProcessId -ErrorAction SilentlyContinue }
    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { throw 'Port 8080 nije oslobođen.' }
    New-Item -ItemType Directory -Path $backupPath -Force | Out-Null
    $stamp = Get-Date -Format 'yyyyMMdd_HHmmss_fff'
    $archive = Join-Path $backupPath "iam_db_before_005_006_$stamp.dump"
    & "$PostgresBin\pg_dump.exe" -w -h localhost -p 5432 -U $AdminUser -d iam_db --format=custom --file=$archive
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $archive) -or (Get-Item $archive).Length -eq 0) { throw 'Backup nije uspeo. Migracije nisu pokrenute.' }
    & "$PostgresBin\pg_restore.exe" --list $archive | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Backup arhiva nije čitljiva. Migracije nisu pokrenute.' }
    Write-Host "Backup je napravljen i čitljiv: $archive"
    # Kontrolni otisci ostaju samo u memoriji; ne ispisuju podatke korisnika.
    $fingerprintSql = @'
SELECT 'users', count(*), md5(coalesce(string_agg((to_jsonb(t)-'security_version')::text,'' ORDER BY id),'')) FROM public.users t
'@
    foreach ($table in @('roles','user_roles','resources','access_requests','access_grants','audit_logs')) {
        $fingerprintSql += " UNION ALL SELECT '$table',count(*),md5(coalesce(string_agg(to_jsonb(t)::text,'' ORDER BY to_jsonb(t)::text),'')) FROM public.$table t"
    }
    $before = Invoke-Sql $fingerprintSql
    foreach ($migration in @('005_session_security_version.sql','006_application_privileges.sql')) {
        & "$PostgresBin\psql.exe" @pgArgs -f "docs\database\$migration"
        if ($LASTEXITCODE -ne 0) { throw "Migracija $migration nije uspela. Dalji koraci nisu izvršeni." }
    }
    if ((Invoke-Sql $fingerprintSql) -cne $before) { throw 'Kontrolni otisci podataka se razlikuju. Ne pokretati aplikaciju pre provere.' }
    $verification = @'
SELECT
 (SELECT count(*)=7 AND bool_and(tableowner='iam_owner') FROM pg_tables WHERE schemaname='public')
 AND EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name='users' AND column_name='security_version' AND data_type='bigint' AND is_nullable='NO' AND column_default='0')
 AND (SELECT pg_get_userbyid(datdba)='iam_owner' FROM pg_database WHERE datname=current_database())
 AND (SELECT pg_get_userbyid(nspowner)='iam_owner' FROM pg_namespace WHERE nspname='public')
 AND NOT EXISTS (SELECT 1 FROM pg_auth_members WHERE member=(SELECT oid FROM pg_roles WHERE rolname='iam_user'))
 AND NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname='iam_user' AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls))
 AND has_table_privilege('iam_user','public.audit_logs','SELECT')
 AND has_table_privilege('iam_user','public.audit_logs','INSERT')
 AND NOT has_table_privilege('iam_user','public.audit_logs','UPDATE,DELETE,TRUNCATE')
 AND NOT has_schema_privilege('iam_user','public','CREATE')
 AND NOT has_database_privilege('iam_user',current_database(),'CREATE');
'@
    if ((Invoke-Sql $verification) -ne 't') { throw 'Provera konačne šeme ili privilegija nije uspela.' }
    Write-Host 'Migracije proverene; sedam tabela; postojeći podaci očuvani; audit zaštićen od izmene i brisanja aplikacionim nalogom.'
    # Administratorska tajna ne sme biti nasleđena u Maven/Java procesu.
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    & .\mvnw.cmd -B -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Pakovanje aplikacije nije uspelo. Migracije su primenjene, aplikacija nije pokrenuta.' }
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { (Get-Command java.exe).Source }
    $jar = Join-Path $projectPath 'target\iam-portal-0.0.1-SNAPSHOT.jar'
    $appProcess = Start-Process -FilePath $java -ArgumentList @('-jar',('"'+$jar+'"'),'--server.port=8080','--spring.datasource.url=jdbc:postgresql://localhost:5432/iam_db','--spring.datasource.username=iam_user','--spring.jpa.hibernate.ddl-auto=validate','--spring.profiles.active=default') -WorkingDirectory $projectPath -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $backupPath "iam_start_$stamp.log") -RedirectStandardError (Join-Path $backupPath "iam_start_$stamp.error.log")
    $ready = $false
    for ($attempt=0; $attempt -lt 90; $attempt++) {
        $appProcess.Refresh()
        if ($appProcess.HasExited) { throw 'Aplikacija se ugasila. Proverite startup log u backup direktorijumu.' }
        try {
            $response = Invoke-WebRequest 'http://localhost:8080/login' -UseBasicParsing -TimeoutSec 2
            if ($response.StatusCode -eq 200 -and $response.Content -match 'name="username"') { $ready=$true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) { throw 'Login stranica nije dostupna u predviđenom roku.' }
    Write-Host "Uspešno: http://localhost:8080/login (HTTP 200), PID $($appProcess.Id). PostgreSQL ostaje uključen."
} catch {
    if ($null -ne $appProcess -and -not $appProcess.HasExited) { Stop-Process -Id $appProcess.Id -Force -ErrorAction SilentlyContinue }
    Write-Error $_
    exit 1
} finally {
    [Environment]::SetEnvironmentVariable('PGPASSWORD',$previousPassword,'Process')
    [Environment]::SetEnvironmentVariable('PGCONNECT_TIMEOUT',$previousTimeout,'Process')
    Pop-Location
}
