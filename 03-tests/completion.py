"""Start on the first Lessons clip, paused, at 1.5x with autoplay on. Requires Pillow."""
from collections import Counter
from io import BytesIO
import re
import subprocess
from PIL import Image
from device import ADB, SERIAL, click, labels, shell, time, ui


def check_badge():
    nodes = list(ui().iter("node"))
    png = subprocess.check_output([ADB, "-s", SERIAL, "exec-out", "screencap", "-p"])
    image = Image.open(BytesIO(png))

    def pixels(name):
        node = next(n for n in nodes if name in (n.get("text"), n.get("content-desc")))
        l,t,r,b = map(int, re.findall(r"\d+", node.get("bounds")))
        return Counter(image.getpixel((x,y))[:3] for x in range(l,r) for y in range(t,b))

    primary = pixels("按序播放").most_common(1)[0][0]
    badge = pixels("编辑标签 10.mp4")
    assert badge[primary] > 800 and badge[255,255,255] > 40, (primary,badge.most_common(5))
    assert pixels("编辑标签 2.mp4")[primary] < 100
    print("PASS filled completion check matches primary button", primary)
    return primary


def verify():
    click("全屏")
    time.sleep(1)
    click("下一集")
    time.sleep(6)
    shell("cmd media_session dispatch pause")
    time.sleep(.7)
    assert "3 / 3   2.mp4" in labels()
    click("上一集")
    shell("cmd media_session dispatch pause")
    time.sleep(.7)
    assert "2 / 3   10.mp4" in labels()
    click("上一集")
    shell("cmd media_session dispatch pause")
    time.sleep(.7)
    click("返回")
    time.sleep(1)
    assert "1 / 3   2.mp4" in labels()
    first = check_badge()
    click("编辑标签 10.mp4")
    assert "视频标签" in labels()
    shell("input keyevent BACK")
    time.sleep(.6)
    for name in ("新芽绿", "晴空蓝"):
        click("更多")
        click("播放设置")
        click("主题与外观")
        click(name)
        click("返回上一级")
        color = check_badge()
        assert (color == first) == (name == "晴空蓝")


if __name__ == "__main__":
    verify()
