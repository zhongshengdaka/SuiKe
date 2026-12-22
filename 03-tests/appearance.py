"""Start on a fixture course paused on episode one on the dedicated test emulator."""
from device import click, shell, labels, ui, time
from controls import state


def inspect():
    nodes = list(ui().iter("node"))
    desc = {n.get("content-desc"): n for n in nodes}
    titles = [n.get("text") for n in nodes]
    assert "课程目录" in titles and "按序播放" in titles, titles
    for name in ("播放", "下一集", "定时关闭", "全屏"):
        assert name in desc and not desc[name].get("text"), name
    assert "倍速" in desc and desc["倍速"].get("text").endswith("×")
    assert any(t.startswith("共 ") and "集 · 已看完" in t for t in titles)
    assert "已暂停" in titles and any(t.endswith("%") for t in titles)
    print("PASS compact playlist, course progress and accessible icon controls")


def verify():
    inspect()
    click("播放")
    assert state()[0].startswith("PLAYING")
    shell("cmd media_session dispatch pause")
    click("倍速")
    click("1.25×")
    click("定时关闭")
    click("15 分钟")
    click("定时关闭")
    click("取消定时")
    click("下一集")
    shell("cmd media_session dispatch pause")
    assert "已暂停" in labels()
    assert "上一集" in [n.get("content-desc") for n in ui().iter("node")]
    click("上一集")
    shell("cmd media_session dispatch pause")
    print("PASS icon playback, speed, timer, next and previous")
    click("樱花粉")
    click("新芽绿")
    click("莓果红")
    click("晴空蓝")
    inspect()
    click("倍速")
    click("1.5×")


if __name__ == "__main__":
    verify()
