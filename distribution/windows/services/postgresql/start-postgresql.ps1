param(
    [string] $BaseDirectory,
    [string] $PostgresRoot,
    [int] $Port = 0
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'PostgreSql.Common.ps1')
$pgRoot = Resolve-PostgresRoot $PostgresRoot
$paths = Resolve-TatuPaths $BaseDirectory
$metadata = Assert-CompletedCluster $paths $pgRoot
if ($Port -eq 0) { $Port = [int]$metadata.port }
if ($Port -lt 1024 -or $Port -gt 65535) { throw 'A porta deve estar entre 1024 e 65535.' }
$credentials = Read-PortableCredentials $paths
$pgCtl = Join-Path $pgRoot 'bin\pg_ctl.exe'
$pgReady = Join-Path $pgRoot 'bin\pg_isready.exe'
$psql = Join-Path $pgRoot 'bin\psql.exe'
$alreadyRunning = Test-PgCtlRunning $pgCtl $paths.Data
if (-not $alreadyRunning) { Test-PortFree $Port }
if (-not (Test-Path -LiteralPath $paths.Logs)) { New-Item -ItemType Directory -Path $paths.Logs -Force | Out-Null }

$oldPassword = $env:PGPASSWORD
try {
    if (-not $alreadyRunning) {
        Invoke-Pg $pgCtl @('start', '-D', $paths.Data, '-l', $paths.Log, '-o', "-h 127.0.0.1 -p $Port", '-w', '-t', '30')
    }
    & $pgReady -h 127.0.0.1 -p $Port -d tatuwallet_portable -U tatuwallet_app *> $null
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL portátil não ficou pronto na porta $Port. Consulte $($paths.Log)." }

    $env:PGPASSWORD = $credentials.appPassword
    $query = "SELECT current_database() || '|' || current_setting('port') || '|' || current_setting('listen_addresses') || '|' || current_setting('server_version_num');"
    $identity = & $psql -X -A -t -v ON_ERROR_STOP=1 -h 127.0.0.1 -p $Port -U $credentials.appUser -d tatuwallet_portable -c $query
    if ($LASTEXITCODE -ne 0) { throw 'pg_isready respondeu, mas a autenticação SCRAM da aplicação falhou.' }
    $parts = $identity.Trim() -split '\|', 4
    if ($parts.Count -ne 4 -or $parts[0] -ne 'tatuwallet_portable' -or [int]$parts[1] -ne $Port -or
        $parts[2] -ne '127.0.0.1' -or -not $parts[3].StartsWith('180')) {
        throw 'A conexão autenticada respondeu, mas não pertence ao cluster portátil registrado.'
    }
    $env:PGPASSWORD = $credentials.adminPassword
    $serverData = & $psql -X -A -t -v ON_ERROR_STOP=1 -h 127.0.0.1 -p $Port -U $credentials.adminUser -d tatuwallet_portable -c "SELECT current_setting('data_directory');"
    if ($LASTEXITCODE -ne 0 -or [IO.Path]::GetFullPath($serverData.Trim()) -ne [IO.Path]::GetFullPath($paths.Data)) {
        throw 'O cluster responde, mas data_directory não corresponde ao diretório portátil registrado.'
    }
    Write-Output "PostgreSQL portátil ativo e autenticado em 127.0.0.1:$Port; cluster: $($paths.Data)"
} finally {
    $env:PGPASSWORD = $oldPassword
}

