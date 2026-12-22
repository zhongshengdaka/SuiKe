"""Start on a fixture course paused on episode one on the dedicated test emulator."""
from device import click, shell, labels, ui, time
from controls import state


def inspect():
    nodes = list(ui().iter("node"))
    desc = {n.get("content-desc"): n for n in nodes}
    titles = [n.get("text") for n in nodes]
    assert {"晴空蓝", "樱花粉", "新芽绿", "草莓红"}.isdisjoint(titles), titles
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
    previous = None
    for choice in ("樱花粉", "新芽绿", "草莓红", "晴空蓝"):
        click("更多")
        click("播放设置")
        click("主题与外观")
        nodes = list(ui().iter("node"))
        if previous:
            assert any(n.get("text")==previous and n.get("selected")=="true" for n in nodes)
        assert all("切换栏" not in n.get("text") for n in nodes)
        click(choice)
        previous = choice
        click("返回上一级")
        inspect()
    print("PASS theme selection in settings only, playback remains paused")
    shell("input keyevent BACK")
    time.sleep(.6)
    for mode in ("浅色", "深色"):
        assert "我的课程" in labels()
        click("设置")
        click("主题与外观")
        assert any(n.get("text")=="晴空蓝" and n.get("selected")=="true" for n in ui().iter("node"))
        click(mode)
        time.sleep(.7)
        click("返回上一级")
    click("返回播放列表")
    inspect()
    print("PASS appearance modes preserve library and current lesson")
    click("倍速")
    click("1.5×")


if __name__ == "__main__":
    verify()
