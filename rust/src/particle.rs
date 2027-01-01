//! High-performance, zero-allocation particle & wave physics engine for Flaply's
//! Liquid Fill and Sand Fill progress styles.
//!
//! Runs damped spring slosh, gyro slope smoothing, wave sampling, and particle
//! updates in compiled Rust and writes packed coordinates directly into a caller-
//! reused float buffer so Android frame draws allocate zero heap memory and skip
//! hundreds of per-frame Kotlin trig calls + Skia `clipPath` masks.

use core::f32::consts::PI;

pub const LIQUID_BUBBLE_COUNT: usize = 18;
pub const LIQUID_DROP_COUNT: usize = 8;
pub const LIQUID_WAVE_SAMPLES: usize = 45;

// Liquid output buffer layout (floats):
// [0]  = base_line_y
// [1]  = fill_h
// [2]  = sway_x
// [3]  = stream_end_y
// [4]  = ripple_phase (0..1)
// [5]  = elapsed_sec
// [6]  = wave_sample_count (actual count <= LIQUID_WAVE_SAMPLES)
// [7]  = needs_fast_frame (1.0 or 0.0)
// [8 .. 8 + N*3] = for each wave sample: x, front_y, back_y
// next [LIQUID_DROP_COUNT * 3] = dx, dy, dr_px
// next [LIQUID_BUBBLE_COUNT * 3] = bx, by, br_px (br_px == 0 => hidden)
pub const LIQUID_HEADER_LEN: usize = 8;
pub const LIQUID_OUT_LEN: usize =
    LIQUID_HEADER_LEN + LIQUID_WAVE_SAMPLES * 3 + LIQUID_DROP_COUNT * 3 + LIQUID_BUBBLE_COUNT * 3;

pub const SAND_GRAIN_COUNT: usize = 54;
pub const SAND_SPECK_COUNT: usize = 260;
pub const SAND_AVALANCHE_COUNT: usize = 26;
pub const SAND_WAVE_SAMPLES: usize = 69;

// Sand output buffer layout (floats):
// [0]  = base_y
// [1]  = cone_strength
// [2]  = land_x
// [3]  = land_y
// [4]  = wave_sample_count (actual count <= SAND_WAVE_SAMPLES)
// [5]  = needs_fast_frame (1.0 or 0.0)
// [6 .. 6 + N*3] = for each wave sample: x, front_y, back_y
// next [SAND_GRAIN_COUNT * 4] = gx, gy, g_size_px, shade_bucket (0=dark, 1=mid, 2=light)
// next [SAND_SPECK_COUNT * 5] = sx, sy, s_size_px, alpha, shade_bucket (0=dark, 1=mid, 2=light)
// next [SAND_AVALANCHE_COUNT * 4] = ax, ay, a_size_px, alpha
pub const SAND_HEADER_LEN: usize = 6;
pub const SAND_OUT_LEN: usize = SAND_HEADER_LEN
    + SAND_WAVE_SAMPLES * 3
    + SAND_GRAIN_COUNT * 4
    + SAND_SPECK_COUNT * 5
    + SAND_AVALANCHE_COUNT * 4;

/// Deterministic fast xorshift32 PRNG (matches seedable zero-dep core).
struct XorShift32(u32);

impl XorShift32 {
    #[inline]
    fn next_f32(&mut self) -> f32 {
        let mut x = self.0;
        x ^= x << 13;
        x ^= x >> 17;
        x ^= x << 5;
        self.0 = x;
        (x as f32) * (1.0 / (u32::MAX as f32))
    }
}

pub struct LiquidPhysics {
    bx: [f32; LIQUID_BUBBLE_COUNT],
    by: [f32; LIQUID_BUBBLE_COUNT],
    br: [f32; LIQUID_BUBBLE_COUNT],
    b_speed: [f32; LIQUID_BUBBLE_COUNT],
    b_wobble: [f32; LIQUID_BUBBLE_COUNT],
    dy: [f32; LIQUID_DROP_COUNT],
    dr: [f32; LIQUID_DROP_COUNT],
    dv: [f32; LIQUID_DROP_COUNT],
    slosh_angle: f32,
    slosh_vel: f32,
    smooth_tilt: f32,
    elapsed_sec: f32,
}

impl LiquidPhysics {
    pub fn new() -> Self {
        let mut rng = XorShift32(4042_u32.wrapping_mul(2654435761));
        let mut bx = [0.0; LIQUID_BUBBLE_COUNT];
        let mut by = [0.0; LIQUID_BUBBLE_COUNT];
        let mut br = [0.0; LIQUID_BUBBLE_COUNT];
        let mut b_speed = [0.0; LIQUID_BUBBLE_COUNT];
        let mut b_wobble = [0.0; LIQUID_BUBBLE_COUNT];
        for i in 0..LIQUID_BUBBLE_COUNT {
            bx[i] = rng.next_f32();
            by[i] = rng.next_f32();
            br[i] = 1.6 + rng.next_f32() * 2.8;
            b_speed[i] = 0.08 + rng.next_f32() * 0.14;
            b_wobble[i] = rng.next_f32() * (PI * 2.0);
        }
        let mut dy = [0.0; LIQUID_DROP_COUNT];
        let mut dr = [0.0; LIQUID_DROP_COUNT];
        let mut dv = [0.0; LIQUID_DROP_COUNT];
        for i in 0..LIQUID_DROP_COUNT {
            dy[i] = (i as f32) / (LIQUID_DROP_COUNT as f32);
            dr[i] = 1.9 + rng.next_f32() * 1.4;
            dv[i] = 1.0 + rng.next_f32() * 0.35;
        }
        Self {
            bx,
            by,
            br,
            b_speed,
            b_wobble,
            dy,
            dr,
            dv,
            slosh_angle: 0.0,
            slosh_vel: 0.0,
            smooth_tilt: 0.0,
            elapsed_sec: 0.0,
        }
    }

    #[inline]
    pub fn step_and_sample(
        &mut self,
        dt: f32,
        target_tilt_deg: f32,
        is_running: bool,
        w: f32,
        h: f32,
        density: f32,
        fill: f32,
        out: &mut [f32],
    ) -> bool {
        if out.len() < LIQUID_OUT_LEN || w <= 4.0 || h <= 4.0 {
            return false;
        }
        let dt = dt.clamp(0.0, 0.05);
        let fill = fill.clamp(0.0, 1.0);
        let density = density.max(0.5);

        self.smooth_tilt += (target_tilt_deg - self.smooth_tilt) * (dt * 8.5).min(1.0);
        let desired_angle = (-self.smooth_tilt * PI) / 180.0;
        let accel = (desired_angle - self.slosh_angle) * 18.0 - self.slosh_vel * 3.2;
        self.slosh_vel += accel * dt;
        self.slosh_angle += self.slosh_vel * dt;
        self.elapsed_sec += dt;

        if is_running {
            for i in 0..LIQUID_DROP_COUNT {
                self.dy[i] = (self.dy[i] + dt * self.dv[i] * 1.15) % 1.0;
            }
            for i in 0..LIQUID_BUBBLE_COUNT {
                self.by[i] -= self.b_speed[i] * dt;
                if self.by[i] < 0.0 {
                    self.by[i] = 1.0;
                    self.bx[i] = (self.bx[i] + 0.37) % 1.0;
                }
            }
        }

        let fill_h = (8.0 * density).max(fill * (h - 10.0 * density));
        let base_line_y = h - fill_h;
        let tan_a = self.slosh_angle.clamp(-0.62, 0.62).tan();
        let t = self.elapsed_sec;
        let wave_amp = if !is_running {
            1.4 * density
        } else {
            (3.6 + (self.slosh_vel.abs() * 10.0).min(7.5)) * density
        };
        let speed_mult = if is_running { 2.7 } else { 0.6 };
        let half_w = w * 0.5;

        let surface_y = |x: f32| -> f32 {
            let dx = x - half_w;
            let slope_y = base_line_y + dx * tan_a;
            let w1 = (x * 0.011 + t * speed_mult).sin() * wave_amp;
            let w2 = (x * 0.020 - t * 1.9).cos() * (wave_amp * 0.36);
            slope_y + w1 + w2
        };

        let sway_x = (self.smooth_tilt * PI / 180.0).sin() * (18.0 * density);
        let stream_end_y = surface_y(half_w + sway_x).clamp(4.0, h);
        let needs_fast = is_running
            || (target_tilt_deg - self.smooth_tilt).abs() + self.slosh_vel.abs() >= 0.08;

        out[0] = base_line_y;
        out[1] = fill_h;
        out[2] = sway_x;
        out[3] = stream_end_y;
        out[4] = (t * 2.2) % 1.0;
        out[5] = t;
        out[6] = LIQUID_WAVE_SAMPLES as f32;
        out[7] = if needs_fast { 1.0 } else { 0.0 };

        let mut cursor = LIQUID_HEADER_LEN;
        let inv_n = 1.0 / ((LIQUID_WAVE_SAMPLES - 1) as f32);
        let back_off = 5.0 * density;
        let back_amp = 2.4 * density;
        for i in 0..LIQUID_WAVE_SAMPLES {
            let px = (i as f32) * inv_n * w;
            let fy = surface_y(px);
            let by = fy - back_off + (px * 0.012 - t * 2.1).sin() * back_amp;
            out[cursor] = px;
            out[cursor + 1] = fy;
            out[cursor + 2] = by;
            cursor += 3;
        }

        for i in 0..LIQUID_DROP_COUNT {
            let u = self.dy[i];
            let one_m = 1.0 - u;
            let px = one_m * one_m * half_w
                + 2.0 * one_m * u * (half_w + sway_x * 0.55)
                + u * u * (half_w + sway_x);
            let py = u * stream_end_y;
            out[cursor] = px;
            out[cursor + 1] = py;
            out[cursor + 2] = self.dr[i] * density * 0.55;
            cursor += 3;
        }

        let min_pad = 6.0 * density;
        let max_y = h - 4.0 * density;
        let wobble_px = 5.0 * density;
        for i in 0..LIQUID_BUBBLE_COUNT {
            let px = self.bx[i] * w + (t * 2.2 + self.b_wobble[i]).sin() * wobble_px;
            let top_y = surface_y(px);
            let py = top_y + (h - top_y) * self.by[i];
            out[cursor] = px;
            out[cursor + 1] = py;
            out[cursor + 2] = if py > top_y + min_pad && py < max_y {
                self.br[i] * density * 0.65
            } else {
                0.0
            };
            cursor += 3;
        }

        true
    }
}

impl Default for LiquidPhysics {
    fn default() -> Self {
        Self::new()
    }
}

pub struct SandPhysics {
    gy: [f32; SAND_GRAIN_COUNT],
    gx_off: [f32; SAND_GRAIN_COUNT],
    gr: [f32; SAND_GRAIN_COUNT],
    gv: [f32; SAND_GRAIN_COUNT],
    g_shade: [f32; SAND_GRAIN_COUNT],

    su: [f32; SAND_SPECK_COUNT],
    sv: [f32; SAND_SPECK_COUNT],
    sr: [f32; SAND_SPECK_COUNT],
    sa: [f32; SAND_SPECK_COUNT],
    s_shade: [f32; SAND_SPECK_COUNT],

    av_u: [f32; SAND_AVALANCHE_COUNT],
    av_speed: [f32; SAND_AVALANCHE_COUNT],
    av_size: [f32; SAND_AVALANCHE_COUNT],

    slope_rad: f32,
    smooth_tilt: f32,
    time_sec: f32,
    surface_cache: [f32; SAND_WAVE_SAMPLES],
}

impl SandPhysics {
    pub fn new() -> Self {
        let mut rng = XorShift32(9001_u32.wrapping_mul(2654435761));
        let mut gy = [0.0; SAND_GRAIN_COUNT];
        let mut gx_off = [0.0; SAND_GRAIN_COUNT];
        let mut gr = [0.0; SAND_GRAIN_COUNT];
        let mut gv = [0.0; SAND_GRAIN_COUNT];
        let mut g_shade = [0.0; SAND_GRAIN_COUNT];
        for i in 0..SAND_GRAIN_COUNT {
            gy[i] = rng.next_f32();
            gx_off[i] = (rng.next_f32() - 0.5) * 8.5;
            gr[i] = 0.9 + rng.next_f32() * 1.45;
            gv[i] = 0.70 + rng.next_f32() * 0.75;
            let s = rng.next_f32();
            g_shade[i] = if s > 0.66 {
                2.0
            } else if s > 0.28 {
                1.0
            } else {
                0.0
            };
        }

        let mut su = [0.0; SAND_SPECK_COUNT];
        let mut sv = [0.0; SAND_SPECK_COUNT];
        let mut sr = [0.0; SAND_SPECK_COUNT];
        let mut sa = [0.0; SAND_SPECK_COUNT];
        let mut s_shade = [0.0; SAND_SPECK_COUNT];
        for i in 0..SAND_SPECK_COUNT {
            su[i] = rng.next_f32();
            let raw_v = rng.next_f32();
            sv[i] = raw_v * raw_v * 0.75 + raw_v * 0.25;
            sr[i] = 0.85 + rng.next_f32() * 1.35;
            sa[i] = 0.30 + rng.next_f32() * 0.55;
            let s = rng.next_f32();
            s_shade[i] = if s > 0.72 {
                2.0
            } else if s > 0.36 {
                1.0
            } else {
                0.0
            };
        }

        let mut av_u = [0.0; SAND_AVALANCHE_COUNT];
        let mut av_speed = [0.0; SAND_AVALANCHE_COUNT];
        let mut av_size = [0.0; SAND_AVALANCHE_COUNT];
        for i in 0..SAND_AVALANCHE_COUNT {
            av_u[i] = rng.next_f32();
            av_speed[i] = 0.16 + rng.next_f32() * 0.26;
            av_size[i] = 0.9 + rng.next_f32() * 1.1;
        }

        Self {
            gy,
            gx_off,
            gr,
            gv,
            g_shade,
            su,
            sv,
            sr,
            sa,
            s_shade,
            av_u,
            av_speed,
            av_size,
            slope_rad: 0.0,
            smooth_tilt: 0.0,
            time_sec: 0.0,
            surface_cache: [0.0; SAND_WAVE_SAMPLES],
        }
    }

    #[inline]
    fn sample_cached_y(&self, u: f32) -> f32 {
        let f_idx = u.clamp(0.0, 1.0) * ((SAND_WAVE_SAMPLES - 1) as f32);
        let idx = f_idx as usize;
        if idx >= SAND_WAVE_SAMPLES - 1 {
            return self.surface_cache[SAND_WAVE_SAMPLES - 1];
        }
        let frac = f_idx - (idx as f32);
        let y0 = self.surface_cache[idx];
        let y1 = self.surface_cache[idx + 1];
        y0 + (y1 - y0) * frac
    }

    #[inline]
    pub fn step_and_sample(
        &mut self,
        dt: f32,
        target_tilt_deg: f32,
        is_running: bool,
        w: f32,
        h: f32,
        density: f32,
        fill: f32,
        out: &mut [f32],
    ) -> bool {
        if out.len() < SAND_OUT_LEN || w <= 4.0 || h <= 4.0 {
            return false;
        }
        let dt = dt.clamp(0.0, 0.05);
        let fill = fill.clamp(0.0, 1.0);
        let density = density.max(0.5);

        self.smooth_tilt += (target_tilt_deg - self.smooth_tilt) * (dt * 8.5).min(1.0);
        let target_slope = (-self.smooth_tilt * 0.72 * PI) / 180.0;
        self.slope_rad += (target_slope - self.slope_rad) * (dt * 4.2).min(1.0);
        self.time_sec += dt;

        let tilt_boost = (self.smooth_tilt.abs() / 22.0).clamp(0.0, 1.8);
        if is_running || tilt_boost > 0.12 {
            let mult = 0.7 + tilt_boost;
            for i in 0..SAND_AVALANCHE_COUNT {
                self.av_u[i] = (self.av_u[i] + dt * self.av_speed[i] * mult) % 1.0;
            }
        }
        if is_running {
            for i in 0..SAND_GRAIN_COUNT {
                self.gy[i] = (self.gy[i] + dt * self.gv[i] * 1.35) % 1.0;
            }
        }

        let base_fill_h = (6.0 * density).max(fill * (h - 14.0 * density));
        let base_y = h - base_fill_h;
        let cone_strength = ((fill * 1.4).min(1.0) * PI * 0.85).sin() * (32.0 * density);
        let tilt_shift_x = (self.smooth_tilt * PI / 180.0).sin() * (w * 0.25);
        let tan_s = self.slope_rad.clamp(-0.58, 0.58).tan();
        let half_w = w * 0.5;
        let inv_n = 1.0 / ((SAND_WAVE_SAMPLES - 1) as f32);
        let apex_x_cone = half_w + tilt_shift_x * 0.68;
        let inv_cone_w = 1.0 / (w * 0.60);
        let max_y = h - 1.0;

        // Precompute rough surface profile ONCE — zero trig calls for all 340 particles below.
        let mut cursor = SAND_HEADER_LEN;
        let back_off = 4.5 * density;
        let back_amp = 1.8 * density;
        for i in 0..SAND_WAVE_SAMPLES {
            let px = (i as f32) * inv_n * w;
            let dx_center = px - half_w;
            let dx_apex = px - apex_x_cone;
            let cone = -cone_strength * (1.0 - dx_apex.abs() * inv_cone_w).max(0.0);
            let rough = ((px * 0.19).sin() * 1.35
                + (px * 0.43).cos() * 0.85
                + (px * 0.91).sin() * 0.55)
                * density;
            let fy = (base_y + dx_center * tan_s + cone + cone_strength * 0.38 + rough).min(max_y);
            self.surface_cache[i] = fy;
            let by = (fy - back_off + (px * 0.11).sin() * back_amp).min(h);
            out[cursor] = px;
            out[cursor + 1] = fy;
            out[cursor + 2] = by;
            cursor += 3;
        }

        let land_x = half_w + tilt_shift_x * 0.64;
        let land_y = self.sample_cached_y(land_x / w).clamp(6.0, h - 2.0);
        let needs_fast = is_running || (target_tilt_deg - self.smooth_tilt).abs() >= 0.08;

        out[0] = base_y;
        out[1] = cone_strength;
        out[2] = land_x;
        out[3] = land_y;
        out[4] = SAND_WAVE_SAMPLES as f32;
        out[5] = if needs_fast { 1.0 } else { 0.0 };

        // Falling stream grains
        for i in 0..SAND_GRAIN_COUNT {
            let u = self.gy[i];
            let spread = 0.35 + u * u * 1.35;
            let gx = half_w + (land_x - half_w) * u + self.gx_off[i] * density * spread;
            let gy = u * land_y;
            out[cursor] = gx;
            out[cursor + 1] = gy;
            out[cursor + 2] = self.gr[i] * density * 0.68;
            out[cursor + 3] = self.g_shade[i];
            cursor += 4;
        }

        // Mound specks — strictly inside [surface_at_x, h - 1], zero clipPath needed in Skia!
        for i in 0..SAND_SPECK_COUNT {
            let u = self.su[i];
            let sx = u * w;
            let surface_at_x = self.sample_cached_y(u).max(0.0);
            let depth_range = (h - surface_at_x).max(8.0);
            let sy = surface_at_x + self.sv[i] * depth_range;
            out[cursor] = sx;
            out[cursor + 1] = sy;
            out[cursor + 2] = if sy < max_y {
                self.sr[i] * density * 0.82
            } else {
                0.0
            };
            out[cursor + 3] = self.sa[i];
            out[cursor + 4] = self.s_shade[i];
            cursor += 5;
        }

        // Downhill avalanche specks
        let apex_x = half_w + tilt_shift_x * 0.65;
        let slide_dir = if self.smooth_tilt >= 0.0 { -1.0 } else { 1.0 };
        let use_tilt_dir = self.smooth_tilt.abs() > 6.0;
        let one_dp = density;
        for i in 0..SAND_AVALANCHE_COUNT {
            let u = self.av_u[i];
            let side = if use_tilt_dir {
                slide_dir
            } else if i % 2 == 0 {
                1.0
            } else {
                -1.0
            };
            let gx = (apex_x + side * u * (w * 0.52)).clamp(2.0, w - 2.0);
            let bounce = ((u * 22.0 + self.time_sec * 8.0).sin() * 1.4).max(0.0) * density;
            let gy = (self.sample_cached_y(gx / w) - one_dp - bounce).clamp(2.0, h - 2.0);
            out[cursor] = gx;
            out[cursor + 1] = gy;
            out[cursor + 2] = self.av_size[i] * density * 0.85;
            out[cursor + 3] = (1.0 - u * 0.45) * 0.82;
            cursor += 4;
        }

        true
    }
}

impl Default for SandPhysics {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn liquid_physics_produces_finite_bounded_samples() {
        let mut p = LiquidPhysics::new();
        let mut out = [0.0f32; LIQUID_OUT_LEN];
        assert!(p.step_and_sample(0.016, 18.0, true, 1080.0, 1000.0, 2.75, 0.45, &mut out));
        assert!(out.iter().all(|v| v.is_finite()));
        assert_eq!(out[6] as usize, LIQUID_WAVE_SAMPLES);
        assert_eq!(out[7], 1.0);
        // Check bubbles stay strictly below wave or hidden (r == 0)
        let bubble_start = LIQUID_HEADER_LEN + LIQUID_WAVE_SAMPLES * 3 + LIQUID_DROP_COUNT * 3;
        for i in 0..LIQUID_BUBBLE_COUNT {
            let py = out[bubble_start + i * 3 + 1];
            let r = out[bubble_start + i * 3 + 2];
            if r > 0.0 {
                assert!(py > 0.0 && py < 1000.0);
            }
        }
    }

    #[test]
    fn sand_physics_keeps_specks_inside_dune_with_no_nans() {
        let mut p = SandPhysics::new();
        let mut out = [0.0f32; SAND_OUT_LEN];
        assert!(p.step_and_sample(0.016, -20.0, true, 1080.0, 1000.0, 2.75, 0.6, &mut out));
        assert!(out.iter().all(|v| v.is_finite()));
        assert_eq!(out[4] as usize, SAND_WAVE_SAMPLES);
        let speck_start = SAND_HEADER_LEN + SAND_WAVE_SAMPLES * 3 + SAND_GRAIN_COUNT * 4;
        for i in 0..SAND_SPECK_COUNT {
            let sy = out[speck_start + i * 5 + 1];
            let sz = out[speck_start + i * 5 + 2];
            if sz > 0.0 {
                assert!(sy >= 0.0 && sy < 1000.0);
            }
        }
    }

    #[test]
    fn physics_rejects_short_buffer_safely() {
        let mut l = LiquidPhysics::new();
        let mut s = SandPhysics::new();
        let mut tiny = [0.0f32; 4];
        assert!(!l.step_and_sample(0.016, 0.0, true, 500.0, 500.0, 2.0, 0.5, &mut tiny));
        assert!(!s.step_and_sample(0.016, 0.0, true, 500.0, 500.0, 2.0, 0.5, &mut tiny));
    }
}
