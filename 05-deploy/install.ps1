[CmdletBinding(SupportsShouldProcess)]
param(
    [string]$Serial=$env:ANDROID_SERIAL,
    [string]$Apk,
    [string]$Adb=$env:ADB
)
$ErrorActionPreference='Stop'
if(!$Apk){
    . "$PSScriptRoot/toolchain.ps1"
    $Apk="$PSScriptRoot/../04-release/$(Get-KouDaiApkName)"
}
$apkPath=(Resolve-Path -LiteralPath $Apk).Path
if (!$Adb) {
    $local="$PSScriptRoot/../.tooling/platform-tools/adb.exe"
    $sdk="$env:ANDROID_HOME/platform-tools/adb.exe"
    if (Test-Path -LiteralPath $local) { $Adb=$local }
    elseif (Test-Path -LiteralPath $sdk) { $Adb=$sdk }
    else { $Adb=(Get-Command adb.exe -ErrorAction Stop).Source }
}
$options=@()
if ($Serial) { $options=@("-s",$Serial) }
if ($PSCmdlet.ShouldProcess("$Serial $apkPath","adb install -r")) {
    & $Adb @options install -r $apkPath
    if ($LASTEXITCODE) { throw "ADB installation failed ($LASTEXITCODE)" }
}
