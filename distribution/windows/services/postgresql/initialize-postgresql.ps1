param(
    [string] $BaseDirectory,
    [string] $PostgresRoot,
    [ValidateRange(1024, 65535)] [int] $Port = 15433
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'PostgreSql.Common.ps1')
$pgRoot = Resolve-PostgresRoot $PostgresRoot
$paths = Resolve-TatuPaths $BaseDirectory

if (Test-Path -LiteralPath (Join-Path $paths.Data 'PG_VERSION')) {
    $null = Assert-CompletedCluster $paths $pgRoot
    Write-Output "Cluster existente e válido reutilizado; nenhuma tabela ou seed foi reaplicado. Dados: $($paths.Data)"
    return
}
if (Test-Path -LiteralPath $paths.Data) {
    $contents = Get-ChildItem -LiteralPath $paths.Data -Force | Select-Object -First 1
    if ($contents) { throw "Diretório de dados parcial ou sem PG_VERSION; preservado sem reinicialização: $($paths.Data)" }
}
$sqlRoot = Resolve-PortableSqlRoot
$initdb = Join-Path $pgRoot 'bin\initdb.exe'
# O bootstrap do PostgreSQL 18.7 usa o caminho de share em SQL UTF-8.
if ($pgRoot -match '[^\x00-\x7f]') {
    $fileSystem = New-Object -ComObject Scripting.FileSystemObject
    $shortRoot = $fileSystem.GetFolder($pgRoot).ShortPath
    if (-not $shortRoot -or $shortRoot -match '[^\x00-\x7f]') {
        throw 'O PostgreSQL requer um caminho sem acentos ou um nome curto ASCII para inicializar. Extraia a mesma distribuição em um caminho sem acentos.'
    }
    $initdb = Join-Path $shortRoot 'bin\initdb.exe'
}
Test-PortFree $Port
foreach ($directory in @($paths.Data, $paths.Config, $paths.Logs)) {
    New-Item -ItemType Directory -Path $directory -Force | Out-Null
}
Set-PrivateDirectoryAcl $paths.Config
$probe = Join-Path $paths.Data ('.tatuwallet-write-' + [guid]::NewGuid().ToString('N'))
try { [IO.File]::WriteAllText($probe, 'write-check'); Remove-Item -LiteralPath $probe -Force }
catch { throw "Sem permissão de escrita no diretório de dados: $($paths.Data)" }

$adminPassword = New-RandomPassword
$appPassword = New-RandomPassword
$credentials = [pscustomobject]@{ adminUser = 'postgres'; adminPassword = $adminPassword; appUser = 'tatuwallet_app'; appPassword = $appPassword }
$credentials | ConvertTo-Json | Set-Content -LiteralPath $paths.Credentials -Encoding ascii
Set-PrivateFileAcl $paths.Credentials
$passwordFile = Join-Path $paths.Config ('.initdb-password-' + [guid]::NewGuid().ToString('N'))
$roleSql = Join-Path $paths.Config ('.create-app-role-' + [guid]::NewGuid().ToString('N') + '.sql')
$startAttempted = $false
$pgCtl = Join-Path $pgRoot 'bin\pg_ctl.exe'
$psql = Join-Path $pgRoot 'bin\psql.exe'
$createdb = Join-Path $pgRoot 'bin\createdb.exe'
$oldPassword = $env:PGPASSWORD
try {
    $adminPassword | Set-Content -LiteralPath $passwordFile -Encoding ascii
    Set-PrivateFileAcl $passwordFile
    Invoke-Pg $initdb @('-D', $paths.Data, '-U', 'postgres', '--encoding=UTF8', '--locale=C',
        '--auth-local=scram-sha-256', '--auth-host=scram-sha-256', "--pwfile=$passwordFile")
    Remove-Item -LiteralPath $passwordFile -Force

    Add-Content -LiteralPath (Join-Path $paths.Data 'postgresql.conf') -Encoding ascii -Value @(
        "listen_addresses = '127.0.0.1'",
        "port = $Port",
        "password_encryption = 'scram-sha-256'"
    )
    $startAttempted = $true
    Start-PortablePostgres $pgCtl $paths "-h 127.0.0.1 -p $Port -c log_min_error_statement=panic" 60

    $roleSqlText = "CREATE ROLE tatuwallet_app WITH LOGIN PASSWORD '$appPassword';`r`n"
    Set-Content -LiteralPath $roleSql -Value $roleSqlText -Encoding ascii
    Set-PrivateFileAcl $roleSql
    $env:PGPASSWORD = $adminPassword
    Invoke-Pg $psql @('-X', '-w', '-v', 'ON_ERROR_STOP=1', '-h', '127.0.0.1', '-p', "$Port", '-U', 'postgres', '-d', 'postgres', '-f', $roleSql)
    Remove-Item -LiteralPath $roleSql -Force
    Invoke-Pg $createdb @('-w', '-h', '127.0.0.1', '-p', "$Port", '-U', 'postgres', '--owner=tatuwallet_app', '--encoding=UTF8', '--locale=C', '--template=template0', 'tatuwallet_portable')

    $env:PGPASSWORD = $appPassword
    foreach ($sqlName in @('01_schema.sql', '02_seed.sql')) {
        $sqlFile = Join-Path $sqlRoot $sqlName
        Invoke-Pg $psql @('-X', '-w', '-v', 'ON_ERROR_STOP=1', '--single-transaction', '-h', '127.0.0.1', '-p', "$Port", '-U', 'tatuwallet_app', '-d', 'tatuwallet_portable', '-f', $sqlFile)
    }

    $verification = "SELECT current_database() = 'tatuwallet_portable' AND current_setting('server_encoding') = 'UTF8' AND current_setting('port') = '$Port' AND current_setting('listen_addresses') = '127.0.0.1' AND (SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_type = 'BASE TABLE') = 8 AND (SELECT count(*) FROM pg_constraint WHERE contype = 'f') = 7 AND (SELECT count(*) FROM pg_constraint WHERE contype = 'c') >= 7 AND to_regclass('public.uk_carteira_endereco_lower') IS NOT NULL AND (SELECT count(*) FROM criptomoeda) = 3;"
    $check = & $psql -X -A -t -w -v ON_ERROR_STOP=1 -h 127.0.0.1 -p $Port -U tatuwallet_app -d tatuwallet_portable -c $verification
    if ($LASTEXITCODE -ne 0 -or $check.Trim() -ne 't') { throw 'A validação do banco portátil falhou; cluster foi preservado para inspeção.' }
    $env:PGPASSWORD = $adminPassword
    Assert-PostgresDataDirectory $psql $Port 'postgres' $paths.Data
    $env:PGPASSWORD = $appPassword

    $metadata = [pscustomobject]@{
        version = '18.7';
        dataDirectory = $paths.Data;
        database = 'tatuwallet_portable';
        applicationUser = 'tatuwallet_app';
        port = $Port;
        encoding = 'UTF8';
        locale = 'C';
        bindAddress = '127.0.0.1'
    }
    $metadata | ConvertTo-Json | Set-Content -LiteralPath $paths.Marker -Encoding UTF8
    Set-PrivateFileAcl $paths.Marker
    Write-Output "Cluster PostgreSQL 18.7 inicializado, schema verificado, porta $Port, diretório $($paths.Data). Credenciais guardadas em arquivo ACL local; nenhum segredo foi exibido."
} finally {
    $env:PGPASSWORD = $oldPassword
    if (Test-Path -LiteralPath $passwordFile) { Remove-Item -LiteralPath $passwordFile -Force }
    if (Test-Path -LiteralPath $roleSql) { Remove-Item -LiteralPath $roleSql -Force }
    if ($startAttempted -and (Test-PgCtlRunning $pgCtl $paths.Data)) {
        & $pgCtl stop -D $paths.Data -m fast -w -t 30 *> $null
        if ($LASTEXITCODE -ne 0) { throw "Falha ao parar cluster após inicialização; verifique o log: $($paths.Log)" }
    }
}

