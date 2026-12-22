"""On the dedicated emulator, add the generated long list to Lessons, refresh and run this check."""
from device import shell,time,labels,click

click("更多")
click("刷新本课")
time.sleep(1)
assert any("43 集" in text for text in labels()), "Fixture must contain the 40 additional clips"
shell("input swipe 698 895 698 1395 900")
time.sleep(.8)
bottom=labels()
print("End:",bottom[-10:])
assert any("Clip-40.mp4" in text for text in bottom),bottom
shell("input swipe 698 1380 698 870 900")
time.sleep(.8)
top=labels()
print("Start:",top[:22])
assert "2.mp4" in top and "Clip-40.mp4" not in top
print("PASS playlist scrollbar both directions")
