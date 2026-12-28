[CmdletBinding()]
param([string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin',
      [ValidateSet('Check','Verify','Demo')][string]$Mode = 'Check',
      [switch]$Bundle, [switch]$NoBrowser)
# Run the Compose initialization SQL on a temporary local PostgreSQL cluster.
$ErrorActionPreference = 'Stop'
$originalPath = $env:Path
if ($Bundle) {
    $Mode = 'Demo'
    $PgBin = Join-Path $PSScriptRoot '..\postgres\bin'
    $env:Path = "$PgBin;$env:Path"
    Write-Host 'Starting Deadlock. Please wait...'
}
if (!(Test-Path -LiteralPath (Join-Path $PgBin 'initdb.exe'))) { throw 'PostgreSQL utilities missing.' }
$repo = (Get-Item $PSScriptRoot).Parent.FullName
$testBase = Join-Path $env:LOCALAPPDATA 'DeadlockCourseworkPortableChecks'
$tag = [Guid]::NewGuid().ToString('N')
$testRoot = Join-Path $testBase $tag
$data = Join-Path $testRoot 'data'
$pw = Join-Path $testRoot 'pw.once'
$flag = Join-Path $testRoot 'created-by-current-test'
$port = 55434
if (Test-Path -LiteralPath $testRoot) { throw 'Unexpected validation directory collision.' }
$ports = @($port)
if ($Mode -eq 'Demo') { $ports += 18080 }
foreach ($number in $ports) {
    $t = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,$number)
    try { $t.Start() } catch { throw "Port $number is busy. Close the other demo first." } finally { $t.Stop() }
}
$baseOriginal = $env:COURSEWORK_DDL_DIR
$appOriginal = $env:COURSEWORK_APP_PASSWORD
$pwdOriginal = $env:PGPASSWORD
$optionsOriginal = $env:PGOPTIONS
function Require-Code([string]$action) { if ($LASTEXITCODE -ne 0) { throw "$action failed: $LASTEXITCODE" } }
function Random-Text {
    $b = New-Object byte[] 36; $r = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $r.GetBytes($b) } finally { $r.Dispose() }; return [Convert]::ToBase64String($b)
}
function Start-LocalDemo {
    $env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD = (Random-Text).Substring(0,12)
    $env:DEADLOCK_BOOTSTRAP_READER_EMAIL = 'user@coursework.invalid'
    $env:DEADLOCK_BOOTSTRAP_READER_PASSWORD = (Random-Text).Substring(0,12)
    $url = 'http://127.0.0.1:18080/'
    $log = Join-Path $testRoot 'app.log'
    $app = Start-Process -FilePath (Join-Path $repo 'java\bin\java.exe') -ArgumentList '-jar app.jar' -WorkingDirectory $repo -WindowStyle Hidden -PassThru -RedirectStandardOutput $log -RedirectStandardError (Join-Path $testRoot 'java.err')
    try {
        $limit = [DateTime]::UtcNow.AddSeconds(120)
        while ($true) {
            if ($app.HasExited -or [DateTime]::UtcNow -gt $limit) {
                Get-Content $log,(Join-Path $testRoot 'java.err') -Tail 25
                throw 'Could not start the application.'
            }
            if (Select-String -Path $log -Pattern 'Started DeadlockApplication' -Quiet) {
                try {
                    $response = Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 3
                    if ($response.StatusCode -eq 200) { break }
                } catch { }
            }
            Start-Sleep -Milliseconds 500
        }
        Write-Host ""
        Write-Host "  Deadlock    $url" -ForegroundColor Cyan
        Write-Host "  ADMIN   admin@coursework.invalid    $env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD"
        Write-Host "  USER    user@coursework.invalid     $env:DEADLOCK_BOOTSTRAP_READER_PASSWORD"
        Write-Host ""
        if (!$NoBrowser) {
            try { Start-Process $url } catch { Write-Host "Open $url in a browser." }
        }
        Read-Host 'Press Enter to stop and discard demo changes' | Out-Null
    } finally {
        if (!$app.HasExited) { $app.Kill(); $app.WaitForExit() }
    }
}
function Run-TestSql([string]$user, [string]$database,[string]$query) {
    $query | & (Join-Path $PgBin 'psql.exe') -X -w -q -h 127.0.0.1 -p $port -U $user -d $database -v ON_ERROR_STOP=1
    Require-Code 'SQL'
}
$original = @{}
foreach ($key in @('DB_URL','DB_USERNAME','DB_PASSWORD','DEADLOCK_SYNC_PG_TEST','DEADLOCK_SYNC_TEST_URL',
                   'DEADLOCK_SYNC_TEST_USER','DEADLOCK_SYNC_TEST_PASSWORD','DEADLOCK_BOOTSTRAP_ADMIN_EMAIL',
                   'DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD','DEADLOCK_BOOTSTRAP_READER_EMAIL','DEADLOCK_BOOTSTRAP_READER_PASSWORD',
                   'DEADLOCK_SYNC_ENABLED','DEADLOCK_SYNC_ONCE','PORT')) {
    $original[$key] = [Environment]::GetEnvironmentVariable($key)
}
$started = $false
$okToRemove = $true
try {
    New-Item -ItemType Directory -Force -Path $testBase | Out-Null
    New-Item -ItemType Directory -Path $testRoot | Out-Null
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    & icacls.exe $testRoot /inheritance:r /grant:r ("*" + $sid + ':(OI)(CI)F') '*S-1-5-18:(OI)(CI)F' | Out-Null
    Require-Code 'private ACL'
    Set-Content -LiteralPath $flag -Value $tag -Encoding Ascii
    $adminPass = Random-Text
    $env:PGPASSWORD = $adminPass
    $env:PGOPTIONS = ''
    $env:COURSEWORK_APP_PASSWORD = Random-Text
    $env:COURSEWORK_DDL_DIR = (Join-Path $repo 'db').Replace('\','/')
    try {
        [IO.File]::WriteAllText($pw,$adminPass+[Environment]::NewLine,[Text.Encoding]::ASCII)
        & (Join-Path $PgBin 'initdb.exe') -D $data --encoding=UTF8 --locale=C --auth=scram-sha-256 --username=coursework_local_admin --pwfile=$pw | Out-Null
        Require-Code 'initdb'
    } finally { if (Test-Path -LiteralPath $pw) { Remove-Item -LiteralPath $pw } }
    $okToRemove = $false
    # Wait for the short pg_ctl helper, not its long-running postgres descendant.
    $ctlArgs = 'start -D "{0}" -o "-h 127.0.0.1 -p {1}" -l "{2}" -w -t 45' -f $data,$port,(Join-Path $testRoot 'pg.log')
    $ctl = Start-Process -FilePath (Join-Path $PgBin 'pg_ctl.exe') -ArgumentList $ctlArgs -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $testRoot 'ctl.out') -RedirectStandardError (Join-Path $testRoot 'ctl.err')
    if (!$ctl.WaitForExit(65000)) { throw 'PostgreSQL start timed out.' }
    # Windows PowerShell 5 may lose ExitCode after WaitForExit. Check this cluster directly.
    & (Join-Path $PgBin 'pg_ctl.exe') status -D $data | Out-Null
    Require-Code 'PostgreSQL startup'
    $started = $true
    Write-Output 'Temporary isolated test cluster started.'
    & (Join-Path $PgBin 'createdb.exe') -w -h 127.0.0.1 -p $port -U coursework_local_admin --template=template0 deadlock_coursework
    Require-Code 'createdb'
    & (Join-Path $PgBin 'psql.exe') -X -w -q -h 127.0.0.1 -p $port -U coursework_local_admin -d deadlock_coursework -v ON_ERROR_STOP=1 -f (Join-Path $repo 'scripts\portable\init-db.sql')
    Require-Code 'portable initialization SQL'
    if ($Mode -eq 'Verify') {
        & (Join-Path $PgBin 'createdb.exe') -w -h 127.0.0.1 -p $port -U coursework_local_admin -T deadlock_coursework deadlock_coursework_test
        Require-Code 'test database'
    }
    & (Join-Path $PgBin 'psql.exe') -X -w -q -h 127.0.0.1 -p $port -U coursework_local_admin -d deadlock_coursework -v ON_ERROR_STOP=1 -f (Join-Path $repo 'db\90_demo.sql')
    Require-Code 'optional demo seed'
    $env:PGPASSWORD = $env:COURSEWORK_APP_PASSWORD
    Run-TestSql 'coursework_app' 'deadlock_coursework' @'
DO $$
BEGIN
 IF (SELECT count(*) FROM matches)<>1 OR (SELECT count(*) FROM match_players)<>12
 OR (SELECT count(*) FROM v_hero_match_stats)<>12 OR (SELECT count(*) FROM player_snapshots)<>12
 OR (SELECT count(*) FROM item_purchases)<>12 OR (SELECT count(*) FROM ability_upgrades)<>12
 OR (SELECT count(*) FROM get_inventory_at((SELECT min(participant_id) FROM match_players),100))<>1 THEN
   RAISE EXCEPTION 'Unexpected demo counts';
 END IF;
 IF NOT has_table_privilege(current_user,'public.web_accounts','INSERT') OR
    NOT has_column_privilege(current_user,'public.web_accounts','password_hash','UPDATE') OR
    has_column_privilege(current_user,'public.web_accounts','app_role','UPDATE') OR
    has_schema_privilege(current_user,'public','CREATE') THEN RAISE EXCEPTION 'Unexpected app permissions'; END IF;
 BEGIN
   INSERT INTO item_purchases(participant_id,event_no,item_id,game_time_s,flags)
   SELECT min(participant_id),999,800000000000001,900,0 FROM match_players;
   RAISE EXCEPTION 'Trigger did not reject purchase after match end';
 EXCEPTION WHEN check_violation THEN NULL;
 END;
END $$;
SELECT current_database(), current_user, (SELECT count(*) FROM matches) AS synthetic_matches, (SELECT count(*) FROM match_players) AS synthetic_participations;
'@
    Write-Output 'PostgreSQL checks passed.'
    if ($Mode -ne 'Check') {
        if (!$Bundle) {
            $maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
            if (!$maven) {
                $maven = Get-ChildItem 'C:\Program Files\JetBrains\IntelliJ IDEA*\plugins\maven\lib\maven3\bin\mvn.cmd' -ErrorAction SilentlyContinue | Select-Object -First 1
            }
            if (!$maven) { throw 'Install Maven or IntelliJ IDEA.' }
            $mavenPath = if ($maven -is [IO.FileInfo]) { $maven.FullName } else { $maven.Source }
        }
        $env:DB_URL = "jdbc:postgresql://127.0.0.1:$port/deadlock_coursework"
        $env:DB_USERNAME = 'coursework_app'
        $env:DB_PASSWORD = $env:COURSEWORK_APP_PASSWORD
        $env:DEADLOCK_SYNC_ENABLED = 'false'
        $env:DEADLOCK_SYNC_ONCE = 'false'
        $env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL = $null
        $env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD = $null
        $env:DEADLOCK_BOOTSTRAP_READER_EMAIL = $null
        $env:DEADLOCK_BOOTSTRAP_READER_PASSWORD = $null
        Push-Location $repo
        try {
            if ($Mode -eq 'Verify') {
                $env:DEADLOCK_SYNC_PG_TEST = 'true'
                $env:DEADLOCK_SYNC_TEST_URL = $env:DB_URL + '_test'
                $env:DEADLOCK_SYNC_TEST_USER = $env:DB_USERNAME
                $env:DEADLOCK_SYNC_TEST_PASSWORD = $env:DB_PASSWORD
                & $mavenPath -B -ntp clean verify
                Require-Code 'Maven verify'
            } else {
                $env:PORT = '18080'
                $env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL = 'admin@coursework.invalid'
                if ($Bundle) {
                    Start-LocalDemo
                    return
                }
                & $mavenPath -B -ntp -DskipTests package
                Require-Code 'Maven package'
                $secret = Read-Host 'Temporary admin password (12+ characters, max 72 UTF-8 bytes)' -AsSecureString
                $env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD = [PSCredential]::new('demo',$secret).GetNetworkCredential().Password
                Write-Host 'Open http://127.0.0.1:18080/ as admin@coursework.invalid. Stop with Ctrl+C.'
                & java.exe -jar target/deadlock-stats-1.0.0.jar
                Require-Code 'demo application'
            }
        } finally { Pop-Location }
    }
} finally {
    $env:Path = $originalPath
    foreach ($entry in $original.GetEnumerator()) {
        [Environment]::SetEnvironmentVariable($entry.Key, $entry.Value)
    }
    $env:COURSEWORK_DDL_DIR = $baseOriginal; $env:COURSEWORK_APP_PASSWORD = $appOriginal
    $env:PGPASSWORD = $pwdOriginal; $env:PGOPTIONS = $optionsOriginal
    if ($started) {
        & (Join-Path $PgBin 'pg_ctl.exe') -D $data stop -m fast -w -t 45 | Out-Null
        if ($LASTEXITCODE -eq 0) { $okToRemove = $true }
    }
    # Check the marker and path before removing the temporary cluster.
    if ($okToRemove -and (Test-Path -LiteralPath $flag) -and
        (Get-Content -LiteralPath $flag -Raw).Trim() -eq $tag -and
        $tag -match '^[0-9a-f]{32}$' -and !(Test-Path -LiteralPath (Join-Path $data 'postmaster.pid'))) {
        $resolved = (Resolve-Path -LiteralPath $testRoot).ProviderPath
        $expected = [IO.Path]::GetFullPath((Join-Path $testBase $tag))
        if ($resolved -eq $expected -and (Split-Path $resolved) -eq [IO.Path]::GetFullPath($testBase)) {
            Remove-Item -LiteralPath $resolved -Recurse -Force
        }
    }
}
