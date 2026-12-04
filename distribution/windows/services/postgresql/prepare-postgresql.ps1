param(
    [string] $ArchivePath,
    [string] $DestinationPath
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'PostgreSql.Common.ps1')

$expectedHash = '74f3740a2e7844118857f297c2067d226f8f2b0652de96022ce54bb27cd60a79'
if ([string]::IsNullOrWhiteSpace($ArchivePath)) {
    $ArchivePath = Join-Path $script:ProjectRoot 'target\distribution-deps\postgresql\postgresql-18.7-2-windows-x64-binaries.zip'
}
if ([string]::IsNullOrWhiteSpace($DestinationPath)) {
    $DestinationPath = Join-Path $script:ProjectRoot 'target\distribution-deps\postgresql\unpacked'
}
$ArchivePath = (Resolve-Path -LiteralPath $ArchivePath).Path
$actualHash = (Get-FileHash -LiteralPath $ArchivePath -Algorithm SHA256).Hash.ToLowerInvariant()
if ($actualHash -ne $expectedHash) { throw "SHA-256 do ZIP não confere com o checksum oficial da EDB. Extração cancelada." }
if (Test-Path -LiteralPath $DestinationPath) {
    $existingPostgres = Join-Path $DestinationPath 'pgsql\bin\postgres.exe'
    if (Test-Path -LiteralPath $existingPostgres) {
        $existingVersion = & $existingPostgres --version
        if ($LASTEXITCODE -ne 0 -or $existingVersion -notmatch 'PostgreSQL\) 18\.7\b') { throw "Destino já preparado com versão inesperada: $existingVersion" }
        Write-Output "PostgreSQL 18.7 já estava preparado em: $(Join-Path $DestinationPath 'pgsql')"
        return
    }
    if (Get-ChildItem -LiteralPath $DestinationPath -Force | Select-Object -First 1) {
        throw "Destino já existe e não está vazio; nada foi substituído: $DestinationPath"
    }
} else {
    New-Item -ItemType Directory -Path $DestinationPath -Force | Out-Null
}

Expand-Archive -LiteralPath $ArchivePath -DestinationPath $DestinationPath
$postgresRoot = Join-Path $DestinationPath 'pgsql'
foreach ($name in @('postgres.exe', 'pg_ctl.exe', 'initdb.exe', 'pg_isready.exe', 'psql.exe', 'createdb.exe', 'pg_dump.exe')) {
    if (-not (Test-Path -LiteralPath (Join-Path $postgresRoot "bin\$name"))) { throw "Pacote EDB incompleto; binário ausente: $name" }
}
$version = & (Join-Path $postgresRoot 'bin\postgres.exe') --version
if ($LASTEXITCODE -ne 0 -or $version -notmatch 'PostgreSQL\) 18\.7\b') { throw "Versão PostgreSQL inesperada no pacote: $version" }
Write-Output "PostgreSQL 18.7 preparado em: $postgresRoot"

