param(
    [string] $ArchivePath,
    [string] $DestinationPath
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Anvil.Common.ps1')
if ([string]::IsNullOrWhiteSpace($ArchivePath)) { $ArchivePath = Join-Path $script:ProjectRoot 'target\distribution-deps\anvil\foundry_v1.10.1_win32_amd64.zip' }
if ([string]::IsNullOrWhiteSpace($DestinationPath)) { $DestinationPath = Join-Path $PSScriptRoot 'anvil.exe' }
$ArchivePath = (Resolve-Path -LiteralPath $ArchivePath).Path
$DestinationPath = [IO.Path]::GetFullPath($DestinationPath)
$checksumFile = "$ArchivePath.sha256"
if (-not (Test-Path -LiteralPath $checksumFile)) { throw "Checksum oficial ausente: $checksumFile" }
$expectedHash = [regex]::Match((Get-Content -Raw $checksumFile), '(?i)^[0-9a-f]{64}').Value.ToLowerInvariant()
$actualHash = (Get-FileHash -LiteralPath $ArchivePath -Algorithm SHA256).Hash.ToLowerInvariant()
if (-not $expectedHash -or $actualHash -ne $expectedHash -or $actualHash -ne $script:AnvilSha256) {
    throw 'SHA-256 do pacote não corresponde ao checksum publicado pela release oficial Foundry v1.10.1. Extração cancelada.'
}
$parent = Split-Path -Parent $DestinationPath
if (-not (Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Path $parent -Force | Out-Null }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$temporaryExecutable = "$DestinationPath.prepare-$PID.tmp"
if (Test-Path -LiteralPath $temporaryExecutable) { throw "Extração temporária já existe; nada foi alterado: $temporaryExecutable" }
$archive = [IO.Compression.ZipFile]::OpenRead($ArchivePath)
try {
    $entry = $archive.GetEntry('anvil.exe')
    if (-not $entry) { throw 'O pacote oficial não contém anvil.exe.' }
    [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $temporaryExecutable)
} finally { $archive.Dispose() }
$extractedHash = (Get-FileHash -LiteralPath $temporaryExecutable -Algorithm SHA256).Hash
if (Test-Path -LiteralPath $DestinationPath) {
    $existingHash = (Get-FileHash -LiteralPath $DestinationPath -Algorithm SHA256).Hash
    if ($existingHash -ne $extractedHash) {
        Remove-Item -LiteralPath $temporaryExecutable -Force
        throw "Destino já existe com binário diferente; nada foi substituído: $DestinationPath"
    }
    Remove-Item -LiteralPath $temporaryExecutable -Force
} else {
    Move-Item -LiteralPath $temporaryExecutable -Destination $DestinationPath
}
$version = & $DestinationPath --version 2>$null
if ($LASTEXITCODE -ne 0 -or ($version -join ' ') -notmatch 'anvil Version: 1\.10\.1\b') { throw 'O executável extraído não reportou Foundry 1.10.1.' }
$releaseBase = 'https://github.com/foundry-rs/foundry/releases/download/v1.10.1/foundry_v1.10.1_win32_amd64.zip'
$sourceRoot = Split-Path -Parent $ArchivePath
foreach ($suffix in @('.sha256', '.attestation.txt', '.sigstore.json', '.spdx.json')) {
    $source = Join-Path $sourceRoot "foundry_v1.10.1_win32_amd64.zip$suffix"
    $sidecar = "$DestinationPath$suffix"
    if ((Test-Path -LiteralPath $source) -and -not (Test-Path -LiteralPath $sidecar)) { Copy-Item -LiteralPath $source -Destination $sidecar }
}
$manifest = [pscustomobject]@{
    version = $script:AnvilVersion; architecture = 'Windows x64'; artifact = 'foundry_v1.10.1_win32_amd64.zip'
    officialUrl = $releaseBase; artifactBytes = (Get-Item -LiteralPath $ArchivePath).Length
    sha256 = $actualHash; checksumSource = "$releaseBase.sha256"
    attestationSource = "$releaseBase.attestation.txt"; sbomSource = "$releaseBase.spdx.json"
    executable = 'anvil.exe'; executableBytes = (Get-Item -LiteralPath $DestinationPath).Length
}
$manifest | ConvertTo-Json | Set-Content -LiteralPath "$DestinationPath.provenance.json" -Encoding ascii
Write-Output "Anvil v1.10.1 preparado: $DestinationPath ($((Get-Item -LiteralPath $DestinationPath).Length) bytes). SHA-256 verificado contra checksum oficial."
