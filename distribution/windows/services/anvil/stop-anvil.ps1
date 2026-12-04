param(
    [string] $BaseDirectory,
    [string] $AnvilPath,
    [ValidateRange(1024, 65535)] [int] $Port = 0
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Anvil.Common.ps1')
$exe = Resolve-AnvilExecutable $AnvilPath
$paths = Resolve-AnvilPaths $BaseDirectory
$identity = Get-AnvilIdentity $paths
$record = Get-AnvilProcess $paths
if (-not $record) { Write-Output 'Nenhum processo portátil está registrado; estado preservado.'; return }
if ($Port -eq 0) { $Port = [int]$identity.port }
if ($Port -ne [int]$identity.port) { throw 'Porta solicitada difere da instalação registrada.' }
if (-not (Assert-AnvilProcessIdentity $record $exe $Port $paths)) {
    Remove-Item -LiteralPath $paths.Process -Force
    Write-Output 'Processo já encerrado; marcador obsoleto removido após confirmar que o PID não existe. Estado preservado.'
    return
}
Assert-AnvilRpcIdentity $Port $identity
$before = if (Test-Path -LiteralPath $paths.State) { (Get-Item -LiteralPath $paths.State).LastWriteTimeUtc } else { [DateTime]::MinValue }
Send-AnvilCtrlBreak ([int]$record.processId)
$until = [DateTime]::UtcNow.AddSeconds(20)
do {
    Start-Sleep -Milliseconds 250
    $alive = Get-Process -Id ([int]$record.processId) -ErrorAction SilentlyContinue
} while ($alive -and [DateTime]::UtcNow -lt $until)
if ($alive) { throw 'Anvil não encerrou via CTRL_BREAK; nada foi morto à força. Processo e estado foram preservados.' }
if (-not (Test-Path -LiteralPath $paths.State)) { throw 'Processo encerrou sem snapshot; estado considerado não salvo.' }
$stateFile = Get-Item -LiteralPath $paths.State
if ($stateFile.Length -lt 100 -or $stateFile.LastWriteTimeUtc -lt $before) { throw 'Snapshot não foi atualizado durante o encerramento; estado considerado não salvo.' }
try { $snapshot = Get-Content -LiteralPath $paths.State -Raw | ConvertFrom-Json } catch { throw 'Snapshot após encerramento inválido; preservado para inspeção.' }
if (-not $snapshot) { throw 'Snapshot após encerramento está vazio; preservado para inspeção.' }
Remove-Item -LiteralPath $paths.Process -Force
Write-Output "Anvil portátil encerrou por CTRL_BREAK; snapshot JSON atualizado e verificado ($($stateFile.Length) bytes). Estado em $($paths.State)."
