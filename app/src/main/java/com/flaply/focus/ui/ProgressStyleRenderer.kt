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
import com.flaply.focus.nativecore.FlaplyNative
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

private class RingPathCache {
    var w = -1f
    var h = -1f
    var r = -1f
    val fullPath = Path()
    val progressPath = Path()
    val shimmerPath = Path()
    val measure = PathMeasure()
}

private class ContainerFrameState {
    var widthPx = 0f
    var heightPx = 0f
    var density = 2f
    var lastDt = 0.016f
    var lastNanos = 0L
    val liquidOut = FloatArray(FlaplyNative.LIQUID_OUT_LEN)
    val sandOut = FloatArray(FlaplyNative.SAND_OUT_LEN)
    var hasNativeLiquidFrame = false
    var hasNativeSandFrame = false
    var needsFastFrame = true
}

/**
 * Renders the Liquid Fill or Sand Fill container inside the seconds card.
 * Physics & wave sampling execute inside the compiled Rust `flaply-core` engine
 * (`libflaply_core.so`) writing into pre-allocated float buffers (zero heap allocation,
 * zero recompositions, zero Skia `clipPath` masks).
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
    val useNative = FlaplyNative.isLoaded
    val liquidPool = remember { if (!useNative) LiquidParticlePool() else null }
    val sandPool = remember { if (!useNative) SandParticlePool() else null }
    val wavePath = remember { Path() }
    val backWavePath = remember { Path() }
    val streamPath = remember { Path() }
    val crestPath = remember { Path() }
    val frameClockNanos = remember { mutableLongStateOf(0L) }
    val frameState = remember { ContainerFrameState() }

    val liquidHandleState = remember { mutableLongStateOf(0L) }
    val sandHandleState = remember { mutableLongStateOf(0L) }

    DisposableEffect(style, useNative) {
        if (useNative && style == TimerProgressStyle.LIQUID && liquidHandleState.longValue == 0L) {
            liquidHandleState.longValue = FlaplyNative.liquidCreate()
        }
        if (useNative && style == TimerProgressStyle.SAND && sandHandleState.longValue == 0L) {
            sandHandleState.longValue = FlaplyNative.sandCreate()
        }
        onDispose {
            val lh = liquidHandleState.longValue
            if (lh != 0L) {
                FlaplyNative.liquidDestroy(lh)
                liquidHandleState.longValue = 0L
            }
            val sh = sandHandleState.longValue
            if (sh != 0L) {
                FlaplyNative.sandDestroy(sh)
                sandHandleState.longValue = 0L
            }
        }
    }

    // Precompute accent-derived palettes once per color change (zero lerp per frame).
    val liquidTopColor = remember(accentColor) { lerp(accentColor, Color.White, 0.30f) }
    val liquidBotColor = remember(accentColor) { lerp(accentColor, Color(0xFF040A0B), 0.52f) }
    val liquidStreamColor = remember(accentColor) { lerp(accentColor, Color.White, 0.45f) }

    val sandTop = remember(accentColor) { lerp(accentColor, Color(0xFFFFFDF7), 0.36f) }
    val sandMid = remember(accentColor) { lerp(accentColor, Color(0xFF1A1916), 0.14f) }
    val sandBot = remember(accentColor) { lerp(accentColor, Color(0xFF0A0A0C), 0.56f) }
    val sandDarkGrain = remember(accentColor) { lerp(accentColor, Color.Black, 0.64f) }
    val sandLightGrain = remember(accentColor) { lerp(accentColor, Color.White, 0.58f) }

    LaunchedEffect(style, isRunning) {
        if (style != TimerProgressStyle.LIQUID && style != TimerProgressStyle.SAND) {
            return@LaunchedEffect
        }
        frameState.lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (frameState.lastNanos == 0L) 0.016f else {
                    ((now - frameState.lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                frameState.lastNanos = now
                frameState.lastDt = dt
                val targetTilt = tiltDegState.value
                val w = frameState.widthPx
                val h = frameState.heightPx

                if (useNative && w > 4f && h > 4f) {
                    val fill = progressState.value.coerceIn(0f, 1f)
                    if (style == TimerProgressStyle.LIQUID) {
                        val lh = liquidHandleState.longValue
                        val ok = FlaplyNative.liquidStepAndSample(
                            lh, dt, targetTilt, isRunning, w, h, frameState.density, fill, frameState.liquidOut
                        )
                        frameState.hasNativeLiquidFrame = ok
                        frameState.needsFastFrame = if (ok) frameState.liquidOut[7] > 0.5f else isRunning
                    } else {
                        val sh = sandHandleState.longValue
                        val ok = FlaplyNative.sandStepAndSample(
                            sh, dt, targetTilt, isRunning, w, h, frameState.density, fill, frameState.sandOut
                        )
                        frameState.hasNativeSandFrame = ok
                        frameState.needsFastFrame = if (ok) frameState.sandOut[5] > 0.5f else isRunning
                    }
                } else if (style == TimerProgressStyle.LIQUID && liquidPool != null) {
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
                    frameState.needsFastFrame = isRunning || abs(targetTilt - liquidPool.smoothTilt) + abs(liquidPool.sloshVel) >= 0.08f
                } else if (style == TimerProgressStyle.SAND && sandPool != null) {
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
                    frameState.needsFastFrame = isRunning || abs(targetTilt - sandPool.smoothTilt) >= 0.08f
                }

                frameClockNanos.longValue = now
            }
            if (!isRunning && !frameState.needsFastFrame) {
                kotlinx.coroutines.delay(90L)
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
        frameState.widthPx = w
        frameState.heightPx = h
        frameState.density = density
        val fill = progressState.value.coerceIn(0f, 1f)

        if (style == TimerProgressStyle.LIQUID) {
            if (useNative && frameState.hasNativeLiquidFrame) {
                val buf = frameState.liquidOut
                val baseLineY = buf[0]
                val swayX = buf[2]
                val streamEndY = buf[3]
                val rip = buf[4]
                val sampleCount = buf[6].toInt().coerceIn(2, FlaplyNative.LIQUID_WAVE_SAMPLES)
                val topX = w * 0.5f

                // 1) Trickling stream + droplets + ripple ring
                val dropStart = FlaplyNative.LIQUID_HEADER_LEN + FlaplyNative.LIQUID_WAVE_SAMPLES * 3
                if (isRunning && fill < 0.995f) {
                    streamPath.reset()
                    streamPath.moveTo(topX, 2f)
                    streamPath.quadraticTo(topX + swayX * 0.55f, streamEndY * 0.52f, topX + swayX, streamEndY)
                    drawPath(
                        path = streamPath,
                        color = liquidStreamColor.copy(alpha = 0.56f * alphaScale),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val dropColor = liquidStreamColor.copy(alpha = 0.85f * alphaScale)
                    for (i in 0 until FlaplyNative.LIQUID_DROP_COUNT) {
                        val o = dropStart + i * 3
                        drawCircle(color = dropColor, radius = buf[o + 2], center = Offset(buf[o], buf[o + 1]))
                    }
                    val rx = (4f + rip * 16f).dp.toPx()
                    val ry = (1.6f + rip * 3.5f).dp.toPx()
                    drawOval(
                        color = Color.White.copy(alpha = (1f - rip) * 0.44f * alphaScale),
                        topLeft = Offset(topX + swayX - rx, streamEndY - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }

                // 2) Wave paths built straight from precomputed Rust samples (zero Kotlin trig!)
                backWavePath.reset()
                wavePath.reset()
                crestPath.reset()
                backWavePath.moveTo(0f, h)
                wavePath.moveTo(0f, h)
                for (i in 0 until sampleCount) {
                    val o = FlaplyNative.LIQUID_HEADER_LEN + i * 3
                    val px = buf[o]
                    val fy = buf[o + 1]
                    val by = buf[o + 2]
                    wavePath.lineTo(px, fy)
                    backWavePath.lineTo(px, by)
                    if (i == 0) crestPath.moveTo(px, fy) else crestPath.lineTo(px, fy)
                }
                backWavePath.lineTo(w, h)
                backWavePath.close()
                wavePath.lineTo(w, h)
                wavePath.close()

                drawPath(
                    path = backWavePath,
                    color = accentColor.copy(alpha = (if (isRunning) 0.24f else 0.14f) * alphaScale)
                )
                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        0.0f to liquidTopColor.copy(alpha = (if (isRunning) 0.80f else 0.54f) * alphaScale),
                        0.30f to accentColor.copy(alpha = (if (isRunning) 0.78f else 0.52f) * alphaScale),
                        1.0f to liquidBotColor.copy(alpha = (if (isRunning) 0.86f else 0.58f) * alphaScale),
                        startY = max(0f, baseLineY - 26.dp.toPx()),
                        endY = h
                    )
                )

                // 3) Rising micro-bubbles — pre-bounded in Rust, ZERO Skia clipPath needed!
                val bubbleStart = dropStart + FlaplyNative.LIQUID_DROP_COUNT * 3
                val bubbleColor = Color.White.copy(alpha = 0.22f * alphaScale)
                for (i in 0 until FlaplyNative.LIQUID_BUBBLE_COUNT) {
                    val o = bubbleStart + i * 3
                    val r = buf[o + 2]
                    if (r > 0f) {
                        drawCircle(color = bubbleColor, radius = r, center = Offset(buf[o], buf[o + 1]))
                    }
                }

                // 4) Specular meniscus line + nozzle lip
                drawPath(
                    path = crestPath,
                    color = Color.White.copy(alpha = (if (isRunning) 0.72f else 0.34f) * alphaScale),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                val nozzleW = 28.dp.toPx()
                val nozzleH = 3.5.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f * alphaScale),
                    topLeft = Offset((w - nozzleW) * 0.5f, 0f),
                    size = Size(nozzleW, nozzleH),
                    cornerRadius = CornerRadius(nozzleH, nozzleH)
                )
            } else if (liquidPool != null) {
                val fillH = max(8.dp.toPx(), fill * (h - 10.dp.toPx()))
                val baseLineY = h - fillH
                val tanA = tan(liquidPool.sloshAngle.coerceIn(-0.62f, 0.62f))
                val t = liquidPool.elapsedSec
                val waveAmp = if (!isRunning) 1.4.dp.toPx() else (3.6f + min(7.5f, abs(liquidPool.sloshVel) * 10f)).dp.toPx()
                fun surfaceY(x: Float): Float {
                    val dx = x - w * 0.5f
                    return baseLineY + dx * tanA + sin(x * 0.011f + t * if (isRunning) 2.7f else 0.6f) * waveAmp +
                        cos(x * 0.020f - t * 1.9f) * (waveAmp * 0.36f)
                }
                val stepPx = max(8f, w / 44f)
                wavePath.reset()
                wavePath.moveTo(0f, h)
                var x = 0f
                while (x <= w + stepPx) {
                    wavePath.lineTo(min(x, w), surfaceY(min(x, w)))
                    x += stepPx
                }
                wavePath.lineTo(w, h)
                wavePath.close()
                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        0.0f to liquidTopColor.copy(alpha = 0.72f * alphaScale),
                        1.0f to liquidBotColor.copy(alpha = 0.80f * alphaScale),
                        startY = max(0f, baseLineY - 26.dp.toPx()),
                        endY = h
                    )
                )
            }
        } else if (style == TimerProgressStyle.SAND) {
            if (useNative && frameState.hasNativeSandFrame) {
                val buf = frameState.sandOut
                val baseY = buf[0]
                val coneStrength = buf[1]
                val sampleCount = buf[4].toInt().coerceIn(2, FlaplyNative.SAND_WAVE_SAMPLES)

                val grainStart = FlaplyNative.SAND_HEADER_LEN + FlaplyNative.SAND_WAVE_SAMPLES * 3
                val speckStart = grainStart + FlaplyNative.SAND_GRAIN_COUNT * 4
                val avStart = speckStart + FlaplyNative.SAND_SPECK_COUNT * 5

                // 1) Scattered falling grain stream
                if (isRunning && fill < 0.995f) {
                    val gLight = sandLightGrain.copy(alpha = 0.88f * alphaScale)
                    val gMid = sandMid.copy(alpha = 0.88f * alphaScale)
                    val gDark = sandDarkGrain.copy(alpha = 0.88f * alphaScale)
                    for (i in 0 until FlaplyNative.SAND_GRAIN_COUNT) {
                        val o = grainStart + i * 4
                        val gSize = buf[o + 2]
                        val c = when (buf[o + 3].toInt()) {
                            2 -> gLight
                            1 -> gMid
                            else -> gDark
                        }
                        drawRect(
                            color = c,
                            topLeft = Offset(buf[o] - gSize * 0.5f, buf[o + 1] - gSize * 0.5f),
                            size = Size(gSize, gSize)
                        )
                    }
                }

                // 2) Back & front rough dune paths from Rust cache
                backWavePath.reset()
                wavePath.reset()
                backWavePath.moveTo(0f, h)
                wavePath.moveTo(0f, h)
                for (i in 0 until sampleCount) {
                    val o = FlaplyNative.SAND_HEADER_LEN + i * 3
                    val px = buf[o]
                    wavePath.lineTo(px, buf[o + 1])
                    backWavePath.lineTo(px, buf[o + 2])
                }
                backWavePath.lineTo(w, h)
                backWavePath.close()
                wavePath.lineTo(w, h)
                wavePath.close()

                drawPath(
                    path = backWavePath,
                    color = sandBot.copy(alpha = (if (isRunning) 0.44f else 0.30f) * alphaScale)
                )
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

                // 3) 260 discrete mineral specks — strictly bounded in Rust, ZERO Skia clipPath needed!
                for (i in 0 until FlaplyNative.SAND_SPECK_COUNT) {
                    val o = speckStart + i * 5
                    val gPx = buf[o + 2]
                    if (gPx > 0f) {
                        val baseC = when (buf[o + 4].toInt()) {
                            2 -> sandLightGrain
                            1 -> sandMid
                            else -> sandDarkGrain
                        }
                        drawRect(
                            color = baseC.copy(alpha = buf[o + 3] * alphaScale),
                            topLeft = Offset(buf[o] - gPx * 0.5f, buf[o + 1] - gPx * 0.5f),
                            size = Size(gPx, gPx)
                        )
                    }
                }

                // 4) Downhill avalanche grains
                for (i in 0 until FlaplyNative.SAND_AVALANCHE_COUNT) {
                    val o = avStart + i * 4
                    val gPx = buf[o + 2]
                    val baseC = if (i % 3 == 0) sandLightGrain else sandTop
                    drawRect(
                        color = baseC.copy(alpha = buf[o + 3] * alphaScale),
                        topLeft = Offset(buf[o] - gPx * 0.5f, buf[o + 1] - gPx * 0.5f),
                        size = Size(gPx, gPx)
                    )
                }

                // 5) Tiny inlet nozzle lip at top center
                val nozzleW = 28.dp.toPx()
                val nozzleH = 3.5.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f * alphaScale),
                    topLeft = Offset((w - nozzleW) * 0.5f, 0f),
                    size = Size(nozzleW, nozzleH),
                    cornerRadius = CornerRadius(nozzleH, nozzleH)
                )
            } else if (sandPool != null) {
                val baseFillH = max(6.dp.toPx(), fill * (h - 14.dp.toPx()))
                val baseY = h - baseFillH
                wavePath.reset()
                wavePath.moveTo(0f, h)
                wavePath.lineTo(0f, baseY)
                wavePath.lineTo(w, baseY)
                wavePath.lineTo(w, h)
                wavePath.close()
                drawPath(path = wavePath, color = sandMid.copy(alpha = 0.78f * alphaScale))
            }
        }
    }
}

/**
 * Winning C · Energy Shimmer border strip around the rounded seconds card.
 * Caches the rounded-rect Path & PathMeasure by (w, h, r) so frames only slice segments.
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
    val cache = remember { RingPathCache() }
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

        // Rebuild full perimeter path + PathMeasure ONLY when size or corner radius changes.
        if (cache.w != w || cache.h != h || cache.r != r) {
            cache.w = w
            cache.h = h
            cache.r = r
            val left = inset
            val top = inset
            val right = w - inset
            val bottom = h - inset
            val cx = w / 2f
            cache.fullPath.reset()
            cache.fullPath.moveTo(cx, top)
            cache.fullPath.lineTo(right - r, top)
            cache.fullPath.arcTo(Rect(right - 2f * r, top, right, top + 2f * r), -90f, 90f, false)
            cache.fullPath.lineTo(right, bottom - r)
            cache.fullPath.arcTo(Rect(right - 2f * r, bottom - 2f * r, right, bottom), 0f, 90f, false)
            cache.fullPath.lineTo(left + r, bottom)
            cache.fullPath.arcTo(Rect(left, bottom - 2f * r, left + 2f * r, bottom), 90f, 90f, false)
            cache.fullPath.lineTo(left, top + r)
            cache.fullPath.arcTo(Rect(left, top, left + 2f * r, top + 2f * r), 180f, 90f, false)
            cache.fullPath.lineTo(cx, top)
            cache.measure.setPath(cache.fullPath, false)
        }

        val segEnd = cache.measure.length * ringVal
        cache.progressPath.reset()
        cache.measure.getSegment(0f, segEnd, cache.progressPath, true)

        drawPath(
            path = cache.progressPath,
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
                    cache.shimmerPath.reset()
                    cache.measure.getSegment(visStart, visEnd, cache.shimmerPath, true)
                    drawPath(
                        path = cache.shimmerPath,
                        color = accentColor.copy(alpha = 0.28f * env),
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = cache.shimmerPath,
                        color = Color.White.copy(alpha = 0.78f * env),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
