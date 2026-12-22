"""Run on Lessons/2.mp4 paused in portrait on the dedicated test emulator."""
import re
from controls import state
from device import click, shell, time, ui


def bounds():
    return {n.get("content-desc"): tuple(map(int, re.findall(r"\d+", n.get("bounds"))))
            for n in ui().iter("node") if n.get("content-desc")}


def verify():
    assert state()[0].startswith("PAUSED")
    original = int(state()[1])
    for exit_button in ("返回", "退出全屏"):
        click("全屏")
        time.sleep(1)
        b = bounds()
        assert "返回" in b and "全屏" not in b, b
        back = b["返回"]
        title = next(rect for name, rect in b.items() if name.startswith("1 / "))
        assert back[0] < 35 and back[1] < 10 and back[2] <= title[0] and title[3] <= 100, b
        names = ("播放", "上一集", "倍速", "定时关闭", "下一集", "退出全屏")
        row = [b[name] for name in names]
        assert all(r[1] > b["播放进度"][1] and r[3] >= 710 for r in row), b
        assert all(left[2] <= right[0] for left, right in zip(row, row[1:])), b
        last = row[-1]
        assert abs(1520-last[2]-(last[2]-last[0])) <= 12, last
        click(exit_button)
        time.sleep(1)
        small = bounds()
        assert "全屏" in small and "返回" not in small and "退出全屏" not in small
        assert small["全屏"][3] <= small["播放进度"][1] and "上一集" not in small, small
        mode, pos, _ = state()
        assert mode.startswith("PAUSED") and abs(int(pos)-original) < 100
        print("PASS full-screen header, control ordering, end padding, exit via", exit_button)


if __name__ == "__main__":
    verify()
