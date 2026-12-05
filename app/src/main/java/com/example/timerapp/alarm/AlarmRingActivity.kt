package com.example.timerapp.alarm

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.timerapp.data.SettingsRepository
import com.example.timerapp.ui.theme.TimerAppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val title = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL) ?: "Alarm"
        val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
        val soundUri = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_URI)
        val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
        val appearance = SettingsRepository(this).loadAppearance()
        val accent = appearance.accentColor
        val bg = appearance.backgroundPrimary

        setContent {
            TimerAppTheme {
                var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (isActive) {
                        nowMs = System.currentTimeMillis()
                        delay(1000L)
                    }
                }
                LaunchedEffect(Unit) {
                    OverlayAlertBridge.dismissEvents.collect {
                        finish()
                    }
                }
                LaunchedEffect(Unit) {
                    OverlayAlertBridge.snoozeEvents.collect {
                        finish()
                    }
                }

                val pattern = if (appearance.use24HourClock) "HH:mm" else "hh:mm a"
                val timeText = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nowMs))

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bg)
                        .safeDrawingPadding()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = timeText,
                            color = appearance.digitColor,
                            fontSize = 60.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1.5).sp
                        )
                        Text(
                            text = title,
                            color = appearance.digitColor.copy(alpha = 0.85f),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    AlarmScheduler.scheduleSnooze(
                                        context = this@AlarmRingActivity,
                                        alarmId = alarmId,
                                        label = title,
                                        soundUri = soundUri,
                                        vibrate = vibrate,
                                        minutes = 5
                                    )
                                    TimerOverlayService.stopAlertOnly(this@AlarmRingActivity)
                                    finish()
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            ) {
                                Icon(Icons.Rounded.Snooze, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Snooze 5m", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }

                            Button(
                                onClick = {
                                    TimerOverlayService.stopAlertOnly(this@AlarmRingActivity)
                                    finish()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsOff, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Stop", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
