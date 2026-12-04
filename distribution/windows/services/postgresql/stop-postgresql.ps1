param(
    [string] $BaseDirectory,
    [string] $PostgresRoot
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'PostgreSql.Common.ps1')
$pgRoot = Resolve-PostgresRoot $PostgresRoot
$paths = Resolve-TatuPaths $BaseDirectory
$null = Assert-CompletedCluster $paths $pgRoot
$pgCtl = Join-Path $pgRoot 'bin\pg_ctl.exe'
if (-not (Test-PgCtlRunning $pgCtl $paths.Data)) {
    Write-Output 'Cluster portátil já estava parado.'
    return
}
Invoke-Pg $pgCtl @('stop', '-D', $paths.Data, '-m', 'fast', '-w', '-t', '30')
if (Test-PgCtlRunning $pgCtl $paths.Data) { throw "pg_ctl informou sucesso, mas o cluster ainda aparece ativo: $($paths.Data)" }
Write-Output "Cluster PostgreSQL portátil encerrado normalmente. Dados preservados em $($paths.Data)"

