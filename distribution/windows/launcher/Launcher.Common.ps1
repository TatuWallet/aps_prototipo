$script:WindowsRoot = Split-Path $PSScriptRoot -Parent
$script:PgScripts = Join-Path $script:WindowsRoot 'services\postgresql'
$script:AnvilScripts = Join-Path $script:WindowsRoot 'services\anvil'
$script:LauncherLog = $null

function Write-LauncherStatus([string] $Kind, [string] $Message) {
    if (-not $env:TATUWALLET_LAUNCHER_STATUS) { return }
    $line = if ($Kind -eq 'handoff') { $Kind } else { "$Kind|" + ($Message -replace '[\r\n]+', ' ') }
    try { [IO.File]::AppendAllText($env:TATUWALLET_LAUNCHER_STATUS, $line + "`r`n") }
    catch { Write-Warning 'Não foi possível atualizar a janela de inicialização.' }
}

function Write-LauncherLog([string] $Message) {
    $line = '{0:yyyy-MM-dd HH:mm:ss zzz} | {1}' -f [DateTimeOffset]::Now, $Message
    Write-Host $line
    if ($script:LauncherLog) {
        try { Add-Content -LiteralPath $script:LauncherLog -Value $line -Encoding UTF8 }
        catch { Write-Warning 'Não foi possível atualizar o log do inicializador.' }
    }
}

function Resolve-LauncherAssets([string] $AppImage, [string] $PostgresRoot, [string] $AnvilPath) {
    $architecture = if ([Environment]::Is64BitProcess) { $env:PROCESSOR_ARCHITECTURE } else { $env:PROCESSOR_ARCHITEW6432 }
    if ([Environment]::OSVersion.Platform -ne 'Win32NT' -or $architecture -ne 'AMD64') {
        throw 'A distribuição requer Windows x64 (AMD64).'
    }
    foreach ($path in @(
        (Join-Path $script:PgScripts 'PostgreSql.Common.ps1'),
        (Join-Path $script:PgScripts 'initialize-postgresql.ps1'),
        (Join-Path $script:PgScripts 'start-postgresql.ps1'),
        (Join-Path $script:PgScripts 'stop-postgresql.ps1'),
        (Join-Path $script:AnvilScripts 'Anvil.Common.ps1'),
        (Join-Path $script:AnvilScripts 'initialize-anvil.ps1'),
        (Join-Path $script:AnvilScripts 'start-anvil.ps1'),
        (Join-Path $script:AnvilScripts 'stop-anvil.ps1')
    )) {
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Script auxiliar ausente: $path" }
    }
    . (Join-Path $script:PgScripts 'PostgreSql.Common.ps1')
    . (Join-Path $script:AnvilScripts 'Anvil.Common.ps1')
    $preview = Test-Path -LiteralPath (Join-Path $script:WindowsRoot 'TATUWALLET-PORTABLE.txt') -PathType Leaf
    $packaged = $preview -or (Test-Path -LiteralPath (Join-Path $script:WindowsRoot 'TATUWALLET-APP-IMAGE.txt') -PathType Leaf)
    if ($packaged) {
        if (-not $AppImage) {
            $AppImage = if ($preview) { Join-Path $script:WindowsRoot 'application' } else { $script:WindowsRoot }
        }
        if (-not $PostgresRoot) { $PostgresRoot = Join-Path $script:PgScripts 'pgsql' }
        if (-not $AnvilPath) { $AnvilPath = Join-Path $script:AnvilScripts 'anvil.exe' }
        if (-not (Test-Path -LiteralPath (Join-Path $script:PgScripts 'sql') -PathType Container)) {
            throw 'Recursos SQL ausentes na distribuição portátil.'
        }
    }
    if (-not $AppImage) {
        $AppImage = Join-Path $script:WindowsRoot 'TatuWallet'
        if (-not (Test-Path -LiteralPath $AppImage -PathType Container)) {
            $AppImage = Join-Path $script:ProjectRoot 'target\distribution\o1\TatuWallet'
            if (-not (Test-Path -LiteralPath $AppImage -PathType Container)) {
                $AppImage = Join-Path $script:ProjectRoot 'target\distribution\TatuWallet'
            }
        }
    }
    $image = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($AppImage)
    foreach ($name in @('TatuWallet.exe', 'TatuWalletConsole.exe', 'app\TatuWallet.cfg', 'app\TatuWalletConsole.cfg',
            'runtime\bin\java.exe', 'runtime\bin\server\jvm.dll', 'runtime\lib\modules')) {
        if (-not (Test-Path -LiteralPath (Join-Path $image $name) -PathType Leaf)) {
            throw "App-image incompleta: arquivo $name ausente em $image. Informe -AppImage com a imagem da Etapa H."
        }
    }
    $null = Resolve-PortableSqlRoot
    $pgRoot = Resolve-PostgresRoot $PostgresRoot
    return @{
        AppImage = $image
        PostgresRoot = $pgRoot
        AnvilPath = Resolve-AnvilExecutable $AnvilPath
        WindowsPowerShell = Join-Path ([Environment]::SystemDirectory) 'WindowsPowerShell\v1.0\powershell.exe'
    }
}

function Open-InstallationLock([string] $Base) {
    $null = New-Item -ItemType Directory -Path $Base -Force
    $lockPath = Join-Path $Base '.tatuwallet.lock'
    try { return [IO.File]::Open($lockPath, 'OpenOrCreate', 'ReadWrite', 'None') }
    catch [IO.IOException] {
        if (($_.Exception.HResult -band 0xFFFF) -in @(32, 33)) { return $null }
        throw "Não foi possível abrir o controle de instância em $Base. Verifique as permissões da pasta."
    }
}

function Resolve-LauncherPort([int] $Requested, [int] $Default, $Stored, [string] $Service) {
    $port = if ($Requested) { $Requested } elseif ($null -ne $Stored) { [int]$Stored } else { $Default }
    if ($port -lt 1024 -or $port -gt 65535 -or $port -in @(5433, 8545, 8546)) {
        throw "Porta $port inválida ou reservada para desenvolvimento/testes ($Service)."
    }
    if ($null -ne $Stored -and $port -ne [int]$Stored) {
        throw "A porta $port de $Service difere da porta $Stored registrada nesta instalação. Use a porta registrada ou outra base."
    }
    return $port
}

function Assert-EmptyServiceDirectory([string] $Path, [string] $Service) {
    if ((Test-Path -LiteralPath $Path) -and @(Get-ChildItem -LiteralPath $Path -Force).Count) {
        throw "Dados de $Service sem inicialização completa em $Path. Preserve a pasta e verifique a instalação."
    }
}

function Get-LauncherPostgresProcess($Paths, [string] $PostgresRoot) {
    $pidFile = Join-Path $Paths.Data 'postmaster.pid'
    if (-not (Test-Path -LiteralPath $pidFile -PathType Leaf)) { return $null }
    $lines = (ConvertFrom-PostgresWindowsBytes ([IO.File]::ReadAllBytes($pidFile))) -split '\r?\n'
    $processId = 0
    if ($lines.Count -lt 3 -or -not [int]::TryParse($lines[0], [ref]$processId) -or $processId -le 0) {
        throw 'O PostgreSQL tem um marcador de processo incompleto. Verifique se o cluster está em uso.'
    }
    $process = Get-Process -Id $processId -ErrorAction SilentlyContinue
    if (-not $process) { return $null }
    $expectedExe = Join-Path $PostgresRoot 'bin\postgres.exe'
    $startedUtc = [DateTimeOffset]::FromUnixTimeSeconds([long]$lines[2]).UtcDateTime
    if ($process.Path -ne $expectedExe -or [IO.Path]::GetFullPath($lines[1]) -ne $Paths.Data -or
        [Math]::Abs(($process.StartTime.ToUniversalTime() - $startedUtc).TotalSeconds) -gt 5) {
        throw 'O PID do PostgreSQL não corresponde ao executável e ao cluster da instalação.'
    }
    return $process
}

function Assert-LauncherPorts($PgPaths, $AnvilPaths, $Assets, [int] $PgPort, [int] $AnvilPort, $Identity) {
    $pgProcess = Get-LauncherPostgresProcess $PgPaths $Assets.PostgresRoot
    if ($pgProcess) {
        $listeners = @(Get-LoopbackListenerProcessId $PgPort)
        if ($pgProcess.Id -in $listeners) {
            throw "O PostgreSQL desta instalação já está ativo na porta $PgPort. Feche o aplicativo em uso e siga a recuperação do README."
        }
        throw 'O cluster PostgreSQL da instalação já está ativo em outra porta ou ainda está iniciando. Consulte o README.'
    }
    $record = Get-AnvilProcess $AnvilPaths
    if ($record -and (Assert-AnvilProcessIdentity $record $Assets.AnvilPath ([int]$record.port) $AnvilPaths)) {
        if ($Identity -and [int]$record.port -eq $AnvilPort) {
            Assert-AnvilListener $AnvilPort ([int]$record.processId)
            Assert-AnvilRpcIdentity $AnvilPort $Identity
        }
        throw "O Anvil desta instalação já está ativo na porta $($record.port). Feche o aplicativo em uso e siga a recuperação do README."
    }
    Test-PortFree $PgPort
    Test-AnvilPortFree $AnvilPort
}

function Invoke-AnvilLifecycleScript($Assets, [string] $Name, [string[]] $Parameters, [string] $FailureMessage) {
    # Os scripts que enviam CTRL_BREAK mudam o console do processo que os executa.
    # O PowerShell auxiliar faz isso sem desconectar o orquestrador nem a entrada do Java.
    $scriptPath = Join-Path $script:AnvilScripts $Name
    $quoted = for ($i = 0; $i -lt $Parameters.Count; $i += 2) {
        $Parameters[$i] + " '" + $Parameters[$i + 1].Replace("'", "''") + "'"
    }
    $command = '$ProgressPreference = "SilentlyContinue"; try { & ' + "'" + $scriptPath.Replace("'", "''") + "' " +
        ($quoted -join ' ') + ' *> $null; exit 0 } catch { exit 1 }'
    $encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($command))
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName = $Assets.WindowsPowerShell
    $start.Arguments = "-NoLogo -NoProfile -NonInteractive -EncodedCommand $encoded"
    $start.UseShellExecute = $false
    if ($env:TATUWALLET_LAUNCHER_STATUS) { $start.WindowStyle = 'Hidden' }
    $start.EnvironmentVariables.Remove('PGPASSWORD')
    $start.EnvironmentVariables.Remove('DB_PASSWORD')
    $worker = [Diagnostics.Process]::Start($start)
    try {
        $worker.WaitForExit()
        if ($worker.ExitCode -ne 0) { throw $FailureMessage }
    } finally { $worker.Dispose() }
}

function Assert-PortableHistory($Assets, $Credentials, [int] $PgPort, [int] $AnvilPort, $Identity) {
    $psql = Join-Path $Assets.PostgresRoot 'bin\psql.exe'
    $query = "SELECT endereco FROM carteira WHERE tipo = 'CRIADA' UNION ALL SELECT hash FROM transacao WHERE status = 'CONFIRMADA';"
    $oldPassword = $env:PGPASSWORD
    try {
        $env:PGPASSWORD = $Credentials.appPassword
        $values = @(& $psql -X -A -t -w -v ON_ERROR_STOP=1 -h 127.0.0.1 -p $PgPort -U $Credentials.appUser -d tatuwallet_portable -c $query 2>$null)
        if ($LASTEXITCODE -ne 0) { throw 'Não foi possível consultar as carteiras e transações do banco portátil.' }
    } finally { $env:PGPASSWORD = $oldPassword }
    foreach ($value in $values) {
        if ($value -match '^0x[0-9a-f]{40}$' -and $value -in $Identity.accounts) { continue }
        if ($value -match '^0x[0-9a-f]{64}$') {
            try { $receipt = Invoke-AnvilRpc $AnvilPort 'eth_getTransactionReceipt' @($value) }
            catch { throw 'Não foi possível verificar um recibo do histórico no Anvil portátil.' }
            if ($receipt.transactionHash -ieq $value -and $receipt.status -eq '0x1') { continue }
        }
        throw 'O snapshot Anvil não corresponde às carteiras criadas ou às transações confirmadas no banco.'
    }
}

function Start-PortableApp($Assets, [string] $Mode, $Credentials, [int] $PgPort, [int] $AnvilPort, [string] $Base) {
    $name = if ($Mode -eq 'Console') { 'TatuWalletConsole.exe' } else { 'TatuWallet.exe' }
    $start = New-Object Diagnostics.ProcessStartInfo
    $start.FileName = Join-Path $Assets.AppImage $name
    $start.WorkingDirectory = $Assets.AppImage
    $start.UseShellExecute = $false
    foreach ($name in @('JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS', 'PGPASSWORD')) {
        $start.EnvironmentVariables.Remove($name)
    }
    $start.EnvironmentVariables['TATUWALLET_MODE'] = 'portable'
    $start.EnvironmentVariables['TATUWALLET_SERVICES_READY'] = '1'
    $start.EnvironmentVariables['DB_URL'] = "jdbc:postgresql://127.0.0.1:$PgPort/tatuwallet_portable"
    $start.EnvironmentVariables['DB_USER'] = $Credentials.appUser
    $start.EnvironmentVariables['DB_PASSWORD'] = $Credentials.appPassword
    $start.EnvironmentVariables['ANVIL_URL'] = "http://127.0.0.1:$AnvilPort"
    $start.EnvironmentVariables['TATUWALLET_DATA_DIR'] = $Base
    try { return [Diagnostics.Process]::Start($start) }
    catch { throw "Falha ao abrir o launcher em $($start.FileName). Verifique a app-image e o runtime incluído." }
    finally { $start.EnvironmentVariables.Remove('DB_PASSWORD') }
}
