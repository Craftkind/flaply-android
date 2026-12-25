use crate::model::DayMask;

const MS_PER_MIN: i64 = 60_000;
const MS_PER_DAY: i64 = 86_400_000;

/// Civil date broken down using Howard Hinnant's O(1) allocation-free algorithm.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(C)]
pub struct CivilDate {
    pub year: i32,
    pub month: u8, // 1..=12
    pub day: u8,   // 1..=31
    /// 0 = Sunday, 1 = Monday, ..., 6 = Saturday.
    pub dow_sun0: u8,
}

#[inline]
pub const fn days_from_civil(year: i32, month: u8, day: u8) -> i64 {
    let y = year as i64 - if month <= 2 { 1 } else { 0 };
    let era = y.div_euclid(400);
    let yoe = y - era * 400; // [0, 399]
    let m = month as i64;
    let d = day as i64;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468
}

#[inline]
pub const fn civil_from_days(z: i64) -> CivilDate {
    let z = z + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z - era * 146_097; // [0, 146096]
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365;
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = (y + if m <= 2 { 1 } else { 0 }) as i32;
    // 1970-01-01 (days = 0) was Thursday (4).
    let dow_sun0 = (z - 719_468 + 4).rem_euclid(7) as u8;
    CivilDate {
        year,
        month: m as u8,
        day: d as u8,
        dow_sun0,
    }
}

/// Computes the next UTC epoch millisecond when an alarm fires, given the caller's
/// current UTC epoch millis and local timezone offset in minutes (e.g. +330 for IST, -480 for PST).
/// Uses pure integer arithmetic — zero `Calendar` or `TimeZone` allocations.
pub const fn compute_next_trigger_millis(
    hour: u8,
    minute: u8,
    repeat_days: DayMask,
    now_utc_ms: i64,
    tz_offset_minutes: i32,
) -> i64 {
    let offset_ms = tz_offset_minutes as i64 * MS_PER_MIN;
    let now_local_ms = now_utc_ms + offset_ms;
    let local_days = now_local_ms.div_euclid(MS_PER_DAY);
    let time_of_day_ms = ((hour as i64) * 60 + (minute as i64)) * MS_PER_MIN;
    let candidate_local_ms = local_days * MS_PER_DAY + time_of_day_ms;

    if repeat_days.is_empty() {
        let target_local = if candidate_local_ms <= now_local_ms {
            candidate_local_ms + MS_PER_DAY
        } else {
            candidate_local_ms
        };
        return target_local - offset_ms;
    }

    let mut offset_day = 0i64;
    while offset_day <= 7 {
        let check_day = local_days + offset_day;
        let dow_sun0 = (check_day + 4).rem_euclid(7) as u8;
        let check_local_ms = candidate_local_ms + offset_day * MS_PER_DAY;
        if repeat_days.contains_dow(dow_sun0) && check_local_ms > now_local_ms {
            return check_local_ms - offset_ms;
        }
        offset_day += 1;
    }

    (candidate_local_ms + MS_PER_DAY) - offset_ms
}

/// Counts consecutive active days ending on `today_day_index` (or yesterday if today has no sessions),
/// given a slice of civil day indices that have at least one completed session.
/// Uses O(n) scanning with zero heap allocations.
pub fn calculate_streak_days(active_days: &[i64], today_day_index: i64) -> u32 {
    if active_days.is_empty() {
        return 0;
    }
    let contains = |day: i64| active_days.contains(&day);
    let mut cursor = if contains(today_day_index) {
        today_day_index
    } else {
        today_day_index - 1
    };
    let mut streak = 0u32;
    while contains(cursor) {
        streak = streak.saturating_add(1);
        cursor -= 1;
    }
    streak
}

#[cfg(test)]
mod tests {
    use super::*;

    fn utc_ms(year: i32, month: u8, day: u8, hour: u8, minute: u8) -> i64 {
        days_from_civil(year, month, day) * MS_PER_DAY
            + ((hour as i64) * 60 + (minute as i64)) * MS_PER_MIN
    }

    #[test]
    fn civil_date_matches_known_saturday() {
        // 2026-12-05 is Saturday (dow_sun0 == 6)
        let d = days_from_civil(2026, 12, 5);
        let c = civil_from_days(d);
        assert_eq!((c.year, c.month, c.day, c.dow_sun0), (2026, 12, 5, 6));
    }

    #[test]
    fn one_time_alarm_later_today_and_exact_time() {
        let base_before = utc_ms(2026, 12, 5, 6, 59);
        let next = compute_next_trigger_millis(7, 0, DayMask::NONE, base_before, 0);
        assert_eq!(next, utc_ms(2026, 12, 5, 7, 0));

        let base_exact = utc_ms(2026, 12, 5, 7, 0);
        let next_exact = compute_next_trigger_millis(7, 0, DayMask::NONE, base_exact, 0);
        assert_eq!(next_exact, utc_ms(2026, 12, 6, 7, 0));
    }

    #[test]
    fn repeating_alarm_skips_to_monday_from_saturday() {
        let sat = utc_ms(2026, 12, 5, 10, 30);
        let next = compute_next_trigger_millis(7, 15, DayMask::MONDAY, sat, 0);
        assert_eq!(next, utc_ms(2026, 12, 7, 7, 15));
    }

    #[test]
    fn timezone_offset_is_respected() {
        // 2026-12-05 01:00 UTC == 2026-12-05 06:30 IST (+05:30)
        let now_utc = utc_ms(2026, 12, 5, 1, 0);
        let next_utc = compute_next_trigger_millis(7, 0, DayMask::NONE, now_utc, 330);
        // 07:00 IST == 01:30 UTC
        assert_eq!(next_utc, utc_ms(2026, 12, 5, 1, 30));
    }

    #[test]
    fn calculates_focus_streaks_ending_today_or_yesterday() {
        let today = days_from_civil(2026, 12, 25);
        assert_eq!(calculate_streak_days(&[], today), 0);
        assert_eq!(
            calculate_streak_days(&[today, today - 1, today - 2, today - 4], today),
            3
        );
        // Still counts streak ending yesterday when today has no completed session yet.
        assert_eq!(calculate_streak_days(&[today - 1, today - 2], today), 2);
        // Gap yesterday resets streak to 0.
        assert_eq!(calculate_streak_days(&[today - 2, today - 3], today), 0);
    }
}
