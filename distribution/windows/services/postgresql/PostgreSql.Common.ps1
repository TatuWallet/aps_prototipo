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

function Resolve-PortableSqlRoot {
    $root = Join-Path $PSScriptRoot 'sql'
    if (-not (Test-Path -LiteralPath $root -PathType Container)) {
        $root = Join-Path $script:ProjectRoot 'src\main\resources\sql'
    }
    foreach ($name in @('01_schema.sql', '02_seed.sql')) {
        if (-not (Test-Path -LiteralPath (Join-Path $root $name) -PathType Leaf)) {
            throw "Recurso SQL ausente: $name em $root."
        }
    }
    return $root
}

function Invoke-Pg([string] $Executable, [string[]] $Arguments) {
    & $Executable @Arguments
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL falhou com código ${LASTEXITCODE}: $([IO.Path]::GetFileName($Executable))" }
}

function Start-PortablePostgres([string] $PgCtl, $Paths, [string] $Options, [int] $Timeout) {
    # Aguarda pg_ctl diretamente; postgres pode herdar handles até o desligamento.
    $arguments = @('start', '-D', ('"{0}"' -f $Paths.Data), '-l', ('"{0}"' -f $Paths.Log),
        '-o', ('"{0}"' -f $Options), '-s', '-w', '-t', "$Timeout")
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName = $PgCtl
    $start.Arguments = $arguments -join ' '
    $start.UseShellExecute = $false
    $start.EnvironmentVariables.Remove('PGPASSWORD')
    $start.EnvironmentVariables.Remove('DB_PASSWORD')
    $controller = [Diagnostics.Process]::Start($start)
    try {
        $controller.WaitForExit()
        if ($controller.ExitCode -ne 0) { throw "pg_ctl falhou com código $($controller.ExitCode). Consulte $($Paths.Log)." }
    } finally { $controller.Dispose() }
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
    try { $metadata = Get-Content -LiteralPath $Paths.Marker -Raw -Encoding UTF8 | ConvertFrom-Json }
    catch { throw 'O marcador do PostgreSQL está inválido. Preserve os dados da instalação para inspeção.' }
    if ([IO.Path]::GetFullPath($metadata.dataDirectory) -ne [IO.Path]::GetFullPath($Paths.Data)) { throw 'O marcador não corresponde ao diretório de dados solicitado.' }
    if ([string]::IsNullOrWhiteSpace($PostgresRoot)) { throw 'Raiz dos binários PostgreSQL não definida.' }
    return $metadata
}

function Read-PortableCredentials($Paths) {
    if (-not (Test-Path -LiteralPath $Paths.Credentials)) { throw 'Arquivo de credenciais locais não encontrado.' }
    try { return Get-Content -LiteralPath $Paths.Credentials -Raw | ConvertFrom-Json }
    catch { throw 'O arquivo local de credenciais do PostgreSQL é inválido.' }
}

function Test-PortFree([int] $Port) {
    $listener = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Parse('127.0.0.1'), $Port)
    $listener.ExclusiveAddressUse = $true
    try { $listener.Start(); $listener.Stop() }
    catch { throw "A porta $Port em 127.0.0.1 está ocupada ou indisponível. Nenhum processo foi encerrado." }
}

function Test-PgCtlRunning([string] $PgCtl, [string] $DataDirectory) {
    & $PgCtl status -D $DataDirectory *> $null
    return $LASTEXITCODE -eq 0
}

function ConvertFrom-PostgresWindowsBytes([byte[]] $Bytes) {
    # Os caminhos internos do PostgreSQL nativo usam a página ANSI do Windows.
    $buffer = [Runtime.InteropServices.Marshal]::AllocHGlobal($Bytes.Length)
    try {
        [Runtime.InteropServices.Marshal]::Copy($Bytes, 0, $buffer, $Bytes.Length)
        return [Runtime.InteropServices.Marshal]::PtrToStringAnsi($buffer, $Bytes.Length)
    } finally { [Runtime.InteropServices.Marshal]::FreeHGlobal($buffer) }
}

function Assert-PostgresDataDirectory([string] $Psql, [int] $Port, [string] $AdminUser, [string] $DataDirectory) {
    # O hexadecimal evita que psql ou o console recodifique o caminho antes da comparação.
    $sql = "SELECT encode(current_setting('data_directory')::bytea, 'hex');"
    $hex = & $Psql -X -A -t -w -v ON_ERROR_STOP=1 -h 127.0.0.1 -p $Port -U $AdminUser -d tatuwallet_portable -c $sql
    if ($LASTEXITCODE -ne 0 -or $hex -notmatch '^(?:[0-9a-f]{2})+$') {
        throw 'Não foi possível verificar o diretório de dados do PostgreSQL portátil.'
    }
    $bytes = for ($i = 0; $i -lt $hex.Length; $i += 2) { [Convert]::ToByte($hex.Substring($i, 2), 16) }
    $serverDirectory = ConvertFrom-PostgresWindowsBytes $bytes
    if ([IO.Path]::GetFullPath($serverDirectory) -ne [IO.Path]::GetFullPath($DataDirectory)) {
        throw 'O cluster responde, mas data_directory não corresponde ao diretório portátil registrado.'
    }
}

