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
$process = Get-Process -Id ([int]$record.processId)
Assert-AnvilListener $Port $process.Id
Assert-AnvilRpcIdentity $Port $identity
$before = if (Test-Path -LiteralPath $paths.State) { (Get-Item -LiteralPath $paths.State).LastWriteTimeUtc } else { [DateTime]::MinValue }
$null = $process.Handle
Stop-AnvilProcessGracefully $process.Id $process.StartTime
$null = Read-AnvilSnapshot $paths
$stateFile = Get-Item -LiteralPath $paths.State
if ($stateFile.LastWriteTimeUtc -le $before) { throw 'Snapshot não foi atualizado durante o encerramento; estado considerado não salvo.' }
Remove-Item -LiteralPath $paths.Process -Force
Write-Output "Anvil portátil encerrou por CTRL_BREAK; snapshot JSON atualizado e verificado ($($stateFile.Length) bytes). Estado em $($paths.State)."
