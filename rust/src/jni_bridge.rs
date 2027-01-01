use crate::audio::AudioSynth;
use crate::calendar::{
    build_month_grid, compute_day_left, compute_solar_times_minutes, sample_falling_pages,
};
use crate::formatter::{split_countdown, split_stopwatch, SplitDigits};
use crate::model::{AmbientSoundType, DayMask};
use crate::palette::extract_palette_rgba;
use crate::particle::{LiquidPhysics, SandPhysics};
use crate::scheduler::{calculate_streak_days, compute_next_trigger_millis};

use jni::objects::{JByteArray, JClass, JFloatArray, JIntArray, JLongArray, JShortArray, ReleaseMode};
use jni::sys::{jboolean, jfloat, jint, jlong, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

/// Packs `SplitDigits` (8 bytes) into a single `jlong` so ticks cross JNI with zero allocation:
/// bytes [0..2]=left, [2..4]=right, [4]=extra_len, [5..8]=extra.
#[inline]
fn pack_split_digits(d: SplitDigits) -> jlong {
    let bytes = [
        d.left[0],
        d.left[1],
        d.right[0],
        d.right[1],
        d.extra_len,
        d.extra[0],
        d.extra[1],
        d.extra[2],
    ];
    i64::from_le_bytes(bytes)
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSplitCountdown(
    _env: JNIEnv,
    _class: JClass,
    total_seconds: jlong,
) -> jlong {
    pack_split_digits(split_countdown(total_seconds))
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSplitStopwatch(
    _env: JNIEnv,
    _class: JClass,
    elapsed_millis: jlong,
) -> jlong {
    pack_split_digits(split_stopwatch(elapsed_millis))
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeNextAlarmTriggerMs(
    _env: JNIEnv,
    _class: JClass,
    hour: jint,
    minute: jint,
    repeat_day_mask: jint,
    now_utc_ms: jlong,
    tz_offset_minutes: jint,
) -> jlong {
    compute_next_trigger_millis(
        hour.clamp(0, 23) as u8,
        minute.clamp(0, 59) as u8,
        DayMask((repeat_day_mask & 0x7F) as u8),
        now_utc_ms,
        tz_offset_minutes,
    )
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeExtractPalette(
    mut env: JNIEnv,
    _class: JClass,
    rgba: JByteArray,
    out_argb: JIntArray,
) -> jboolean {
    let Ok(out_len) = env.get_array_length(&out_argb) else {
        return JNI_FALSE;
    };
    if out_len < 5 {
        return JNI_FALSE;
    }

    let palette = unsafe {
        let Ok(elements) = env.get_array_elements(&rgba, ReleaseMode::NoCopyBack) else {
            return JNI_FALSE;
        };
        let len = elements.len();
        let slice = core::slice::from_raw_parts(elements.as_ptr() as *const u8, len);
        extract_palette_rgba(slice)
    };

    let values: [jint; 5] = [
        palette.primary_bg_argb as jint,
        palette.secondary_bg_argb as jint,
        palette.card_color_argb as jint,
        palette.digit_color_argb as jint,
        palette.accent_color_argb as jint,
    ];
    if env.set_int_array_region(&out_argb, 0, &values).is_ok() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSynthCreate(
    _env: JNIEnv,
    _class: JClass,
    sample_rate: jint,
) -> jlong {
    let sr = sample_rate.max(8_000) as u32;
    Box::into_raw(Box::new(AudioSynth::new(sr))) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSynthDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        // Safety: handle originated from `nativeSynthCreate` and is destroyed once.
        unsafe {
            drop(Box::from_raw(handle as *mut AudioSynth));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSynthFill(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    sound_type: jint,
    volume: jfloat,
    out_pcm: JShortArray,
) {
    if handle == 0 {
        return;
    }
    let kind = match sound_type {
        1 => AmbientSoundType::Rain,
        2 => AmbientSoundType::DeepBrown,
        3 => AmbientSoundType::WhiteNoise,
        4 => AmbientSoundType::FocusPad,
        _ => AmbientSoundType::None,
    };

    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_pcm, ReleaseMode::CopyBack) else {
            return;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        let synth = &mut *(handle as *mut AudioSynth);
        synth.fill_ambient(kind, volume, buf);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeBuildFlipClick(
    mut env: JNIEnv,
    _class: JClass,
    sample_rate: jint,
    out_pcm: JShortArray,
) -> jint {
    let sr = sample_rate.max(8_000) as u32;
    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_pcm, ReleaseMode::CopyBack) else {
            return 0;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        AudioSynth::write_flip_click(sr, buf) as jint
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeCalculateStreakDays(
    mut env: JNIEnv,
    _class: JClass,
    active_days: JLongArray,
    today_day_index: jlong,
) -> jint {
    unsafe {
        let Ok(elements) = env.get_array_elements(&active_days, ReleaseMode::NoCopyBack) else {
            return 0;
        };
        let len = elements.len();
        let slice = core::slice::from_raw_parts(elements.as_ptr(), len);
        calculate_streak_days(slice, today_day_index) as jint
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeLiquidCreate(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    Box::into_raw(Box::new(LiquidPhysics::new())) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeLiquidDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            drop(Box::from_raw(handle as *mut LiquidPhysics));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeLiquidStepAndSample(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    dt: jfloat,
    target_tilt_deg: jfloat,
    is_running: jboolean,
    width: jfloat,
    height: jfloat,
    density: jfloat,
    fill: jfloat,
    out_buf: JFloatArray,
) -> jboolean {
    if handle == 0 {
        return JNI_FALSE;
    }
    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_buf, ReleaseMode::CopyBack) else {
            return JNI_FALSE;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        let phys = &mut *(handle as *mut LiquidPhysics);
        if phys.step_and_sample(
            dt,
            target_tilt_deg,
            is_running == JNI_TRUE,
            width,
            height,
            density,
            fill,
            buf,
        ) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSandCreate(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    Box::into_raw(Box::new(SandPhysics::new())) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSandDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            drop(Box::from_raw(handle as *mut SandPhysics));
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSandStepAndSample(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    dt: jfloat,
    target_tilt_deg: jfloat,
    is_running: jboolean,
    width: jfloat,
    height: jfloat,
    density: jfloat,
    fill: jfloat,
    out_buf: JFloatArray,
) -> jboolean {
    if handle == 0 {
        return JNI_FALSE;
    }
    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_buf, ReleaseMode::CopyBack) else {
            return JNI_FALSE;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        let phys = &mut *(handle as *mut SandPhysics);
        if phys.step_and_sample(
            dt,
            target_tilt_deg,
            is_running == JNI_TRUE,
            width,
            height,
            density,
            fill,
            buf,
        ) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeComputeDayLeft(
    env: JNIEnv,
    _class: JClass,
    now_sec: jlong,
    start_sec: jlong,
    end_sec: jlong,
    out_longs: JLongArray,
) -> jboolean {
    let Ok(len) = env.get_array_length(&out_longs) else {
        return JNI_FALSE;
    };
    if len < 4 {
        return JNI_FALSE;
    }
    let res = compute_day_left(now_sec, start_sec, end_sec);
    let progress_per_mille = (res.progress * 1000.0).round() as jlong;
    let packed: [jlong; 4] = [
        res.status as jlong,
        res.remaining_seconds,
        res.total_seconds,
        progress_per_mille,
    ];
    if env.set_long_array_region(&out_longs, 0, &packed).is_ok() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeBuildMonthGrid(
    mut env: JNIEnv,
    _class: JClass,
    year: jint,
    month: jint,
    week_starts_monday: jboolean,
    out_cells: JIntArray,
) -> jboolean {
    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_cells, ReleaseMode::CopyBack) else {
            return JNI_FALSE;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        if build_month_grid(year, month, week_starts_monday == JNI_TRUE, buf) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeComputeSolarTimes(
    _env: JNIEnv,
    _class: JClass,
    year: jint,
    month: jint,
    day: jint,
    lat_deg: jfloat,
    lon_deg: jfloat,
    tz_offset_minutes: jint,
) -> jlong {
    let (sunrise, sunset, status) =
        compute_solar_times_minutes(year, month, day, lat_deg, lon_deg, tz_offset_minutes);
    ((sunrise as jlong) & 0xFFFF)
        | (((sunset as jlong) & 0xFFFF) << 16)
        | (((status as jlong) & 0xFF) << 32)
}

#[no_mangle]
pub extern "system" fn Java_com_flaply_focus_nativecore_FlaplyNative_nativeSampleFallingPages(
    mut env: JNIEnv,
    _class: JClass,
    progress: jfloat,
    width: jfloat,
    height: jfloat,
    out_buf: JFloatArray,
) -> jboolean {
    unsafe {
        let Ok(mut elements) = env.get_array_elements(&out_buf, ReleaseMode::CopyBack) else {
            return JNI_FALSE;
        };
        let len = elements.len();
        let buf = core::slice::from_raw_parts_mut(elements.as_mut_ptr(), len);
        if sample_falling_pages(progress, width, height, buf) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}
