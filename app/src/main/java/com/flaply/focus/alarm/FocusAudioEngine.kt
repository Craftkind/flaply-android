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

