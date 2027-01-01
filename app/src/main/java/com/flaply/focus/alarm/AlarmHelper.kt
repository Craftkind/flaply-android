package com.flaply.focus.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.flaply.focus.model.SoundCategory
import com.flaply.focus.model.SystemSoundItem
import java.util.concurrent.CopyOnWriteArrayList

class AlarmHelper(private val context: Context) {

    private val appContext: Context = context.applicationContext
    private val activeRingtones = CopyOnWriteArrayList<Ringtone>()
    private var previewRingtone: Ringtone? = null

    fun triggerAlert(
        playSound: Boolean,
        vibrate: Boolean,
        soundUriString: String? = null
    ) {
        stopAll()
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

        val ringtone = RingtoneManager.getRingtone(appContext, uri)
            ?: RingtoneManager.getRingtone(
                appContext,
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
        activeRingtones.add(ringtone)
        runCatching { ringtone.play() }
    }

    fun previewSound(soundUriString: String?) {
        stopPreview()
        val uri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return

        val ringtone = RingtoneManager.getRingtone(appContext, uri) ?: return
        ringtone.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.isLooping = false
        }
        previewRingtone = ringtone
        runCatching { ringtone.play() }
    }

    fun stopPreview() {
        previewRingtone?.let { r -> runCatching { r.stop() } }
        previewRingtone = null
    }

    private fun vibratePattern() {
        val vibrator = resolveVibrator() ?: return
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
        // Stop every tracked ringtone unconditionally — Ringtone.isPlaying can return
        // false transiently on looping boundaries across Samsung/Xiaomi/Pixel builds.
        val snapshot = activeRingtones.toList()
        activeRingtones.clear()
        snapshot.forEach { ringtone ->
            runCatching { ringtone.stop() }
        }
    }

    private fun stopVibration() {
        runCatching { resolveVibrator()?.cancel() }
    }

    private fun resolveVibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    companion object {
        @Volatile
        private var instance: AlarmHelper? = null

        fun getInstance(context: Context): AlarmHelper {
            return instance ?: synchronized(this) {
                instance ?: AlarmHelper(context.applicationContext).also { instance = it }
            }
        }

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
