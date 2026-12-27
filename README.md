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

- **Split-flap clock** with hinge-flip motion, six visual styles (Split-Flap, Glass, Liquid Glass, Brutalist, Minimal, Ivory) and five type families.
- **Pomodoro focus** with focus and break rounds, presets, and daily focus stats.
- **Countdown timer** with presets and a stock-style flip readout.
- **Stopwatch** with laps, fastest and slowest highlighting, centisecond precision.
- **Alarms** with custom sounds and a full-screen ring screen.
- **Gestures**: swipe between pages, pinch to resize the clock, two-finger drag for brightness.
- **Landscape and large fonts** handled, edge-to-edge on every screen.

## What's New

### 1.2.2

- **Preview-matched flip perspective & physics.** Dynamic `cameraDistance` (`~3.2×` card height across DPIs), exact gravity/cushioned easing curves, and preview-matched durations (`380 ms` Split-Flap/Glass/Liquid Glass, `410 ms` Ivory, `210 ms` Brutalist).
- **Hardware scissor clipping & zero-overlap glass handover.** Replaced `GenericShape` path clips with `Outline.Rectangle` and perspective-projected `clipRect` reveals so **Glass** and **Liquid Glass** flip crisply with zero alpha dip or ghosting.
- **Zero gyro/origin recompositions.** Deferred `Liquid Glass` shader uniforms to `graphicsLayer`, cached `RenderEffect` instances, and added a `0.15°` sensor deadzone for silky frame pacing.

### 1.2.1

- **Glitch-free flip engine.** Fixed the 1-frame flip start flash, double-digit ghosting on translucent glass, and subpixel midline crack.
- **6 clean visual styles.** Added **Liquid Glass** (real AGSL light-bending refraction + gyro rim on Android 13+) and **Ivory**, keeping **Split-Flap**, **Glass**, **Brutalist**, and **Minimal** (same split-flap flip for Glass & Liquid Glass; removed Nixie and E-Ink).
- **Granular accent-colored Sand Fill.** Rough discrete grains, scattered falling stream, downhill avalanche specks, matched to your UI accent.
- **Redesigned Timer Presets.** Roomy 2-column **Saved** cards + uniform `42 dp` **Quick Durations** chips (Custom Duration untouched).
- **Persistent background timers.** Running and paused Timer/Pomodoro sessions survive Activity destroy and process kills, with `START_STICKY` service recovery.

### 1.2

- **Progress styles with gyro physics.** Choose between Border Shimmer, Liquid Fill (trickling stream & sloshing wave), Sand Fill (falling grains & tilted dune), or None under Settings → Behavior.
- **Refined 2.85 s splash.** Weighted `3 → 2 → 1 → F` split-flap ritual with whisper-subtle micro-ticks and the crisp `by Craftkind · Yahya` pill.
- **Polished 4-step Gesture Guide.** Smoked-glass walkthrough with a live Auto / Portrait / Landscape orientation picker and a Replay button in Settings.
- **Lock-screen & over-app alerts.** Full-screen lock-screen wake alerts, sleek thumb-area bottom swipe-up sheet with `+5m` / `+10m` snooze synced back into the app, and reliable timer auto-reset.
- **Rust native core.** Moved formatting, scheduling, palette extraction, streak calculation, and ambient audio synthesis into a lightweight JNI library (`libflaply_core.so`) with bounded bitmap caching.

### 1.1

- **New launch splash.** An amber dot settles, then the whole clock splits at the midline and falls away like a giant split-flap board.
- **Alarms, reworked.** Set alarm times with an AM/PM picker and choose how each alarm repeats.
- **Refreshed icons and colours.** A sharper launcher icon and small theme polish across the app.

### 1.0

The first public release: flip clock, Pomodoro, timer, stopwatch and alarms.

## Install

1. Open [Releases](https://github.com/Craftkind/flaply-android/releases/latest) and download `Flaply-v1.2.2-release.apk`.
2. Tap it on your phone and allow install from this source once.
3. Open Flaply. That is it, no account and no Play Store needed.

> Requires Android 7.0 (API 24) or newer. The APK is signed, 4.8 MB, and R8 minified.

## Tech

- Kotlin, Jetpack Compose, Material 3, plus a lightweight Rust native core (`flaply-core` via JNI).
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
