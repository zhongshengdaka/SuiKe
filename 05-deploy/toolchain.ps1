# Shared by the build and test scripts. Do not modify the machine's JAVA_HOME.
function Get-KouDaiApkName {
    $manifest=[xml](Get-Content -Raw -Encoding UTF8 -LiteralPath "$PSScriptRoot/../01-code/app/src/main/AndroidManifest.xml")
    $version=$manifest.manifest.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
    if($version -notmatch '^([0-9]+\.[0-9]+)\.[0-9]+$'){throw 'Invalid versionName'}
    return "KouDai$($Matches[1]).apk"
}

function Resolve-SuiKeJdk([string]$Jdk) {
    $override = Join-Path $PSScriptRoot '../.tooling/jdk-path.txt'
    if (!$Jdk -and (Test-Path -LiteralPath $override)) {
        $Jdk = (Get-Content -LiteralPath $override -Raw -Encoding UTF8).Trim()
    }
    if (!$Jdk) { $Jdk = $env:JAVA_HOME }
    if (!$Jdk -or !(Test-Path -LiteralPath "$Jdk/bin/javac.exe")) {
        throw 'Set JAVA_HOME to JDK 17 or use -Jdk <path>.'
    }
    return (Resolve-Path -LiteralPath $Jdk).Path
}

function Resolve-SuiKeSdk([string]$Sdk) {
    $tools = Join-Path $PSScriptRoot '../.tooling'
    if (!$Sdk -and (Test-Path -LiteralPath "$tools/android-15/aapt2.exe")) {
        $bt = "$tools/android-15"
        $android = "$tools/android-35/android.jar"
    } else {
        if (!$Sdk) { $Sdk = $env:ANDROID_HOME }
        $bt = "$Sdk/build-tools/35.0.0"
        $android = "$Sdk/platforms/android-35/android.jar"
    }
    if (!(Test-Path -LiteralPath "$bt/aapt2.exe") -or !(Test-Path -LiteralPath $android)) {
        throw 'Set ANDROID_HOME to an SDK with Platform 35 and Build Tools 35.0.0, or use -Sdk <path>.'
    }
    return $bt, $android
}

function Invoke-Checked([string]$exe,[string[]]$arguments) {
    & $exe @arguments
    if ($LASTEXITCODE) {throw "$exe failed ($LASTEXITCODE)"}
}
