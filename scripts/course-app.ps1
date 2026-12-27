[CmdletBinding()]
param([ValidateSet('Build','Test','Start','Stop','Status','Smoke','Credential','Logs')][string]$Action='Status',
      [int]$Port=18080)
$ErrorActionPreference='Stop'
if ($Port -lt 1024 -or $Port -gt 65535) { throw 'Choose a TCP port in 1024..65535.' }
$Repo=(Get-Item $PSScriptRoot).Parent.FullName
$Runtime=Join-Path $env:LOCALAPPDATA 'DeadlockCourseworkDev'
$Jar=Join-Path $Repo 'target\deadlock-stats-1.0.0.jar'
$Db=Join-Path $PSScriptRoot 'course-db.ps1'
$Email='admin@coursework.invalid'
$base="http://127.0.0.1:$Port"
function Maven {
    $cmd=Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($cmd) {return $cmd.Source}
    $idea=Get-ChildItem 'C:\Program Files\JetBrains\IntelliJ IDEA*\plugins\maven\lib\maven3\bin\mvn.cmd' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($idea) {return $idea.FullName}
    throw 'Install Maven 3.9+ or use the bundled Maven in IntelliJ IDEA.'
}
function Invoke-Build([string[]]$Goals) {
    Push-Location $Repo
    try { & (Maven) -B -ntp @Goals; if ($LASTEXITCODE -ne 0) {throw "Maven failed: $LASTEXITCODE"} }
    finally {Pop-Location}
}
function Own() {
    if (!(Test-Path -LiteralPath (Join-Path $Runtime 'coursework-cluster-v1'))) {throw 'Initialize course-db.ps1 -Action Init first.'}
}
function AppCredential {
    Own
    $path=Join-Path $Runtime 'keys\web-admin.dpapi'
    if (!(Test-Path -LiteralPath $path)) {
        $b=New-Object byte[] 30; $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
        try {$rng.GetBytes($b)} finally {$rng.Dispose()}
        $s=ConvertTo-SecureString ([Convert]::ToBase64String($b)) -AsPlainText -Force
        $s | ConvertFrom-SecureString | Set-Content -LiteralPath $path -Encoding Ascii
    }
    $secret=ConvertTo-SecureString (Get-Content -LiteralPath $path -Raw).Trim()
    return [PSCredential]::new($Email,$secret)
}
function Proc() {
    $f=Join-Path $Runtime 'course-app.json'
    if (!(Test-Path -LiteralPath $f)) {return $null}
    $saved=Get-Content -LiteralPath $f -Raw | ConvertFrom-Json
    $p=Get-Process -Id $saved.ProcessId -ErrorAction SilentlyContinue
    if (!$p -or $p.ProcessName -ne 'java' -or $p.StartTime.ToUniversalTime().Ticks.ToString() -ne $saved.UtcTicks) {return $null}
    return $p
}
function Smoke {
    $cookie=New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $cred=AppCredential
    $t=Invoke-RestMethod "$base/api/auth/csrf" -WebSession $cookie
    $hdr=@{}; $hdr[$t.header]=$t.token
    $payload=@{email=$cred.UserName;password=$cred.GetNetworkCredential().Password}|ConvertTo-Json -Compress
    $who=Invoke-RestMethod "$base/api/auth/login" -WebSession $cookie -Method Post -Headers $hdr -ContentType 'application/json' -Body $payload
    $summary=Invoke-RestMethod "$base/api/stats/overview" -WebSession $cookie
    $m=Invoke-RestMethod "$base/api/matches?size=2" -WebSession $cookie
    $t=Invoke-RestMethod "$base/api/auth/csrf" -WebSession $cookie; $hdr=@{};$hdr[$t.header]=$t.token
    # Only a synthetic identifier well outside public game accounts; delete only a row we created.
    $demoId=[long]7000000000000000 + [long](Get-Random -Maximum 1000000000)
    $resource="$base/api/players/$demoId"; $created=$false
    try {
        $anon=0
        try { Invoke-WebRequest "$base/api/stats/overview" -UseBasicParsing -ErrorAction Stop | Out-Null } catch { $anon=[int]$_.Exception.Response.StatusCode }
        if($anon -ne 401){ throw "Expected anonymous HTTP 401, got $anon" }
        $new=@{accountId=$demoId;name='coursework-smoke-fixture'}|ConvertTo-Json -Compress
        $c=Invoke-WebRequest "$base/api/players" -WebSession $cookie -Method Post -Headers $hdr -ContentType 'application/json' -Body $new -UseBasicParsing
        if([int]$c.StatusCode -ne 201){throw 'Expected HTTP 201'}; $created=$true
        $g=Invoke-WebRequest $resource -WebSession $cookie -UseBasicParsing
        $changed=@{accountId=$demoId;name='coursework-smoke-updated'}|ConvertTo-Json -Compress
        $put=Invoke-WebRequest $resource -WebSession $cookie -Method Put -Headers $hdr -ContentType 'application/json' -Body $changed -UseBasicParsing
        if(($put.Content|ConvertFrom-Json).name -ne 'coursework-smoke-updated'){throw 'PUT did not update the fixture'}
    } finally {if($created){$del=Invoke-WebRequest $resource -WebSession $cookie -Method Delete -Headers $hdr -UseBasicParsing}}
    $missing=0
    try { Invoke-WebRequest $resource -WebSession $cookie -UseBasicParsing -ErrorAction Stop | Out-Null } catch {$missing=[int]$_.Exception.Response.StatusCode}
    if($missing -ne 404){throw "Expected deleted record to return 404, got $missing"}
    $logout=Invoke-WebRequest "$base/api/auth/logout" -WebSession $cookie -Method Post -Headers $hdr -UseBasicParsing
    $top=@($summary.mostPlayedHeroes)[0]
    [PSCustomObject]@{authenticated=$true;role=($who.roles -join ',');anonymous=$anon;matches=$summary.matches;players=$summary.players;participants=$summary.participants;listed=$m.content.Count;topHero=$top.name;topAppearances=$top.played;topWins=$top.victories;create=[int]$c.StatusCode;read=[int]$g.StatusCode;update=[int]$put.StatusCode;delete=[int]$del.StatusCode;missing=$missing;logout=[int]$logout.StatusCode}
}
if ($Action -eq 'Build') {Invoke-Build @('clean','package');return}
if ($Action -eq 'Test') {
    & $Db -Action TestInit
    & $Db -Action TestEnv
    $env:DEADLOCK_SYNC_PG_TEST='true'
    $env:DEADLOCK_SYNC_TEST_URL=$env:DB_URL
    $env:DEADLOCK_SYNC_TEST_USER=$env:DB_USERNAME
    $env:DEADLOCK_SYNC_TEST_PASSWORD=$env:DB_PASSWORD
    try {Invoke-Build @('clean','verify')} finally {
        Remove-Item Env:DEADLOCK_SYNC_PG_TEST,Env:DEADLOCK_SYNC_TEST_URL,Env:DEADLOCK_SYNC_TEST_USER,Env:DEADLOCK_SYNC_TEST_PASSWORD,Env:DB_PASSWORD -ErrorAction SilentlyContinue
    }
    return
}
Own
if ($Action -eq 'Credential') {AppCredential;return}
if ($Action -eq 'Smoke') {Smoke;return}
if ($Action -eq 'Logs') {
    $file=Join-Path $Runtime 'app.log'
    if(Test-Path -LiteralPath $file){Get-Content -LiteralPath $file -Tail 35};return
}
$p=Proc
if ($Action -eq 'Status') {if($p){"Running: PID $($p.Id) ($base)"}else{'Stopped'};return}
if ($Action -eq 'Stop') {if($p){Stop-Process -Id $p.Id -ErrorAction Stop; $p.WaitForExit(15000)|Out-Null};'Stopped';return}
if ($p) {throw 'The coursework application is already running. Use Status or Stop.'}
$rebuild = !(Test-Path -LiteralPath $Jar -PathType Leaf)
if (!$rebuild) {
    $built = (Get-Item -LiteralPath $Jar).LastWriteTimeUtc
    $rebuild = [bool](Get-ChildItem (Join-Path $Repo 'src\main'),(Join-Path $Repo 'pom.xml') -Recurse -File |
        Where-Object LastWriteTimeUtc -gt $built | Select-Object -First 1)
}
if ($rebuild) {Invoke-Build @('-DskipTests','package')}
& $Db -Action Start
& $Db -Action ApplySchema
& $Db -Action Env
$cred=AppCredential
try {
    $env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL=$cred.UserName
    $env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD=$cred.GetNetworkCredential().Password
    $env:PORT="$Port";$env:DEADLOCK_SYNC_ENABLED='true';$env:DEADLOCK_SYNC_ONCE='false'
    $stdout=Join-Path $Runtime 'app.log'; $stderr=Join-Path $Runtime 'app-errors.log'
    $process=Start-Process -FilePath (Get-Command java.exe).Source -ArgumentList @('-jar',('"' + $Jar + '"')) -WorkingDirectory $Repo -RedirectStandardOutput $stdout -RedirectStandardError $stderr -WindowStyle Hidden -PassThru
    @{ProcessId=$process.Id;UtcTicks=$process.StartTime.ToUniversalTime().Ticks.ToString();Port=$Port} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $Runtime 'course-app.json') -Encoding Ascii
    $ready=$false
    for ($i=0;$i -lt 45;$i++) {
        if ($process.HasExited) {throw "Application exited. Inspect $stdout and $stderr"}
        try { $null=Invoke-RestMethod "$base/api/auth/csrf" -TimeoutSec 2; $ready=$true;break } catch {Start-Sleep -Seconds 1}
    }
    if (!$ready) {throw 'Readiness not confirmed: see course-app.ps1 -Action Logs.'}
    "Ready: $base ; periodic import enabled (10 minutes while running)."
} finally {
    Remove-Item Env:DB_PASSWORD,Env:DEADLOCK_BOOTSTRAP_ADMIN_EMAIL,Env:DEADLOCK_BOOTSTRAP_ADMIN_PASSWORD,Env:PORT,Env:DEADLOCK_SYNC_ENABLED,Env:DEADLOCK_SYNC_ONCE -ErrorAction SilentlyContinue
}
