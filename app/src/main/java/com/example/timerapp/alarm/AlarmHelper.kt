package com.example.timerapp.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.timerapp.model.SoundCategory
import com.example.timerapp.model.SystemSoundItem

class AlarmHelper(private val context: Context) {

    private var activeRingtone: Ringtone? = null
    private var previewRingtone: Ringtone? = null

    fun triggerAlert(
        playSound: Boolean,
        vibrate: Boolean,
        soundUriString: String? = null
    ) {
        stopPreview()
        if (playSound) {
            playAlarmTone(soundUriString)
        }
        if (vibrate) {
            vibratePattern()
        }
    }

    private fun playAlarmTone(soundUriString: String?) {
        stopSound()
        val uri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        val ringtone = RingtoneManager.getRingtone(context, uri)
            ?: RingtoneManager.getRingtone(
                context,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            )
            ?: return

        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.isLooping = true
        }
        runCatching { ringtone.play() }
        activeRingtone = ringtone
    }

    fun previewSound(soundUriString: String?) {
        stopPreview()
        val uri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return

        val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.isLooping = false
        }
        runCatching { ringtone.play() }
        previewRingtone = ringtone
    }

    fun stopPreview() {
        previewRingtone?.let {
            runCatching {
                if (it.isPlaying) it.stop()
            }
        }
        previewRingtone = null
    }

    private fun vibratePattern() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0L, 400L, 250L, 400L, 250L, 500L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(timings, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, 0)
        }
    }

    fun stopAll() {
        stopPreview()
        stopSound()
        stopVibration()
    }

    private fun stopSound() {
        activeRingtone?.let {
            runCatching {
                if (it.isPlaying) it.stop()
            }
        }
        activeRingtone = null
    }

    private fun stopVibration() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.cancel()
    }

    companion object {
        fun loadAllSystemSounds(context: Context): List<SystemSoundItem> {
            val result = mutableListOf<SystemSoundItem>()
            val types = listOf(
                RingtoneManager.TYPE_ALARM to SoundCategory.ALARM,
                RingtoneManager.TYPE_NOTIFICATION to SoundCategory.NOTIFICATION,
                RingtoneManager.TYPE_RINGTONE to SoundCategory.RINGTONE
            )

            for ((type, category) in types) {
                runCatching {
                    val manager = RingtoneManager(context)
                    manager.setType(type)
                    val cursor = manager.cursor
                    cursor?.use { c ->
                        while (c.moveToNext()) {
                            val title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: "System Sound"
                            val uri = runCatching { manager.getRingtoneUri(c.position) }.getOrNull()
                            if (uri != null) {
                                result.add(
                                    SystemSoundItem(
                                        title = title,
                                        uriString = uri.toString(),
                                        category = category
                                    )
                                )
                            }
                        }
                    }
                }
            }
            return result
        }

        fun resolveSoundTitle(context: Context, uriString: String?): String {
            if (uriString.isNullOrBlank()) return "Default System Alarm"
            return runCatching {
                val uri = Uri.parse(uriString)
                RingtoneManager.getRingtone(context, uri)?.getTitle(context)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Custom Sound"
            }.getOrDefault("Custom Sound")
        }
    }
}
