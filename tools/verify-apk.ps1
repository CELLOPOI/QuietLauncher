[CmdletBinding()]
param([Parameter(Mandatory)] [string]$Apk, [switch]$Release)
$ErrorActionPreference = 'Stop'
$buildTools = Join-Path $env:ANDROID_HOME 'build-tools/37.0.0'
$aapt = Join-Path $buildTools 'aapt.exe'
& (Join-Path $buildTools 'apksigner.bat') verify --verbose $Apk
if ($LASTEXITCODE) { throw 'APK signature verification failed' }
$archive = [System.IO.Compression.ZipFile]::OpenRead($Apk)
try {
    $requiredAssets = @(
        'license.html', 'licenses.json', 'notices/LICENSE', 'notices/NOTICE',
        'notices/Lawnchair-Apache-2.0.txt', 'notices/Calculator-MIT.txt',
        'notices/GoogleSansFlex-OFL.txt', 'notices/Dependencies.txt'
    )
    foreach ($asset in $requiredAssets) {
        if (!$archive.GetEntry("assets/$asset").Length) { throw "Missing APK notice: $asset" }
    }
} finally {
    $archive.Dispose()
}
Write-Output 'APK license notices verified'
$xml = (& $aapt dump xmltree $Apk AndroidManifest.xml) -join [Environment]::NewLine
if ($LASTEXITCODE -or !$xml.Contains('package="app.quietlauncher"')) { throw 'Unexpected application ID' }
if ($Release) {
    $badging = (& $aapt dump badging $Apk) -join [Environment]::NewLine
    if ($LASTEXITCODE -or $badging -notmatch "package: name='app.quietlauncher'") { throw 'Could not verify release metadata' }
    if ($badging.Contains('application-debuggable') -or $xml -match 'android:debuggable[^\r\n]*0xffffffff') {
        throw 'Release APK is debuggable'
    }
    Write-Output 'Release APK is not debuggable'
}
foreach ($required in 'android.intent.category.HOME','app.lawnchair.LawnchairLauncher','app.lawnchair.ui.preferences.PreferenceActivity') {
    if (!$xml.Contains($required)) { throw "Missing component or category $required" }
}
foreach ($blocked in 'TouchInteractionService','RecentsActivity','QUICKSTEP_SERVICE','quickstepswitcher','LawnchairAccessibilityService','BIND_DEVICE_ADMIN','UploaderService','android.permission.INTERNET') {
    if ($xml.Contains($blocked)) { throw "Forbidden capability $blocked" }
}
$allowed = @('android.permission.QUERY_ALL_PACKAGES','android.permission.SET_WALLPAPER',
    'android.permission.SET_WALLPAPER_HINTS','android.permission.BIND_APPWIDGET',
    'android.permission.REQUEST_DELETE_PACKAGES','android.permission.VIBRATE',
    'app.quietlauncher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION')
$permissions = & $aapt dump permissions $Apk
if ($LASTEXITCODE) { throw 'Could not inspect permissions' }
foreach ($line in $permissions) {
    if ($line -match "^uses-permission\S*:\s+name='([^']+)'") {
        if ($Matches[1] -notin $allowed) { throw "Unexpected permission $($Matches[1])" }
        Write-Output $Matches[1]
    }
}
if (!(($permissions -join ' ').Contains('android.permission.QUERY_ALL_PACKAGES'))) { throw 'Permission check incomplete' }
Write-Output "APK verified $Apk"
Write-Output "SHA256 $((Get-FileHash -LiteralPath $Apk).Hash)"
