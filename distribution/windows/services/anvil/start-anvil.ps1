param(
    [string] $BaseDirectory,
    [string] $AnvilPath,
    [int] $Port = 0
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Anvil.Common.ps1')
$exe = Resolve-AnvilExecutable $AnvilPath
$paths = Resolve-AnvilPaths $BaseDirectory
$identity = Get-AnvilIdentity $paths
if ([IO.Path]::GetFullPath($identity.statePath) -ne [IO.Path]::GetFullPath($paths.State)) { throw 'Identidade aponta para outra base de dados; estado preservado.' }
$null = Read-AnvilSnapshot $paths
if ($Port -eq 0) { $Port = [int]$identity.port }
if ($Port -ne [int]$identity.port) { throw 'A porta difere da instalação registrada; não reutilize o estado com uma configuração diferente.' }
$existing = Get-AnvilProcess $paths
if ($existing -and (Assert-AnvilProcessIdentity $existing $exe $Port $paths)) {
    Assert-AnvilListener $Port ([int]$existing.processId)
    Assert-AnvilRpcIdentity $Port $identity
    Write-Output "Anvil portátil já ativo em 127.0.0.1:$Port, PID $($existing.processId); identidade validada."
    return
}
Test-AnvilPortFree $Port
$argumentLine = "--host 127.0.0.1 --port $Port --chain-id $($identity.chainId) --accounts $(@($identity.accounts).Count) --state `"$($paths.State)`" --state-interval 20 --preserve-historical-states --quiet"
$started = Start-AnvilProcess $exe $argumentLine
$record = [pscustomobject]@{
    processId = $started.Id; processStartUtcTicks = $started.StartTime.ToUniversalTime().Ticks
    executable = $exe; port = $Port; statePath = $paths.State; baseDirectory = $paths.Base
}
$record | ConvertTo-Json | Set-Content -LiteralPath $paths.Process -Encoding UTF8
try {
    $null = Wait-AnvilRpc $Port 30
    Assert-AnvilListener $Port $started.Id
    Assert-AnvilRpcIdentity $Port $identity
    Write-Output "Anvil portátil iniciado em 127.0.0.1:$Port, chain ID $($identity.chainId), PID $($started.Id). Saída suprimida para não registrar segredos de desenvolvimento."
} catch {
    throw "Anvil iniciou sem passar a validação de identidade. O processo permanece registrado e nenhum estado foi removido. $($_.Exception.Message)"
}
