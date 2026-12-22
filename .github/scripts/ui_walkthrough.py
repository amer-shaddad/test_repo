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
        found = list(nodes())
        for text, center in found:
            if pred(text):
                return text, center
        # A slow emulator sometimes shows "<app> isn't responding" over everything; wait it out.
        if any("isn't responding" in t for t, _ in found):
            for t, (x, y) in found:
                if t == "Wait":
                    print("dismissing ANR dialog", flush=True)
                    adb("shell", "input", "tap", str(x), str(y))
            time.sleep(3)
            continue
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


problems = []


def attempt(label, fn):
    try:
        fn()
    except BaseException as e:  # keep going so the remaining screenshots still get taken
        print(f"STEP FAILED: {label}: {e}", flush=True)
        problems.append(label)


adb("shell", "settings", "put", "global", "window_animation_scale", "0")
adb("shell", "settings", "put", "global", "transition_animation_scale", "0")

# 1. First launch: the built-in defaults go straight to the counters.
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
time.sleep(6)
find(is_("↑"), scroll=False)
shot("1-main")

# 2. Settings show the default birth details and count-up date.
tap(is_("Settings"), scroll=False)
find(is_("May 9, 1989"), scroll=False)
shot("2-settings-top")
find(is_("Set as live wallpaper"))
time.sleep(1)
shot("3-settings-wallpaper-buttons")


# 3. Live wallpaper: open the system preview from the app, then apply it.
def wallpaper():
    tap(is_("Set as live wallpaper"), scroll=False)
    time.sleep(5)
    shot("4-wallpaper-preview")
    tap(lambda t: t.lower() in ("set wallpaper", "set"), scroll=False)
    time.sleep(2)
    attempt("choose home+lock", lambda: tap(lambda t: "lock" in t.lower() and "home" in t.lower(), tries=3, scroll=False))
    time.sleep(3)
    adb("shell", "input", "keyevent", "3")  # HOME
    time.sleep(4)
    shot("5-home-screen")


attempt("live wallpaper", wallpaper)


# 4. Screen saver: the app's button opens the system list, then start it.
def screensaver():
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
    time.sleep(3)
    tap(is_("Settings"), scroll=False)
    tap(is_("Set as screen saver"))
    time.sleep(3)
    shot("7-screensaver-settings")
    # Pick Moon Countdown in the system list, then use the system "Preview" button.
    adb("shell", "input", "swipe", "540", "1800", "540", "1100", "400")
    time.sleep(2)
    tap(lambda t: t.startswith("Moon Count"))
    time.sleep(2)
    shot("7b-screensaver-chosen")
    tap(lambda t: t.lower() == "preview", scroll=False)
    time.sleep(6)
    shot("8-screen-saver")


attempt("screen saver", screensaver)

if problems:
    sys.exit(f"Walkthrough finished with failed steps: {problems}")
print("UI walkthrough passed")
