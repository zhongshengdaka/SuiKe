param([string]$Sdk,[string]$Jdk,[switch]$UpdateFixture)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/toolchain.ps1"
$Jdk=Resolve-SuiKeJdk $Jdk
$bt,$android=Resolve-SuiKeSdk $Sdk
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $src='01-code/app/src/main'
    $out="04-release/build/tmp-"+[guid]::NewGuid().ToString('N').Substring(0,8)
    New-Item -ItemType Directory -Force "$out/classes","$out/gen","$out/dex",'.tooling' | Out-Null
    Invoke-Checked "$bt/aapt2.exe" @("compile","--dir","$src/res","-o","$out/res.zip")
    $manifest="$src/AndroidManifest.xml"
    if($UpdateFixture){
        # This lower-version build exercises the updater only on the test emulator.
        $doc=[xml](Get-Content -Raw -Encoding UTF8 -LiteralPath $manifest)
        $ns="http://schemas.android.com/apk/res/android"
        $code=[int]$doc.manifest.GetAttribute('versionCode',$ns)
        [void]$doc.manifest.SetAttribute('versionCode',$ns,[string]($code-1))
        [void]$doc.manifest.SetAttribute('versionName',$ns,'0.0.0-test')
        $manifest="$out/AndroidManifest.xml"
        $doc.Save((Join-Path (Get-Location).Path $manifest))
    }
    Invoke-Checked "$bt/aapt2.exe" @("link","-I",$android,"--manifest",$manifest,"--java","$out/gen","-o","$out/base.apk","$out/res.zip")
    $javaFiles=(Get-ChildItem "$src/java","$out/gen" -Filter *.java -Recurse).FullName
    Invoke-Checked "$Jdk/bin/javac.exe" (@("-J-Duser.language=en","-encoding","UTF-8","--release","8","-classpath",$android,"-d","$out/classes")+$javaFiles)
    Invoke-Checked "$Jdk/bin/jar.exe" @("cf","$out/input.jar","-C","$out/classes",".")
    Invoke-Checked "$Jdk/bin/java.exe" @("-cp","$bt/lib/d8.jar","com.android.tools.r8.D8","--lib",$android,"--min-api","26","--output","$out/dex","$out/input.jar")
    Invoke-Checked "$Jdk/bin/jar.exe" @("uf","$out/base.apk","-C","$out/dex","classes.dex")
    Invoke-Checked "$bt/zipalign.exe" @("-f","4","$out/base.apk","$out/aligned.apk")
    $key='.tooling/local-test.jks'
    if (!(Test-Path $key)){
        Invoke-Checked "$Jdk/bin/keytool.exe" @("-genkeypair","-alias","study","-keystore",$key,"-storepass","android","-keypass","android","-dname","CN=Local Android Test","-keyalg","RSA","-keysize","2048","-validity","10000")
    }
    $apk="04-release/build/$(Get-KouDaiApkName)"
    if($UpdateFixture){$apk='04-release/build/UpdateFixture.apk'}
    Invoke-Checked "$Jdk/bin/java.exe" @("-jar","$bt/lib/apksigner.jar","sign","--ks",$key,"--ks-pass","pass:android","--out",$apk,"$out/aligned.apk")
    Invoke-Checked "$Jdk/bin/java.exe" @("-jar","$bt/lib/apksigner.jar","verify","--verbose",$apk)
    Get-Item $apk | Format-Table FullName,Length
} finally { Pop-Location }
