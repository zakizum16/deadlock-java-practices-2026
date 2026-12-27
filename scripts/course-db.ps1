[CmdletBinding()]
param(
    [ValidateSet('Init', 'Start', 'Stop', 'Check', 'Env', 'ApplySchema', 'Restore', 'TestInit', 'TestEnv')]
    [string]$Action = 'Check',
    [string]$Backup,
    [string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin'
)
$ErrorActionPreference = 'Stop'
# No services, registry edits, production connections or external binds.
$Root = Join-Path $env:LOCALAPPDATA 'DeadlockCourseworkDev'
$Data = Join-Path $Root 'pgdata'
$Keys = Join-Path $Root 'keys'
$Port = 55432
$Db = 'deadlock_coursework'
$HostName = '127.0.0.1'
$Admin = 'coursework_local_admin'
$App = 'coursework_app'
$Marker = Join-Path $Root 'coursework-cluster-v1'
$Repo = (Get-Item $PSScriptRoot).Parent.FullName
if (!$Backup) {
    $Backup = Join-Path (Split-Path $Repo) 'Deadlock\evidence\backup\deadlock_public.backup'
}
function P([string]$name) { return (Join-Path $PgBin ($name + '.exe')) }
function Checked([string]$operation) { if ($LASTEXITCODE -ne 0) { throw "$operation failed: $LASTEXITCODE" } }
function New-Secret {
    $b = New-Object byte[] 36
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($b) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($b)
}
function Save-Secret([string]$name, [string]$plain) {
    ConvertTo-SecureString $plain -AsPlainText -Force | ConvertFrom-SecureString |
        Set-Content -LiteralPath (Join-Path $Keys ($name + '.dpapi')) -Encoding Ascii
}
function Read-Secret([string]$name) {
    $cipher = (Get-Content -LiteralPath (Join-Path $Keys ($name + '.dpapi')) -Raw).Trim()
    $ss = ConvertTo-SecureString $cipher
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($ss)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}
function Require-Marker {
    if (!(Test-Path -LiteralPath $Marker -PathType Leaf) -or
        (Get-Content -LiteralPath $Marker -Raw).Trim() -ne 'DeadlockCourseworkDev:v1') {
        throw 'Not an initialized, script-owned coursework cluster.'
    }
}
function Start-Local {
    Require-Marker
    & (P 'pg_ctl') status -D $Data 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { return }
    $ctlArgs = 'start -D "{0}" -o "-h 127.0.0.1 -p {1}" -l "{2}" -w -t 45' -f $Data,$Port,(Join-Path $Root 'postgres.log')
    $ctl = Start-Process -FilePath (P 'pg_ctl') -ArgumentList $ctlArgs -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $Root 'ctl-start.out') -RedirectStandardError (Join-Path $Root 'ctl-start.err')
    if (!$ctl.WaitForExit(65000) -or $ctl.ExitCode -ne 0) { throw 'Unable to start isolated coursework database. See postgres.log.' }
}
function Assert-Identity {
    # Authenticate with this cluster's unique secret, then verify its own data dir.
    $actual = & (P 'psql') -X -w -A -t -h $HostName -p $Port -U $Admin -d postgres -v ON_ERROR_STOP=1 -c 'SHOW data_directory;'
    Checked 'cluster identity'
    if ([IO.Path]::GetFullPath($actual.Trim()) -ne [IO.Path]::GetFullPath($Data)) {
        throw 'Unexpected PostgreSQL data directory; no operation performed.'
    }
}
function Sql([string]$database, [string]$sql) {
    $sql | & (P 'psql') -X -w -q -h $HostName -p $Port -U $Admin -d $database -v ON_ERROR_STOP=1
    Checked 'coursework SQL'
}
function Apply-Extra([string]$database = $Db) {
    $rules = Join-Path $Repo 'db\05_trigger.sql'
    & (P 'psql') -X -w -q -h $HostName -p $Port -U $Admin -d $database -v ON_ERROR_STOP=1 -f $rules
    Checked 'statistics integrity rules'
    $extra = Join-Path $Repo 'db\10_web_accounts.sql'
    if (Test-Path -LiteralPath $extra -PathType Leaf) {
        & (P 'psql') -X -w -q -h $HostName -p $Port -U $Admin -d $database -v ON_ERROR_STOP=1 -f $extra
        Checked 'web_accounts schema'
        Sql $database ('GRANT SELECT, INSERT, DELETE, UPDATE (password_hash, session_version) ON public.web_accounts TO ' + $App + ';')
    }
}
function Check-Db {
    $env:PGPASSWORD = Read-Secret 'app'
    $query = @'
SELECT current_database() AS database, current_user AS app, inet_server_port() AS port;
SELECT rel AS table_name, n AS rows FROM (
 SELECT 'matches' rel, count(*) n FROM matches UNION ALL
 SELECT 'match_players',count(*) FROM match_players UNION ALL
 SELECT 'players',count(*) FROM players UNION ALL SELECT 'heroes',count(*) FROM heroes UNION ALL
 SELECT 'items',count(*) FROM items UNION ALL SELECT 'abilities',count(*) FROM abilities UNION ALL
 SELECT 'item_purchases',count(*) FROM item_purchases UNION ALL
 SELECT 'ability_upgrades',count(*) FROM ability_upgrades UNION ALL
 SELECT 'player_snapshots',count(*) FROM player_snapshots) c ORDER BY rel;
SELECT (SELECT count(*) FROM (SELECT match_id FROM match_players GROUP BY match_id HAVING count(*) <> 12) n) AS matches_with_nonstandard_roster,
       (SELECT count(*) FROM pg_constraint WHERE contype='f' AND connamespace='public'::regnamespace) AS checked_foreign_keys,
       (SELECT rolsuper OR rolcreatedb OR rolcreaterole FROM pg_roles WHERE rolname=current_user) AS app_is_privileged;
'@
    $query | & (P 'psql') -X -w -h $HostName -p $Port -U $App -d $Db -v ON_ERROR_STOP=1
    Checked 'coursework counts'
}
function Restore-EmptyDatabase([string]$database, [switch]$SchemaOnly) {
    if ($database -notin @('deadlock_coursework','deadlock_coursework_test')) { throw 'Unexpected target.' }
    $digest = (Get-FileHash -LiteralPath $Backup -Algorithm SHA256).Hash
    if ($digest -ne 'F3E0B8BC1C00AB1F8541E286D89D8A1D7EC7F2D9BA3B051B9D026996DB4CBB0C') { throw 'Wrong backup hash.' }
    $rows = & (P 'psql') -X -w -A -t -h $HostName -p $Port -U $Admin -d $database -v ON_ERROR_STOP=1 -c "SELECT count(*) FROM pg_class WHERE relnamespace='public'::regnamespace AND relkind IN ('r','p','v','S','m','f');"
    Checked 'ensure schema empty'
    if ($rows.Trim() -ne '0') { throw 'Refusing to overwrite objects in a non-empty public schema.' }
    $toc = & (P 'pg_restore') --list $Backup
    Checked 'read archive TOC'
    # template0 already supplies an empty public schema; keep it, skip only its CREATE and COMMENT.
    $tocPath = Join-Path $Root 'reviewed-restore.list'
    $toc | Where-Object { $_ -notmatch '^\d+; \d+ \d+ SCHEMA - public ' -and $_ -notmatch '^\d+; \d+ \d+ COMMENT - SCHEMA public ' } | Set-Content -LiteralPath $tocPath -Encoding Ascii
    $argsRestore = @('--exit-on-error','--single-transaction','--no-owner','--no-acl','--use-list',$tocPath,'-w','-h',$HostName,'-p',$Port,'-U',$Admin,'-d',$database)
    if ($SchemaOnly) { $argsRestore += '--schema-only' }
    $argsRestore += $Backup
    & (P 'pg_restore') @argsRestore
    Checked 'transactional restore'
    Sql $database "REVOKE ALL ON DATABASE $database FROM PUBLIC; GRANT CONNECT ON DATABASE $database TO coursework_app;"
    Sql $database @'
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO coursework_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.heroes, public.players, public.matches, public.items, public.abilities,
    public.match_players, public.item_purchases, public.ability_upgrades, public.player_snapshots TO coursework_app;
GRANT SELECT ON public.v_hero_match_stats, public.v_purchase_details TO coursework_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO coursework_app;
'@
    Apply-Extra $database
    if (!$SchemaOnly) {
        $env:PGPASSWORD = Read-Secret 'app'
        $count = & (P 'psql') -X -w -A -t -h $HostName -p $Port -U $App -d $database -v ON_ERROR_STOP=1 -c 'SELECT count(*) FROM public.matches;'
        Checked 'baseline count'
        if ($count.Trim() -ne '60') { throw 'Original snapshot did not yield the expected 60 matches.' }
        Set-Content -LiteralPath (Join-Path $Root 'restored.ok') -Encoding Ascii -Value "SHA256=$digest;matches=60"
        Check-Db
    }
}

if (!(Test-Path -LiteralPath (P 'pg_ctl') -PathType Leaf)) { throw "pg_ctl missing from $PgBin" }
if ($Action -in @('Env','TestEnv')) {
    if ($Action -eq 'TestEnv') { $Db = 'deadlock_coursework_test' }
    Require-Marker
    $env:DB_URL = "jdbc:postgresql://127.0.0.1:$Port/$Db"
    $env:DB_USERNAME = $App
    $env:DB_PASSWORD = Read-Secret 'app'
    Write-Output "Loaded coursework DB variables for this PowerShell process ($Db on 127.0.0.1:$Port)."
    return
}
$oldPwd = $env:PGPASSWORD
$oldClientEncoding = $env:PGCLIENTENCODING
$oldOptions = $env:PGOPTIONS
try {
    $env:PGCLIENTENCODING = 'UTF8'; $env:PGOPTIONS = ''
    if ($Action -eq 'Init') {
        if (Test-Path -LiteralPath $Marker) {
            Require-Marker
            if (Test-Path -LiteralPath (Join-Path $Root 'restored.ok')) {
                Start-Local; $env:PGPASSWORD = Read-Secret 'admin'; Assert-Identity; Apply-Extra; Check-Db
                return
            }
            throw 'Earlier initialization is incomplete. Inspect the private cluster log; do not overwrite existing data.'
        }
        if (Test-Path -LiteralPath $Root) { throw 'Refusing to overwrite an existing data directory.' }
        if (!(Test-Path -LiteralPath $Backup -PathType Leaf)) { throw "Provide -Backup pointing to deadlock_public.backup." }
        $digest = (Get-FileHash -LiteralPath $Backup -Algorithm SHA256).Hash
        if ($digest -ne 'F3E0B8BC1C00AB1F8541E286D89D8A1D7EC7F2D9BA3B051B9D026996DB4CBB0C') {
            throw 'Unexpected backup hash. This script only initializes the reviewed original snapshot.'
        }
        $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,$Port)
        try { $listener.Start() } finally { $listener.Stop() }
        New-Item -ItemType Directory -Path $Root -ErrorAction Stop | Out-Null
        $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
        & icacls.exe $Root /inheritance:r /grant:r ("*" + $sid + ':(OI)(CI)F') '*S-1-5-18:(OI)(CI)F' | Out-Null
        Checked 'private project data ACL'
        New-Item -ItemType Directory -Path $Keys | Out-Null
        $adminPass = New-Secret; $appPass = New-Secret
        Save-Secret 'admin' $adminPass; Save-Secret 'app' $appPass
        $pwFile = Join-Path $Keys 'initdb.one-time'
        try {
            [IO.File]::WriteAllText($pwFile,$adminPass+[Environment]::NewLine,[Text.Encoding]::ASCII)
            & (P 'initdb') -D $Data --encoding=UTF8 --locale=C --auth=scram-sha-256 --username=$Admin --pwfile=$pwFile
            Checked 'initdb'
        } finally { if (Test-Path -LiteralPath $pwFile) { Remove-Item -LiteralPath $pwFile } }
        Set-Content -LiteralPath $Marker -Value 'DeadlockCourseworkDev:v1' -Encoding Ascii
        Start-Local
        $env:PGPASSWORD = $adminPass
        Assert-Identity
        # The random string uses Base64 with no quote characters. Never put it in argv or logs.
        Sql 'postgres' ("CREATE ROLE " + $App + " LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION PASSWORD '" + $appPass + "';")
        & (P 'createdb') -w -h $HostName -p $Port -U $Admin --template=template0 $Db
        Checked 'createdb'
        Restore-EmptyDatabase $Db
    } elseif ($Action -eq 'Stop') {
        Require-Marker
        # Only the pidfile of this isolated cluster is used.
        & (P 'pg_ctl') -D $Data stop -m fast -w -t 45; Checked 'pg_ctl stop'
    } else {
        Require-Marker
        if ($Action -eq 'Start') { Start-Local; $env:PGPASSWORD=Read-Secret 'admin'; Assert-Identity }
        elseif ($Action -eq 'TestInit') {
            Start-Local
            $env:PGPASSWORD=Read-Secret 'admin'; Assert-Identity
            $testName = 'deadlock_coursework_test'
            $exists = & (P 'psql') -X -w -A -t -h $HostName -p $Port -U $Admin -d postgres -v ON_ERROR_STOP=1 -c "SELECT count(*) FROM pg_database WHERE datname='deadlock_coursework_test';"
            Checked 'test database existence'
            if ($exists.Trim() -eq '0') {
                & (P 'createdb') -w -h $HostName -p $Port -U $Admin --template=template0 $testName
                Checked 'create separate test database'
                Restore-EmptyDatabase $testName -SchemaOnly
                Sql $testName 'GRANT TEMP ON DATABASE deadlock_coursework_test TO coursework_app;'
                Set-Content -LiteralPath (Join-Path $Root 'test-ready.ok') -Encoding Ascii -Value $testName
            } elseif (!(Test-Path -LiteralPath (Join-Path $Root 'test-ready.ok'))) {
                throw 'Pre-existing test database not initialized by this script.'
            }
            Apply-Extra $testName
            Write-Output 'Separate test database deadlock_coursework_test ready.'
        }
        elseif ($Action -eq 'Restore') {
            $env:PGPASSWORD=Read-Secret 'admin'; Assert-Identity
            if (Test-Path -LiteralPath (Join-Path $Root 'restored.ok')) { throw 'Coursework data already restored.' }
            Restore-EmptyDatabase $Db
        }
        elseif ($Action -eq 'ApplySchema') { $env:PGPASSWORD=Read-Secret 'admin'; Assert-Identity; Apply-Extra }
        elseif ($Action -eq 'Check') { $env:PGPASSWORD=Read-Secret 'admin'; Assert-Identity; Check-Db }
    }
} finally {
    $env:PGPASSWORD = $oldPwd
    $env:PGCLIENTENCODING = $oldClientEncoding
    $env:PGOPTIONS = $oldOptions
}
