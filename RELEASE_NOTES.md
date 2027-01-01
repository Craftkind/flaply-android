## Flaply 1.3.5 — Full-Tile Dog-Ear Peel Fix, Stop-Loop Fix & Auto-Hiding Thumb Scrubber

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, alarm, calendar, and world clock app for Android.

### What's New in 1.3.5
- **Full, Smooth Dog-Ear Peel Stop.** Fixed the diagonal crease sweep calculation (`maxLeg = (w + h) * 1.05f` instead of `min(w, h)`) so peeling sweeps smoothly across **100%** of any rectangular card (`450 ms` ease), with the `STOP` label gliding cleanly to tile center.
- **Post-Stop Lag & Dead Tap Fix.** Broke an infinite echo loop between `TimerViewModel.dismissActiveAlert()` and `TimerOverlayService.stopAlertOnly()` via a dedicated silent `ACTION_SILENCE_ALERT` action and re-entrancy guard. Stopping a ringing timer/alarm now returns cleanly to `IDLE` with zero lag and instant seconds/minutes taps.
- **Auto-Hiding Right-Edge Thumb Scrubber (Zero-Lag 8-Screen Jump).** Completely invisible at rest so the clock stays pure. Touch and drag vertically along the centered right-edge thumb strip (protected by `systemGestureExclusion()` so Android's Back gesture won't hijack it) to expand all 8 screens (**Settings · Clock · Pomodoro · Timer · Stopwatch · Alarm · Calendar · World**) with a floating page badge, subtle haptic detents, and `600 ms` auto-hide on release. Multi-page jumps (`|Δ| > 1`) use instant `scrollToPage()` + a crisp `140 ms` fade/scale instead of sliding through intermediate pages.

### Earlier Releases
- **1.3.4** — Physical Corner Dog-Ear Peel Stop, V6 Shutter Micro-Flutter, `#2` Rising Liquid Tide in-app updater, screen-off wake & unconditional stop fixes.
- **1.3.3** — Tear-Away Daily Calendar with 18-sheet Rust burst & reminders, Live "Day Left" countdown, 64-city Dual World Desk Clock with online city search, 3 fixed native home-screen widgets, and darkened smoked Liquid Glass.
- **1.2.2** — Preview-matched split-flap perspective, scissor clipping, and cached Liquid Glass shader.
- **1.2.1** — Streamlined 6 visual styles, granular accent-colored Sand Fill, redesigned presets sheet, persistent background timers.
- **1.2** — Rust native core (`flaply-core`), Border Shimmer / Liquid Fill / Sand Fill progress styles with gyro tilt, 2.85 s splash, 4-step Gesture Guide, lock-screen/over-app alerts.
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker, refreshed launcher icons and themes.
- **1.0** — First public release.

### Install
1. Download `Flaply-v1.3.5-release.apk` below (or update directly inside Flaply via the **Rising Liquid** top capsule if you're on `v1.3.4+`).
2. On your phone, allow installs from this source when prompted.

Signed R8-minified release build (`versionCode 14`, `versionName 1.3.5`). Android 7.0+ (API 24). No account, no ads. Optional internet permission is used only for online World Clock city search and GitHub Release update checks.
