//! Pure-Rust calendar grid math, Day-Left window calculation, offline solar
//! (sunrise/sunset/daylight) estimation, and deterministic falling-pages burst
//! physics for Flaply v1.3.0.
//!
//! Zero external dependencies, zero heap allocations in hot loops.

use core::f32::consts::PI;

pub const FALLING_PAGE_COUNT: usize = 18;
/// Per falling page output layout: [tx, ty, rot_x, rot_y, rot_z, scale, alpha]
pub const FALLING_PAGE_STRIDE: usize = 7;
pub const FALLING_PAGE_OUT_LEN: usize = FALLING_PAGE_COUNT * FALLING_PAGE_STRIDE;

pub const DAY_LEFT_STATUS_BEFORE: i32 = 0;
pub const DAY_LEFT_STATUS_ACTIVE: i32 = 1;
pub const DAY_LEFT_STATUS_DONE: i32 = 2;

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct DayLeftResult {
    pub status: i32,
    pub remaining_seconds: i64,
    pub total_seconds: i64,
    pub progress: f32,
}

/// Computes live Day-Left countdown & progress for either normal (`09:00..18:00`)
/// or overnight (`22:00..06:00`) windows.
pub fn compute_day_left(now_sec: i64, start_sec: i64, end_sec: i64) -> DayLeftResult {
    const DAY_SEC: i64 = 86_400;
    let now = now_sec.rem_euclid(DAY_SEC);
    let start = start_sec.rem_euclid(DAY_SEC);
    let end = end_sec.rem_euclid(DAY_SEC);

    if start == end {
        return DayLeftResult {
            status: DAY_LEFT_STATUS_ACTIVE,
            remaining_seconds: DAY_SEC - now,
            total_seconds: DAY_SEC,
            progress: (now as f32 / DAY_SEC as f32).clamp(0.0, 1.0),
        };
    }

    if start < end {
        let total = end - start;
        if now < start {
            DayLeftResult {
                status: DAY_LEFT_STATUS_BEFORE,
                remaining_seconds: start - now,
                total_seconds: total,
                progress: 0.0,
            }
        } else if now < end {
            let elapsed = now - start;
            DayLeftResult {
                status: DAY_LEFT_STATUS_ACTIVE,
                remaining_seconds: end - now,
                total_seconds: total,
                progress: (elapsed as f32 / total as f32).clamp(0.0, 1.0),
            }
        } else {
            DayLeftResult {
                status: DAY_LEFT_STATUS_DONE,
                remaining_seconds: 0,
                total_seconds: total,
                progress: 1.0,
            }
        }
    } else {
        // Overnight window (e.g., 22:00 -> 06:00)
        let total = (DAY_SEC - start) + end;
        if now >= start {
            let elapsed = now - start;
            DayLeftResult {
                status: DAY_LEFT_STATUS_ACTIVE,
                remaining_seconds: total - elapsed,
                total_seconds: total,
                progress: (elapsed as f32 / total as f32).clamp(0.0, 1.0),
            }
        } else if now < end {
            let elapsed = (DAY_SEC - start) + now;
            DayLeftResult {
                status: DAY_LEFT_STATUS_ACTIVE,
                remaining_seconds: end - now,
                total_seconds: total,
                progress: (elapsed as f32 / total as f32).clamp(0.0, 1.0),
            }
        } else {
            DayLeftResult {
                status: DAY_LEFT_STATUS_BEFORE,
                remaining_seconds: start - now,
                total_seconds: total,
                progress: 0.0,
            }
        }
    }
}

#[inline]
pub fn is_leap_year(year: i32) -> bool {
    (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}

#[inline]
pub fn days_in_month(year: i32, month: i32) -> i32 {
    match month {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
        4 | 6 | 9 | 11 => 30,
        2 => {
            if is_leap_year(year) {
                29
            } else {
                28
            }
        }
        _ => 30,
    }
}

/// Sakamoto's algorithm: returns `0 = Sunday .. 6 = Saturday`.
pub fn weekday_of_date(year: i32, month: i32, day: i32) -> i32 {
    const T: [i32; 12] = [0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4];
    let m = month.clamp(1, 12) as usize;
    let y = if m < 3 { year - 1 } else { year };
    (y + y / 4 - y / 100 + y / 400 + T[m - 1] + day).rem_euclid(7)
}

/// Writes 42 cells (6 weeks x 7 days) into `out`.
/// Each packed integer:
/// - low 8 bits: day number (`1..31`)
/// - bits 8..15: month offset (`0` = previous, `1` = current, `2` = next)
pub fn build_month_grid(year: i32, month: i32, week_starts_monday: bool, out: &mut [i32]) -> bool {
    if out.len() < 42 {
        return false;
    }
    let m = month.clamp(1, 12);
    let dim = days_in_month(year, m);
    let (prev_y, prev_m) = if m == 1 {
        (year - 1, 12)
    } else {
        (year, m - 1)
    };
    let prev_dim = days_in_month(prev_y, prev_m);

    let first_sun0 = weekday_of_date(year, m, 1); // 0=Sun..6=Sat
    let leading = if week_starts_monday {
        (first_sun0 + 6) % 7
    } else {
        first_sun0
    };

    for i in 0..42 {
        let cell_idx = i as i32;
        let (d, tag) = if cell_idx < leading {
            (prev_dim - leading + 1 + cell_idx, 0)
        } else if cell_idx < leading + dim {
            (cell_idx - leading + 1, 1)
        } else {
            (cell_idx - leading - dim + 1, 2)
        };
        out[i] = (d & 0xFF) | (tag << 8);
    }
    true
}

/// Computes day-of-year (`1..=366`).
pub fn day_of_year(year: i32, month: i32, day: i32) -> i32 {
    let m = month.clamp(1, 12);
    let mut sum = 0;
    for mm in 1..m {
        sum += days_in_month(year, mm);
    }
    sum + day.clamp(1, days_in_month(year, m))
}

/// Offline NOAA-style sunrise & sunset calculator (minutes from local midnight).
/// Returns `(sunrise_min, sunset_min, status)` where:
/// - `status == 0`: normal sunrise & sunset
/// - `status == 1`: polar day (always daylight)
/// - `status == 2`: polar night (always night)
pub fn compute_solar_times_minutes(
    year: i32,
    month: i32,
    day: i32,
    lat_deg: f32,
    lon_deg: f32,
    tz_offset_minutes: i32,
) -> (i32, i32, i32) {
    let doy = day_of_year(year, month, day) as f32;
    let total_days = if is_leap_year(year) { 366.0 } else { 365.0 };
    let gamma = (2.0 * PI / total_days) * (doy - 1.0);

    // Equation of time (minutes)
    let eq_time = 229.18
        * (0.000075 + 0.001868 * gamma.cos()
            - 0.032077 * gamma.sin()
            - 0.014615 * (2.0 * gamma).cos()
            - 0.040849 * (2.0 * gamma).sin());

    // Solar declination (radians)
    let decl = 0.006918 - 0.399912 * gamma.cos() + 0.070257 * gamma.sin()
        - 0.006758 * (2.0 * gamma).cos()
        + 0.000907 * (2.0 * gamma).sin()
        - 0.002697 * (3.0 * gamma).cos()
        + 0.00148 * (3.0 * gamma).sin();

    let lat_rad = lat_deg.clamp(-89.0, 89.0).to_radians();
    let zenith_rad = 90.833_f32.to_radians();
    let cos_ha = (zenith_rad.cos() / (lat_rad.cos() * decl.cos())) - lat_rad.tan() * decl.tan();

    if cos_ha < -1.0 {
        return (0, 1440, 1);
    }
    if cos_ha > 1.0 {
        return (720, 720, 2);
    }

    let ha_deg = cos_ha.acos().to_degrees();
    let tz = tz_offset_minutes as f32;
    let sunrise_utc = 720.0 - 4.0 * (lon_deg + ha_deg) - eq_time;
    let sunset_utc = 720.0 - 4.0 * (lon_deg - ha_deg) - eq_time;

    let sunrise_local = ((sunrise_utc + tz).round() as i32).rem_euclid(1440);
    let sunset_local = ((sunset_utc + tz).round() as i32).rem_euclid(1440);
    (sunrise_local, sunset_local, 0)
}

#[inline]
fn hash_f32(seed: u32) -> f32 {
    let mut x = seed.wrapping_mul(747796405).wrapping_add(2891336453);
    x = ((x >> ((x >> 28).wrapping_add(4))) ^ x).wrapping_mul(277803737);
    x ^= x >> 22;
    (x as f32) * (1.0 / (u32::MAX as f32))
}

/// Evaluates deterministic 3D paper-sheet tumble trajectories for the long-press
/// Calendar burst revealing the full month grid.
pub fn sample_falling_pages(
    progress: f32,
    width: f32,
    height: f32,
    out: &mut [f32],
) -> bool {
    if out.len() < FALLING_PAGE_OUT_LEN {
        return false;
    }
    let p_global = progress.clamp(0.0, 1.0);
    let w = width.max(100.0);
    let h = height.max(100.0);

    for i in 0..FALLING_PAGE_COUNT {
        let base_seed = (i as u32).wrapping_add(1) * 97_u32;
        let delay = (i as f32) * 0.015; // crisp staggered cascade over ~27% of duration
        let span = 0.72;
        let u = ((p_global - delay) / span).clamp(0.0, 1.0);

        // Balanced symmetric fan burst plus gentle deterministic randomness
        let fan = ((i as f32) / ((FALLING_PAGE_COUNT - 1) as f32) - 0.5) * 2.0;
        let dir_x = (fan * 0.68 + (hash_f32(base_seed + 1) - 0.5) * 1.1).clamp(-1.15, 1.15);
        let flutter_freq = 5.2 + hash_f32(base_seed + 2) * 5.6;
        let flutter_phase = hash_f32(base_seed + 3) * PI * 2.0;
        let rot_x_total = (hash_f32(base_seed + 4) - 0.5) * 185.0;
        let rot_y_total = (hash_f32(base_seed + 5) - 0.5) * 145.0;
        let rot_z_total = fan * 46.0 + (hash_f32(base_seed + 6) - 0.5) * 44.0;
        let drift_speed = 0.84 + hash_f32(base_seed + 7) * 0.58;
        let start_scale = 0.99 - (i as f32) * 0.010;

        // Crisp spring-like pop upward -> fluttering gravity cascade
        let lift = -h * 0.115 * (u * PI * 1.12).min(PI).sin() * (1.0 - u * 0.5);
        let fall_eased = u * u * (1.28 - 0.28 * u);
        let flutter = (u * flutter_freq + flutter_phase).sin() * (w * 0.105) * u;
        let tx = dir_x * (w * 0.64) * u.powf(0.82) + flutter;
        let ty = lift + h * 1.18 * drift_speed * fall_eased;

        let rot_x = rot_x_total * u + (u * flutter_freq * 0.55).sin() * 18.0 * u;
        let rot_y = rot_y_total * u + (u * flutter_freq * 0.72 + flutter_phase).cos() * 20.0 * u;
        let rot_z = rot_z_total * u + dir_x * 20.0 * u;
        let scale = (start_scale * (1.0 - 0.16 * u)).max(0.68);
        let alpha = if u <= 0.0 {
            1.0
        } else if u < 0.70 {
            1.0
        } else {
            ((1.0 - u) / 0.30).clamp(0.0, 1.0)
        };

        let o = i * FALLING_PAGE_STRIDE;
        out[o] = tx;
        out[o + 1] = ty;
        out[o + 2] = rot_x;
        out[o + 3] = rot_y;
        out[o + 4] = rot_z;
        out[o + 5] = scale;
        out[o + 6] = alpha;
    }

    true
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn day_left_handles_normal_and_overnight_windows() {
        // Normal 09:00..18:00 at 13:30 => 4h30m left, 50% progress
        let mid = compute_day_left(13 * 3600 + 30 * 60, 9 * 3600, 18 * 3600);
        assert_eq!(mid.status, DAY_LEFT_STATUS_ACTIVE);
        assert_eq!(mid.remaining_seconds, 4 * 3600 + 30 * 60);
        assert!((mid.progress - 0.5).abs() < 0.001);

        // Before 09:00
        let before = compute_day_left(7 * 3600, 9 * 3600, 18 * 3600);
        assert_eq!(before.status, DAY_LEFT_STATUS_BEFORE);
        assert_eq!(before.remaining_seconds, 2 * 3600);

        // After 18:00
        let done = compute_day_left(20 * 3600, 9 * 3600, 18 * 3600);
        assert_eq!(done.status, DAY_LEFT_STATUS_DONE);
        assert_eq!(done.progress, 1.0);

        // Overnight 22:00..06:00 at 02:00 => 4h left, 50% progress
        let night = compute_day_left(2 * 3600, 22 * 3600, 6 * 3600);
        assert_eq!(night.status, DAY_LEFT_STATUS_ACTIVE);
        assert_eq!(night.remaining_seconds, 4 * 3600);
        assert!((night.progress - 0.5).abs() < 0.001);
    }

    #[test]
    fn month_grid_matches_december_2026_sunday_start() {
        // Dec 1, 2026 is Tuesday (weekday = 2 when Sun=0)
        assert_eq!(weekday_of_date(2026, 12, 1), 2);
        let mut grid = [0i32; 42];
        assert!(build_month_grid(2026, 12, false, &mut grid));
        assert_eq!(grid[0] & 0xFF, 29); // Sun Nov 29
        assert_eq!(grid[0] >> 8, 0);
        assert_eq!(grid[2] & 0xFF, 1); // Tue Dec 1
        assert_eq!(grid[2] >> 8, 1);
        assert_eq!(grid[32] & 0xFF, 31); // Thu Dec 31
        assert_eq!(grid[32] >> 8, 1);
        assert_eq!(grid[33] & 0xFF, 1); // Fri Jan 1
        assert_eq!(grid[33] >> 8, 2);
    }

    #[test]
    fn solar_times_mumbai_reasonable_and_finite() {
        let (sr, ss, status) = compute_solar_times_minutes(2026, 12, 27, 19.076, 72.8777, 330);
        assert_eq!(status, 0);
        // Mumbai Dec sunrise ~07:05 (425m), sunset ~18:05 (1085m)
        assert!(sr > 400 && sr < 460, "unexpected sunrise min: {sr}");
        assert!(ss > 1050 && ss < 1120, "unexpected sunset min: {ss}");
    }

    #[test]
    fn falling_pages_converges_cleanly_to_zero_alpha() {
        let mut out = [0.0f32; FALLING_PAGE_OUT_LEN];
        assert!(sample_falling_pages(0.0, 1080.0, 2200.0, &mut out));
        assert!(out.iter().all(|v| v.is_finite()));
        assert_eq!(out[6], 1.0);
        assert!(sample_falling_pages(1.0, 1080.0, 2200.0, &mut out));
        for i in 0..FALLING_PAGE_COUNT {
            assert_eq!(out[i * FALLING_PAGE_STRIDE + 6], 0.0);
        }
    }
}
