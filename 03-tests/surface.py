"""Verify playback continuity on the 720x1520 emulator during the first 60s clip."""
from device import shell,time,timeline
import re
def pos():
 session=shell("dumpsys media_session").split("cn.study.player/Lessons")[-1]
 return int(re.search(r"state=PlaybackState .*?position=(\d+)",session)[1])
def command(cmd):
 shell("cmd media_session dispatch",cmd)
 time.sleep(.45)
shell("input tap "+timeline(.05));time.sleep(1)
command("play")
time.sleep(1)
shell("input keyevent HOME")
time.sleep(2)
command("pause")
before=pos()
command("play")
shell("am start -n cn.study.player/.MainActivity")
time.sleep(1.6)
command("pause")
after=pos()
print("background",before,"return",after)
assert after>before and before>3000, (before,after)
