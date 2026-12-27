## Flaply 1.2 — Rust core, gyro progress styles & refined polish

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, and alarm app for Android.

### What's New in 1.2
- **Countdown progress styles with gyro physics.** Pick **Border Shimmer** (default), **Liquid Fill** (trickling stream, rising bubbles & damped-spring sloshing wave), **Sand Fill** (falling mineral grains & tilted resting dune), or **None** under **Settings → Behavior**. Gravity tilt uses low-pass filtered `TYPE_GRAVITY` only while visible.
- **Refined 2.85 s launch splash.** Weighted `3 → 2 → 1 → F` split-flap countdown with whisper-subtle micro-ticks (`PRIMITIVE_TICK` / silent shutter exit) and the crisp **`by Craftkind · Yahya`** capsule pill.
- **Polished 4-step Gesture Guide.** Smoked-glass walkthrough with a live **Auto / Portrait / Landscape** orientation picker in Step 4 and a **Replay** button right inside **Settings → Behavior**.
- **Lock-screen & over-app alerts.** Full-screen lock-screen wake alerts, sleek thumb-area bottom swipe-up sheet with **`+5m` / `+10m`** snooze synced back into the app UI, and reliable auto-reset for finished timers.
- **Rust native core (`flaply-core`).** Formatting, alarm scheduling, palette extraction, streak calculation, and ambient audio synthesis moved into a lightweight JNI library (`libflaply_core.so`) with bounded `RGB_565` bitmap caching for lower RAM usage.
- **UI polish.** Temporary `Clock % [Reset]` zoom pill moved cleanly into the center gap between cards so digits stay unobstructed; **Craftkind** added to Settings credits.

### Earlier Releases
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker with repeat schedules, refreshed launcher icons and themes.
- **1.0** — First public release: split-flap clock, Pomodoro, timer, stopwatch, alarms, wallpapers, and gesture controls.

### Install
1. Download `Flaply-v1.2-release.apk` below.
2. On your phone, allow installs from this source when prompted.
3. Open Flaply.

Signed R8-minified release build (`versionCode 3`, `versionName 1.2`). Android 7.0+ (API 24). No account, no ads, no network calls.
