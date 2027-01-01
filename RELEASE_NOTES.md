## Flaply 1.3.4 — Physical Dog-Ear Peel Stop, Rising Liquid Updater & Alarm Reliability Fixes

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, alarm, calendar, and world clock app for Android.

### What's New in 1.3.4
- **Alarm & Timer Screen-Off Wake Fix.** Removed the restrictive fallback guard in `TimerOverlayService` and `FLAG_ALLOW_LOCK_WHILE_SCREEN_ON` in `AlarmRingActivity`, extended the screen wake hold to `12 s`, and re-applied lock-screen flags in `onResume()` so ringing alerts wake reliably across OEMs.
- **Unconditional Stop (No Ghost Ringing Fix).** Unified `AlarmHelper` into a process-wide singleton tracking every active `Ringtone`, calling `stop()` unconditionally without the unreliable `isPlaying` check, cancelling wake backup alarms, and invoking `TimerOverlayService.stopAlertOnly()` on dismiss.
- **V6 Shutter Micro-Flutter & Real Corner Dog-Ear Peel Stop.** When a Timer or Pomodoro finishes, both `00` cards perform a subtle staggered zero-FBO mechanical `rotationX` shutter flutter (~every `1.75 s`). A real diagonally folded bottom-right paper corner breathes open to reveal the angled `STOP` wedge — drag diagonally with haptic detent or tap once to peel the sheet away and stop/reset, with a quiet `+5m` pill at the bottom-left. The overlapping top alert banner is suppressed while viewing the finished Timer or Pomodoro screen itself.
- **In-App Updater — #2 Rising Liquid Tide Capsule.** Automatically checks GitHub Releases every 24 hours (plus a manual **Check for updates** control in **Settings → About**), streams APK downloads with an animated undulating liquid tide progress fill, MB readout, cancel/retry, and launches the Android package installer via `FileProvider`.

### Earlier Releases
- **1.3.3** — Tear-Away Daily Calendar with 18-sheet Rust burst & reminders, Live "Day Left" countdown, 64-city Dual World Desk Clock with online city search, 3 fixed native home-screen widgets, and darkened smoked Liquid Glass.
- **1.2.2** — Preview-matched split-flap perspective, scissor clipping, and cached Liquid Glass shader.
- **1.2.1** — Streamlined 6 visual styles, granular accent-colored Sand Fill, redesigned presets sheet, persistent background timers.
- **1.2** — Rust native core (`flaply-core`), Border Shimmer / Liquid Fill / Sand Fill progress styles with gyro tilt, 2.85 s splash, 4-step Gesture Guide, lock-screen/over-app alerts.
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker, refreshed launcher icons and themes.
- **1.0** — First public release.

### Install
1. Download `Flaply-v1.3.4-release.apk` below (or update directly inside Flaply via the **Rising Liquid** top capsule starting from `v1.3.4`).
2. On your phone, allow installs from this source when prompted.

Signed R8-minified release build (`versionCode 13`, `versionName 1.3.4`). Android 7.0+ (API 24). No account, no ads. Optional internet permission is used only for online World Clock city search and GitHub Release update checks.
