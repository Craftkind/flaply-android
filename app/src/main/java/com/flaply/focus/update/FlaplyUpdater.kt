package com.flaply.focus.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.flaply.focus.BuildConfig
import com.flaply.focus.model.contrastContentColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val apkUrl: String,
    val releaseUrl: String,
    val totalBytes: Long
)

sealed interface UpdateState {
    data object Hidden : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: AppUpdateInfo) : UpdateState
    data class Downloading(
        val info: AppUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float
    ) : UpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : UpdateState
    data class Error(val info: AppUpdateInfo?, val message: String) : UpdateState
}

object FlaplyUpdateManager {
    private const val RELEASES_LATEST_URL =
        "https://api.github.com/repos/Craftkind/flaply-android/releases/latest"
    private const val PREFS_NAME = "flaply_updater_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Hidden)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var downloadJob: Job? = null

    internal fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val r = parseVersionParts(remoteVersion)
        val c = parseVersionParts(currentVersion)
        val len = maxOf(r.size, c.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return clean.split(".").map { it.toIntOrNull() ?: 0 }
    }

    fun checkForUpdate(context: Context, scope: CoroutineScope, force: Boolean = false) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force) {
            val last = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
            if (now - last < CHECK_INTERVAL_MS) return
        }
        if (_state.value is UpdateState.Downloading) return

        if (force) _state.value = UpdateState.Checking
        scope.launch {
            val result = withContext(Dispatchers.IO) { fetchLatestRelease() }
            prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()
            result.onSuccess { info ->
                if (info != null && isNewerVersion(info.versionName, BuildConfig.VERSION_NAME)) {
                    _state.value = UpdateState.Available(info)
                } else if (force) {
                    _state.value = UpdateState.UpToDate
                }
            }.onFailure {
                if (force) {
                    _state.value = UpdateState.Error(null, "Couldn't check for updates")
                }
            }
        }
    }

    private fun fetchLatestRelease(): Result<AppUpdateInfo?> = runCatching {
        val conn = (URL(RELEASES_LATEST_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty()) return@runCatching null
            val releaseUrl = json.optString("html_url", "")
            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var apkSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            if (apkUrl.isEmpty()) return@runCatching null
            AppUpdateInfo(
                versionName = tag.removePrefix("v").removePrefix("V"),
                tagName = tag,
                apkUrl = apkUrl,
                releaseUrl = releaseUrl,
                totalBytes = apkSize
            )
        } finally {
            conn.disconnect()
        }
    }

    fun startDownload(context: Context, scope: CoroutineScope, info: AppUpdateInfo) {
        downloadJob?.cancel()
        val appCtx = context.applicationContext
        _state.value = UpdateState.Downloading(info, 0L, info.totalBytes, 0f)

        downloadJob = scope.launch(Dispatchers.IO) {
            val updatesDir = File(appCtx.cacheDir, "updates").apply { mkdirs() }
            // Clear stale APKs / partial files so every version gets a fresh URI
            updatesDir.listFiles()?.forEach { old ->
                if (old.name.endsWith(".apk") || old.name.endsWith(".part")) {
                    runCatching { old.delete() }
                }
            }
            val safeVer = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val partFile = File(updatesDir, "flaply-$safeVer.apk.part")
            val targetFile = File(updatesDir, "flaply-$safeVer.apk")

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 10_000
                    readTimeout = 25_000
                    setRequestProperty("Accept-Encoding", "identity")
                }
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: info.totalBytes
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                var lastEmitMs = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 50L || (total > 0L && downloaded >= total)) {
                                lastEmitMs = now
                                val p = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                _state.value = UpdateState.Downloading(info, downloaded, total, p)
                            }
                        }
                        output.flush()
                        runCatching { output.fd.sync() }
                    }
                }

                // Verify complete download before presenting Install
                if (total > 0L && downloaded != total) {
                    partFile.delete()
                    _state.value = UpdateState.Error(info, "Download incomplete. Please retry.")
                    return@launch
                }
                if (partFile.length() < 1_000_000L) {
                    partFile.delete()
                    _state.value = UpdateState.Error(info, "Update file looks incomplete. Retry.")
                    return@launch
                }
                // Validate APK parses cleanly with Android's own PackageParser before renaming
                val archivePkg = runCatching {
                    appCtx.packageManager.getPackageArchiveInfo(partFile.absolutePath, 0)?.packageName
                }.getOrNull()
                if (archivePkg != appCtx.packageName) {
                    partFile.delete()
                    _state.value = UpdateState.Error(info, "Update file could not be verified. Retry.")
                    return@launch
                }
                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                _state.value = UpdateState.ReadyToInstall(info, targetFile)
            } catch (ce: CancellationException) {
                if (partFile.exists()) partFile.delete()
                if (targetFile.exists()) targetFile.delete()
                _state.value = UpdateState.Available(info)
                throw ce
            } catch (_: Throwable) {
                if (partFile.exists()) partFile.delete()
                if (targetFile.exists()) targetFile.delete()
                _state.value = UpdateState.Error(info, "Download failed. Check your connection.")
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun dismiss() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateState.Hidden
    }

    fun installDownloadedApk(context: Context, apkFile: File) {
        val currentInfo = (_state.value as? UpdateState.ReadyToInstall)?.info
            ?: (_state.value as? UpdateState.Error)?.info
        if (!apkFile.exists() || apkFile.length() < 1_000_000L) {
            _state.value = UpdateState.Error(currentInfo, "Update file missing. Tap Retry.")
            return
        }
        val archivePkg = runCatching {
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)?.packageName
        }.getOrNull()
        if (archivePkg != context.packageName) {
            runCatching { apkFile.delete() }
            _state.value = UpdateState.Error(currentInfo, "Update file unreadable. Tap Retry.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                // ClipData ensures read permission propagates reliably on ColorOS/Oppo/OnePlus/Android 11+
                clipData = android.content.ClipData.newRawUri("Flaply Update", uri)
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
            context.packageManager.queryIntentActivities(installIntent, 0).forEach { resolveInfo ->
                val pkg = resolveInfo.activityInfo?.packageName ?: return@forEach
                runCatching {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(installIntent)
        } catch (_: Throwable) {
            _state.value = UpdateState.Error(currentInfo, "Couldn't open installer. Download in browser.")
        }
    }
}

private fun formatMb(bytes: Long): String =
    String.format(Locale.US, "%.1f", bytes.coerceAtLeast(0L) / (1024f * 1024f))

/**
 * Approved Style #2 — Rising Liquid Tide Floating Top Capsule.
 * Non-blocking at top safe area so the clock remains fully visible during download.
 */
@Composable
fun RisingLiquidUpdateCapsule(
    state: UpdateState,
    accentColor: Color,
    cardColor: Color,
    textColor: Color,
    hapticsEnabled: Boolean,
    onStartDownload: (AppUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (File) -> Unit,
    onRetry: (AppUpdateInfo?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = state is UpdateState.Available ||
        state is UpdateState.Downloading ||
        state is UpdateState.ReadyToInstall ||
        (state is UpdateState.Error && state.info != null)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically { -it },
        exit = fadeOut(tween(180)) + slideOutVertically { -it },
        modifier = modifier
            .safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        val haptics = LocalHapticFeedback.current
        val infinite = rememberInfiniteTransition(label = "liquidCapsuleWave")
        val wavePhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )

        val statusColor = when (state) {
            is UpdateState.ReadyToInstall -> Color(0xFF34D399)
            is UpdateState.Error -> Color(0xFFFB7185)
            else -> accentColor
        }
        val fillFrac = when (state) {
            is UpdateState.Downloading -> state.progress.coerceIn(0f, 1f)
            is UpdateState.ReadyToInstall -> 1f
            is UpdateState.Error -> 0.14f
            else -> 0f
        }
        val onStatus = contrastContentColor(statusColor)

        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(50))
                .background(cardColor.copy(alpha = 0.94f))
                .border(1.dp, statusColor.copy(alpha = if (fillFrac > 0f) 0.55f else 0.30f), RoundedCornerShape(50))
        ) {
            // #2 Rising Liquid Tide background fill with curved undulating meniscus & bubbles
            if (fillFrac > 0.01f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val edgeX = w * fillFrac

                    val tidePath = Path().apply {
                        moveTo(0f, 0f)
                        if (fillFrac >= 0.995f) {
                            lineTo(w, 0f)
                            lineTo(w, h)
                        } else {
                            lineTo(edgeX, 0f)
                            val steps = 12
                            for (i in 1..steps) {
                                val y = (i / steps.toFloat()) * h
                                val sway = sin((i / steps.toFloat()) * PI * 2.0 + wavePhase).toFloat() * 4.dp.toPx()
                                lineTo((edgeX + sway).coerceIn(0f, w), y)
                            }
                        }
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        path = tidePath,
                        brush = Brush.horizontalGradient(
                            0f to statusColor.copy(alpha = 0.18f),
                            0.85f to statusColor.copy(alpha = 0.36f),
                            1f to statusColor.copy(alpha = 0.56f),
                            startX = 0f,
                            endX = edgeX.coerceAtLeast(1f)
                        )
                    )
                    if (state is UpdateState.Downloading) {
                        val b1x = (edgeX * 0.28f)
                        val b1y = h * (0.62f + 0.12f * sin(wavePhase))
                        val b2x = (edgeX * 0.64f)
                        val b2y = h * (0.38f + 0.14f * sin(wavePhase + 2.1f))
                        drawCircle(Color.White.copy(alpha = 0.35f), 2.5.dp.toPx(), Offset(b1x, b1y))
                        drawCircle(Color.White.copy(alpha = 0.28f), 1.8.dp.toPx(), Offset(b2x, b2y))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )

                Column(modifier = Modifier.weight(1f)) {
                    val title = when (state) {
                        is UpdateState.Available -> "Update ${state.info.tagName} ready"
                        is UpdateState.Downloading -> "Downloading ${state.info.tagName}…"
                        is UpdateState.ReadyToInstall -> "${state.info.tagName} downloaded"
                        is UpdateState.Error -> state.message
                        else -> ""
                    }
                    Text(
                        text = title,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state is UpdateState.Downloading) {
                        val sub = if (state.totalBytes > 0L) {
                            "${formatMb(state.downloadedBytes)} / ${formatMb(state.totalBytes)} MB"
                        } else {
                            "${formatMb(state.downloadedBytes)} MB"
                        }
                        Text(
                            text = sub,
                            color = textColor.copy(alpha = 0.68f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                when (state) {
                    is UpdateState.Available -> {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(statusColor)
                                .clickable {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStartDownload(state.info)
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Update", color = onStatus, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss update",
                            tint = textColor.copy(alpha = 0.62f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onDismiss)
                        )
                    }
                    is UpdateState.Downloading -> {
                        val pct = (state.progress * 100f).roundToInt().coerceIn(0, 100)
                        Text(
                            text = "$pct%",
                            color = statusColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel download",
                            tint = textColor.copy(alpha = 0.72f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onCancelDownload)
                        )
                    }
                    is UpdateState.ReadyToInstall -> {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(statusColor)
                                .clickable {
                                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onInstall(state.apkFile)
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Install", color = onStatus, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss update",
                            tint = textColor.copy(alpha = 0.62f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onDismiss)
                        )
                    }
                    is UpdateState.Error -> {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(statusColor)
                                .clickable { onRetry(state.info) }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Retry", color = onStatus, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss error",
                            tint = textColor.copy(alpha = 0.62f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onDismiss)
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}
