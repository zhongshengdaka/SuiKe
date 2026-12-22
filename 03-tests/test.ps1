param([string]$Course="",[string]$Jdk)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/../05-deploy/toolchain.ps1"
$Jdk=Resolve-SuiKeJdk $Jdk
$output="$PSScriptRoot/../04-release/build/tests"
New-Item -ItemType Directory -Force $output | Out-Null
Invoke-Checked "$Jdk/bin/javac.exe" @("-encoding","UTF-8","-d",$output,"-sourcepath","$PSScriptRoot/../01-code/app/src/main/java","$PSScriptRoot/CoreTest.java")
Invoke-Checked "$Jdk/bin/java.exe" @("-ea","-cp",$output,"cn.study.player.CoreTest",$Course)
Invoke-Checked "$Jdk/bin/javac.exe" @("-encoding","UTF-8","-d",$output,"-sourcepath","$PSScriptRoot/../01-code/app/src/main/java","$PSScriptRoot/UpdateTest.java")
Invoke-Checked "$Jdk/bin/java.exe" @("-ea","-cp",$output,"cn.study.player.UpdateTest")
