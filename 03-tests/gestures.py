"""Test a paused 60s video using a 720 x 1520 emulator (Android 15, 300 dpi)."""
import re
import time
from controls import state
from device import labels,shell,timeline,click

def assert_position(low,high):
    # Exact seeking in a long GOP can complete after input returns.
    deadline=time.monotonic()+6
    while time.monotonic()<deadline:
        mode,pos,_=state()
        if mode.startswith("PAUSED") and low<=int(pos)<=high:return
        time.sleep(.25)
    raise AssertionError((low,high,state()))

def brightness():
    windows=shell("dumpsys window windows")
    matches=re.findall(r"sbrt=([0-9.]+)",windows)
    return float(matches[0]) if matches else None

def verify():
    assert "720x1520" in shell("wm size")
    assert state()[0].startswith("PAUSED")
    quarter=timeline(.25)
    shell("input tap "+quarter)
    assert_position(14000,16000)
    shell("input swipe "+quarter+" "+timeline(.77)+" 1350")
    assert_position(45000,48000)
    print("PASS tap 15s and drag to 46s")
    click("全屏")
    time.sleep(1.4)
    if "Got it" in labels():
        click("Got it")
    shell("input swipe 245 480 245 85 500")
    time.sleep(.4)
    high=brightness()
    shell("input swipe 245 100 245 400 500")
    time.sleep(.4)
    low=brightness()
    assert high is not None and low is not None and high>low, (high,low)
    shell("input swipe 1190 115 1190 461 700")
    assert brightness()==low
    shell("input swipe 1190 490 1190 35 500")
    assert_position(45000,48000)
    shell("input keyevent BACK")
    time.sleep(1.5)
    assert brightness() is None
    assert_position(45000,48000)
    shell("input tap "+timeline(.045))
    assert_position(1500,4000)
    print("PASS independent full-screen zones, no accidental play, brightness restored")

if __name__=="__main__":verify()
