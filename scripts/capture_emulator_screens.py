#!/usr/bin/env python3
"""Install Flaply APK on a booted Android emulator and capture all 8 screens."""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.flaply.focus"
ACTIVITY = f"{PKG}/.MainActivity"
DISMISS_LABELS = ("Skip", "Not now", "Start Focusing", "Nice, got it", "Done")


def log(msg: str) -> None:
    print(msg, flush=True)


def run(cmd: list[str], check: bool = True, capture: bool = False, timeout: int = 45) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, check=check, capture_output=capture, text=True, timeout=timeout)


def adb(*args: str, check: bool = True, capture: bool = False, timeout: int = 30) -> subprocess.CompletedProcess:
    return run(["adb", *args], check=check, capture=capture, timeout=timeout)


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
    try:
        adb("shell", "rm", "-f", remote, check=False, timeout=8)
        adb("shell", "uiautomator", "dump", "--compressed", remote, check=False, timeout=14)
        res = adb("shell", "cat", remote, check=False, capture=True, timeout=10)
        xml = res.stdout or ""
    except subprocess.TimeoutExpired:
        log(f"  uiautomator dump timed out on {tag}")
        return ""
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
            if not xml:
                log(f"  no xml for {prefix}-{i}; stopping dismiss loop")
            return
        label, x, y = hit
        log(f"  Dismissing '{label}' at ({x}, {y})")
        adb("shell", "input", "tap", str(x), str(y), check=False)
        time.sleep(1.1)


def swipe_page(width: int, height: int, direction: str) -> None:
    y = int(height * 0.50)
    if direction == "right_to_left":
        x1, x2 = int(width * 0.88), int(width * 0.12)
    else:
        x1, x2 = int(width * 0.12), int(width * 0.88)
    adb("shell", "input", "swipe", str(x1), str(y), str(x2), str(y), "260", check=False)
    time.sleep(1.3)


def capture(out_dir: Path, filename: str) -> None:
    dest = out_dir / filename
    with open(dest, "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, check=True, timeout=20)
    size = dest.stat().st_size
    log(f"Captured {filename} ({size // 1024} KB)")


def save_logcat(out_dir: Path) -> None:
    try:
        res = adb("logcat", "-d", "-t", "400", check=False, capture=True, timeout=15)
        if res.stdout:
            (out_dir / "logcat.txt").write_text(res.stdout, encoding="utf-8", errors="replace")
            log("Saved logcat.txt")
    except Exception as exc:
        log(f"Could not save logcat: {exc}")


def main() -> None:
    if len(sys.argv) < 3:
        print("Usage: capture_emulator_screens.py <apk_path> <out_dir>", file=sys.stderr)
        sys.exit(2)

    apk_path = sys.argv[1]
    out_dir = Path(sys.argv[2])
    out_dir.mkdir(parents=True, exist_ok=True)

    try:
        log("Waiting for device boot...")
        adb("wait-for-device", timeout=60)
        adb("shell", "wm", "dismiss-keyguard", check=False)
        adb("shell", "settings", "put", "system", "screen_off_timeout", "600000", check=False)
        adb("shell", "settings", "put", "system", "accelerometer_rotation", "0", check=False)
        adb("shell", "settings", "put", "system", "user_rotation", "0", check=False)

        # Clean demo-mode status bar
        adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1", check=False)
        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "enter", check=False)
        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "clock", "-e", "hhmm", "0941", check=False)
        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "battery", "-e", "level", "100", "-e", "plugged", "false", check=False)
        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "network", "-e", "wifi", "show", "-e", "level", "4", check=False)

        log(f"Installing {apk_path}...")
        adb("install", "-r", "-g", apk_path, timeout=60)
        adb("shell", "appops", "set", PKG, "SYSTEM_ALERT_WINDOW", "allow", check=False)
        adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)

        width, height = get_screen_size()
        log(f"Display size: {width}x{height}")

        adb("shell", "am", "start", "-W", "-S", "-n", ACTIVITY, timeout=30)
        log("Waiting 8s for splash animation and Gesture Guide...")
        time.sleep(8.0)

        # Tap Gesture Guide 'Skip' (verified bounds [881,162][1017,288] on 1080x2400)
        skip_x, skip_y = int(width * 0.878), int(height * 0.094)
        log(f"Dismissing Gesture Guide 'Skip' at ({skip_x}, {skip_y})...")
        adb("shell", "input", "tap", str(skip_x), str(skip_y), check=False)
        time.sleep(1.5)

        # Dismiss What's New overlay if present (Skip button via uiautomator, fallback to BACK)
        dismiss_overlays(out_dir, "whatsnew", max_attempts=3)
        time.sleep(1.5)

        # Capture Clock (page 1 — default landing page)
        capture(out_dir, "screenshot-clock.png")

        # Pages 2..7: Pomodoro, Timer, Stopwatch, Alarms, Calendar, World Clock
        # (Navigate forward BEFORE Settings so Settings' horizontal carousels can't swallow a swipe!)
        pages = [
            ("pomodoro", "screenshot-pomodoro.png"),
            ("timer", "screenshot-timer.png"),
            ("stopwatch", "screenshot-stopwatch.png"),
            ("alarms", "screenshot-alarms.png"),
            ("calendar", "screenshot-calendar.png"),
            ("world", "screenshot-world.png"),
        ]
        for name, filename in pages:
            log(f"Navigating to {name}...")
            swipe_page(width, height, "right_to_left")
            if name == "pomodoro":
                # PomodoroIntroDialog animates in shortly after arriving; dismiss it
                # completely so it neither photobombs Pomodoro nor eats the next swipe!
                time.sleep(1.8)
                for _ in range(4):
                    xml = dump_ui_xml(out_dir, f"pomodoro-check-{_}")
                    hit = find_node_center(xml, ("Start Focusing", "Nice, got it", "Skip"))
                    if hit:
                        label, x, y = hit
                        log(f"  Dismissing '{label}' at ({x}, {y})")
                        adb("shell", "input", "tap", str(x), str(y), check=False)
                        time.sleep(1.2)
                    elif "FOCUS CONTROLS" not in xml:
                        break
                    else:
                        time.sleep(0.8)
            else:
                dismiss_overlays(out_dir, name, max_attempts=2)
            time.sleep(1.4 if name in ("calendar", "world") else 1.0)
            capture(out_dir, filename)

        # Page 0: Settings (Studio) — relaunch cleanly on Clock (page 1) and swipe left-to-right once
        log("Relaunching cleanly to capture Settings (page 0)...")
        adb("shell", "am", "start", "-W", "-S", "-n", ACTIVITY, timeout=30)
        time.sleep(7.0)
        dismiss_overlays(out_dir, "relaunch", max_attempts=2)
        swipe_page(width, height, "left_to_right")
        time.sleep(1.0)
        capture(out_dir, "screenshot-settings.png")

        # Record a short 8s comparison clip
        log("Recording 8s emulator comparison clip...")
        rec_remote = "/sdcard/flaply-emu-test.mp4"
        adb("shell", "screenrecord", "--time-limit", "8", "--bit-rate", "6000000", rec_remote, check=False, timeout=25)
        adb("pull", rec_remote, str(out_dir / "emulator-test-clip.mp4"), check=False, timeout=25)
        adb("shell", "rm", "-f", rec_remote, check=False)

        adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "exit", check=False)
        log("Done capturing all 8 screens!")
    finally:
        save_logcat(out_dir)


if __name__ == "__main__":
    main()
