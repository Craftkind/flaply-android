package com.flaply.focus.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.flaply.focus.model.TimerProgressStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/**
 * Lifecycle-aware, rotation-aware gravity tilt sensor (degrees, clamped to -35..+35).
 * Registers only when [enabled] is true AND the lifecycle is STARTED; unregisters immediately
 * on ON_STOP or disposal so battery and RAM usage remain flat when unused.
 */
@Composable
fun rememberGravityTiltDegrees(enabled: Boolean): State<Float> {
    val tiltState = remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(enabled, context, lifecycleOwner) {
        if (!enabled) {
            tiltState.floatValue = 0f
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose {}
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return@DisposableEffect onDispose {}

        var registered = false
        var smoothed = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rotation = getDisplayRotation(context)

                // Map sensor axes to screen-relative lateral & vertical gravity.
                val (sx, sy) = when (rotation) {
                    Surface.ROTATION_90 -> -rawY to rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> rawY to -rawX
                    else -> rawX to rawY
                }

                // When phone rests nearly flat on a desk, keep tilt calm at 0°.
                val magnitudeXY = kotlin.math.sqrt(sx * sx + sy * sy)
                val targetDeg = if (magnitudeXY < 1.8f) {
                    0f
                } else {
                    Math.toDegrees(atan2(-sx.toDouble(), max(1.5, abs(sy.toDouble())))).toFloat()
                        .coerceIn(-35f, 35f)
                }

                smoothed += (targetDeg - smoothed) * 0.16f
                val prev = tiltState.floatValue
                if (abs(smoothed - prev) >= 0.15f || (targetDeg == 0f && abs(smoothed) < 0.15f && prev != 0f)) {
                    tiltState.floatValue = if (targetDeg == 0f && abs(smoothed) < 0.15f) 0f else smoothed
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(
                    listener,
                    sensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    return tiltState
}

@Suppress("DEPRECATION")
private fun getDisplayRotation(context: Context): Int {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_0
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }.getOrDefault(Surface.ROTATION_0)
}

/**
 * Container physics state allocated once per FlipCard so frame draws do zero heap allocations.
 */
private class LiquidParticlePool(count: Int = 18, dropCount: Int = 8) {
    val bx = FloatArray(count)
    val by = FloatArray(count)
    val br = FloatArray(count)
    val bSpeed = FloatArray(count)
    val bWobble = FloatArray(count)

    val dy = FloatArray(dropCount)
    val dr = FloatArray(dropCount)
    val dv = FloatArray(dropCount)

    var sloshAngle = 0f
    var sloshVel = 0f
    var smoothTilt = 0f
    var elapsedSec = 0f

    init {
        val rng = Random(4042)
        for (i in 0 until count) {
            bx[i] = rng.nextFloat()
            by[i] = rng.nextFloat()
            br[i] = 1.6f + rng.nextFloat() * 2.8f
            bSpeed[i] = 0.08f + rng.nextFloat() * 0.14f
            bWobble[i] = rng.nextFloat() * (PI * 2.0).toFloat()
        }
        for (i in 0 until dropCount) {
            dy[i] = i.toFloat() / dropCount.toFloat()
            dr[i] = 1.9f + rng.nextFloat() * 1.4f
            dv[i] = 1.0f + rng.nextFloat() * 0.35f
        }
    }
}

private class SandParticlePool(
    grainCount: Int = 54,
    speckCount: Int = 260,
    avalancheCount: Int = 26
) {
    val gy = FloatArray(grainCount)
    val gxOff = FloatArray(grainCount)
    val gr = FloatArray(grainCount)
    val gv = FloatArray(grainCount)
    val gShade = FloatArray(grainCount)

    val su = FloatArray(speckCount)
    val sv = FloatArray(speckCount)
    val sr = FloatArray(speckCount)
    val sa = FloatArray(speckCount)
    val sShade = FloatArray(speckCount)

    val avU = FloatArray(avalancheCount)
    val avSpeed = FloatArray(avalancheCount)
    val avSize = FloatArray(avalancheCount)

    var slopeRad = 0f
    var smoothTilt = 0f
    var timeSec = 0f

    init {
        val rng = Random(9001)
        for (i in 0 until grainCount) {
            gy[i] = rng.nextFloat()
            gxOff[i] = (rng.nextFloat() - 0.5f) * 8.5f
            gr[i] = 0.9f + rng.nextFloat() * 1.45f
            gv[i] = 0.70f + rng.nextFloat() * 0.75f
            gShade[i] = rng.nextFloat()
        }
        for (i in 0 until speckCount) {
            su[i] = rng.nextFloat()
            // Bias slightly denser near the top surface where grains freshly land.
            val rawV = rng.nextFloat()
            sv[i] = rawV * rawV * 0.75f + rawV * 0.25f
            sr[i] = 0.85f + rng.nextFloat() * 1.35f
            sa[i] = 0.30f + rng.nextFloat() * 0.55f
            sShade[i] = rng.nextFloat()
        }
        for (i in 0 until avalancheCount) {
            avU[i] = rng.nextFloat()
            avSpeed[i] = 0.16f + rng.nextFloat() * 0.26f
            avSize[i] = 0.9f + rng.nextFloat() * 1.1f
        }
    }
}

/**
 * Renders the Liquid Fill or Sand Fill container inside the seconds card.
 * Keeps all per-frame state updates inside the Compose draw phase (zero recompositions).
 */
@Composable
fun ContainerProgressFill(
    style: TimerProgressStyle,
    progressState: State<Float>,
    tiltDegState: State<Float>,
    isRunning: Boolean,
    accentColor: Color,
    alphaScale: Float,
    modifier: Modifier = Modifier
) {
    val liquidPool = remember { LiquidParticlePool() }
    val sandPool = remember { SandParticlePool() }
    val wavePath = remember { Path() }
    val backWavePath = remember { Path() }
    val streamPath = remember { Path() }
    val crestPath = remember { Path() }
    val frameClockNanos = remember { mutableLongStateOf(0L) }

    LaunchedEffect(style, isRunning) {
        if (style != TimerProgressStyle.LIQUID && style != TimerProgressStyle.SAND) {
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                val targetTilt = tiltDegState.value

                if (style == TimerProgressStyle.LIQUID) {
                    liquidPool.smoothTilt += (targetTilt - liquidPool.smoothTilt) * min(1f, dt * 8.5f)
                    val desiredAngle = (-liquidPool.smoothTilt * PI.toFloat()) / 180f
                    val accel = (desiredAngle - liquidPool.sloshAngle) * 18f - liquidPool.sloshVel * 3.2f
                    liquidPool.sloshVel += accel * dt
                    liquidPool.sloshAngle += liquidPool.sloshVel * dt
                    liquidPool.elapsedSec += dt
                    if (isRunning) {
                        for (i in liquidPool.dy.indices) {
                            liquidPool.dy[i] = (liquidPool.dy[i] + dt * liquidPool.dv[i] * 1.15f) % 1f
                        }
                        for (i in liquidPool.bx.indices) {
                            liquidPool.by[i] -= liquidPool.bSpeed[i] * dt
                            if (liquidPool.by[i] < 0f) {
                                liquidPool.by[i] = 1f
                                liquidPool.bx[i] = ((liquidPool.bx[i] + 0.37f) % 1f)
                            }
                        }
                    }
                } else {
                    sandPool.smoothTilt += (targetTilt - sandPool.smoothTilt) * min(1f, dt * 8.5f)
                    val targetSlope = (-sandPool.smoothTilt * 0.72f * PI.toFloat()) / 180f
                    sandPool.slopeRad += (targetSlope - sandPool.slopeRad) * min(1f, dt * 4.2f)
                    sandPool.timeSec += dt
                    val tiltBoost = (abs(sandPool.smoothTilt) / 22f).coerceIn(0f, 1.8f)
                    if (isRunning || tiltBoost > 0.12f) {
                        for (i in sandPool.avU.indices) {
                            sandPool.avU[i] = (sandPool.avU[i] + dt * sandPool.avSpeed[i] * (0.7f + tiltBoost)) % 1f
                        }
                    }
                    if (isRunning) {
                        for (i in sandPool.gy.indices) {
                            sandPool.gy[i] = (sandPool.gy[i] + dt * sandPool.gv[i] * 1.35f) % 1f
                        }
                    }
                }

                frameClockNanos.longValue = now
            }
            if (!isRunning) {
                // Keep gyro response silky at low overhead when paused/idle
                val tiltDelta = if (style == TimerProgressStyle.LIQUID) {
                    abs(tiltDegState.value - liquidPool.smoothTilt) + abs(liquidPool.sloshVel)
                } else {
                    abs(tiltDegState.value - sandPool.smoothTilt)
                }
                if (tiltDelta < 0.08f) {
                    kotlinx.coroutines.delay(90L)
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frame token inside draw phase so Compose never recomposes on tick.
        @Suppress("UNUSED_EXPRESSION")
        frameClockNanos.longValue

        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas
        val fill = progressState.value.coerceIn(0f, 1f)

        if (style == TimerProgressStyle.LIQUID) {
            val topColor = lerp(accentColor, Color.White, 0.30f)
            val midColor = accentColor
            val botColor = lerp(accentColor, Color(0xFF040A0B), 0.52f)
            val streamColor = lerp(accentColor, Color.White, 0.45f)

            val fillH = max(8.dp.toPx(), fill * (h - 10.dp.toPx()))
            val baseLineY = h - fillH
            val tanA = tan(liquidPool.sloshAngle.coerceIn(-0.62f, 0.62f))
            val t = liquidPool.elapsedSec
            val waveAmp = if (!isRunning) {
                1.4.dp.toPx()
            } else {
                (3.6f + min(7.5f, abs(liquidPool.sloshVel) * 10f)).dp.toPx()
            }

            fun surfaceY(x: Float): Float {
                val dx = x - w * 0.5f
                val slopeY = baseLineY + dx * tanA
                val w1 = sin(x * 0.011f + t * if (isRunning) 2.7f else 0.6f) * waveAmp
                val w2 = cos(x * 0.020f - t * 1.9f) * (waveAmp * 0.36f)
                return slopeY + w1 + w2
            }

            // 1) Trickling stream + falling droplets + ripple ring
            if (isRunning && fill < 0.995f) {
                val swayX = sin(liquidPool.smoothTilt * PI.toFloat() / 180f) * 18.dp.toPx()
                val topX = w * 0.5f
                val streamEndY = surfaceY(topX + swayX).coerceIn(4f, h)

                streamPath.reset()
                streamPath.moveTo(topX, 2f)
                streamPath.quadraticTo(
                    topX + swayX * 0.55f,
                    streamEndY * 0.52f,
                    topX + swayX,
                    streamEndY
                )
                drawPath(
                    path = streamPath,
                    color = streamColor.copy(alpha = 0.56f * alphaScale),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                for (i in liquidPool.dy.indices) {
                    val u = liquidPool.dy[i]
                    val px = (1f - u) * (1f - u) * topX +
                        2f * (1f - u) * u * (topX + swayX * 0.55f) +
                        u * u * (topX + swayX)
                    val py = u * streamEndY
                    drawCircle(
                        color = streamColor.copy(alpha = 0.85f * alphaScale),
                        radius = liquidPool.dr[i].dp.toPx() * 0.55f,
                        center = Offset(px, py)
                    )
                }

                val rip = (t * 2.2f) % 1f
                val rx = (4f + rip * 16f).dp.toPx()
                val ry = (1.6f + rip * 3.5f).dp.toPx()
                drawOval(
                    color = Color.White.copy(alpha = (1f - rip) * 0.44f * alphaScale),
                    topLeft = Offset(topX + swayX - rx, streamEndY - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            val stepPx = max(8f, w / 44f)

            // 2) Back translucent wave layer for 3D depth
            backWavePath.reset()
            backWavePath.moveTo(0f, h)
            var bx = 0f
            while (bx <= w + stepPx) {
                val px = min(bx, w)
                val py = surfaceY(px) - 5.dp.toPx() + sin(px * 0.012f - t * 2.1f) * 2.4.dp.toPx()
                backWavePath.lineTo(px, py)
                bx += stepPx
            }
            backWavePath.lineTo(w, h)
            backWavePath.close()
            drawPath(
                path = backWavePath,
                color = accentColor.copy(alpha = (if (isRunning) 0.24f else 0.14f) * alphaScale)
            )

            // 3) Main liquid body gradient + rising micro-bubbles
            wavePath.reset()
            crestPath.reset()
            wavePath.moveTo(0f, h)
            var x = 0f
            var first = true
            while (x <= w + stepPx) {
                val px = min(x, w)
                val py = surfaceY(px)
                wavePath.lineTo(px, py)
                if (first) {
                    crestPath.moveTo(px, py)
                    first = false
                } else {
                    crestPath.lineTo(px, py)
                }
                x += stepPx
            }
            wavePath.lineTo(w, h)
            wavePath.close()

            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    0.0f to topColor.copy(alpha = (if (isRunning) 0.80f else 0.54f) * alphaScale),
                    0.30f to midColor.copy(alpha = (if (isRunning) 0.78f else 0.52f) * alphaScale),
                    1.0f to botColor.copy(alpha = (if (isRunning) 0.86f else 0.58f) * alphaScale),
                    startY = max(0f, baseLineY - 26.dp.toPx()),
                    endY = h
                )
            )

            clipPath(wavePath) {
                for (i in liquidPool.bx.indices) {
                    val px = liquidPool.bx[i] * w + sin(t * 2.2f + liquidPool.bWobble[i]) * 5.dp.toPx()
                    val topY = surfaceY(px)
                    val py = topY + (h - topY) * liquidPool.by[i]
                    if (py > topY + 6.dp.toPx() && py < h - 4.dp.toPx()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f * alphaScale),
                            radius = liquidPool.br[i].dp.toPx() * 0.65f,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // 4) Crisp specular meniscus line
            drawPath(
                path = crestPath,
                color = Color.White.copy(alpha = (if (isRunning) 0.72f else 0.34f) * alphaScale),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // 5) Tiny inlet nozzle lip at top center
            val nozzleW = 28.dp.toPx()
            val nozzleH = 3.5.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f * alphaScale),
                topLeft = Offset((w - nozzleW) * 0.5f, 0f),
                size = Size(nozzleW, nozzleH),
                cornerRadius = CornerRadius(nozzleH, nozzleH)
            )
        } else if (style == TimerProgressStyle.SAND) {
            // UI-matched granular sand palette derived directly from the active theme accent.
            val sandTop = lerp(accentColor, Color(0xFFFFFDF7), 0.36f)
            val sandMid = lerp(accentColor, Color(0xFF1A1916), 0.14f)
            val sandBot = lerp(accentColor, Color(0xFF0A0A0C), 0.56f)
            val sandDarkGrain = lerp(accentColor, Color.Black, 0.64f)
            val sandLightGrain = lerp(accentColor, Color.White, 0.58f)

            val baseFillH = max(6.dp.toPx(), fill * (h - 14.dp.toPx()))
            val baseY = h - baseFillH
            val coneStrength = sin(min(1f, fill * 1.4f) * PI.toFloat() * 0.85f) * 32.dp.toPx()
            val tiltShiftX = sin(sandPool.smoothTilt * PI.toFloat() / 180f) * (w * 0.25f)
            val tanS = tan(sandPool.slopeRad.coerceIn(-0.58f, 0.58f))

            fun sandY(x: Float): Float {
                val dxCenter = x - w * 0.5f
                val dxApex = x - (w * 0.5f + tiltShiftX * 0.68f)
                val cone = -coneStrength * max(0f, 1f - abs(dxApex) / (w * 0.60f))
                // Subtle multi-frequency granular roughness so the dune edge never looks silky.
                val rough = (sin(x * 0.19f) * 1.35f + cos(x * 0.43f) * 0.85f + sin(x * 0.91f) * 0.55f).dp.toPx()
                return (baseY + dxCenter * tanS + cone + coneStrength * 0.38f + rough).coerceAtMost(h - 1f)
            }

            // 1) Scattered falling grain stream (no solid smooth line)
            if (isRunning && fill < 0.995f) {
                val landX = w * 0.5f + tiltShiftX * 0.64f
                val landY = sandY(landX).coerceIn(6f, h - 2f)

                for (i in sandPool.gy.indices) {
                    val u = sandPool.gy[i]
                    val spread = (0.35f + u * u * 1.35f)
                    val gx = w * 0.5f + (landX - w * 0.5f) * u + sandPool.gxOff[i].dp.toPx() * spread
                    val gy = u * landY
                    val grainColor = when {
                        sandPool.gShade[i] > 0.66f -> sandLightGrain
                        sandPool.gShade[i] > 0.28f -> sandMid
                        else -> sandDarkGrain
                    }
                    val gSize = sandPool.gr[i].dp.toPx() * 0.68f
                    drawRect(
                        color = grainColor.copy(alpha = 0.88f * alphaScale),
                        topLeft = Offset(gx - gSize * 0.5f, gy - gSize * 0.5f),
                        size = Size(gSize, gSize)
                    )
                }
            }

            val stepPx = max(5f, w / 68f)

            // 2) Darker recessed back dune ridge for granular depth
            backWavePath.reset()
            backWavePath.moveTo(0f, h)
            var bx = 0f
            while (bx <= w + stepPx) {
                val px = min(bx, w)
                val py = min(h, sandY(px) - 4.5.dp.toPx() + sin(px * 0.11f) * 1.8.dp.toPx())
                backWavePath.lineTo(px, py)
                bx += stepPx
            }
            backWavePath.lineTo(w, h)
            backWavePath.close()
            drawPath(
                path = backWavePath,
                color = sandBot.copy(alpha = (if (isRunning) 0.44f else 0.30f) * alphaScale)
            )

            // 3) Main textured sand dune body
            wavePath.reset()
            wavePath.moveTo(0f, h)
            var x = 0f
            while (x <= w + stepPx) {
                val px = min(x, w)
                wavePath.lineTo(px, sandY(px))
                x += stepPx
            }
            wavePath.lineTo(w, h)
            wavePath.close()

            drawPath(
                path = wavePath,
                brush = Brush.verticalGradient(
                    0.0f to sandTop.copy(alpha = (if (isRunning) 0.72f else 0.50f) * alphaScale),
                    0.24f to sandMid.copy(alpha = (if (isRunning) 0.84f else 0.58f) * alphaScale),
                    1.0f to sandBot.copy(alpha = (if (isRunning) 0.92f else 0.66f) * alphaScale),
                    startY = max(0f, baseY - coneStrength),
                    endY = h
                )
            )

            // 4) Dense discrete square/grit mineral grains clipped inside mound (tactile real sand!)
            clipPath(wavePath) {
                for (i in sandPool.su.indices) {
                    val sx = sandPool.su[i] * w
                    val surfaceAtX = max(0f, sandY(sx))
                    val depthRange = max(8f, h - surfaceAtX)
                    val sy = surfaceAtX + sandPool.sv[i] * depthRange
                    if (sy < h - 1f) {
                        val grainColor = when {
                            sandPool.sShade[i] > 0.72f -> sandLightGrain
                            sandPool.sShade[i] > 0.36f -> sandMid
                            else -> sandDarkGrain
                        }
                        val gPx = sandPool.sr[i].dp.toPx() * 0.82f
                        drawRect(
                            color = grainColor.copy(alpha = sandPool.sa[i] * alphaScale),
                            topLeft = Offset(sx - gPx * 0.5f, sy - gPx * 0.5f),
                            size = Size(gPx, gPx)
                        )
                    }
                }
            }

            // 5) Loose crest & avalanche grains rolling down the tilted slope
            val apexX = w * 0.5f + tiltShiftX * 0.65f
            val slideDir = if (sandPool.smoothTilt >= 0f) -1f else 1f
            for (i in sandPool.avU.indices) {
                val u = sandPool.avU[i]
                val side = if (abs(sandPool.smoothTilt) > 6f) slideDir else if (i % 2 == 0) 1f else -1f
                val gx = (apexX + side * u * (w * 0.52f)).coerceIn(2f, w - 2f)
                val bounce = (sin(u * 22f + sandPool.timeSec * 8f) * 1.4f).coerceAtLeast(0f).dp.toPx()
                val gy = (sandY(gx) - 1.dp.toPx() - bounce).coerceIn(2f, h - 2f)
                val gPx = sandPool.avSize[i].dp.toPx() * 0.85f
                drawRect(
                    color = (if (i % 3 == 0) sandLightGrain else sandTop).copy(alpha = (1f - u * 0.45f) * 0.82f * alphaScale),
                    topLeft = Offset(gx - gPx * 0.5f, gy - gPx * 0.5f),
                    size = Size(gPx, gPx)
                )
            }

            // 6) Tiny inlet nozzle lip at top center
            val nozzleW = 28.dp.toPx()
            val nozzleH = 3.5.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f * alphaScale),
                topLeft = Offset((w - nozzleW) * 0.5f, 0f),
                size = Size(nozzleW, nozzleH),
                cornerRadius = CornerRadius(nozzleH, nozzleH)
            )
        }
    }
}

/**
 * Winning C · Energy Shimmer border strip around the rounded seconds card.
 * Glides a calm bright highlight along the lit segment while [isRunning] is true;
 * flattens and dims cleanly when paused. Uses [accentColor] directly (no Final 60s amber shift).
 */
@Composable
fun ShimmerBorderProgressRing(
    ringProgressState: State<Float>,
    isRunning: Boolean,
    cornerRadius: Dp,
    trackColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val fullRingPath = remember { Path() }
    val progressRingPath = remember { Path() }
    val shimmerPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    val shimmerPhase = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRunning) {
        if (!isRunning) {
            shimmerPhase.floatValue = 0f
            return@LaunchedEffect
        }
        val periodNs = 2_400_000_000L
        val startNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                shimmerPhase.floatValue = (((now - startNs) % periodNs).toFloat() / periodNs.toFloat())
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val strokePx = 4.dp.toPx()
        val inset = strokePx / 2f
        val w = size.width
        val h = size.height
        val r = (cornerRadius.toPx() - inset).coerceIn(4f, min(w, h) / 2f - inset)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(inset, inset),
            size = Size(w - strokePx, h - strokePx),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = strokePx)
        )

        val ringVal = ringProgressState.value.coerceIn(0f, 1f)
        if (ringVal <= 0.002f) return@Canvas

        val left = inset
        val top = inset
        val right = w - inset
        val bottom = h - inset
        val cx = w / 2f

        fullRingPath.reset()
        fullRingPath.moveTo(cx, top)
        fullRingPath.lineTo(right - r, top)
        fullRingPath.arcTo(Rect(right - 2f * r, top, right, top + 2f * r), -90f, 90f, false)
        fullRingPath.lineTo(right, bottom - r)
        fullRingPath.arcTo(Rect(right - 2f * r, bottom - 2f * r, right, bottom), 0f, 90f, false)
        fullRingPath.lineTo(left + r, bottom)
        fullRingPath.arcTo(Rect(left, bottom - 2f * r, left + 2f * r, bottom), 90f, 90f, false)
        fullRingPath.lineTo(left, top + r)
        fullRingPath.arcTo(Rect(left, top, left + 2f * r, top + 2f * r), 180f, 90f, false)
        fullRingPath.lineTo(cx, top)

        pathMeasure.setPath(fullRingPath, false)
        val segEnd = pathMeasure.length * ringVal
        progressRingPath.reset()
        pathMeasure.getSegment(0f, segEnd, progressRingPath, true)

        drawPath(
            path = progressRingPath,
            color = if (isRunning) accentColor else accentColor.copy(alpha = 0.45f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        if (isRunning) {
            val p = shimmerPhase.floatValue
            val env = sin(p * PI.toFloat()).coerceIn(0f, 1f)
            if (env > 0.02f) {
                val shimLen = min(segEnd * 0.32f, 92.dp.toPx())
                val startPos = p * (segEnd + shimLen) - shimLen
                val visStart = max(0f, startPos)
                val visEnd = min(segEnd, startPos + shimLen)
                if (visEnd - visStart > 2f) {
                    shimmerPath.reset()
                    pathMeasure.getSegment(visStart, visEnd, shimmerPath, true)
                    // Soft halo under gliding highlight
                    drawPath(
                        path = shimmerPath,
                        color = accentColor.copy(alpha = 0.28f * env),
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Crisp luminous energy highlight
                    drawPath(
                        path = shimmerPath,
                        color = Color.White.copy(alpha = 0.78f * env),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
