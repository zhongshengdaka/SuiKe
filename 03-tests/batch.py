"""On the test emulator, open the 3-episode Lessons fixture. Resets its records."""
import re
from device import click, labels, shell, time, ui
from pocket import reset, search


def expect(*values):
    rows = labels()
    assert all(v in rows for v in values), (values, rows)
    return rows


def tap(*names):
    for name in names:
        click(name)


def hold(name):
    node = next(n for n in ui().iter("node") if n.get("content-desc") == name)
    l,t,r,b = map(int,re.findall(r"\d+",node.get("bounds")))
    x,y = (l+r)//2,(t+b)//2
    shell("input","swipe",x,y,x,y,800)
    time.sleep(.5)


def verify():
    expect("Lessons", "Zed", "10.mp4", "2.mp4")
    rows = reset("播放进度","观看次数","标签")
    assert sum("未观看" in row for row in rows)==3, rows
    hold("10.mp4")
    click("标为已看完")
    expect("33%","已看完 · 手动标记")
    hold("10.mp4")
    click("取消已看完")
    expect("0%")
    print("PASS single manual completion and undo")
    tap("编辑标签 10.mp4","收藏","保存")
    tap("多选","全选","取消全选","全选文件夹 Zed","10.mp4")
    expect("已选 2 / 3 集")
    tap("添加标签","重点","确认添加")
    rows = expect("#重点")
    assert any("收藏" in s and "重点" in s for s in rows),rows
    tap("标签筛选","#重点","多选","全选")
    expect("已选 2 / 2 集")
    click("标为已看完")
    rows = expect("66%")
    assert sum("手动标记" in s for s in rows)==2,rows
    tap("多选","全选","移除标签","重点","确认移除")
    tap("切换标签","全部视频")
    rows = expect("66%","#收藏","未观看")
    assert not any("重点" in s for s in rows),rows
    print("PASS multi-select, folder selection, label isolation and filtered completion")
    search("Zed mp4")
    tap("多选","全选")
    expect("已选 1 / 1 集")
    click("取消已看完")
    expect("33%","Zed mp4")
    tap("多选","全选","‹ 返回")
    expect("Zed mp4","多选","33%")
    tap("清除搜索","‹ 返回")
    expect("整课进度   1 / 3 集")
    click("Lessons")
    expect("33%","已看完 · 手动标记","#收藏")
    print("PASS filtered undo, Back exits selection, home and reopened course")
    click("2.mp4")
    time.sleep(2)
    shell("cmd media_session dispatch pause")
    time.sleep(.6)
    tap("多选","2.mp4","标为已看完")
    expect("66%","已暂停")
    shell("cmd media_session dispatch play")
    time.sleep(3)
    shell("cmd media_session dispatch pause")
    time.sleep(.7)
    rows = expect("66%")
    assert any("已看完 · 0 次" in row for row in rows),rows
    tap("多选","2.mp4","取消已看完")
    rows = expect("33%","已暂停")
    assert any(s.startswith("已看 00:") for s in rows), rows
    print("PASS active player checkpoint keeps marks and real position without counting a view")


if __name__ == "__main__":
    verify()
