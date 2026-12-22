"""Exercise 16:9 Lessons/2.mp4 on the dedicated 720x1520, 300 dpi emulator. Requires Pillow."""
from io import BytesIO
from pathlib import Path
import re
import subprocess
import time
from PIL import Image
from controls import state
from device import ADB, SERIAL, shell, timeline

OUT = Path(__file__).resolve().parents[1] / "04-release/build"
BOUNDS = re.compile(r"android.view.SurfaceView\{[^\n]*? (-?\d+),(-?\d+)-(-?\d+),(-?\d+)\}")


def check_frame(full):
    # The fixed display uses a 45px status bar and a 101px title bar in portrait.
    expected = (120, 0, 1400, 720) if full else (0, 0, 720, 405)
    view = BOUNDS.search(shell("dumpsys activity top"))
    actual = tuple(map(int, view.groups())) if view else None
    png = subprocess.check_output([ADB, "-s", SERIAL, "exec-out", "screencap", "-p"])
    (OUT / ("rotation-full.png" if full else "rotation-small.png")).write_bytes(png)
    image = Image.open(BytesIO(png))
    assert image.size == ((1520, 720) if full else (720, 1520)), image.size
    assert actual == expected, (actual, expected)
    # Check the rendered bars, including both edges, above the transport overlay.
    left, _, right, height = expected
    top = 0 if full else 146
    for y in (top+100, top+height//2, top+height*2//3):
        colors = [image.getpixel((x, y))[:3] for x in range(left+8, right-8, 10)]
        assert sum(max(c)-min(c)>75 for c in colors) > len(colors)*.7, (y, colors[:4])
        if full:
            assert max(image.getpixel((left-15, y))[:3]) < 20
            assert max(image.getpixel((right+15, y))[:3]) < 20


def repeat(playing, count):
    before = int(state()[1])
    for i in range(count):
        for full in (True, False):
            if full:
                if playing:
                    shell("input tap 100 310")  # reveal controls without toggling
                    time.sleep(.2)
                shell("input tap 670 470")
            elif i%3 == 1:
                shell("input tap 1395 675")  # bottom exit, one button in from the edge
            elif i%3 == 2:
                shell("input tap 51 41")  # top back arrow
            else:
                shell("input keyevent BACK")
            time.sleep(1.35)
            check_frame(full)
            mode, pos, _ = state()
            assert mode.startswith("PLAYING" if playing else "PAUSED"), mode
            if not playing:
                assert abs(int(pos)-before) < 100, (before, pos)
        print("PASS", mode, "round trip", i+1, "surface, visible pixels, position", pos)


if __name__ == "__main__":
    assert state()[0].startswith("PAUSED")
    shell("input tap "+timeline(.1))
    time.sleep(1)
    check_frame(False)
    repeat(False, 6)
    paused_at = int(state()[1])
    shell("cmd media_session dispatch play")
    time.sleep(.5)
    try:
        repeat(True, 2)
    finally:
        shell("cmd media_session dispatch pause")
    time.sleep(.6)
    assert int(state()[1]) > paused_at + 1000, state()
    repeat(False, 2)
