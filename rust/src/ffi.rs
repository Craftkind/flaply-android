//! Flat C ABI entry points so Android (via JNI or NDK) or a native UI shell can drive
//! `flaply-core` without passing JSON strings or allocating boxed JVM objects.

use crate::audio::AudioSynth;
use crate::formatter::{split_countdown, split_stopwatch, SplitDigits};
use crate::model::{AmbientSoundType, DayMask};
use crate::palette::{extract_palette_rgba, ExtractedPalette};
use crate::scheduler::{calculate_streak_days, compute_next_trigger_millis};

#[no_mangle]
pub extern "C" fn flaply_split_countdown(total_seconds: i64) -> SplitDigits {
    split_countdown(total_seconds)
}

#[no_mangle]
pub extern "C" fn flaply_split_stopwatch(elapsed_millis: i64) -> SplitDigits {
    split_stopwatch(elapsed_millis)
}

#[no_mangle]
pub extern "C" fn flaply_next_alarm_trigger_ms(
    hour: u8,
    minute: u8,
    repeat_day_mask: u8,
    now_utc_ms: i64,
    tz_offset_minutes: i32,
) -> i64 {
    compute_next_trigger_millis(
        hour,
        minute,
        DayMask(repeat_day_mask),
        now_utc_ms,
        tz_offset_minutes,
    )
}

/// # Safety
/// `rgba_ptr` must be valid for reads of `rgba_len` bytes.
#[no_mangle]
pub unsafe extern "C" fn flaply_extract_palette(
    rgba_ptr: *const u8,
    rgba_len: usize,
) -> ExtractedPalette {
    if rgba_ptr.is_null() || rgba_len < 4 {
        return extract_palette_rgba(&[]);
    }
    let slice = unsafe { core::slice::from_raw_parts(rgba_ptr, rgba_len) };
    extract_palette_rgba(slice)
}

/// Creates a heap-allocated `AudioSynth` owned by the caller (free with `flaply_synth_free`).
#[no_mangle]
pub extern "C" fn flaply_synth_new(sample_rate: u32) -> *mut AudioSynth {
    Box::into_raw(Box::new(AudioSynth::new(sample_rate)))
}

/// # Safety
/// `synth` must be null or a pointer returned by `flaply_synth_new` not yet freed.
#[no_mangle]
pub unsafe extern "C" fn flaply_synth_free(synth: *mut AudioSynth) {
    if !synth.is_null() {
        drop(unsafe { Box::from_raw(synth) });
    }
}

/// # Safety
/// `synth` must be a valid pointer from `flaply_synth_new` and `out_ptr` must be writable
/// for `out_len` `i16` elements.
#[no_mangle]
pub unsafe extern "C" fn flaply_synth_fill(
    synth: *mut AudioSynth,
    sound_type: u8,
    volume: f32,
    out_ptr: *mut i16,
    out_len: usize,
) {
    if synth.is_null() || out_ptr.is_null() || out_len == 0 {
        return;
    }
    let kind = match sound_type {
        1 => AmbientSoundType::Rain,
        2 => AmbientSoundType::DeepBrown,
        3 => AmbientSoundType::WhiteNoise,
        4 => AmbientSoundType::FocusPad,
        _ => AmbientSoundType::None,
    };
    let s = unsafe { &mut *synth };
    let buf = unsafe { core::slice::from_raw_parts_mut(out_ptr, out_len) };
    s.fill_ambient(kind, volume, buf);
}

/// # Safety
/// `active_days_ptr` must be valid for reads of `active_days_len` `i64` elements.
#[no_mangle]
pub unsafe extern "C" fn flaply_calculate_streak_days(
    active_days_ptr: *const i64,
    active_days_len: usize,
    today_day_index: i64,
) -> u32 {
    if active_days_ptr.is_null() || active_days_len == 0 {
        return 0;
    }
    let slice = unsafe { core::slice::from_raw_parts(active_days_ptr, active_days_len) };
    calculate_streak_days(slice, today_day_index)
}
