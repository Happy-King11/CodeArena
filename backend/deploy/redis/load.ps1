param([string]$RedisHost = '127.0.0.1', [int]$Port = 6379)
$ErrorActionPreference = 'Stop'
$source = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $PSScriptRoot 'functions/codearena_seckill_v1.lua')
$library = $source | redis-cli -h $RedisHost -p $Port --raw -x FUNCTION LOAD REPLACE
if ($LASTEXITCODE -ne 0 -or $library -ne 'codearena_seckill_v1') { throw "Function load failed $library" }
redis-cli -h $RedisHost -p $Port FUNCTION LIST LIBRARYNAME codearena_seckill_v1
