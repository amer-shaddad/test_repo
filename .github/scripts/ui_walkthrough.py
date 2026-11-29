"""Drives the installed app on an emulator like a person would and saves screenshots.

Every step finds on-screen elements by their visible text (via uiautomator),
taps them, and captures a screenshot into ./screenshots/.
"""
import os
import re
import subprocess
import sys
import time

PKG = "app.moonsign.countdown"
OUT = "screenshots"
os.makedirs(OUT, exist_ok=True)


def adb(*args, check=True):
    return subprocess.run(["adb", *args], check=check, capture_output=True, text=True).stdout


def shot(name):
    path = f"{OUT}/{name}.png"
    with open(path, "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], check=True, capture_output=True).stdout)
    print("saved", path, flush=True)


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
    xml = adb("shell", "cat", "/sdcard/ui.xml", check=False)
    for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        text, x1, y1, x2, y2 = m.group(1), *map(int, m.groups()[1:])
        yield text, ((x1 + x2) // 2, (y1 + y2) // 2)


def find(pred, tries=8, scroll=True):
    for i in range(tries):
        for text, center in nodes():
            if pred(text):
                return text, center
        if scroll and i % 2 == 1:
            adb("shell", "input", "swipe", "540", "1600", "540", "900", "300")
        time.sleep(1.5)
    all_text = [t for t, _ in nodes() if t]
    sys.exit(f"Could not find element. Visible text: {all_text}")


def tap(pred, **kw):
    text, (x, y) = find(pred, **kw)
    print(f"tap '{text}' at {x},{y}", flush=True)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)


def is_(s):
    return lambda t: t == s


adb("shell", "settings", "put", "global", "window_animation_scale", "0")
adb("shell", "settings", "put", "global", "transition_animation_scale", "0")
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
time.sleep(4)
find(is_("☾ Moon Countdown"), scroll=False)
shot("1-setup-empty")

# Birth date: open the picker and accept its default (1 Jan 1990).
tap(is_("Choose date"))
shot("2-date-picker")
tap(lambda t: t.upper() == "OK", scroll=False)

# Birth time: accept the default (12:00).
tap(is_("Choose time"))
tap(lambda t: t.upper() == "OK", scroll=False)

# Birth place: search a real city through the live geocoding service.
# The city box is the last text-entry field on the screen.
adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
xml = adb("shell", "cat", "/sdcard/ui.xml", check=False)
boxes = re.findall(r'class="android.widget.EditText"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
if not boxes:
    sys.exit("No text fields found")
x1, y1, x2, y2 = map(int, boxes[-1])
adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
time.sleep(1)
adb("shell", "input", "text", "London")
adb("shell", "input", "keyevent", "66")  # keyboard "search" key
time.sleep(5)
adb("shell", "input", "keyevent", "4")  # hide keyboard if still open
time.sleep(1)
shot("3-city-results")
tap(lambda t: t.startswith("London, England"))
shot("4-setup-filled")

tap(is_("Start countdown"))
time.sleep(6)
adb("shell", "input", "swipe", "540", "900", "540", "1700", "200")  # scroll back to top
time.sleep(1)
find(lambda t: t.startswith("The Moon enters") or t.startswith("🌙 The Moon is in"), scroll=False)
shot("5-countdown")
time.sleep(5)
shot("6-countdown-5s-later")

# Close and reopen: details should be remembered.
adb("shell", "am", "force-stop", PKG)
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
time.sleep(6)
find(lambda t: t.startswith("The Moon enters") or t.startswith("🌙 The Moon is in"), scroll=False)
shot("7-reopened")
print("UI walkthrough passed")
