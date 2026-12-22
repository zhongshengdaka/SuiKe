param([switch]$LongList)
$ErrorActionPreference='Stop'
$root="$PSScriptRoot/../04-release/build/fixture/Lessons"
New-Item -Type Directory -Force "$root/Zed" | Out-Null
ffmpeg.exe -nostdin -loglevel error -y -f lavfi -i "testsrc2=size=1280x720:rate=20" -f lavfi -i "anullsrc=r=44100:cl=stereo" -t 60 -c:v libx264 -threads 4 -preset veryfast -profile:v high -crf 30 -c:a aac -movflags +faststart "$root/2.mp4"
if($LASTEXITCODE){throw "Missing ffmpeg with x264"}
ffmpeg.exe -nostdin -loglevel error -y -f lavfi -i "smptebars=size=1280x720:rate=24" -f lavfi -i "anullsrc=r=44100:cl=stereo" -t 7 -c:v libx264 -threads 4 -preset veryfast -profile:v main -c:a aac "$root/10.mp4"
if($LASTEXITCODE){throw "Failed to create fixture"}
Copy-Item "$root/2.mp4" "$root/Zed/2.mp4" -Force
Set-Content "$root/Notes.txt" "Ignore me" -Encoding ascii
if ($LongList) {
    $series="$PSScriptRoot/../04-release/build/fixture-long/Series"
    New-Item -Type Directory -Force $series | Out-Null
    foreach ($index in 1..40) {
        Copy-Item -LiteralPath "$root/10.mp4" -Destination "$series/Clip-$index.mp4" -Force
    }
}
Get-ChildItem $root -Recurse | Select-Object Name,Length
