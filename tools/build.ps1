[CmdletBinding()]
param(
    [switch]$Mirrors,
    [switch]$Offline,
    [switch]$Release,
    [switch]$SkipTests
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot 'prepare.ps1') -Offline:$Offline
$gradleArgs = @('--no-configuration-cache', '--console=plain', '--max-workers=6')
# KSP 增量缓存使用相对路径，Windows 下项目和 Gradle 缓存跨盘时无法计算。
$gradleHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $HOME '.gradle' }
if ($IsWindows -and [IO.Path]::GetPathRoot($root) -ne [IO.Path]::GetPathRoot($gradleHome)) {
    $gradleArgs += '-Pksp.incremental=false'
}
if ($Mirrors) {
    $gradleArgs += @('-I', (Join-Path $PSScriptRoot 'mirrors.gradle'))
    # JitPack 在某些网络中间歇断连。固定上游版本并核对缓存，避免全局修改 Maven 路径。
    $artifact = 'com/github/ChickenHook/RestrictionBypass/c59bd6a680/RestrictionBypass-c59bd6a680'
    $hashes = @{
        aar = 'BDB022133EFD7D669D8141611AF0D29B1D00175FCC5FBCFA7D199AF67D1E412E'
        module = '5ABF2BC636C5FFE65304BA8204DC194022C57EE25FC4D49FA6B7B1DD76D807F1'
        pom = '0E771E8F86ED6A10F7224520ECD21D384E682CD7D3C8692C68579E284AF0D9AF'
    }
    foreach ($ext in $hashes.Keys) {
        $path = Join-Path $root ".gradle/quiet-maven/$artifact.$ext"
        if (!(Test-Path -LiteralPath $path)) {
            if ($Offline) { throw "Missing offline dependency $artifact.$ext" }
            New-Item -ItemType Directory -Path (Split-Path -Parent $path) -Force | Out-Null
            Invoke-WebRequest "https://jitpack.io/$artifact.$ext" -OutFile "$path.tmp" -MaximumRetryCount 3
            if ((Get-FileHash "$path.tmp").Hash -ne $hashes[$ext]) { throw "Checksum mismatch for $artifact.$ext" }
            Move-Item -LiteralPath "$path.tmp" -Destination $path
        }
        if ((Get-FileHash $path).Hash -ne $hashes[$ext]) { throw "Checksum mismatch for $artifact.$ext" }
    }
}
if ($Offline) { $gradleArgs += '--offline' }
$type = if ($Release) { 'Release' } else { 'Debug' }
$gradleArgs += ":assembleLawnWithQuickstepGithub$type"
# 上游仅为 Debug 变体注册这些共用逻辑测试。Release 的签名、权限和调试标志另查最终 APK。
if (!$SkipTests) { $gradleArgs += ':testLawnWithQuickstepGithubDebugUnitTest' }
Push-Location (Join-Path $root 'launcher')
try {
    & .\gradlew.bat @gradleArgs
    if ($LASTEXITCODE) { throw "Gradle failed ($LASTEXITCODE)" }
    $folder = "build/outputs/apk/lawnWithQuickstepGithub/$($type.ToLowerInvariant())"
    $metadata = Get-Content -Raw -LiteralPath "$folder/output-metadata.json" | ConvertFrom-Json
    if ($metadata.variantName -cne "lawnWithQuickstepGithub$type" -or $metadata.elements.Count -ne 1) {
        throw "Unexpected APK outputs for $type"
    }
    $apk = Get-Item -LiteralPath (Join-Path $folder $metadata.elements[0].outputFile)
    & (Join-Path $PSScriptRoot 'verify-apk.ps1') -Apk $apk.FullName -Release:$Release
} finally {
    Pop-Location
}
