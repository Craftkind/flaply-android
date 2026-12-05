<div align="center">

<img src="docs/tock-logo.svg" alt="Tock Logo" width="104" height="104" />

# Tock

**Minimalist split-flap desk clock, Pomodoro focus timer, countdown & stock-style alarm app for Android.**

[![Build Tock APK](https://github.com/Yahhhyya/tock-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/Yahhhyya/tock-android/actions/workflows/build-apk.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android API](https://img.shields.io/badge/API-24%2B%20(Target%2035)-3DDC84?logo=android&logoColor=white)
![Ad Free](https://img.shields.io/badge/Ads-None-141418)

</div>

---

## Highlights

- **Full-Screen Split-Flap Desk Clock** — True 3D hinged flip-card transitions with optional seconds, 12h/24h format, OLED burn-in pixel shift, keep-screen-awake desk lock, and full 4-way sensor auto-rotate.
- **Pomodoro Focus Engine** — Independent focus, short break, and long break cycles with a wrapped progress ring around the seconds card, task tags, daily streak & 7-day focus chart, and offline synthesized focus soundscapes.
- **Countdown Timer & Draggable Presets** — Quick presets plus wheel-roller `HH:MM:SS` custom duration creation. Custom saved presets appear first in the line and support drag-and-drop reordering.
- **Stock-Style Background Alarms** — Scheduled with Android's `AlarmManager.setAlarmClock`, reboot persistence (`BOOT_COMPLETED`), and a full-screen lock-screen wake alert (**Snooze 5m** / **Stop**) so alarms ring even when the app is closed.
- **Floating Over-App Stop Pill** — When a timer, Pomodoro, or alarm finishes while you are in another app, a draggable floating pill pops up so you can silence or snooze without switching screens.
- **Minimalist Wallpapers & Dynamic Accent Matching** — Includes 5 bundled minimalist studio wallpapers (`Terracotta`, `Horizon`, `Zen Moss`, `Eclipse`, `Monolith`) and automatic dominant-color extraction for custom gallery photos so buttons, rings, chips, and switches harmonize with your background.

---

## Gesture & Control Guide

Tock keeps the entire screen clean with zero tab bars—navigate everything by gesture:

| Gesture / Control | Action |
| :--- | :--- |
| **Swipe Left → Right** (from Clock) | Open **Studio & Settings** |
| **Swipe Right → Left** (from Clock) | Switch through **Pomodoro → Timer → Alarms** |
| **Tap Seconds Card** (Pomodoro / Timer) | Start, Pause, or Resume with spring bounce |
| **Tap Minutes Card** (Pomodoro / Timer) | Reset countdown |
| **Hold Seconds Card** | Open Presets & Wheel-Roller Creator |
| **Hold & Drag Preset Chips** | Reorder presets directly in the line |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml                  # Full-sensor rotation, exact alarms, boot & overlay permissions
├── res/drawable-nodpi/                  # Bundled minimalist WebP wallpapers
└── java/com/example/timerapp/
    ├── MainActivity.kt                  # Edge-to-edge immersive host, orientation & wake lock
    ├── alarm/
    │   ├── AlarmScheduler.kt            # Exact AlarmManager.setAlarmClock scheduling & snooze
    │   ├── AlarmReceiver.kt             # Background alarm trigger & one-time auto-disable
    │   ├── BootCompletedReceiver.kt     # Re-arms alarms after reboot or timezone changes
    │   ├── AlarmRingActivity.kt         # Lock-screen wake UI with Snooze 5m & Stop
    │   ├── TimerOverlayService.kt       # Keep-alive FGS, alarm playback & floating Stop pill
    │   ├── AlarmHelper.kt               # System RingtoneManager browser, alarm tone & vibration
    │   ├── FocusAudioEngine.kt          # Offline synthesized soundscapes & mechanical flip click
    │   └── OverlayAlertBridge.kt        # Cross-component alert & dismiss event bridge
    ├── data/
    │   └── SettingsRepository.kt        # Persistent preferences, alarms, streaks & preset order
    ├── model/
    │   ├── TimerModels.kt               # UI state, presets, minimalist wallpapers & themes
    │   └── TimerFormatter.kt            # Split-flap digit & duration formatting
    └── ui/
        ├── TimerScreen.kt               # HorizontalPager screens, draggable chips & alerts
        ├── TimerViewModel.kt            # Independent clock/Pomodoro/timer engines & color sync
        ├── FlipClockComponents.kt       # 3D flip card, wrapped seconds progress & background layer
        ├── WheelRollerPicker.kt         # Snapping vertical wheel roller with tick haptics
        ├── BackgroundColorExtractor.kt  # Dominant accent & contrast palette extraction
        ├── CelebrationEffects.kt        # Accent-matched completion confetti burst
        ├── SettingsPage.kt              # Studio & Settings, wallpapers, audio & momentum chart
        ├── AlarmPage.kt                 # Alarms list & wheel-roller alarm editor
        ├── CustomizationSheet.kt        # Draggable presets & wheel-roller duration creator
        ├── SystemSoundSheet.kt          # Device alarm, notification & ringtone picker
        ├── PomodoroIntroDialog.kt       # First-visit guide, swipe tips & overlay prompt
        └── TockSplashOverlay.kt         # Cold-launch split-T flip animation
```

---

## Building

### Cloud Build (GitHub Actions)
Every push to `main` runs unit tests (`gradle testDebugUnitTest`) and builds the debug APK (`Tock-debug-apk`) via [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml).

### Local Build
Requires JDK 17 and Android SDK (API 35):

```bash
gradle testDebugUnitTest
gradle assembleDebug
```

The compiled APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

---

<div align="center">

Built by **Yahya**

</div>
