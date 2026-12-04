param(
    [string] $BaseDirectory,
    [string] $AnvilPath,
    [ValidateRange(1024, 65535)] [int] $Port = 18545,
    [ValidateRange(1, 100)] [int] $Accounts = 10,
    [ValidateRange(1, 2147483647)] [int] $ChainId = 31337
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Anvil.Common.ps1')
$exe = Resolve-AnvilExecutable $AnvilPath
$paths = Resolve-AnvilPaths $BaseDirectory
Test-AnvilPortFree $Port
if ((Test-Path -LiteralPath $paths.Identity) -or (Test-Path -LiteralPath $paths.State) -or (Test-Path -LiteralPath $paths.Process)) {
    throw 'Já existem dados ou marcadores do Anvil. Inicialização cancelada; nenhum arquivo foi substituído.'
}

# A primeira identidade só pode ser criada junto de um banco portátil vazio e verificado.
$pgMarker = Join-Path $paths.Config 'postgresql-initialized.json'
$pgCredentials = Join-Path $paths.Config 'postgres-credentials.json'
if (-not (Test-Path -LiteralPath $pgMarker) -or -not (Test-Path -LiteralPath $pgCredentials)) {
    throw 'Inicialize primeiro o PostgreSQL portátil neste BaseDirectory. O Anvil não será vinculado a um banco desconhecido.'
}
$pgMeta = Get-Content -LiteralPath $pgMarker -Raw | ConvertFrom-Json
$pgRoot = Join-Path $script:ProjectRoot 'target\distribution-deps\postgresql\unpacked\pgsql'
if (-not (Test-Path -LiteralPath (Join-Path $pgRoot 'bin\psql.exe'))) { throw 'Cliente psql portátil não preparado para confirmar o banco.' }
$credentials = Get-Content -LiteralPath $pgCredentials -Raw | ConvertFrom-Json
$oldPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $credentials.appPassword
    $psql = Join-Path $pgRoot 'bin\psql.exe'
    $sql = "SELECT (SELECT count(*) FROM usuario) + (SELECT count(*) FROM carteira) + (SELECT count(*) FROM transacao);"
    $rows = & $psql -X -A -t -v ON_ERROR_STOP=1 -h 127.0.0.1 -p ([int]$pgMeta.port) -U $credentials.appUser -d tatuwallet_portable -c $sql 2>$null
    if ($LASTEXITCODE -ne 0 -or $rows.Trim() -ne '0') { throw 'Banco portátil indisponível ou contém usuários/carteiras/transações. A nova identidade blockchain foi recusada.' }
} finally { $env:PGPASSWORD = $oldPassword }

foreach ($directory in @($paths.Config, $paths.Data, $paths.Logs)) { New-Item -ItemType Directory -Path $directory -Force | Out-Null }
$argumentLine = "--host 127.0.0.1 --port $Port --chain-id $ChainId --accounts $Accounts --state `"$($paths.State)`" --state-interval 20 --preserve-historical-states --quiet"
$started = Start-AnvilProcess $exe $argumentLine
$proc = [pscustomobject]@{
    processId = $started.Id; processStartUtcTicks = $started.StartTime.ToUniversalTime().Ticks
    executable = $exe; port = $Port; statePath = $paths.State; baseDirectory = $paths.Base
}
$proc | ConvertTo-Json | Set-Content -LiteralPath $paths.Process -Encoding ascii
try {
    $chain = Wait-AnvilRpc $Port 30
    $rpcIdentity = [pscustomobject]@{
        chainId = [Convert]::ToInt64($chain.Substring(2), 16)
        accounts = @(Invoke-AnvilRpc $Port 'eth_accounts')
        genesisHash = (Invoke-AnvilRpc $Port 'eth_getBlockByNumber' @('0x0', $false)).hash
    }
    if ($rpcIdentity.chainId -ne $ChainId -or $rpcIdentity.accounts.Count -ne $Accounts -or -not $rpcIdentity.genesisHash) {
        throw 'Chain inicial não corresponde à configuração solicitada.'
    }
    Send-AnvilCtrlBreak $started.Id
    $until = [DateTime]::UtcNow.AddSeconds(15)
    do { Start-Sleep -Milliseconds 250; $alive = Get-Process -Id $started.Id -ErrorAction SilentlyContinue } while ($alive -and [DateTime]::UtcNow -lt $until)
    if ($alive) { throw 'Anvil não encerrou após CTRL_BREAK; processo e diretório foram preservados.' }
    if (-not (Test-Path -LiteralPath $paths.State) -or (Get-Item -LiteralPath $paths.State).Length -lt 100) { throw 'Anvil encerrou sem produzir snapshot verificável.' }
    $snapshot = Get-Content -LiteralPath $paths.State -Raw | ConvertFrom-Json
    if (-not $snapshot) { throw 'Snapshot salvo não é JSON válido; identidade não registrada.' }
    $identity = [pscustomobject]@{
        schemaVersion = 1; installationId = [guid]::NewGuid().ToString('D'); anvilVersion = $script:AnvilVersion
        chainId = $ChainId; port = $Port; accounts = $rpcIdentity.accounts; genesisHash = $rpcIdentity.genesisHash
        statePath = $paths.State; database = 'tatuwallet_portable'; initializedUtc = [DateTime]::UtcNow.ToString('o')
    }
    $identity | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $paths.Identity -Encoding ascii
    Remove-Item -LiteralPath $paths.Process -Force
    Write-Output "Blockchain portátil inicializada e snapshot verificado em $($paths.State); chain ID $ChainId, $Accounts contas, porta $Port."
} catch {
    throw "Inicialização Anvil incompleta. Nenhum estado foi apagado. Processo registrado em $($paths.Process), se ainda ativo. $($_.Exception.Message)"
}
