[CmdletBinding()]
param(
    [ValidateSet('Graphical', 'Console')] [string] $Mode = 'Graphical',
    [string] $BaseDirectory,
    [string] $AppImage,
    [string] $PostgresRoot,
    [string] $AnvilPath,
    [ValidateRange(0, 65535)] [int] $PostgresPort,
    [ValidateRange(0, 65535)] [int] $AnvilPort
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Launcher.Common.ps1')

$exitCode = 10
$lock = $null
$app = $null
$pgAttempt = $null
$anvilAttempt = $null
$pgProcess = $null
$anvilProcess = $null
$cleanupFailed = $false
try {
    Write-LauncherStatus status 'Verificando a distribuição portátil…'
    Write-LauncherLog 'Verificando a distribuição portátil do Tatu Wallet.'
    $assets = Resolve-LauncherAssets $AppImage $PostgresRoot $AnvilPath
    . (Join-Path $script:PgScripts 'PostgreSql.Common.ps1')
    . (Join-Path $script:AnvilScripts 'Anvil.Common.ps1')
    if (-not $BaseDirectory) { $BaseDirectory = $env:TATUWALLET_DATA_DIR }
    if ($BaseDirectory) { $BaseDirectory = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($BaseDirectory) }
    $pgPaths = Resolve-TatuPaths $BaseDirectory
    $anvilPaths = Resolve-AnvilPaths $pgPaths.Base
    foreach ($directory in @($script:WindowsRoot, $assets.AppImage, $assets.PostgresRoot, (Split-Path $assets.AnvilPath -Parent))) {
        $root = $directory.TrimEnd('\') + '\'
        if ($pgPaths.Base.TrimEnd('\') -ieq $directory.TrimEnd('\') -or $pgPaths.Base.StartsWith($root, 'OrdinalIgnoreCase')) {
            throw 'Escolha um diretório de dados separado dos arquivos distribuíveis.'
        }
    }
    $lock = Open-InstallationLock $pgPaths.Base
    if ($null -eq $lock) {
        $exitCode = 11
        throw 'O Tatu Wallet já está sendo iniciado ou usado nesta instalação. Feche a primeira execução antes de tentar novamente.'
    }
    foreach ($directory in @($pgPaths.Config, $pgPaths.Logs, $pgPaths.Data, $anvilPaths.Data)) {
        $null = New-Item -ItemType Directory -Path $directory -Force
        $probe = Join-Path $directory ('.write-check-' + [guid]::NewGuid().ToString('N'))
        [IO.File]::Open($probe, 'CreateNew', 'Write', 'None').Dispose()
        Remove-Item -LiteralPath $probe
    }
    $script:LauncherLog = Join-Path $pgPaths.Logs 'launcher.log'
    [IO.File]::Open($script:LauncherLog, 'Append', 'Write', 'Read').Dispose()
    Write-LauncherStatus log $script:LauncherLog
    Write-LauncherLog "Base de dados: $($pgPaths.Base). Interface: $Mode."

    Write-LauncherStatus status 'Verificando PostgreSQL e Anvil…'
    $pgMeta = $null
    if (Test-Path -LiteralPath (Join-Path $pgPaths.Data 'PG_VERSION')) {
        $pgMeta = Assert-CompletedCluster $pgPaths $assets.PostgresRoot
        $credentials = Read-PortableCredentials $pgPaths
        if ($pgMeta.database -ne 'tatuwallet_portable' -or $pgMeta.applicationUser -ne 'tatuwallet_app' -or
            $pgMeta.bindAddress -ne '127.0.0.1' -or -not $pgMeta.port -or
            $credentials.appUser -ne 'tatuwallet_app' -or $credentials.adminUser -ne 'postgres' -or
            -not $credentials.appPassword -or -not $credentials.adminPassword) {
            throw 'Metadados ou credenciais do PostgreSQL inválidos. Verifique os arquivos da instalação.'
        }
    } else {
        Assert-EmptyServiceDirectory $pgPaths.Data 'PostgreSQL'
        if ((Test-Path -LiteralPath $pgPaths.Marker) -or (Test-Path -LiteralPath $pgPaths.Credentials)) {
            throw 'A instalação tem credenciais ou marcador do PostgreSQL sem cluster. Verifique a base antes de prosseguir.'
        }
    }
    $identity = $null
    if (Test-Path -LiteralPath $anvilPaths.Identity) {
        $identity = Get-AnvilIdentity $anvilPaths
        if (-not $pgMeta -or $identity.schemaVersion -ne 1 -or $identity.anvilVersion -ne $script:AnvilVersion -or
            $identity.database -ne 'tatuwallet_portable' -or $identity.statePath -ne $anvilPaths.State -or
            $identity.chainId -lt 1 -or $identity.port -lt 1024 -or $identity.genesisHash -notmatch '^0x[0-9a-f]{64}$' -or
            @($identity.accounts).Count -notin (1..100) -or $identity.accounts -notmatch '^0x[0-9a-f]{40}$') {
            throw 'A identidade do Anvil é incompatível com esta base. Verifique os dados e marcadores locais.'
        }
        $null = Read-AnvilSnapshot $anvilPaths
    } else {
        Assert-EmptyServiceDirectory $anvilPaths.Data 'Anvil'
        if (Test-Path -LiteralPath $anvilPaths.Process) {
            throw 'Há um marcador de processo Anvil sem identidade. Consulte a recuperação no README.'
        }
    }
    $pgPort = Resolve-LauncherPort $PostgresPort 15433 $pgMeta.port 'PostgreSQL'
    $rpcPort = Resolve-LauncherPort $AnvilPort 18545 $identity.port 'Anvil'
    if ($pgPort -eq $rpcPort) { throw 'PostgreSQL e Anvil precisam de portas distintas.' }
    Assert-LauncherPorts $pgPaths $anvilPaths $assets $pgPort $rpcPort $identity
    Write-LauncherLog "Pré-verificações concluídas. PostgreSQL: $pgPort. Anvil: $rpcPort."

    $exitCode = 20
    $pgArgs = @{BaseDirectory = $pgPaths.Base; PostgresRoot = $assets.PostgresRoot}
    $pgAttempt = [DateTime]::UtcNow
    if (-not $pgMeta) {
        Write-LauncherStatus status 'Preparando o banco PostgreSQL…'
        Write-LauncherLog 'Preparando credenciais, cluster, schema e seed do PostgreSQL.'
        try { & (Join-Path $script:PgScripts 'initialize-postgresql.ps1') @pgArgs -Port $pgPort 2>$null | Out-Null }
        catch {
            Write-LauncherLog "Erro na preparação do PostgreSQL ($($_.FullyQualifiedErrorId))."
            throw "Falha na preparação do PostgreSQL. Consulte os logs em $($pgPaths.Logs) e preserve os arquivos da base."
        }
        $credentials = Read-PortableCredentials $pgPaths
    }
    Write-LauncherStatus status 'Iniciando PostgreSQL…'
    Write-LauncherLog "Iniciando PostgreSQL portátil na porta $pgPort."
    $pgAttempt = [DateTime]::UtcNow
    try { & (Join-Path $script:PgScripts 'start-postgresql.ps1') @pgArgs -Port $pgPort 2>$null | Out-Null }
    catch { throw "Falha ao iniciar, autenticar ou identificar o PostgreSQL portátil. Confira as credenciais da instalação e consulte $($pgPaths.Log)." }
    $pgProcess = Get-LauncherPostgresProcess $pgPaths $assets.PostgresRoot
    if (-not $pgProcess -or $pgProcess.Id -notin @(Get-LoopbackListenerProcessId $pgPort)) {
        throw 'O processo PostgreSQL registrado não é o ouvinte da porta portátil.'
    }
    Write-LauncherLog "PostgreSQL autenticado e identificado (PID $($pgProcess.Id), porta $pgPort)."

    $exitCode = 21
    $anvilArgs = @('-BaseDirectory', $pgPaths.Base, '-AnvilPath', $assets.AnvilPath, '-Port', [string]$rpcPort)
    if (-not $identity) {
        Write-LauncherStatus status 'Preparando o estado inicial do Anvil…'
        Write-LauncherLog "Preparando a identidade e o snapshot inicial do Anvil na porta $rpcPort."
        Invoke-AnvilLifecycleScript $assets 'initialize-anvil.ps1' ($anvilArgs + @('-PostgresRoot', $assets.PostgresRoot)) `
            'A preparação do Anvil falhou. Ela exige um banco portátil vazio e uma base sem estado anterior. Consulte a recuperação no README.'
        $identity = Get-AnvilIdentity $anvilPaths
    }
    Write-LauncherStatus status 'Iniciando Anvil…'
    Write-LauncherLog "Iniciando Anvil portátil na porta $rpcPort."
    $anvilAttempt = [DateTime]::UtcNow
    Invoke-AnvilLifecycleScript $assets 'start-anvil.ps1' $anvilArgs `
        'O Anvil não iniciou com a identidade esperada. Verifique a porta, o snapshot e os marcadores da instalação.'
    $anvilRecord = Get-AnvilProcess $anvilPaths
    if (-not (Assert-AnvilProcessIdentity $anvilRecord $assets.AnvilPath $rpcPort $anvilPaths)) {
        throw 'O Anvil encerrou antes da verificação da aplicação.'
    }
    $anvilProcess = Get-Process -Id ([int]$anvilRecord.processId)
    Write-LauncherLog "Anvil RPC identificado (PID $($anvilProcess.Id), porta $rpcPort)."

    $exitCode = 22
    Write-LauncherStatus status 'Validando carteiras e recibos…'
    Assert-PortableHistory $assets $credentials $pgPort $rpcPort $identity
    $exitCode = 30
    Write-LauncherStatus status 'Abrindo Tatu Wallet…'
    $app = Start-PortableApp $assets $Mode $credentials $pgPort $rpcPort $pgPaths.Base
    Write-LauncherStatus handoff
    $credentials = $null
    Write-LauncherLog "Tatu Wallet em execução (PID $($app.Id)). Feche a aplicação para salvar e encerrar os serviços."
    $serviceExited = $false
    while (-not $app.WaitForExit(1000)) {
        if (-not $serviceExited -and ($pgProcess.HasExited -or $anvilProcess.HasExited)) {
            $serviceExited = $true
            Write-LauncherLog 'Um serviço portátil encerrou durante o uso. Feche o Tatu Wallet e verifique os logs.'
        }
    }
    Write-LauncherLog "Tatu Wallet encerrou com código $($app.ExitCode)."
    $exitCode = $app.ExitCode
    if ($exitCode -ne 0) { Write-LauncherStatus error "O Tatu Wallet encerrou com código $exitCode. Consulte o log do inicializador." }
    if ($serviceExited -and $exitCode -eq 0) { $exitCode = 32 }
} catch {
    # Os scripts auxiliares têm saída suprimida. Erros do launcher não incluem dados de credenciais.
    Write-LauncherLog "Falha: $($_.Exception.Message)"
    Write-LauncherStatus error $_.Exception.Message
} finally {
    try {
        if ($app -and -not $app.HasExited) {
            $cleanupFailed = $true
            Write-LauncherLog 'A aplicação ainda está ativa. Os serviços foram mantidos para ela.'
        } else {
            if ($anvilAttempt) {
                try {
                    $record = Get-AnvilProcess $anvilPaths
                    if ($record -and (Assert-AnvilProcessIdentity $record $assets.AnvilPath $rpcPort $anvilPaths) -and
                        [long]$record.processStartUtcTicks -ge $anvilAttempt.Ticks -and
                        (-not $anvilProcess -or [int]$record.processId -eq $anvilProcess.Id)) {
                        Write-LauncherLog "Salvando snapshot e encerrando Anvil próprio na porta $rpcPort."
                        Invoke-AnvilLifecycleScript $assets 'stop-anvil.ps1' $anvilArgs `
                            'Falha ao salvar e encerrar o Anvil. Consulte a recuperação no README.'
                        Write-LauncherLog 'Anvil encerrado. Snapshot atualizado e verificado.'
                    } elseif ($anvilProcess) {
                        throw 'O Anvil da execução já encerrou. Não foi possível confirmar o salvamento final.'
                    }
                } catch {
                    $cleanupFailed = $true
                    Write-LauncherLog "Falha: $($_.Exception.Message)"
                }
            }
            if ($pgAttempt) {
                try {
                    $running = Get-LauncherPostgresProcess $pgPaths $assets.PostgresRoot
                    if ($running -and $running.StartTime.ToUniversalTime() -ge $pgAttempt -and
                        (-not $pgProcess -or $running.Id -eq $pgProcess.Id)) {
                        & (Join-Path $script:PgScripts 'stop-postgresql.ps1') @pgArgs 2>$null | Out-Null
                        Write-LauncherLog "PostgreSQL próprio encerrado na porta $pgPort."
                    } elseif ($running) {
                        throw 'O PostgreSQL ativo não corresponde ao processo iniciado nesta execução.'
                    }
                } catch {
                    $cleanupFailed = $true
                    Write-LauncherLog 'Falha ao confirmar o encerramento do PostgreSQL. Consulte o log e a recuperação no README.'
                }
            }
        }
    } finally {
        if ($cleanupFailed) {
            $exitCode = 40
            Write-LauncherStatus error 'Não foi possível confirmar o encerramento dos serviços. Consulte o log e a recuperação no LEIA-ME.txt.'
        }
        Write-LauncherLog "Inicializador encerrado com código $exitCode."
        if ($lock) { $lock.Dispose() }
        if ($app) { $app.Dispose() }
    }
}
exit $exitCode
