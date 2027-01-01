## Flaply 1.3.3 — Tear-Away Calendar, Dual World Clock, Home Widgets & Smoked Liquid Glass

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, alarm, calendar, and world clock app for Android.

### What's New in 1.3.3
- **Tear-Away Daily Calendar & Full-Month Burst.** New swipeable Calendar desk sheet (~95% viewport) with a once-per-day curl/tear-off entrance (plus header replay button). Holding the sheet triggers an **18-sheet Rust-driven falling-pages burst** revealing a 6×7 month grid with focus, alarm, and reminder indicators.
- **Live "Day Left" Countdown.** Configurable window shown on the Clock page, Calendar sheet, and Home-Screen Widgets — plus inline **Day Left settings** (`Tune` button) directly inside Calendar.
- **Daily Use Streak Tracker & Reminders.** Tracks daily app opens via Rust streak math (badge + 7-day dot strip) and lets you schedule date-specific **"Someday" reminders** backed by `AlarmManager`.
- **Dual-Time-Zone World Desk Clock.** Side-by-side Home & World split-flap boards reusing Flaply's zero-FBO `FlipCard` engine, DST-aware **64-city catalog** (including Saudi Arabia: Riyadh, Jeddah, Makkah, Madinah, Dammam + `ksa`/`uae`/`uk`/`usa` aliases), **keyless Open-Meteo online city search**, offline Rust NOAA sunrise/sunset horizon strips, live ±12h time-zone scrubber, vertical riffle-to-set gesture, and searchable Solari departure-board picker.
- **3 Native Home-Screen Widgets (Fixed for All Launchers).** Zero-`<View>` `@RemoteView`-legal layouts for **Flip Clock (4×2)**, **Dual World Clock (4×2)**, and **Day & Focus (2×2)** with live `<TextClock>` ticks, theme tinting, picker previews, and deep-link taps straight to Clock, World Clock, or Calendar.
- **Darkened Smoked Liquid Glass & Full-App Rust Physics (`v1.2.3`–`v1.2.5`).** Zero-FBO `BasicText` split-flap rendering with 400 ms harmonic easing, Rust `LiquidPhysics` & `SandPhysics` particle engine, deeper smoked Liquid Glass refraction tint, and anti-crop text/icon sizing.

### Earlier Releases
- **1.2.2** — Preview-matched split-flap perspective, scissor clipping, and cached Liquid Glass shader.
- **1.2.1** — Streamlined 6 visual styles, granular accent-colored Sand Fill, redesigned presets sheet, persistent background timers.
- **1.2** — Rust native core (`flaply-core`), Border Shimmer / Liquid Fill / Sand Fill progress styles with gyro tilt, 2.85 s splash, 4-step Gesture Guide, lock-screen/over-app alerts.
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker, refreshed launcher icons and themes.
- **1.0** — First public release.

### Install
1. Download `Flaply-v1.3.3-release.apk` below.
2. On your phone, allow installs from this source when prompted.
3. If you added blank widgets from `v1.3.2`, remove them and re-add them after updating.

Signed R8-minified release build (`versionCode 12`, `versionName 1.3.3`). Android 7.0+ (API 24). No account, no ads. Optional internet permission is used only when you explicitly search for a city online inside World Clock.
