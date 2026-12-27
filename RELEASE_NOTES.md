## Flaply 1.2.2 — Silky preview-matched flips & zero-recomposition Liquid Glass

A quiet, ad-free split-flap clock, Pomodoro focus timer, countdown timer, stopwatch, and alarm app for Android.

### What's New in 1.2.2
- **Preview-matched flip perspective & physics.** Scaled `cameraDistance` dynamically per card (`~3.2×` card height across every phone DPI/orientation instead of `14f`), matching the calm architectural flip angle and exact easing curves (`380 ms` Split-Flap/Glass/Liquid Glass, `410 ms` Ivory, `210 ms` Brutalist, `240 ms` fast catch-up).
- **Hardware-accelerated scissor clipping.** Replaced offscreen `GenericShape` path clip masks with true `Outline.Rectangle` half-clips centered at exact `0.5f`, removing HWUI rotation shimmer and edge wobble.
- **Zero-overlap Glass & Liquid Glass handover.** Replaced the translucent `p = 0.36..0.64` alpha crossfade dip with perspective-projected `clipRect` scissor clipping so old and new digits stay crisp at full contrast with zero overlap.
- **Zero gyro/origin recompositions.** Deferred `Liquid Glass` tilt and window-origin reads strictly into `graphicsLayer`, cached `blurEffect` + `chainEffect`, and added a `0.15°` sensor deadzone to prevent 50 Hz frame drops during flips.

### Earlier Releases
- **1.2.1** — Streamlined 6 visual styles (added **Liquid Glass** AGSL refraction + **Ivory**, removed Nixie & E-Ink), granular accent-colored Sand Fill, redesigned Timer Presets sheet, and persistent background timers.
- **1.2** — Rust native core (`flaply-core`), selectable Border Shimmer / Liquid Fill / Sand Fill progress styles with gyro tilt, refined 2.85 s splash, polished 4-step Gesture Guide, and lock-screen/over-app alerts.
- **1.1** — Midline split-flap launch splash, reworked AM/PM alarm picker with repeat schedules, refreshed launcher icons and themes.
- **1.0** — First public release: split-flap clock, Pomodoro, timer, stopwatch, alarms, wallpapers, and gesture controls.

### Install
1. Download `Flaply-v1.2.2-release.apk` below.
2. On your phone, allow installs from this source when prompted.
3. Open Flaply.

Signed R8-minified release build (`versionCode 5`, `versionName 1.2.2`). Android 7.0+ (API 24). No account, no ads, no network calls.
