"""Regression checks for the dedicated 720x1520 emulator, first 60s video paused at 1.5x."""
import re
import subprocess
from device import ADB, SERIAL, shell, labels, click, time

def state():
    record = shell("dumpsys media_session").split("cn.study.player/Lessons")[-1]
    return re.search(r"state=PlaybackState \{state=([^,]+), position=(\d+), .*?speed=([\d.]+)",record).groups()

def toggle():
    shell("input tap 355 320")
    time.sleep(.6)

def gesture():
    items=labels()
    assert "暂停" not in items and "播放" not in items and "定时" in items,items
    toggle()
    assert state()[0].startswith("PLAYING"),state()
    with subprocess.Popen([ADB,"-s",SERIAL,"shell","input swipe 355 320 355 320 2800"]) as p:
        time.sleep(1.3)
        assert float(state()[2])==2.0,state()
        assert p.wait()==0
    time.sleep(.6)
    assert float(state()[2])==1.5,state()
    toggle()
    assert state()[0].startswith("PAUSED"),state()
    print("PASS tap play/pause and hold 1.5 -> 2 -> 1.5")

def banner():
    click("‹ 返回")
    items=labels()
    assert "我的课程" in items and "全屏" not in items and "下一集" not in items,items
    assert "2.mp4" in items and "打开播放列表  ›" in items,items
    click("返回播放列表")
    items=labels()
    assert "全屏" in items and "定时" in items,items
    print("PASS banner opens original queue")

def custom():
    click("定时")
    click("自定义时间")
    click("秒数")
    shell("input text 12")
    click("开始计时")
    toggle()
    shell("input keyevent HOME")
    time.sleep(14)
    assert "isForeground=true" not in shell("dumpsys activity services cn.study.player")
    shell("am start -n cn.study.player/.MainActivity")
    time.sleep(.8)
    items=labels()
    assert "全屏" not in items and any("最近" in s for s in items),items
    print("PASS custom timer stops background service and saves progress")

def tags():
    # The two 2.mp4 files live in separate directories. Skip 10.mp4 between them.
    click("编辑标签 2.mp4")
    click("重点")
    click("新标签")
    shell("input text Review")
    click("保存")
    items=labels()
    assert sum("#重点" in s for s in items)==1 and any("#Review" in s for s in items),items
    click("编辑标签 2.mp4",1)
    click("重点")
    click("保存")
    filtered()

def filtered():
    click("标签筛选")
    click("#重点")
    items=labels()
    assert items.count("2.mp4")==2 and "10.mp4" not in items and "按序播放" in items,items
    click("按序播放")
    time.sleep(1)
    shell("cmd media_session dispatch pause")
    time.sleep(.5)
    items=labels()
    assert "1 / 2   2.mp4" in items,items
    shell("input tap 512 582")
    deadline=time.monotonic()+6
    while time.monotonic()<deadline and int(state()[1])<55000:
        time.sleep(.25)
    assert int(state()[1])>=55000, state()
    shell("cmd media_session dispatch play")
    time.sleep(4)
    shell("cmd media_session dispatch pause")
    time.sleep(.5)
    items=labels()
    assert "2 / 2   2.mp4" in items and "10.mp4" not in items,items
    print("PASS custom and preset tags, filtered autoplay across folders")
    click("上一集")
    shell("cmd media_session dispatch pause")
    time.sleep(.5)
    assert "1 / 2   2.mp4" in labels()
    click("下一集")
    shell("cmd media_session dispatch pause")
    time.sleep(.5)
    assert "2 / 2   2.mp4" in labels()
    click("切换标签")
    click("#Review")
    items=labels()
    assert items.count("2.mp4")==1 and "10.mp4" not in items and "全屏" not in items,items
    click("切换标签")
    click("全部视频")
    assert "10.mp4" in labels()
    print("PASS filtered previous/next and clearing selection")

if __name__=="__main__":
    gesture()
    banner()
    custom()
    tags()
