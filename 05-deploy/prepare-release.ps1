param([Parameter(Mandatory=$true)][string]$Notes)
$ErrorActionPreference="Stop"
. "$PSScriptRoot/toolchain.ps1"
$Jdk=Resolve-SuiKeJdk
$bt,$android=Resolve-SuiKeSdk
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $file=Get-KouDaiApkName
    $apk="04-release/build/$file"
    $out='04-release/build/update.properties'
    $candidate=& "$bt/aapt2.exe" dump badging $apk
    if ($LASTEXITCODE -or ($candidate[0] -notmatch "name='cn.study.player' versionCode='([0-9]+)' versionName='([0-9]+\.[0-9]+\.[0-9]+)'")) {throw 'Invalid APK'}
    $code=$Matches[1]
    $version=$Matches[2]
    function Get-ReleaseCertificate([string]$path) {
        $data=& "$Jdk/bin/java.exe" -jar "$bt/lib/apksigner.jar" verify --print-certs $path
        if($LASTEXITCODE){throw "Invalid signature on $path"}
        $sha=$data | Select-String 'Signer #1 certificate SHA-256 digest:'
        if(!$sha){throw 'Missing signer'}
        return $sha.Line
    }
    if((Get-ReleaseCertificate $apk) -ne (Get-ReleaseCertificate '04-release/SuiKe-1.3.0-offline.apk')){
        throw 'Signing key changed. Do not distribute.'
    }
    if ($Notes.Length -gt 1500 -or $Notes -match '[\r\n\\]'){throw 'Use a single plain-text line of release notes'}
    $hash=(Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash.ToLowerInvariant()
    $size=(Get-Item -LiteralPath $apk).Length
    $body=@("version=$version","code=$code","file=$file","size=$size","sha256=$hash","notes=$Notes")
    [IO.File]::WriteAllLines((Join-Path (Get-Location).Path $out),$body,[Text.UTF8Encoding]::new($false))
    $classes='04-release/build/tests'
    Invoke-Checked "$Jdk/bin/javac.exe" @("-encoding","UTF-8","-sourcepath","01-code/app/src/main/java","-d",$classes,"03-tests/UpdateTest.java")
    Invoke-Checked "$Jdk/bin/java.exe" @("-ea","-cp",$classes,"cn.study.player.UpdateTest",$out,$apk)
    Copy-Item -LiteralPath $apk,$out -Destination '04-release/'
    Write-Output "Ready for Git tag v$version"
} finally {Pop-Location}
