param(
    [string]$Server = '8.155.133.12',
    [string]$User = 'root',
    [ValidateRange(1, 65535)][int]$LocalPort = 18888,
    [ValidateRange(1, 65535)][int]$RemotePort = 8888,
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
$existing = Get-NetTCPConnection -State Listen -LocalPort $LocalPort -ErrorAction SilentlyContinue
if ($existing) {
    $owner = Get-Process -Id $existing[0].OwningProcess
    if ($owner.ProcessName -ne 'ssh') { throw "Port $LocalPort is occupied by another process." }
    $healthRequest = [System.Net.HttpWebRequest]::Create("http://127.0.0.1:$LocalPort/status/health")
    $healthRequest.Proxy = $null
    $healthRequest.Timeout = 5000
    $healthResponse = $null
    $healthReader = $null
    try {
        $healthResponse = $healthRequest.GetResponse()
        $healthReader = New-Object System.IO.StreamReader($healthResponse.GetResponseStream())
        if ($healthReader.ReadToEnd().Trim() -ne 'true') { throw 'Druid health check did not return true.' }
    } finally {
        if ($healthReader) { $healthReader.Dispose() }
        if ($healthResponse) { $healthResponse.Dispose() }
    }
    Write-Output "Druid tunnel is already listening and healthy on 127.0.0.1:$LocalPort."
    return
}
$sshArguments = @('-N', '-T', '-o', 'StrictHostKeyChecking=yes',
    '-o', "UserKnownHostsFile=$knownHosts", '-o', 'ConnectTimeout=10',
    '-o', 'ExitOnForwardFailure=yes', '-o', 'ServerAliveInterval=30',
    '-o', 'ServerAliveCountMax=3',
    '-L', "127.0.0.1:${LocalPort}:127.0.0.1:${RemotePort}", "$User@$Server")
if ($IdentityFile) { $sshArguments = @('-i', $IdentityFile, '-o', 'IdentitiesOnly=yes') + $sshArguments }
Write-Output "Opening Druid tunnel: 127.0.0.1:$LocalPort -> $Server loopback:$RemotePort."
Write-Output 'Keep this terminal open; Ctrl+C closes the tunnel.'
& "$env:WINDIR/System32/OpenSSH/ssh.exe" @sshArguments
if ($LASTEXITCODE -ne 0) { throw "Druid SSH tunnel exited with code $LASTEXITCODE." }
