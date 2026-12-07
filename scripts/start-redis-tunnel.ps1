param(
    [string]$Server = '8.155.133.12',
    [string]$User = 'root',
    [int]$LocalPort = 16379,
    [string]$IdentityFile = ''
)
$ErrorActionPreference = 'Stop'
$settingsDirectory = Join-Path ([Environment]::GetFolderPath('UserProfile')) '.shop_mvc'
$knownHosts = Join-Path $settingsDirectory 'known_hosts'
if (!(Test-Path -LiteralPath $knownHosts)) {
    throw 'Missing verified known_hosts in the user .shop_mvc directory.'
}
$existing = Get-NetTCPConnection -State Listen -LocalPort $LocalPort -ErrorAction SilentlyContinue
if ($existing) {
    $process = Get-Process -Id $existing[0].OwningProcess
    if ($process.ProcessName -ne 'ssh') { throw "Port $LocalPort is occupied by another process." }
    Write-Output "SSH is already listening on 127.0.0.1:$LocalPort."
    return
}
$sshArguments = @('-N', '-T', '-o', 'StrictHostKeyChecking=yes',
    '-o', "UserKnownHostsFile=$knownHosts", '-o', 'ExitOnForwardFailure=yes',
    '-o', 'ServerAliveInterval=30', '-o', 'ServerAliveCountMax=3',
    '-L', "127.0.0.1:${LocalPort}:127.0.0.1:6379", "$User@$Server")
if (!$IdentityFile -and $User -eq 'root' -and $Server -in @('8.155.133.12', 'hadoop-13')) {
    $recoveryKey = Join-Path $settingsDirectory 'hadoop-13-cleanup'
    if (Test-Path -LiteralPath $recoveryKey) { $IdentityFile = $recoveryKey }
}
if ($IdentityFile) {
    if (!(Test-Path -LiteralPath $IdentityFile -PathType Leaf)) { throw 'SSH identity file does not exist.' }
    $sshArguments = @('-i', $IdentityFile, '-o', 'IdentitiesOnly=yes') + $sshArguments
}
Write-Output "Opening Redis tunnel on 127.0.0.1:$LocalPort. Keep this terminal open; Ctrl+C closes it."
& "$env:WINDIR/System32/OpenSSH/ssh.exe" @sshArguments
if ($LASTEXITCODE -ne 0) { throw "SSH tunnel exited with code $LASTEXITCODE." }
