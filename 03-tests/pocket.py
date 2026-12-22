"""Run on the dedicated Lessons fixture, 720 x 1520. Resets only the test course."""
from device import click, labels, shell, time
from controls import state, toggle


def search(text):
    click("搜索")
    shell("input text " + text.replace(" ", "%s"))
    shell("input keyevent ENTER")
    time.sleep(.7)
    return labels()


def reset(*choices):
    click("更多")
    click("重置本课记录")
    for choice in choices:
        click(choice)
    click("确认重置")
    return labels()


def zones():
    for expected in ("PAUSED", "PLAYING"):
        for x in (115, 610):
            shell(f"input tap {x} 320")
            assert state()[0].startswith(expected), state()
        toggle()
    assert state()[0].startswith("PAUSED"), state()
    print("PASS side taps preserve playback, center toggles")


def finished(times):
    deadline = time.monotonic() + 16
    while not state()[0].startswith("PAUSED") and time.monotonic() < deadline:
        time.sleep(.5)
    rows = labels()
    assert any(f"已看完 · {times} 次" in row for row in rows), rows
    assert "33%" in rows and any("共 3 集 · 已看完 1 集" in s for s in rows), rows
    assert "播放完毕 · 点击中间重播" in rows, rows


def verify():
    rows = labels()
    assert "Lessons" in rows and "1 / 3   2.mp4" in rows, rows
    zones()
    rows = reset("播放进度", "观看次数", "标签")
    assert sum("未观看" in s for s in rows) == 3, rows
    rows = search("ZeD  10")
    assert any("没有匹配" in s for s in rows), rows
    click("清除搜索")
    rows = search("MP4  Zed")
    assert rows.count("2.mp4") == 1 and "10.mp4" not in rows, rows
    click("清除搜索")
    rows = search("10 mp4")
    assert rows.count("10.mp4") == 1 and "2.mp4" not in rows, rows
    print("PASS multi-word search, mixed case, empty results, clear")
    click("编辑标签 10.mp4")
    click("重点")
    click("保存")
    click("标签筛选")
    click("#重点")
    click("按序播放")
    finished(1)
    toggle()
    finished(2)
    rows = reset("观看次数")
    assert any("已看完 · 0 次" in s for s in rows) and "#重点" in rows, rows
    toggle()
    finished(1)
    rows = reset("播放进度")
    assert any("无进度 · 完播 1 次" in s for s in rows), rows
    assert "#重点" in rows and "全屏" not in rows, rows
    rows = reset("标签")
    assert "标签筛选" in rows and not any("重点" in s for s in rows), rows
    assert any("完播 1 次" in s for s in rows) and "10 mp4" in rows, rows
    click("清除搜索")
    reset("观看次数")
    print("PASS repeated completions, independent resets and combined search/tag filter")


if __name__ == "__main__":
    verify()
