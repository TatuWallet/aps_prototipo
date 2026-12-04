$ErrorActionPreference = 'Stop'

$script:ProjectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..\..'))

function Resolve-PostgresRoot([string] $RequestedRoot) {
    if (-not [string]::IsNullOrWhiteSpace($RequestedRoot)) {
        $resolved = (Resolve-Path -LiteralPath $RequestedRoot).Path
    } else {
        $bundled = Join-Path $PSScriptRoot 'pgsql'
        $prepared = Join-Path $script:ProjectRoot 'target\distribution-deps\postgresql\unpacked\pgsql'
        if (Test-Path -LiteralPath (Join-Path $bundled 'bin\pg_ctl.exe')) { $resolved = (Resolve-Path -LiteralPath $bundled).Path }
        elseif (Test-Path -LiteralPath (Join-Path $prepared 'bin\pg_ctl.exe')) { $resolved = (Resolve-Path -LiteralPath $prepared).Path }
        else { throw 'PostgreSQL não preparado. Execute prepare-postgresql.ps1 ou informe -PostgresRoot.' }
    }
    foreach ($name in @('postgres.exe', 'pg_ctl.exe', 'initdb.exe', 'pg_isready.exe', 'psql.exe', 'createdb.exe')) {
        if (-not (Test-Path -LiteralPath (Join-Path $resolved "bin\$name"))) { throw "Binário PostgreSQL ausente: $name em $resolved" }
    }
    return $resolved
}

function Resolve-TatuPaths([string] $BaseDirectory) {
    if ([string]::IsNullOrWhiteSpace($BaseDirectory)) { $BaseDirectory = $env:TATUWALLET_DATA_DIR }
    if ([string]::IsNullOrWhiteSpace($BaseDirectory)) {
        if ([string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) { throw 'Defina TATUWALLET_DATA_DIR ou LOCALAPPDATA.' }
        $BaseDirectory = Join-Path $env:LOCALAPPDATA 'TatuWallet'
    }
    $base = [IO.Path]::GetFullPath($BaseDirectory)
    return [pscustomobject]@{
        Base = $base
        Config = Join-Path $base 'config'
        Data = Join-Path $base 'data\postgres'
        Logs = Join-Path $base 'logs'
        Credentials = Join-Path $base 'config\postgres-credentials.json'
        Marker = Join-Path $base 'config\postgresql-initialized.json'
        Log = Join-Path $base 'logs\postgresql.log'
    }
}

function Invoke-Pg([string] $Executable, [string[]] $Arguments) {
    & $Executable @Arguments
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL falhou com código ${LASTEXITCODE}: $([IO.Path]::GetFileName($Executable))" }
}

function Set-PrivateFileAcl([string] $Path) {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = New-Object Security.AccessControl.FileSecurity
    $acl.SetOwner($identity)
    $acl.SetAccessRuleProtection($true, $false)
    $rule = New-Object Security.AccessControl.FileSystemAccessRule($identity, 'FullControl', 'Allow')
    $acl.AddAccessRule($rule)
    Set-Acl -LiteralPath $Path -AclObject $acl
}

function Set-PrivateDirectoryAcl([string] $Path) {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = New-Object Security.AccessControl.DirectorySecurity
    $acl.SetOwner($identity)
    $acl.SetAccessRuleProtection($true, $false)
    $rule = New-Object Security.AccessControl.FileSystemAccessRule($identity, 'FullControl', 'Allow')
    $acl.AddAccessRule($rule)
    Set-Acl -LiteralPath $Path -AclObject $acl
}

function New-RandomPassword {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes); return ([BitConverter]::ToString($bytes) -replace '-', '') }
    finally { $rng.Dispose(); [Array]::Clear($bytes, 0, $bytes.Length) }
}

function Assert-CompletedCluster($Paths, [string] $PostgresRoot) {
    if (-not (Test-Path -LiteralPath (Join-Path $Paths.Data 'PG_VERSION'))) { throw "Cluster PostgreSQL não inicializado: $($Paths.Data)" }
    $version = (Get-Content -LiteralPath (Join-Path $Paths.Data 'PG_VERSION') -Raw).Trim()
    if ($version -ne '18') { throw "Cluster incompatível: PG_VERSION=$version; esta preparação requer PostgreSQL 18." }
    if (-not (Test-Path -LiteralPath $Paths.Marker) -or -not (Test-Path -LiteralPath $Paths.Credentials)) {
        throw 'Cluster existente sem marcador ou credenciais da instalação. Preservado; não será reinicializado.'
    }
    $metadata = Get-Content -LiteralPath $Paths.Marker -Raw | ConvertFrom-Json
    if ([IO.Path]::GetFullPath($metadata.dataDirectory) -ne [IO.Path]::GetFullPath($Paths.Data)) { throw 'O marcador não corresponde ao diretório de dados solicitado.' }
    if ([string]::IsNullOrWhiteSpace($PostgresRoot)) { throw 'Raiz dos binários PostgreSQL não definida.' }
    return $metadata
}

function Read-PortableCredentials($Paths) {
    if (-not (Test-Path -LiteralPath $Paths.Credentials)) { throw 'Arquivo de credenciais locais não encontrado.' }
    return Get-Content -LiteralPath $Paths.Credentials -Raw | ConvertFrom-Json
}

function Test-PortFree([int] $Port) {
    $listener = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Parse('127.0.0.1'), $Port)
    try { $listener.Start(); $listener.Stop() }
    catch { throw "A porta $Port em 127.0.0.1 está ocupada ou indisponível. Nenhum processo foi encerrado." }
}

function Test-PgCtlRunning([string] $PgCtl, [string] $DataDirectory) {
    & $PgCtl status -D $DataDirectory *> $null
    return $LASTEXITCODE -eq 0
}

