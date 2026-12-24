# This script runs only in an ephemeral GitHub-hosted Windows job.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
if ($env:GITHUB_ACTIONS -ne 'true' -or $env:RUNNER_ENVIRONMENT -ne 'github-hosted') {
    throw 'Use python backend/tests/integration.py --web on a local Windows development machine.'
}

function Expand-ReleasePackage([string]$Repository, [string]$Tag, [string]$Pattern, [string]$Name) {
    $headers = @{ Authorization = "Bearer $env:GH_TOKEN"; Accept = 'application/vnd.github+json' }
    $release = Invoke-RestMethod "https://api.github.com/repos/$Repository/releases/tags/$Tag" -Headers $headers
    $matchesFound = @($release.assets | Where-Object { $_.name -match $Pattern })
    if ($matchesFound.Count -ne 1) { throw "Expected a single $Name package in $Repository at $Tag" }
    $asset = $matchesFound[0]
    $zip = Join-Path $env:RUNNER_TEMP "$Name.zip"
    $dest = Join-Path $env:RUNNER_TEMP $Name
    Invoke-WebRequest -Uri $asset.browser_download_url -OutFile $zip -MaximumRetryCount 2
    if ((Get-Item $zip).Length -ne $asset.size) { throw "Truncated $Name archive" }
    $hash = (Get-FileHash $zip -Algorithm SHA256).Hash
    if ($asset.digest -and $asset.digest -ne "sha256:$hash") { throw "$Name checksum mismatch" }
    Write-Host "$($asset.name) SHA256 $hash"
    Expand-Archive -LiteralPath $zip -DestinationPath $dest
    return $dest
}

$mysql = Get-ChildItem "$env:ProgramFiles\MySQL\MySQL Server 8*\bin\mysqld.exe" |
    Select-Object -First 1
if (!$mysql) { throw 'MySQL 8 is missing from the runner image.' }
$redis = Expand-ReleasePackage 'redis-windows/redis-windows' '8.2.2' '^Redis-8\.2\.2-Windows-x64-cygwin\.zip$' 'redis-ci'
$nacos = Expand-ReleasePackage 'alibaba/nacos' '2.5.1' '^nacos-server-2\.5\.1\.zip$' 'nacos-ci'
Remove-Item Env:GH_TOKEN
$redisServer = Get-ChildItem $redis -Filter redis-server.exe -Recurse | Select-Object -First 1
if (!$redisServer) { throw 'Redis server executable not found' }
$env:Path = "$($mysql.DirectoryName);$($redisServer.DirectoryName);$env:Path"
Get-Command mysql,mysqld,mysqladmin,redis-cli,redis-server,java,python,node | Select-Object Name, Source
$nacosHome = Join-Path $nacos 'nacos'
$jar = Join-Path $nacosHome 'target/nacos-server.jar'
$conf = ([uri](Join-Path $nacosHome 'conf/')).AbsoluteUri.TrimEnd('/') + '/'
$javaArgs = @(
    '-Xms128m', '-Xmx512m', '-Dnacos.standalone=true', "-Dnacos.home=$nacosHome",
    '-jar', $jar, "--spring.config.additional-location=$conf", '--server.address=127.0.0.1'
)
$server = Start-Process -FilePath java -ArgumentList $javaArgs -PassThru -WindowStyle Hidden -WorkingDirectory $nacosHome
try {
    $ready = $false
    for ($i = 0; $i -lt 90; $i++) {
        if ($server.HasExited) { throw "Nacos exited with code $($server.ExitCode)" }
        try {
            $response = Invoke-WebRequest 'http://127.0.0.1:8848/nacos/v1/console/health/readiness' -TimeoutSec 2
            if ($response.StatusCode -eq 200) { $ready = $true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (!$ready) { throw 'Nacos did not become ready within the startup window.' }
    python backend/tests/integration.py --web
    if ($LASTEXITCODE) { throw "Integration failed with code $LASTEXITCODE" }
} finally {
    if (!$server.HasExited) { $server.Kill($true); $server.WaitForExit(15000) | Out-Null }
}
