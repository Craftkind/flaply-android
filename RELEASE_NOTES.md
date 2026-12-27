## Flaply 1.2.1 — Glitch-free flips, real Liquid Glass, granular sand & reliable background timers

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, and alarm app for Android.

### What's New in 1.2.1
- **Glitch-free flip engine.** Fixed the 1-frame flash at flip start, removed double-digit ghosting on translucent cards, snapped the midline split to whole pixels (no hairline seam flicker), and tuned flip timings (`400 ms` / `280 ms`, `240/210 ms` Brutalist).
- **Streamlined 6 visual styles.** Removed **Nixie** and **E-Ink** (legacy saved choices auto-migrate to **Split-Flap**), added **Liquid Glass** and **Ivory** alongside **Split-Flap**, **Glass**, **Brutalist**, and **Minimal**.
- **True light-bending Liquid Glass.** Android 13+ AGSL `RuntimeShader` bends the live backdrop pixels along curved glass edges with subtle RGB chromatic dispersion and a gyro-tracked Fresnel rim, while **Glass** and **Liquid Glass** share the same crisp split-flap motion as **Split-Flap**.
- **Granular accent-colored Sand Fill.** Rebuilt with 260+ discrete mineral grains, a rough granular dune crest, scattered falling grains, and downhill avalanche specks derived directly from your active UI accent color.
- **Redesigned Timer Presets sheet.** Split into roomy 2-column **Saved** cards (no more truncated names) and uniform `42 dp` **Quick Durations** chips, leaving **Custom Duration** untouched.
- **Bulletproof background timers.** Active Timer and Pomodoro sessions are persisted across Activity destroy and process kills, restored automatically on reopen, and `TimerOverlayService` uses `START_STICKY` while active with a clean silent running notification behind the bottom swipe-up sheet.

### Earlier Releases
- **1.2** — Rust native core (`flaply-core`), selectable Border Shimmer / Liquid Fill / Sand Fill progress styles with gyro tilt, refined 2.85 s splash, polished 4-step Gesture Guide, and lock-screen/over-app alerts.
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker with repeat schedules, refreshed launcher icons and themes.
- **1.0** — First public release: split-flap clock, Pomodoro, timer, stopwatch, alarms, wallpapers, and gesture controls.

### Install
1. Download `Flaply-v1.2.1-release.apk` below.
2. On your phone, allow installs from this source when prompted.
3. Open Flaply.

Signed R8-minified release build (`versionCode 4`, `versionName 1.2.1`). Android 7.0+ (API 24). No account, no ads, no network calls.
