param([string]$Sdk,[string]$Jdk)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/../05-deploy/toolchain.ps1"
$Jdk=Resolve-SuiKeJdk $Jdk
$bt,$android=Resolve-SuiKeSdk $Sdk
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $key='.tooling/local-test.jks'
    if (!(Test-Path $key)) {throw 'Run 05-deploy/build.ps1 first to create the local test key.'}
    $out="04-release/build/dbtest-"+[guid]::NewGuid().ToString('N').Substring(0,8)
    New-Item -ItemType Directory -Force "$out/dex","$out/classes" | Out-Null
    Invoke-Checked "$bt/aapt2.exe" @("link","-I",$android,"--manifest","03-tests/android/AndroidManifest.xml","-o","$out/dbtest.apk")
    Invoke-Checked "$Jdk/bin/javac.exe" @("-encoding","UTF-8","--release","8","-cp",$android,"-d","$out/classes","-sourcepath","01-code/app/src/main/java","03-tests/android/StoreTest.java")
    Invoke-Checked "$Jdk/bin/java.exe" @("-cp","$bt/lib/d8.jar","com.android.tools.r8.D8","--lib",$android,"--min-api","26","--output","$out/dex","$out/classes/cn/study/player/StoreTest.class")
    Invoke-Checked "$Jdk/bin/jar.exe" @("uf","$out/dbtest.apk","-C","$out/dex","classes.dex")
    Invoke-Checked "$Jdk/bin/java.exe" @("-jar","$bt/lib/apksigner.jar","sign","--ks",$key,"--ks-pass","pass:android","--out","04-release/build/dbtest.apk","$out/dbtest.apk")
} finally { Pop-Location }
