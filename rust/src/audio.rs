use crate::model::AmbientSoundType;
use core::f64::consts::PI;

/// Zero-allocation PCM16 audio synthesizer matching Flaply's `FocusAudioEngine.kt`.
/// Keeps all filter state in a ~64-byte struct — no coroutine scope or per-frame heap buffers.
pub struct AudioSynth {
    sample_rate: u32,
    rng_state: u32,
    last_brown: f32,
    b0: f32,
    b1: f32,
    b2: f32,
    phase1: f64,
    phase2: f64,
    phase3: f64,
    lfo_phase: f64,
}

impl AudioSynth {
    pub const fn new(sample_rate: u32) -> Self {
        Self {
            sample_rate: if sample_rate == 0 { 22_050 } else { sample_rate },
            rng_state: 0x6D2B_79F5,
            last_brown: 0.0,
            b0: 0.0,
            b1: 0.0,
            b2: 0.0,
            phase1: 0.0,
            phase2: 0.0,
            phase3: 0.0,
            lfo_phase: 0.0,
        }
    }

    /// Fast xorshift32 PRNG mapped to [-1.0, 1.0].
    #[inline]
    fn next_white(&mut self) -> f32 {
        let mut x = self.rng_state;
        x ^= x << 13;
        x ^= x >> 17;
        x ^= x << 5;
        self.rng_state = x;
        (x as f32 / u32::MAX as f32) * 2.0 - 1.0
    }

    /// Fills a caller-owned PCM16 buffer with ambient audio samples.
    pub fn fill_ambient(&mut self, sound: AmbientSoundType, volume: f32, out: &mut [i16]) {
        let vol = volume.clamp(0.0, 1.0);
        let sr = self.sample_rate as f64;
        for sample in out.iter_mut() {
            let raw = match sound {
                AmbientSoundType::None => 0.0,
                AmbientSoundType::WhiteNoise => self.next_white() * 0.22,
                AmbientSoundType::Rain => {
                    let white = self.next_white();
                    self.b0 = 0.997_65 * self.b0 + white * 0.099_046;
                    self.b1 = 0.963 * self.b1 + white * 0.296_516_4;
                    self.b2 = 0.57 * self.b2 + white * 1.052_691_3;
                    (self.b0 + self.b1 + self.b2 + white * 0.1848) * 0.12
                }
                AmbientSoundType::DeepBrown => {
                    let white = self.next_white();
                    self.last_brown = (self.last_brown + 0.02 * white) / 1.02;
                    self.last_brown * 2.6
                }
                AmbientSoundType::FocusPad => {
                    let lfo = 0.72 + 0.28 * self.lfo_phase.sin();
                    self.lfo_phase += 2.0 * PI * 0.12 / sr;
                    self.phase1 += 2.0 * PI * 110.0 / sr;
                    self.phase2 += 2.0 * PI * 164.81 / sr;
                    self.phase3 += 2.0 * PI * 220.0 / sr;
                    let pad = (self.phase1.sin() * 0.45
                        + self.phase2.sin() * 0.30
                        + self.phase3.sin() * 0.25)
                        * lfo;
                    (pad * 0.32) as f32
                }
            };
            let scaled = (raw * vol * i16::MAX as f32).clamp(i16::MIN as f32, i16::MAX as f32);
            *sample = scaled as i16;
        }
    }

    /// Writes the 18ms mechanical split-flap click sound into `out` and returns sample count.
    pub fn write_flip_click(sample_rate: u32, out: &mut [i16]) -> usize {
        let sr = if sample_rate == 0 { 22_050 } else { sample_rate };
        let target = ((sr as f64) * 0.018) as usize;
        let count = target.min(out.len());
        for (i, sample) in out[..count].iter_mut().enumerate() {
            let t = i as f64 / sr as f64;
            let env = (-t * 240.0).exp();
            let tone = (2.0 * PI * 920.0 * t).sin() * 0.65 + (2.0 * PI * 310.0 * t).sin() * 0.35;
            let v = (tone * env * 0.30 * i16::MAX as f64).clamp(i16::MIN as f64, i16::MAX as f64);
            *sample = v as i16;
        }
        count
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn synthesizes_nonzero_ambient_and_click_samples() {
        let mut synth = AudioSynth::new(22_050);
        let mut buf = [0i16; 256];
        for kind in [
            AmbientSoundType::Rain,
            AmbientSoundType::DeepBrown,
            AmbientSoundType::WhiteNoise,
            AmbientSoundType::FocusPad,
        ] {
            synth.fill_ambient(kind, 0.8, &mut buf);
            assert!(buf.iter().any(|&s| s != 0));
        }

        let mut click = [0i16; 512];
        let written = AudioSynth::write_flip_click(22_050, &mut click);
        assert_eq!(written, 396);
        assert!(click[..written].iter().any(|&s| s != 0));
    }
}
