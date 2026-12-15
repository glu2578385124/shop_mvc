param(
    [string]$Server = '8.155.133.12',
    [string]$User = 'root',
    [ValidateRange(1, 65535)][int]$LocalPort = 16379,
    [ValidateRange(1, 65535)][int]$RemotePort = 6379,
    [string]$IdentityFile = ''
)
$ErrorActionPreference = 'Stop'
$settingsDirectory = Join-Path ([Environment]::GetFolderPath('UserProfile')) '.shop_mvc'
$knownHosts = Join-Path $settingsDirectory 'known_hosts'
if (!(Test-Path -LiteralPath $knownHosts -PathType Leaf)) {
    throw 'Missing verified known_hosts in the user .shop_mvc directory.'
}
if (!$IdentityFile -and $User -eq 'root' -and $Server -in @('8.155.133.12', 'hadoop-13')) {
    $recoveryKey = Join-Path $settingsDirectory 'hadoop-13-cleanup'
    if (Test-Path -LiteralPath $recoveryKey -PathType Leaf) { $IdentityFile = $recoveryKey }
}
if ($IdentityFile -and !(Test-Path -LiteralPath $IdentityFile -PathType Leaf)) {
    throw 'SSH identity file does not exist.'
}

function Test-TcpPort([int]$port) {
    $client = $null
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $async = $client.BeginConnect('127.0.0.1', $port, $null, $null)
        if (!$async.AsyncWaitHandle.WaitOne(3000)) { return $false }
        $client.EndConnect($async)
        return $true
    } catch {
        return $false
    } finally {
        if ($client) { $client.Close() }
    }
}

$existing = Get-NetTCPConnection -State Listen -LocalPort $LocalPort -ErrorAction SilentlyContinue
if ($existing) {
    $owner = Get-Process -Id $existing[0].OwningProcess
    if ($owner.ProcessName -ne 'ssh') { throw "Port $LocalPort is occupied by another process." }
    if (Test-TcpPort $LocalPort) {
        Write-Output "SSH is already listening on 127.0.0.1:$LocalPort."
        return
    }
    Write-Output "Existing SSH tunnel on 127.0.0.1:$LocalPort is not responding; restarting it."
    Stop-Process -Id $owner.Id -Force
    Start-Sleep -Seconds 1
}

$sshExe = Join-Path $env:WINDIR 'System32\OpenSSH\ssh.exe'
if (!(Test-Path -LiteralPath $sshExe)) { $sshExe = 'ssh' }
$sshArguments = @('-N', '-T', '-o', 'StrictHostKeyChecking=yes',
    '-o', "UserKnownHostsFile=$knownHosts", '-o', 'ConnectTimeout=10',
    '-o', 'BatchMode=yes',
    '-o', 'ExitOnForwardFailure=yes', '-o', 'ServerAliveInterval=30',
    '-o', 'ServerAliveCountMax=3',
    '-L', "127.0.0.1:${LocalPort}:127.0.0.1:${RemotePort}", "$User@$Server")
if ($IdentityFile) { $sshArguments = @('-i', $IdentityFile, '-o', 'IdentitiesOnly=yes') + $sshArguments }
Write-Output "Opening Redis tunnel on 127.0.0.1:$LocalPort. Keep this terminal open; Ctrl+C closes it."
& $sshExe @sshArguments
if ($LASTEXITCODE -ne 0) {
    $hint = "Check that $Server is reachable on port 22, that this computer's public IP is allowed by the cloud security group AND by the server iptables whitelist (SHOP_IR_IN), and that the SSH key is authorized."
    throw "SSH tunnel exited with code $LASTEXITCODE. $hint"
}
