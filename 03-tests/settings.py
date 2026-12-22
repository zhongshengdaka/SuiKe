"""Settings history from the paused player and the library, 720x1520 emulator."""
from device import click, labels, shell, time
from controls import state


def back():
    shell("input keyevent BACK")
    time.sleep(.65)


def on_settings():
    items = labels()
    assert "设置" in items and "主题与外观" in items and "返回上一级" in items, items
    assert "关闭面板" not in items and "课程目录" not in items and "我的课程" not in items


def verify():
    assert state()[0].startswith("PAUSED")
    back()
    click("设置")
    on_settings()
    for section, child, parent in (
        ("隐私与数据", "隐私政策与权限说明", "已授权的文件夹"),
        ("版本更新", "更新日志", "自动检查更新"),
    ):
        click(section)
        click(child)
        back()
        assert parent in labels()
        back()
        on_settings()
    click("默认倍速")
    click("1.25×")
    on_settings()
    assert "1.25×" in labels()
    click("默认倍速")
    click("1.5×")
    click("主题与外观")
    click("浅色")
    time.sleep(1)
    on_settings()
    click("主题与外观")
    click("深色")
    time.sleep(1)
    on_settings()
    click("返回上一级")
    assert "我的课程" in labels()
    click("返回播放列表")
    click("更多")
    click("播放设置")
    click("主题与外观")
    back()
    on_settings()
    back()
    assert "课程目录" in labels() and state()[0].startswith("PAUSED")
    print("PASS nested settings, modes, speed, toolbar and system back, source and pause state")


if __name__ == "__main__":
    verify()
