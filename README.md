# Flaply

**A distraction-free AMOLED flip clock and Pomodoro timer for Android. No ads, no subscriptions.**

A split-flap desk clock that actually feels like hardware: spring-driven flipping tiles, ambient wallpapers, focus sessions, countdown timers, a stopwatch, and alarms in one quiet app.

<p align="center">
  <a href="https://github.com/Yahhhyya/flaply-android/blob/main/assets/demo.mp4">
    <img src="assets/demo-poster.png" alt="Flaply 26 second demo" width="270">
  </a>
</p>

<p align="center"><a href="https://github.com/Yahhhyya/flaply-android/blob/main/assets/demo.mp4"><b>&#9654; Open the 26 s demo</b></a> <sub>(MP4, 7 MB)</sub></p>

## Download

Grab the signed APK from [Releases](https://github.com/Yahhhyya/flaply-android/releases/latest).

> Android 7.0+ (API 24). Install it directly; no Play Store account needed.

## Features

- **Split-flap clock** with real hinge-flip motion, multiple clock styles (Split-Flap, Glass, Brutalist, E-Ink, Nixie, Minimal) and five type families.
- **Pomodoro focus** with focus/break rounds, presets, daily focus stats.
- **Countdown timer** with presets and a stock-style flip readout.
- **Stopwatch** with laps, fastest/slowest highlighting, and centisecond precision.
- **Alarms** with custom sounds and a full-screen ring screen.
- **Themes and wallpapers**: 10 AMOLED-friendly wallpapers, gradient themes, ambient orbs, adjustable dim and card opacity.
- **Gesture-first navigation**: swipe between pages, pinch to resize the clock, two-finger vertical drag for brightness.
- **Works offline.** No accounts, no tracking, no network calls.

## Screenshots

| Clock | Pomodoro |
| :---: | :---: |
| ![Clock](assets/screenshot-clock.png) | ![Pomodoro](assets/screenshot-pomodoro.png) |

| Timer | Stopwatch | Settings |
| :---: | :---: | :---: |
| ![Timer](assets/screenshot-timer.png) | ![Stopwatch](assets/screenshot-stopwatch.png) | ![Settings](assets/screenshot-settings.png) |

## Tech

- Kotlin + Jetpack Compose + Material 3
- Frame-accurate flip animations on the draw phase (`graphicsLayer`), no per-frame recomposition
- `elapsedRealtime` timing so timers stay correct across frame drops and sleep
- Edge-to-edge, portrait and landscape, large-font friendly

## Build

```bash
./gradlew assembleDebug
```

Release builds need a keystore; see `app/build.gradle.kts` and provide `keystore.properties` in the project root:

```properties
storeFile=release-keys/flaply-release.jks
storePassword=...
keyAlias=flaply
keyPassword=...
```

## License

Personal showcase project. Source is public for reading and learning. The Flaply name, icon and wallpapers may not be reused commercially without permission.
