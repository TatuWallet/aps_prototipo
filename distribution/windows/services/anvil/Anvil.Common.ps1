$ErrorActionPreference = 'Stop'

$script:ProjectRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..\..'))
$script:AnvilVersion = '1.10.1'
$script:AnvilSha256 = '997c006ff3ba51f685886c1cb4d4a81eae3643b531ede0a1b84b312507f46d8e'

function Resolve-AnvilExecutable([string] $RequestedPath) {
    if (-not [string]::IsNullOrWhiteSpace($RequestedPath)) {
        $candidate = (Resolve-Path -LiteralPath $RequestedPath).Path
    } else {
        $prepared = Join-Path $script:ProjectRoot 'target\distribution-deps\anvil\prepared\anvil.exe'
        $bundled = Join-Path $PSScriptRoot 'anvil.exe'
        if (Test-Path -LiteralPath $bundled) { $candidate = $bundled }
        elseif (Test-Path -LiteralPath $prepared) { $candidate = $prepared }
        else { throw 'Anvil não preparado. Execute prepare-anvil.ps1 ou informe -AnvilPath.' }
    }
    if ([IO.Path]::GetFileName($candidate) -ne 'anvil.exe') { throw "O executável deve ser anvil.exe: $candidate" }
    $version = & $candidate --version 2>$null
    if ($LASTEXITCODE -ne 0 -or ($version -join ' ') -notmatch 'anvil Version: 1\.10\.1\b') {
        throw "Anvil incompatível; esperado Foundry 1.10.1. Binário: $candidate"
    }
    return [IO.Path]::GetFullPath($candidate)
}

function Resolve-AnvilPaths([string] $BaseDirectory) {
    if ([string]::IsNullOrWhiteSpace($BaseDirectory)) { $BaseDirectory = $env:TATUWALLET_DATA_DIR }
    if ([string]::IsNullOrWhiteSpace($BaseDirectory)) {
        if ([string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) { throw 'Defina TATUWALLET_DATA_DIR ou LOCALAPPDATA.' }
        $BaseDirectory = Join-Path $env:LOCALAPPDATA 'TatuWallet'
    }
    $base = [IO.Path]::GetFullPath($BaseDirectory)
    return [pscustomobject]@{
        Base = $base
        Config = Join-Path $base 'config'
        Data = Join-Path $base 'data\anvil'
        State = Join-Path $base 'data\anvil\state.json'
        Identity = Join-Path $base 'config\anvil-initialized.json'
        Process = Join-Path $base 'config\anvil-process.json'
        Logs = Join-Path $base 'logs'
        Log = Join-Path $base 'logs\anvil.log'
    }
}

function Test-AnvilPortFree([int] $Port) {
    if ($Port -in @(8545, 8546)) { throw "A porta $Port é reservada aos ambientes de desenvolvimento/teste e foi recusada." }
    $listener = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Parse('127.0.0.1'), $Port)
    $listener.ExclusiveAddressUse = $true
    try { $listener.Start(); $listener.Stop() }
    catch { throw "A porta $Port em 127.0.0.1 está ocupada ou indisponível. Nenhum processo foi encerrado." }
}

function Get-LoopbackListenerProcessId([int] $Port) {
    $netstat = Join-Path ([Environment]::SystemDirectory) 'netstat.exe'
    $connections = & $netstat -ano -p tcp
    if ($LASTEXITCODE -ne 0) { throw 'Não foi possível verificar os processos que escutam nas portas portáteis.' }
    foreach ($line in $connections) {
        if ($line -match "^\s*TCP\s+(?:127\.0\.0\.1|0\.0\.0\.0):$Port\s+0\.0\.0\.0:0\s+\S+\s+(\d+)\s*$") {
            [int]$Matches[1]
        }
    }
}

function Assert-AnvilListener([int] $Port, [int] $ProcessId) {
    $listeners = @(Get-LoopbackListenerProcessId $Port)
    if ($listeners.Count -ne 1 -or $listeners[0] -ne $ProcessId) {
        throw "O RPC na porta $Port não pertence ao processo portátil registrado."
    }
}

function Read-AnvilSnapshot($Paths) {
    if (-not (Test-Path -LiteralPath $Paths.State -PathType Leaf)) {
        throw 'Estado blockchain ausente. Restaure o snapshot da instalação antes de prosseguir.'
    }
    try { $snapshot = Get-Content -LiteralPath $Paths.State -Raw -Encoding UTF8 | ConvertFrom-Json }
    catch { throw 'Snapshot blockchain inválido. Preserve o arquivo para inspeção.' }
    if (-not $snapshot.block -or -not $snapshot.accounts -or $null -eq $snapshot.best_block_number -or
        $null -eq $snapshot.blocks -or $null -eq $snapshot.transactions) {
        throw 'Snapshot blockchain incompleto ou incompatível. Preserve o arquivo para inspeção.'
    }
    return $snapshot
}

function Invoke-AnvilRpc([int] $Port, [string] $Method, [object[]] $Params = @()) {
    $body = @{ jsonrpc = '2.0'; id = 1; method = $Method; params = $Params } | ConvertTo-Json -Depth 12 -Compress
    $response = Invoke-RestMethod -Uri "http://127.0.0.1:$Port" -Method Post -ContentType 'application/json' -Body $body -TimeoutSec 3
    if ($response.error) { throw "RPC Anvil $Method falhou: $($response.error.message)" }
    return $response.result
}

function Get-AnvilIdentity($Paths) {
    if (-not (Test-Path -LiteralPath $Paths.Identity)) { throw 'Identidade portátil do Anvil ausente; não inicialize uma chain automaticamente.' }
    try { return Get-Content -LiteralPath $Paths.Identity -Raw -Encoding UTF8 | ConvertFrom-Json }
    catch { throw 'Arquivo de identidade do Anvil inválido; estado preservado para inspeção.' }
}

function Get-AnvilProcess($Paths) {
    if (-not (Test-Path -LiteralPath $Paths.Process)) { return $null }
    try { return Get-Content -LiteralPath $Paths.Process -Raw -Encoding UTF8 | ConvertFrom-Json }
    catch { throw 'Marcador de processo Anvil inválido; nenhum processo será encerrado.' }
}

function Assert-AnvilProcessIdentity($Record, [string] $AnvilPath, [int] $Port, $Paths) {
    if (-not $Record) { throw 'Marcador de processo portátil do Anvil ausente.' }
    $process = Get-Process -Id ([int]$Record.processId) -ErrorAction SilentlyContinue
    if (-not $process) { return $false }
    if ([IO.Path]::GetFullPath($process.Path) -ne [IO.Path]::GetFullPath($AnvilPath) -or
        [IO.Path]::GetFullPath($Record.executable) -ne [IO.Path]::GetFullPath($AnvilPath) -or
        [int]$Record.port -ne $Port -or [IO.Path]::GetFullPath($Record.statePath) -ne [IO.Path]::GetFullPath($Paths.State)) {
        throw 'PID registrado foi reutilizado ou não corresponde ao Anvil portátil. Nada será encerrado.'
    }
    if ($Record.processStartUtcTicks) {
        $recordedStart = [DateTime]::new([int64]$Record.processStartUtcTicks, [DateTimeKind]::Utc)
    } elseif ($Record.processStartUtc -is [DateTime]) {
        $recordedStart = ([DateTime]$Record.processStartUtc).ToUniversalTime()
    } else {
        $recordedStart = [DateTimeOffset]::Parse([string]$Record.processStartUtc).UtcDateTime
    }
    $actualStart = $process.StartTime.ToUniversalTime()
    if (($Record.processStartUtcTicks -and $actualStart.Ticks -ne $recordedStart.Ticks) -or
        (-not $Record.processStartUtcTicks -and [Math]::Abs(($actualStart - $recordedStart).TotalSeconds) -gt 3)) {
        throw 'O horário de criação não corresponde ao marcador do processo. Nada será encerrado.'
    }
    return $true
}

function Start-AnvilProcess([string] $Executable, [string] $Arguments) {
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
using System.Text;
public static class TatuAnvilProcessLauncher {
    [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)] struct STARTUPINFO {
        public int cb; public string lpReserved; public string lpDesktop; public string lpTitle;
        public int dwX; public int dwY; public int dwXSize; public int dwYSize; public int dwXCountChars; public int dwYCountChars;
        public int dwFillAttribute; public int dwFlags; public short wShowWindow; public short cbReserved2;
        public IntPtr lpReserved2; public IntPtr hStdInput; public IntPtr hStdOutput; public IntPtr hStdError;
    }
    [StructLayout(LayoutKind.Sequential)] struct PROCESS_INFORMATION {
        public IntPtr hProcess; public IntPtr hThread; public uint dwProcessId; public uint dwThreadId;
    }
    [StructLayout(LayoutKind.Sequential)] struct SECURITY_ATTRIBUTES {
        public int length; public IntPtr securityDescriptor;
        [MarshalAs(UnmanagedType.Bool)] public bool inheritHandle;
    }
    [DllImport("kernel32.dll", CharSet=CharSet.Unicode, SetLastError=true)] static extern bool CreateProcess(
        string app, StringBuilder command, IntPtr processAttributes, IntPtr threadAttributes, bool inheritHandles,
        uint flags, IntPtr environment, string directory, ref STARTUPINFO startup, out PROCESS_INFORMATION info);
    [DllImport("kernel32.dll", CharSet=CharSet.Unicode, SetLastError=true)] static extern IntPtr CreateFile(
        string name, uint access, uint share, ref SECURITY_ATTRIBUTES security, uint creation, uint flags, IntPtr template);
    [DllImport("kernel32.dll", SetLastError=true)] static extern bool CloseHandle(IntPtr handle);
    public static int Start(string exe, string args) {
        const uint GENERIC_READ=0x80000000, GENERIC_WRITE=0x40000000, SHARE=3, OPEN_EXISTING=3;
        const uint STARTF_USESHOWWINDOW=1, STARTF_USESTDHANDLES=0x100, CREATE_NEW_PROCESS_GROUP=0x200;
        SECURITY_ATTRIBUTES handles = new SECURITY_ATTRIBUTES();
        handles.length = Marshal.SizeOf(typeof(SECURITY_ATTRIBUTES)); handles.inheritHandle = true;
        IntPtr nul=CreateFile("NUL",GENERIC_READ|GENERIC_WRITE,SHARE,ref handles,OPEN_EXISTING,0,IntPtr.Zero);
        if (nul==new IntPtr(-1)) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
        try {
            STARTUPINFO si=new STARTUPINFO(); si.cb=Marshal.SizeOf(typeof(STARTUPINFO));
            si.dwFlags=(int)(STARTF_USESHOWWINDOW|STARTF_USESTDHANDLES); si.wShowWindow=0;
            si.hStdInput=nul; si.hStdOutput=nul; si.hStdError=nul;
            PROCESS_INFORMATION pi;
            StringBuilder command=new StringBuilder("\""+exe+"\" "+args);
            if (!CreateProcess(exe,command,IntPtr.Zero,IntPtr.Zero,true,CREATE_NEW_PROCESS_GROUP,IntPtr.Zero,
                System.IO.Path.GetDirectoryName(exe),ref si,out pi)) throw new System.ComponentModel.Win32Exception(Marshal.GetLastWin32Error());
            CloseHandle(pi.hThread); CloseHandle(pi.hProcess); return (int)pi.dwProcessId;
        } finally { CloseHandle(nul); }
    }
}
'@ -ErrorAction SilentlyContinue
    $processId = [TatuAnvilProcessLauncher]::Start($Executable, $Arguments)
    $process = Get-Process -Id $processId -ErrorAction Stop
    return [pscustomobject]@{ Id = $processId; StartTime = $process.StartTime }
}

function Send-AnvilCtrlBreak([int] $ProcessId) {
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class TatuAnvilConsoleSignal {
    [DllImport("kernel32.dll", SetLastError=true)] public static extern bool AttachConsole(uint processId);
    [DllImport("kernel32.dll", SetLastError=true)] public static extern bool FreeConsole();
    [DllImport("kernel32.dll", SetLastError=true)] public static extern bool GenerateConsoleCtrlEvent(uint ctrlEvent, uint processGroupId);
}

'@ -ErrorAction SilentlyContinue
    try {
        $null = [TatuAnvilConsoleSignal]::FreeConsole()
        if (-not [TatuAnvilConsoleSignal]::AttachConsole([uint32]$ProcessId)) { throw 'Não foi possível anexar ao console isolado do Anvil.' }
        if (-not [TatuAnvilConsoleSignal]::GenerateConsoleCtrlEvent(1, [uint32]$ProcessId)) { throw 'Não foi possível enviar CTRL_BREAK ao grupo do Anvil.' }
    } finally {
        $null = [TatuAnvilConsoleSignal]::FreeConsole()
    }
}

function Stop-AnvilProcessGracefully([int] $ProcessId, [DateTime] $StartTime) {
    $process = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
    if (-not $process -or $process.StartTime.ToUniversalTime() -ne $StartTime.ToUniversalTime()) {
        throw 'O processo Anvil original já encerrou. O salvamento no encerramento não pôde ser confirmado.'
    }
    Send-AnvilCtrlBreak $ProcessId
    if (-not $process.WaitForExit(20000)) {
        throw 'Anvil não encerrou via CTRL_BREAK. Preserve o processo e o snapshot para recuperação.'
    }
}

function Wait-AnvilRpc([int] $Port, [int] $TimeoutSeconds = 30) {
    $until = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    do {
        try { return Invoke-AnvilRpc $Port 'eth_chainId' }
        catch { Start-Sleep -Milliseconds 250 }
    } while ([DateTime]::UtcNow -lt $until)
    throw "Anvil não respondeu em 127.0.0.1:$Port dentro de ${TimeoutSeconds}s. Saída do processo é suprimida para evitar registrar chaves de desenvolvimento."
}

function Assert-AnvilRpcIdentity([int] $Port, $Identity) {
    $chain = Invoke-AnvilRpc $Port 'eth_chainId'
    if ([Convert]::ToInt64($chain.Substring(2), 16) -ne [int64]$Identity.chainId) { throw 'Chain ID do Anvil não corresponde à identidade persistida.' }
    $accounts = @(Invoke-AnvilRpc $Port 'eth_accounts')
    if ($accounts.Count -ne @($Identity.accounts).Count) { throw 'Quantidade da pool Anvil incompatível com a identidade persistida.' }
    for ($i = 0; $i -lt $accounts.Count; $i++) {
        if ($accounts[$i] -ine $Identity.accounts[$i]) { throw 'Pool Anvil incompatível com a identidade persistida; nenhuma identidade será substituída.' }
    }
    $genesis = Invoke-AnvilRpc $Port 'eth_getBlockByNumber' @('0x0', $false)
    if (-not $genesis -or $genesis.hash -ine $Identity.genesisHash) { throw 'Bloco gênese incompatível com a identidade persistida.' }
}
