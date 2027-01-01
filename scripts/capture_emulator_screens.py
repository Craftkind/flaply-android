#!/usr/bin/env python3
"""Install Flaply APK on a booted Android emulator and capture all 8 screens."""

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.flaply.focus"
ACTIVITY = f"{PKG}/.MainActivity"
DISMISS_LABELS = ("Skip", "Not now", "Start Focusing", "Nice, got it", "Done")


def run(cmd: list[str], check: bool = True, capture: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, capture_output=capture, text=True)


def adb(*args: str, check: bool = True, capture: bool = False) -> subprocess.CompletedProcess:
    return run(["adb", *args], check=check, capture=capture)


def get_screen_size() -> tuple[int, int]:
    res = adb("shell", "wm", "size", capture=True)
    m = re.search(r"(\d+)x(\d+)", res.stdout)
    if m:
        return int(m.group(1)), int(m.group(2))
    return 1080, 2400


def parse_bounds(bounds: str) -> tuple[int, int] | None:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds)
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2


def dump_ui_xml(out_dir: Path, tag: str) -> str:
    remote = "/sdcard/window_dump.xml"
    adb("shell", "uiautomator", "dump", remote, check=False)
    res = adb("shell", "cat", remote, check=False, capture=True)
    xml = res.stdout or ""
    if xml.startswith("<?xml"):
        (out_dir / f"ui-{tag}.xml").write_text(xml, encoding="utf-8")
    return xml


def find_node_center(xml: str, labels: tuple[str, ...]) -> tuple[str, int, int] | None:
    if not xml.startswith("<?xml"):
        return None
    try:
        root = ET.fromstring(xml)
    except ET.ParseError:
        return None

    for label in labels:
        target = label.lower()
        for node in root.iter("node"):
            text = (node.attrib.get("text") or "").strip().lower()
            desc = (node.attrib.get("content-desc") or "").strip().lower()
            if text == target or desc == target:
                center = parse_bounds(node.attrib.get("bounds", ""))
                if center:
                    return label, center[0], center[1]
    return None


def dismiss_overlays(out_dir: Path, prefix: str, max_attempts: int = 5) -> None:
    for i in range(max_attempts):
        xml = dump_ui_xml(out_dir, f"{prefix}-{i}")
        hit = find_node_center(xml, DISMISS_LABELS)
        if not hit:
            return
        label, x, y = hit
        print(f"  Dismissing '{label}' at ({x}, {y})")
        adb("shell", "input", "tap", str(x), str(y))
        time.sleep(1.1)


def swipe_page(width: int, height: int, direction: str) -> None:
    y = int(height * 0.50)
    if direction == "right_to_left":
        # Move to next page (index + 1)
        x1, x2 = int(width * 0.88), int(width * 0.12)
    else:
        # Move to previous page (index - 1)
        x1, x2 = int(width * 0.12), int(width * 0.88)
    adb("shell", "input", "swipe", str(x1), str(y), str(x2), str(y), "260")
    time.sleep(1.3)


def capture(out_dir: Path, filename: str) -> None:
    dest = out_dir / filename
    with open(dest, "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, check=True)
    size = dest.stat().st_size
    print(f"Captured {filename} ({size // 1024} KB)")


def main() -> None:
    if len(sys.argv) < 3:
        print("Usage: capture_emulator_screens.py <apk_path> <out_dir>", file=sys.stderr)
        sys.exit(2)

    apk_path = sys.argv[1]
    out_dir = Path(sys.argv[2])
    out_dir.mkdir(parents=True, exist_ok=True)

    print("Waiting for device boot...")
    adb("wait-for-device")
    adb("shell", "wm", "dismiss-keyguard", check=False)
    adb("shell", "settings", "put", "system", "screen_off_timeout", "600000", check=False)
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0", check=False)
    adb("shell", "settings", "put", "system", "user_rotation", "0", check=False)

    # Enable clean demo-mode status bar if supported
    adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1", check=False)
    adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "enter", check=False)
    adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "clock", "-e", "hhmm", "0941", check=False)
    adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "battery", "-e", "level", "100", "-e", "plugged", "false", check=False)
    adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "network", "-e", "wifi", "show", "-e", "level", "4", check=False)

    print(f"Installing {apk_path}...")
    adb("install", "-r", "-g", apk_path)
    adb("shell", "appops", "set", PKG, "SYSTEM_ALERT_WINDOW", "allow", check=False)
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)

    width, height = get_screen_size()
    print(f"Display size: {width}x{height}")

    # Launch Flaply cleanly (initial page = AppPage.CLOCK index 1)
    adb("shell", "am", "start", "-W", "-S", "-n", ACTIVITY)
    print("Waiting for splash animation & overlays...")
    time.sleep(6.5)
    dismiss_overlays(out_dir, "launch", max_attempts=6)
    time.sleep(1.2)

    # Capture Clock (page 1 — default landing page)
    capture(out_dir, "screenshot-clock.png")

    # Record a short 10s comparison clip on Clock (shows live flipping seconds!)
    print("Recording 10s emulator comparison clip...")
    rec_remote = "/sdcard/flaply-emu-test.mp4"
    adb("shell", "screenrecord", "--time-limit", "10", "--bit-rate", "6000000", rec_remote, check=False)
    adb("pull", rec_remote, str(out_dir / "emulator-test-clip.mp4"), check=False)
    adb("shell", "rm", "-f", rec_remote, check=False)

    # Page 0: Settings (Studio) — swipe left-to-right from Clock
    print("Navigating to Settings (page 0)...")
    swipe_page(width, height, "left_to_right")
    dismiss_overlays(out_dir, "settings", max_attempts=2)
    capture(out_dir, "screenshot-settings.png")

    # Return to Clock (page 1)
    print("Returning to Clock (page 1)...")
    swipe_page(width, height, "right_to_left")

    # Pages 2..7: Pomodoro, Timer, Stopwatch, Alarms, Calendar, World Clock
    pages = [
        ("pomodoro", "screenshot-pomodoro.png"),
        ("timer", "screenshot-timer.png"),
        ("stopwatch", "screenshot-stopwatch.png"),
        ("alarms", "screenshot-alarms.png"),
        ("calendar", "screenshot-calendar.png"),
        ("world", "screenshot-world.png"),
    ]
    for name, filename in pages:
        print(f"Navigating to {name}...")
        swipe_page(width, height, "right_to_left")
        dismiss_overlays(out_dir, name, max_attempts=3)
        time.sleep(1.2 if name != "calendar" else 2.0)
        capture(out_dir, filename)

    # Restore status bar demo mode
    adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "exit", check=False)
    print("Done capturing all 8 screens!")


if __name__ == "__main__":
    main()
