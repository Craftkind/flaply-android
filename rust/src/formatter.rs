/// Zero-allocation stack-buffered display output for countdowns, clocks, and stopwatches.
/// Replaces Flaply's 5x `SimpleDateFormat` + `Date` heap allocations per tick.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(C)]
pub struct SplitDigits {
    pub left: [u8; 2],
    pub right: [u8; 2],
    /// Up to 3 ASCII bytes (e.g. `""`, `"05"`, `".43"`, `":05"`).
    pub extra: [u8; 3],
    pub extra_len: u8,
}

impl SplitDigits {
    #[inline]
    pub fn left_str(&self) -> &str {
        core::str::from_utf8(&self.left).unwrap_or("00")
    }

    #[inline]
    pub fn right_str(&self) -> &str {
        core::str::from_utf8(&self.right).unwrap_or("00")
    }

    #[inline]
    pub fn extra_str(&self) -> &str {
        core::str::from_utf8(&self.extra[..self.extra_len as usize]).unwrap_or("")
    }
}

#[inline]
pub const fn two_digits(value: u32) -> [u8; 2] {
    let v = if value > 99 { 99 } else { value };
    [b'0' + (v / 10) as u8, b'0' + (v % 10) as u8]
}

#[inline]
pub const fn split_countdown(total_seconds: i64) -> SplitDigits {
    let safe = if total_seconds < 0 { 0 } else { total_seconds as u64 };
    let hours = (safe / 3600) as u32;
    let minutes = ((safe % 3600) / 60) as u32;
    let seconds = (safe % 60) as u32;

    if hours > 0 {
        let s = two_digits(seconds);
        SplitDigits {
            left: two_digits(hours),
            right: two_digits(minutes),
            extra: [s[0], s[1], 0],
            extra_len: 2,
        }
    } else {
        SplitDigits {
            left: two_digits(minutes),
            right: two_digits(seconds),
            extra: [0; 3],
            extra_len: 0,
        }
    }
}

#[inline]
pub const fn split_stopwatch(elapsed_millis: i64) -> SplitDigits {
    let safe = if elapsed_millis < 0 { 0 } else { elapsed_millis as u64 };
    let total_seconds = safe / 1000;
    let hours = (total_seconds / 3600) as u32;
    let minutes = ((total_seconds % 3600) / 60) as u32;
    let seconds = (total_seconds % 60) as u32;
    let centis = ((safe % 1000) / 10) as u32;

    if hours > 0 {
        let s = two_digits(seconds);
        SplitDigits {
            left: two_digits(hours),
            right: two_digits(minutes),
            extra: [b':', s[0], s[1]],
            extra_len: 3,
        }
    } else {
        let c = two_digits(centis);
        SplitDigits {
            left: two_digits(minutes),
            right: two_digits(seconds),
            extra: [b'.', c[0], c[1]],
            extra_len: 3,
        }
    }
}

pub fn format_duration_readable(total_seconds: u32, out: &mut String) {
    use core::fmt::Write;
    out.clear();
    let h = total_seconds / 3600;
    let m = (total_seconds % 3600) / 60;
    let s = total_seconds % 60;
    if h > 0 {
        let _ = write!(out, "{}h", h);
    }
    if m > 0 {
        if !out.is_empty() {
            out.push(' ');
        }
        let _ = write!(out, "{}m", m);
    }
    if s > 0 || (h == 0 && m == 0) {
        if !out.is_empty() {
            out.push(' ');
        }
        let _ = write!(out, "{}s", s);
    }
}

pub fn format_stopwatch_compact(elapsed_millis: i64, out: &mut String) {
    use core::fmt::Write;
    out.clear();
    let safe = elapsed_millis.max(0) as u64;
    let total_seconds = safe / 1000;
    let hours = total_seconds / 3600;
    let minutes = (total_seconds % 3600) / 60;
    let seconds = total_seconds % 60;
    let centis = (safe % 1000) / 10;

    if hours > 0 {
        let _ = write!(out, "{}:{:02}:{:02}", hours, minutes, seconds);
    } else {
        let _ = write!(out, "{:02}:{:02}.{:02}", minutes, seconds, centis);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn split_countdown_matches_kotlin_behavior() {
        let short = split_countdown(25 * 60 + 7);
        assert_eq!(short.left_str(), "25");
        assert_eq!(short.right_str(), "07");
        assert_eq!(short.extra_str(), "");

        let long = split_countdown(3665);
        assert_eq!(long.left_str(), "01");
        assert_eq!(long.right_str(), "01");
        assert_eq!(long.extra_str(), "05");
    }

    #[test]
    fn split_stopwatch_matches_kotlin_behavior() {
        let under = split_stopwatch(65_430);
        assert_eq!(under.left_str(), "01");
        assert_eq!(under.right_str(), "05");
        assert_eq!(under.extra_str(), ".43");

        let over = split_stopwatch(3_665_120);
        assert_eq!(over.left_str(), "01");
        assert_eq!(over.right_str(), "01");
        assert_eq!(over.extra_str(), ":05");
    }

    #[test]
    fn readable_and_compact_formatting() {
        let mut buf = String::new();
        format_duration_readable(25 * 60, &mut buf);
        assert_eq!(buf, "25m");
        format_duration_readable(3600 + 300 + 30, &mut buf);
        assert_eq!(buf, "1h 5m 30s");
        format_duration_readable(0, &mut buf);
        assert_eq!(buf, "0s");

        format_stopwatch_compact(12_450, &mut buf);
        assert_eq!(buf, "00:12.45");
        format_stopwatch_compact(3_665_000, &mut buf);
        assert_eq!(buf, "1:01:05");
    }
}
