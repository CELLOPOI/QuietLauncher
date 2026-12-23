#Requires -Version 7.0
[CmdletBinding()]
param([switch]$Offline)

$ErrorActionPreference = 'Stop'
$revision = 'bb26b7190ea40cc663a8e8f404b4d64bc2fa44fc'
$source = "https://raw.githubusercontent.com/LawnchairLauncher/lawnchair/$revision/prebuilts/libs"
$timeouts = @{ TimeoutSec = 45 }
if ((Get-Command Invoke-WebRequest).Parameters.ContainsKey('OperationTimeoutSeconds')) {
    $timeouts.OperationTimeoutSeconds = 60
}
$folder = Join-Path (Split-Path -Parent $PSScriptRoot) 'launcher/prebuilts/libs'
New-Item -ItemType Directory -Path $folder -Force | Out-Null

foreach ($line in Get-Content -LiteralPath (Join-Path $PSScriptRoot 'prebuilts.sha256')) {
    if ($line -notmatch '^([a-f0-9]{64})  ([a-zA-Z0-9-]+\.jar)$') { throw "Invalid checksum entry: $line" }
    $expected, $name = $Matches[1], $Matches[2]
    $path = Join-Path $folder $name
    if (Test-Path -LiteralPath $path) {
        if ((Get-FileHash -LiteralPath $path).Hash -ne $expected) {
            throw "Checksum mismatch: $path. Move this file aside and run prepare.ps1 again."
        }
        continue
    }
    if ($Offline) { throw "Missing $name. Run tools/prepare.ps1 once with internet access." }

    # 只有校验通过的文件才交给 Gradle，网络中断时可以续传。
    Write-Output "Fetching $name"
    $partial = "$path.part"
    for ($attempt = 1; $attempt -le 4; $attempt++) {
        try {
            Invoke-WebRequest "$source/$name" -OutFile $partial -Resume @timeouts
            if ((Get-FileHash -LiteralPath $partial).Hash -ne $expected) {
                Remove-Item -LiteralPath $partial
                throw "Checksum mismatch for $name"
            }
            break
        } catch {
            if ($attempt -eq 4) { throw }
            Start-Sleep -Seconds $attempt
        }
    }
    Move-Item -LiteralPath $partial -Destination $path
}
