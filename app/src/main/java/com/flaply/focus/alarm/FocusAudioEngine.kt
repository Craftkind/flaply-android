package com.flaply.focus.alarm

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.flaply.focus.model.AmbientSoundType
import com.flaply.focus.nativecore.FlaplyNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class FocusAudioEngine(private val scope: CoroutineScope) {

    private var ambientJob: Job? = null
    private var currentType: AmbientSoundType = AmbientSoundType.NONE
    @Volatile
    private var currentVolume: Float = 0.45f

    private var clickSamples: ShortArray? = null
    @Volatile
    private var clickTrack: AudioTrack? = null
    private val clickLock = Any()

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    fun updateAmbient(type: AmbientSoundType, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        if (type == currentType && ambientJob?.isActive == true) {
            return
        }
        stopAmbient()
        currentType = type
        if (type == AmbientSoundType.NONE) return

        ambientJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val buffer = ShortArray(2048)
            val soundCode = type.ordinal
            val nativeSynth = FlaplyNative.synthCreate(sampleRate)
            var lastBrown = 0f
            var b0 = 0f
            var b1 = 0f
            var b2 = 0f
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            var lfoPhase = 0.0

            try {
                track.play()
                while (isActive) {
                    val vol = currentVolume
                    if (nativeSynth != 0L) {
                        FlaplyNative.synthFill(nativeSynth, soundCode, vol, buffer)
                    } else {
                        for (i in buffer.indices) {
                            val raw = when (type) {
                                AmbientSoundType.WHITE_NOISE -> {
                                    (Random.nextFloat() * 2f - 1f) * 0.22f
                                }
                                AmbientSoundType.RAIN -> {
                                    val white = Random.nextFloat() * 2f - 1f
                                    b0 = 0.99765f * b0 + white * 0.0990460f
                                    b1 = 0.96300f * b1 + white * 0.2965164f
                                    b2 = 0.57000f * b2 + white * 1.0526913f
                                    ((b0 + b1 + b2 + white * 0.1848f) * 0.12f)
                                }
                                AmbientSoundType.DEEP_BROWN -> {
                                    val white = Random.nextFloat() * 2f - 1f
                                    lastBrown = (lastBrown + 0.02f * white) / 1.02f
                                    (lastBrown * 2.6f)
                                }
                                AmbientSoundType.FOCUS_PAD -> {
                                    val lfo = 0.72 + 0.28 * sin(lfoPhase)
                                    lfoPhase += 2.0 * PI * 0.12 / sampleRate
                                    phase1 += 2.0 * PI * 110.0 / sampleRate
                                    phase2 += 2.0 * PI * 164.81 / sampleRate
                                    phase3 += 2.0 * PI * 220.0 / sampleRate
                                    val pad = (sin(phase1) * 0.45 + sin(phase2) * 0.30 + sin(phase3) * 0.25) * lfo
                                    (pad * 0.32).toFloat()
                                }
                                AmbientSoundType.NONE -> 0f
                            }
                            val scaled = (raw * vol * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            buffer[i] = scaled.toShort()
                        }
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Throwable) {
            } finally {
                if (nativeSynth != 0L) {
                    FlaplyNative.synthDestroy(nativeSynth)
                }
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun playFlipTick() {
        val sampleRate = 22050
        synchronized(clickLock) {
            val track = clickTrack ?: buildReusableClickTrack(sampleRate)?.also { clickTrack = it }
                ?: return
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            }
        }
    }

    private fun buildReusableClickTrack(sampleRate: Int): AudioTrack? {
        val samples = clickSamples ?: buildFlipClickSamples(sampleRate).also { clickSamples = it }
        return runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track
        }.getOrNull()
    }

    private fun buildFlipClickSamples(sampleRate: Int): ShortArray {
        val count = (sampleRate * 0.018).toInt()
        val buf = ShortArray(count)
        if (FlaplyNative.buildFlipClick(sampleRate, buf) == count) {
            return buf
        }
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 240.0)
            val tone = sin(2.0 * PI * 920.0 * t) * 0.65 + sin(2.0 * PI * 310.0 * t) * 0.35
            (tone * env * 0.30 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    /**
     * Q6 · Soft Cotton Slip — 290 ms warm Brownian/pink filtered glide,
     * bandpass sweep 300 → 720 Hz (Q = 0.68), low-pass cap 1250 Hz, zero hiss.
     * Played lazily on a background coroutine and released immediately (0 B idle RAM).
     */
    fun playSoftCottonSlip(level: Float = 0.35f) {
        val clampedLevel = level.coerceIn(0.05f, 1.0f)
        scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val samples = buildCottonSlipSamples(sampleRate, clampedLevel)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(samples, 0, samples.size)
                track.play()
                kotlinx.coroutines.delay(340L)
            } catch (_: Throwable) {
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun buildCottonSlipSamples(sampleRate: Int, level: Float): ShortArray {
        val durSec = 0.29
        val count = (sampleRate * durSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        val rng = Random(System.nanoTime())
        var last = 0.0
        var b0 = 0.0
        // Biquad bandpass state (swept 300 → 720 Hz, Q = 0.68)
        var bpX1 = 0.0; var bpX2 = 0.0; var bpY1 = 0.0; var bpY2 = 0.0
        // Biquad low-pass state (fixed 1250 Hz, Q = 0.707)
        val lpW0 = 2.0 * PI * 1250.0 / sampleRate
        val lpCos = kotlin.math.cos(lpW0)
        val lpAlpha = sin(lpW0) / (2.0 * 0.707)
        val lpA0 = 1.0 + lpAlpha
        val lpB0 = ((1.0 - lpCos) * 0.5) / lpA0
        val lpB1 = (1.0 - lpCos) / lpA0
        val lpB2 = lpB0
        val lpA1 = (-2.0 * lpCos) / lpA0
        val lpA2 = (1.0 - lpAlpha) / lpA0
        var lpX1 = 0.0; var lpX2 = 0.0; var lpY1 = 0.0; var lpY2 = 0.0

        val peak = 0.44 * level
        val attackEnd = 0.25
        val sustainEnd = 0.65
        val f0 = 300.0
        val fRatio = 720.0 / f0
        val q = 0.68

        for (i in 0 until count) {
            val u = i.toDouble() / count.toDouble()
            val w = rng.nextDouble() * 2.0 - 1.0
            last = (last + 0.032 * w) / 1.032
            b0 = 0.994 * b0 + w * 0.04
            val x = (last * 2.6 + b0 * 0.35).coerceIn(-1.0, 1.0) * 0.62

            // Exponential bandpass frequency sweep
            val freq = f0 * Math.pow(fRatio, u)
            val w0 = 2.0 * PI * freq / sampleRate
            val sinW = sin(w0)
            val cosW = kotlin.math.cos(w0)
            val alpha = sinW / (2.0 * q)
            val a0 = 1.0 + alpha
            val bpY = (alpha / a0) * x + (-alpha / a0) * bpX2 - ((-2.0 * cosW) / a0) * bpY1 - ((1.0 - alpha) / a0) * bpY2
            bpX2 = bpX1; bpX1 = x; bpY2 = bpY1; bpY1 = bpY

            // Fixed warm low-pass at 1250 Hz
            val lpY = lpB0 * bpY + lpB1 * lpX1 + lpB2 * lpX2 - lpA1 * lpY1 - lpA2 * lpY2
            lpX2 = lpX1; lpX1 = bpY; lpY2 = lpY1; lpY1 = lpY

            // Smooth velvet gain envelope matching Q6 preview
            val env = when {
                u < attackEnd -> (u / attackEnd) * peak
                u < sustainEnd -> {
                    val v = (u - attackEnd) / (sustainEnd - attackEnd)
                    peak * Math.pow(0.52, v)
                }
                else -> {
                    val v = (u - sustainEnd) / (1.0 - sustainEnd)
                    peak * 0.52 * Math.pow(0.002, v)
                }
            }
            val sample = (lpY * env * Short.MAX_VALUE * 2.2).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    fun stopAmbient() {
        ambientJob?.cancel()
        ambientJob = null
        currentType = AmbientSoundType.NONE
    }

    fun release() {
        stopAmbient()
        synchronized(clickLock) {
            clickTrack?.let { track ->
                runCatching {
                    track.stop()
                    track.release()
                }
            }
            clickTrack = null
        }
    }
}

