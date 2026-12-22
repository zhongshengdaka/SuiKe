"""Run against a dedicated test emulator after selecting the fixture folder in DocumentsUI."""
import os, subprocess, time, xml.etree.ElementTree as ET, sys
from pathlib import Path

LOCAL_ADB = Path(__file__).resolve().parents[1] / ".tooling/platform-tools/adb.exe"
ADB = os.environ.get("ADB", str(LOCAL_ADB) if LOCAL_ADB.is_file() else "adb")
SERIAL = os.environ.get("ANDROID_SERIAL","emulator-5554")
PKG = "cn.study.player"
def shell(*args):
    return subprocess.check_output([ADB,"-s",SERIAL,"shell",*map(str,args)],encoding="utf8")
def ui():
    result=shell("uiautomator","dump","/data/local/tmp/lesson-ui.xml")
    assert "dumped to" in result.lower(), result
    return ET.fromstring(shell("cat","/data/local/tmp/lesson-ui.xml"))
def labels():
    result = []
    for node in ui().iter("node"):
        text, desc = node.get("text"), node.get("content-desc")
        if text:
            result.append(text)
        if desc and desc != text and (not text or desc.endswith(".mp4")):
            result.append(desc)
    return result


def timeline(fraction):
    import re
    node = next(n for n in ui().iter() if n.get("content-desc") == "播放进度")
    l,t,r,b = map(int,re.findall(r"\d+",node.get("bounds")))
    inset = 9  # 5dp, 300 dpi
    return f"{round(l+inset+(r-l-2*inset)*fraction)} {(t+b)//2}"

def click(text,occurrence=0):
    import re
    for v in ui().iter():
        if text in (v.get("text"),v.get("content-desc")):
            if occurrence:
                occurrence-=1
                continue
            l,t,r,b=map(int,re.findall(r"\d+",v.get("bounds")))
            shell("input","tap",(l+r)//2,(t+b)//2)
            time.sleep(.6)
            return
    raise AssertionError("No control "+text+" "+str(labels()))
def check_import():
    rows=labels()
    print(rows)
    assert rows.index("2.mp4") < rows.index("10.mp4") < rows.index("Zed")
    assert "Notes.txt" not in rows
    assert any("3 集" in s for s in rows)
def check_watch():
    # While frames are updating UIAutomator can time out. Use the fixed
    # 720 x 1520 / 300 dpi test display only for the active player controls.
    assert "720x1520" in shell("wm size")
    click("2.mp4")
    time.sleep(4)
    shell("input tap 350 325")
    time.sleep(1)
    assert any("已看 " in s for s in labels())
    click("倍速")
    click("1.5×")
    click("全屏")
    time.sleep(1)
    items=labels()
    if "Got it" in items:
        click("Got it")
        items=labels()
    assert "1.5×" in items and "退出全屏" in items,items
    shell("input","keyevent","BACK")
    time.sleep(1)
    shell("input tap 350 325")
    shell("input","keyevent","HOME")
    time.sleep(2)
    state=shell("dumpsys","media_session").split("cn.study.player/Lessons")[-1]
    assert "state=PLAYING(3)" in state and "speed=1.5" in state,state[:900]
    assert "isForeground=true" in shell("dumpsys activity services",PKG)
    print("PASS progress, 1.5x, full screen, background")
    shell("am start -n cn.study.player/.MainActivity")
    time.sleep(1)
    shell("input tap 350 325")
    time.sleep(1)
    print(labels())
def check_reset():
    click("更多")
    click("重置本课记录")
    click("播放进度")
    click("确认重置")
    rows=labels()
    print(rows)
    assert sum(s.startswith(("未观看","无进度")) for s in rows)==3
    assert not any("累计" in s for s in rows)
if __name__=="__main__":
    for name in sys.argv[1:]:
        {"import":check_import,"watch":check_watch,"reset":check_reset}[name]()
