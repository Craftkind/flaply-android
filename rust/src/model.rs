/// Compact 1-byte bitmask for repeating alarm days (bit 0 = Sunday .. bit 6 = Saturday),
/// replacing Kotlin's heap-allocated `Set<Int>` of boxed integers.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
#[repr(transparent)]
pub struct DayMask(pub u8);

impl DayMask {
    pub const NONE: Self = Self(0);
    pub const SUNDAY: Self = Self(1 << 0);
    pub const MONDAY: Self = Self(1 << 1);
    pub const TUESDAY: Self = Self(1 << 2);
    pub const WEDNESDAY: Self = Self(1 << 3);
    pub const THURSDAY: Self = Self(1 << 4);
    pub const FRIDAY: Self = Self(1 << 5);
    pub const SATURDAY: Self = Self(1 << 6);

    pub const WEEKDAYS: Self = Self(0b011_1110);
    pub const WEEKENDS: Self = Self(0b100_0001);
    pub const ALL_DAYS: Self = Self(0b111_1111);

    #[inline]
    pub const fn is_empty(self) -> bool {
        (self.0 & 0x7F) == 0
    }

    #[inline]
    pub const fn contains_dow(self, dow_sun0: u8) -> bool {
        ((self.0 >> (dow_sun0 % 7)) & 1) == 1
    }

    #[inline]
    pub const fn from_preset(preset: AlarmRepeatPreset) -> Self {
        match preset {
            AlarmRepeatPreset::Once => Self::NONE,
            AlarmRepeatPreset::EveryDay => Self::ALL_DAYS,
            AlarmRepeatPreset::Weekdays => Self::WEEKDAYS,
            AlarmRepeatPreset::Weekends => Self::WEEKENDS,
            AlarmRepeatPreset::Custom => Self::NONE,
        }
    }

    #[inline]
    pub const fn preset(self) -> AlarmRepeatPreset {
        match self.0 & 0x7F {
            0 => AlarmRepeatPreset::Once,
            0b111_1111 => AlarmRepeatPreset::EveryDay,
            0b011_1110 => AlarmRepeatPreset::Weekdays,
            0b100_0001 => AlarmRepeatPreset::Weekends,
            _ => AlarmRepeatPreset::Custom,
        }
    }

    /// Formats a human-readable repeat summary without allocating when matching a preset.
    pub fn write_summary(self, buf: &mut String) {
        buf.clear();
        match self.preset() {
            AlarmRepeatPreset::Once => buf.push_str("Only once"),
            AlarmRepeatPreset::EveryDay => buf.push_str("Every day"),
            AlarmRepeatPreset::Weekdays => buf.push_str("Weekdays"),
            AlarmRepeatPreset::Weekends => buf.push_str("Weekends"),
            AlarmRepeatPreset::Custom => {
                const NAMES: [&str; 7] = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
                let mut first = true;
                for dow in 0..7u8 {
                    if self.contains_dow(dow) {
                        if !first {
                            buf.push(' ');
                        }
                        buf.push_str(NAMES[dow as usize]);
                        first = false;
                    }
                }
            }
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum AlarmRepeatPreset {
    Once = 0,
    EveryDay = 1,
    Weekdays = 2,
    Weekends = 3,
    Custom = 4,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(C)]
pub struct Hour12 {
    pub hour: u8,
    pub is_pm: bool,
}

#[inline]
pub const fn hour24_to_12(hour24: i32) -> Hour12 {
    let normalized = hour24.rem_euclid(24) as u8;
    let h = normalized % 12;
    Hour12 {
        hour: if h == 0 { 12 } else { h },
        is_pm: normalized >= 12,
    }
}

#[inline]
pub const fn hour12_to_24(hour12: u8, is_pm: bool) -> u8 {
    let clamped = if hour12 < 1 {
        1
    } else if hour12 > 12 {
        12
    } else {
        hour12
    };
    (clamped % 12) + if is_pm { 12 } else { 0 }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum AmbientSoundType {
    None = 0,
    Rain = 1,
    DeepBrown = 2,
    WhiteNoise = 3,
    FocusPad = 4,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum PomodoroPhase {
    Focus = 0,
    ShortBreak = 1,
    LongBreak = 2,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum TimerRunState {
    Idle = 0,
    Running = 1,
    Paused = 2,
    Finished = 3,
}

/// Compact stopwatch lap record (16 bytes vs boxed JVM object + header).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(C)]
pub struct StopwatchLap {
    pub index: u32,
    pub lap_millis: u64,
    pub total_millis: u64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PomodoroState {
    pub phase: PomodoroPhase,
    pub cycle_index: u8,
    pub cycles_before_long_break: u8,
    pub focus_seconds: u32,
    pub short_break_seconds: u32,
    pub long_break_seconds: u32,
    pub total_seconds: u32,
    pub remaining_seconds: u32,
    pub run_state: TimerRunState,
}

impl Default for PomodoroState {
    fn default() -> Self {
        Self {
            phase: PomodoroPhase::Focus,
            cycle_index: 1,
            cycles_before_long_break: 4,
            focus_seconds: 25 * 60,
            short_break_seconds: 5 * 60,
            long_break_seconds: 15 * 60,
            total_seconds: 25 * 60,
            remaining_seconds: 25 * 60,
            run_state: TimerRunState::Idle,
        }
    }
}

impl PomodoroState {
    #[inline]
    pub fn progress(&self) -> f32 {
        if self.total_seconds == 0 {
            return 0.0;
        }
        ((self.total_seconds.saturating_sub(self.remaining_seconds)) as f32
            / self.total_seconds as f32)
            .clamp(0.0, 1.0)
    }

    /// Advances to the next phase when a session finishes.
    /// Returns `true` if a focus session was completed.
    pub fn advance_phase(&mut self) -> bool {
        match self.phase {
            PomodoroPhase::Focus => {
                if self.cycle_index >= self.cycles_before_long_break.max(1) {
                    self.phase = PomodoroPhase::LongBreak;
                    self.total_seconds = self.long_break_seconds;
                } else {
                    self.phase = PomodoroPhase::ShortBreak;
                    self.total_seconds = self.short_break_seconds;
                }
                self.remaining_seconds = self.total_seconds;
                self.run_state = TimerRunState::Idle;
                true
            }
            PomodoroPhase::ShortBreak => {
                self.phase = PomodoroPhase::Focus;
                self.cycle_index = self.cycle_index.saturating_add(1);
                self.total_seconds = self.focus_seconds;
                self.remaining_seconds = self.total_seconds;
                self.run_state = TimerRunState::Idle;
                false
            }
            PomodoroPhase::LongBreak => {
                self.phase = PomodoroPhase::Focus;
                self.cycle_index = 1;
                self.total_seconds = self.focus_seconds;
                self.remaining_seconds = self.total_seconds;
                self.run_state = TimerRunState::Idle;
                false
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hour_conversion_round_trips_all_24_hours() {
        for h in 0..24u8 {
            let h12 = hour24_to_12(h as i32);
            assert!((1..=12).contains(&h12.hour));
            assert_eq!(hour12_to_24(h12.hour, h12.is_pm), h);
        }
        assert_eq!(hour24_to_12(0), Hour12 { hour: 12, is_pm: false });
        assert_eq!(hour24_to_12(12), Hour12 { hour: 12, is_pm: true });
        assert_eq!(hour24_to_12(19), Hour12 { hour: 7, is_pm: true });
    }

    #[test]
    fn day_mask_presets_and_summary() {
        let mut s = String::new();
        DayMask::NONE.write_summary(&mut s);
        assert_eq!(s, "Only once");
        DayMask::ALL_DAYS.write_summary(&mut s);
        assert_eq!(s, "Every day");
        DayMask::WEEKDAYS.write_summary(&mut s);
        assert_eq!(s, "Weekdays");
        DayMask::WEEKENDS.write_summary(&mut s);
        assert_eq!(s, "Weekends");

        let mon_wed = DayMask(DayMask::MONDAY.0 | DayMask::WEDNESDAY.0);
        assert_eq!(mon_wed.preset(), AlarmRepeatPreset::Custom);
        mon_wed.write_summary(&mut s);
        assert_eq!(s, "Mon Wed");
    }

    #[test]
    fn pomodoro_cycle_transitions() {
        let mut p = PomodoroState {
            cycles_before_long_break: 2,
            ..Default::default()
        };
        assert!(p.advance_phase());
        assert_eq!(p.phase, PomodoroPhase::ShortBreak);
        assert!(!p.advance_phase());
        assert_eq!(p.phase, PomodoroPhase::Focus);
        assert_eq!(p.cycle_index, 2);
        assert!(p.advance_phase());
        assert_eq!(p.phase, PomodoroPhase::LongBreak);
        assert!(!p.advance_phase());
        assert_eq!(p.phase, PomodoroPhase::Focus);
        assert_eq!(p.cycle_index, 1);
    }
}
