# Flaply

### A flip clock that makes your phone feel like hardware.

Split-flap tiles, real hinge flips, a Pomodoro, a timer, a stopwatch and alarms. One calm Android app. No ads, no account, no subscription, works offline.

[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/Craftkind/flaply-android/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://developer.android.com/jetpack/compose)
[![APK](https://img.shields.io/badge/APK-4.2%20MB-3EE0E8)](https://github.com/Craftkind/flaply-android/releases/latest)
[![No ads](https://img.shields.io/badge/Ads-none-FF7A70)]()

<p align="center">
  <a href="https://github.com/Craftkind/flaply-android/releases/latest">
    <img src="assets/demo-poster.png" alt="Flaply flip clock demo" width="270">
  </a>
</p>

<p align="center">
  <a href="https://github.com/Craftkind/flaply-android/releases/latest"><b>Download the APK</b></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Craftkind/flaply-android/blob/main/assets/demo.mp4">Watch the 26 s demo</a>
</p>

## Why people keep it on the desk

- **It flips, it does not fade.** Every digit is a real split-flap card with a hinge, a shadow and a spring. It reads like a station board, not a widget.
- **One app for the whole day.** Clock, Pomodoro, countdown, stopwatch and alarms on one swipeable surface.
- **Built for OLED.** Ten dark wallpapers, gradient themes, ambient orbs, and dimming that does not burn your panel.
- **Quiet by design.** No login, no telemetry, no network permission needed for the clock. It works in airplane mode forever.

## Screenshots

| Clock | Pomodoro | Timer |
| :---: | :---: | :---: |
| ![Flip clock](assets/screenshot-clock.png) | ![Pomodoro](assets/screenshot-pomodoro.png) | ![Countdown timer](assets/screenshot-timer.png) |

| Stopwatch | Alarms | Settings |
| :---: | :---: | :---: |
| ![Stopwatch](assets/screenshot-stopwatch.png) | ![Alarms](assets/screenshot-alarms.png) | ![Settings](assets/screenshot-settings.png) |

## Features

- **Split-flap clock** with hinge-flip motion, six visual styles (Split-Flap, Glass, Brutalist, E-Ink, Nixie, Minimal) and five type families.
- **Pomodoro focus** with focus and break rounds, presets, and daily focus stats.
- **Countdown timer** with presets and a stock-style flip readout.
- **Stopwatch** with laps, fastest and slowest highlighting, centisecond precision.
- **Alarms** with custom sounds and a full-screen ring screen.
- **Gestures**: swipe between pages, pinch to resize the clock, two-finger drag for brightness.
- **Landscape and large fonts** handled, edge-to-edge on every screen.

## What's New

### 1.1

- **New launch splash.** An amber dot settles, then the whole clock splits at the midline and falls away like a giant split-flap board.
- **Alarms, reworked.** Set alarm times with an AM/PM picker and choose how each alarm repeats.
- **Refreshed icons and colours.** A sharper launcher icon and small theme polish across the app.

### 1.0

The first public release: flip clock, Pomodoro, timer, stopwatch and alarms.

## Install

1. Open [Releases](https://github.com/Craftkind/flaply-android/releases/latest) and download `Flaply-v1.1-release.apk`.
2. Tap it on your phone and allow install from this source once.
3. Open Flaply. That is it, no account and no Play Store needed.

> Requires Android 7.0 (API 24) or newer. The APK is signed, 4.2 MB, and R8 minified.

## Tech

- Kotlin, Jetpack Compose, Material 3.
- Flip animation runs on the draw phase (`graphicsLayer`), so paging and pinching do not recompose per frame.
- `elapsedRealtime` keeps timers exact across frame drops and screen off.
- Edge-to-edge, portrait and landscape, large-font friendly.

## Build

```bash
./gradlew assembleDebug
```

## FAQ

**Is it really free?** Yes. No ads, no in-app purchases, no account.

**Does it phone home?** No. The clock, timers and alarms run fully offline.

**Why not the Play Store?** This is a personal showcase. The signed APK installs directly.

## License

Personal showcase project. Source is public for reading and learning. The Flaply name, icon and wallpapers may not be reused commercially without permission.
