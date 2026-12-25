/// Zero-heap-allocation dominant palette extractor matching Flaply's `BackgroundColorExtractor.kt`.
/// Operates directly on RGBA8 bytes (e.g. a 48x48 thumbnail) using stack arrays only.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(C)]
pub struct ExtractedPalette {
    pub primary_bg_argb: u32,
    pub secondary_bg_argb: u32,
    pub card_color_argb: u32,
    pub digit_color_argb: u32,
    pub accent_color_argb: u32,
}

pub fn extract_palette_rgba(rgba: &[u8]) -> ExtractedPalette {
    let mut sum_r = 0u64;
    let mut sum_g = 0u64;
    let mut sum_b = 0u64;
    let mut count = 0u64;

    let mut hue_scores = [0.0f32; 24];
    let mut hue_r = [0.0f32; 24];
    let mut hue_g = [0.0f32; 24];
    let mut hue_b = [0.0f32; 24];
    let mut hue_counts = [0u32; 24];

    for px in rgba.chunks_exact(4) {
        let (r, g, b, a) = (px[0], px[1], px[2], px[3]);
        if a < 128 {
            continue;
        }
        sum_r += r as u64;
        sum_g += g as u64;
        sum_b += b as u64;
        count += 1;

        let (h, s, v) = rgb_to_hsv(r, g, b);
        if s > 0.18 && v > 0.20 {
            let bin = ((h / 15.0) as usize).min(23);
            let weight = s * s * (0.4 + v);
            hue_scores[bin] += weight;
            hue_r[bin] += r as f32 * weight;
            hue_g[bin] += g as f32 * weight;
            hue_b[bin] += b as f32 * weight;
            hue_counts[bin] += 1;
        }
    }

    let (avg_r, avg_g, avg_b) = if count > 0 {
        (
            (sum_r / count) as u8,
            (sum_g / count) as u8,
            (sum_b / count) as u8,
        )
    } else {
        (18, 18, 22)
    };

    let mut best_bin: Option<usize> = None;
    let mut best_score = 0.0f32;
    for i in 0..24 {
        if hue_scores[i] > best_score && hue_counts[i] > 2 {
            best_score = hue_scores[i];
            best_bin = Some(i);
        }
    }

    let accent_color_argb = if let Some(bin) = best_bin {
        let w = hue_scores[bin];
        let rr = (hue_r[bin] / w).round().clamp(0.0, 255.0) as u8;
        let gg = (hue_g[bin] / w).round().clamp(0.0, 255.0) as u8;
        let bb = (hue_b[bin] / w).round().clamp(0.0, 255.0) as u8;
        let (ah, mut as_, mut av) = rgb_to_hsv(rr, gg, bb);
        as_ = as_.clamp(0.48, 0.90);
        av = av.clamp(0.76, 0.98);
        hsv_to_argb(ah, as_, av)
    } else {
        let (ah, as_, _) = rgb_to_hsv(avg_r, avg_g, avg_b);
        if as_ < 0.08 {
            0xFFE4E7F0
        } else {
            hsv_to_argb(ah, 0.55, 0.92)
        }
    };

    let (bh, bs, _) = rgb_to_hsv(avg_r, avg_g, avg_b);
    let primary_bg_argb = hsv_to_argb(bh, (bs * 0.65).min(0.45), 0.07);
    let secondary_bg_argb = hsv_to_argb(bh, (bs * 0.75).min(0.55), 0.14);
    let card_color_argb = hsv_to_argb(bh, (bs * 0.55).min(0.38), 0.11);

    let digit_color_argb = if (argb_luminance(card_color_argb) - 0.95).abs() > 0.4 {
        0xFFF5F5F7
    } else {
        0xFF18181B
    };

    ExtractedPalette {
        primary_bg_argb,
        secondary_bg_argb,
        card_color_argb,
        digit_color_argb,
        accent_color_argb,
    }
}

#[inline]
fn rgb_to_hsv(r: u8, g: u8, b: u8) -> (f32, f32, f32) {
    let rf = r as f32 / 255.0;
    let gf = g as f32 / 255.0;
    let bf = b as f32 / 255.0;
    let max = rf.max(gf).max(bf);
    let min = rf.min(gf).min(bf);
    let delta = max - min;

    let h = if delta == 0.0 {
        0.0
    } else if max == rf {
        60.0 * (((gf - bf) / delta).rem_euclid(6.0))
    } else if max == gf {
        60.0 * (((bf - rf) / delta) + 2.0)
    } else {
        60.0 * (((rf - gf) / delta) + 4.0)
    };
    let s = if max == 0.0 { 0.0 } else { delta / max };
    (h, s, max)
}

#[inline]
fn hsv_to_argb(h: f32, s: f32, v: f32) -> u32 {
    let c = v * s;
    let hp = h.rem_euclid(360.0) / 60.0;
    let x = c * (1.0 - (hp.rem_euclid(2.0) - 1.0).abs());
    let (r1, g1, b1) = if hp < 1.0 {
        (c, x, 0.0)
    } else if hp < 2.0 {
        (x, c, 0.0)
    } else if hp < 3.0 {
        (0.0, c, x)
    } else if hp < 4.0 {
        (0.0, x, c)
    } else if hp < 5.0 {
        (x, 0.0, c)
    } else {
        (c, 0.0, x)
    };
    let m = v - c;
    let r = ((r1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    let g = ((g1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    let b = ((b1 + m) * 255.0).round().clamp(0.0, 255.0) as u32;
    0xFF000000 | (r << 16) | (g << 8) | b
}

#[inline]
fn argb_luminance(argb: u32) -> f32 {
    let r = ((argb >> 16) & 0xFF) as f32 / 255.0;
    let g = ((argb >> 8) & 0xFF) as f32 / 255.0;
    let b = (argb & 0xFF) as f32 / 255.0;
    0.2126 * r + 0.7152 * g + 0.0722 * b
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn extracts_dominant_cyan_accent_from_image() {
        let mut rgba = Vec::with_capacity(16 * 4);
        for _ in 0..16 {
            rgba.extend_from_slice(&[20, 200, 220, 255]);
        }
        let p = extract_palette_rgba(&rgba);
        assert_eq!(p.digit_color_argb, 0xFFF5F5F7);
        let b = p.accent_color_argb & 0xFF;
        let g = (p.accent_color_argb >> 8) & 0xFF;
        let r = (p.accent_color_argb >> 16) & 0xFF;
        assert!(g > r && b > r);
    }

    #[test]
    fn monochrome_falls_back_to_silver_accent() {
        let mut rgba = Vec::with_capacity(16 * 4);
        for _ in 0..16 {
            rgba.extend_from_slice(&[80, 80, 80, 255]);
        }
        let p = extract_palette_rgba(&rgba);
        assert_eq!(p.accent_color_argb, 0xFFE4E7F0);
    }
}
