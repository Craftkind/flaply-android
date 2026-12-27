package com.flaply.focus.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * AGSL optical lens shader for true light-bending Liquid Glass (Android 13+ / API 33+).
 *
 * Computes a rounded-rectangle signed distance field (SDF) across each card, bends the
 * live backdrop coordinates inward along the curved meniscus bevel, separates R/G/B slightly
 * for realistic chromatic edge dispersion, and overlays a gyro-reactive Fresnel specular rim.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 cardSize;
uniform float2 cardOrigin;
uniform float cornerRadius;
uniform float bezelWidth;
uniform float refractStrength;
uniform float chromaOffset;
uniform float2 lightDir;

float roundedRectSdf(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 localPos = fragCoord - cardOrigin;
    float2 halfSize = cardSize * 0.5;
    float2 centered = localPos - halfSize;

    float d = roundedRectSdf(centered, halfSize, cornerRadius);

    // Outside the card or far beyond the bevel, pass pixels through cleanly.
    if (d > 2.0) {
        return content.eval(fragCoord);
    }

    // Smooth meniscus profile: 1.0 right at the glass edge, 0.0 in the clear center.
    float rim = clamp(1.0 + d / bezelWidth, 0.0, 1.0);
    float curve = rim * rim * (3.0 - 2.0 * rim);

    // Finite-difference normal of the rounded-rect SDF.
    float eps = 1.5;
    float nx = roundedRectSdf(centered + float2(eps, 0.0), halfSize, cornerRadius)
             - roundedRectSdf(centered - float2(eps, 0.0), halfSize, cornerRadius);
    float ny = roundedRectSdf(centered + float2(0.0, eps), halfSize, cornerRadius)
             - roundedRectSdf(centered - float2(0.0, eps), halfSize, cornerRadius);
    float2 normal = normalize(float2(nx, ny) + float2(0.0001));

    // Bend sample coordinates inward along the curved edge like a convex glass lens.
    float2 shift = -normal * (curve * refractStrength);
    float2 chroma = normal * (curve * chromaOffset);

    // Tiny subtle interior magnification towards center for real lens depth.
    float2 centerLens = -centered * (0.018 * (1.0 - rim));

    float2 baseUv = fragCoord + shift + centerLens;
    half rChan = content.eval(baseUv - chroma).r;
    half gChan = content.eval(baseUv).g;
    half bChan = content.eval(baseUv + chroma).b;
    half aChan = content.eval(baseUv).a;

    half3 refracted = half3(rChan, gChan, bChan);

    // Soft glass internal lift (tiny crisp contrast boost, crystal-clear center).
    float luma = dot(refracted, half3(0.299, 0.587, 0.114));
    refracted = mix(half3(luma), refracted, 1.24);
    refracted += half3(0.035) * (1.0 - rim * 0.4);

    // Gyro-reactive Fresnel specular rim lighting + subtle opposite bounce light.
    float fresnel = pow(rim, 2.2);
    float specMain = max(dot(normal, normalize(lightDir)), 0.0);
    float specOpp = max(dot(normal, normalize(-lightDir)), 0.0);
    float rimGlow = fresnel * (0.20 + 0.52 * specMain + 0.18 * specOpp);

    // Faint prismatic dispersion glaze right on the outermost curved edge.
    half3 prism = half3(0.45, 0.90, 1.0) * (specMain * fresnel * 0.18)
                + half3(1.0, 0.78, 0.48) * (specOpp * fresnel * 0.14);

    half3 finalRgb = clamp(refracted + half3(rimGlow) + prism, half3(0.0), half3(1.0));
    return half4(finalRgb, aChan);
}
"""

private class LiquidGlassEffectCache {
    var lastOriginX = Float.NaN
    var lastOriginY = Float.NaN
    var lastWidth = Float.NaN
    var lastHeight = Float.NaN
    var lastTilt = Float.NaN
    var cachedComposeEffect: androidx.compose.ui.graphics.RenderEffect? = null
}

/**
 * Applies true light-bending Liquid Glass refraction on Android 13+ (API 33+),
 * crisp GPU blur on Android 12 (API 31–32), and clean passthrough on API 24–30
 * (paired with our multi-stop specular bevel overlay in FlipClockComponents).
 *
 * Reads [cardOriginState] and [tiltState] purely inside `graphicsLayer` so gyro
 * updates and window shifts never trigger Compose recomposition during flips.
 */
fun Modifier.liquidGlassBackdropEffect(
    cardOriginState: State<Offset>,
    cardWidth: Float,
    cardHeight: Float,
    cornerRadiusPx: Float,
    bezelWidthPx: Float,
    refractStrengthPx: Float,
    chromaOffsetPx: Float,
    tiltState: State<Float>
): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(LIQUID_GLASS_AGSL) }
        val blurEffect = remember {
            RenderEffect.createBlurEffect(10f, 10f, Shader.TileMode.CLAMP)
        }
        val cache = remember { LiquidGlassEffectCache() }
        this.graphicsLayer {
            if (cardWidth <= 4f || cardHeight <= 4f) return@graphicsLayer
            val origin = cardOriginState.value
            val tiltDeg = tiltState.value

            val unchanged = cache.cachedComposeEffect != null &&
                abs(origin.x - cache.lastOriginX) < 0.5f &&
                abs(origin.y - cache.lastOriginY) < 0.5f &&
                abs(cardWidth - cache.lastWidth) < 0.5f &&
                abs(cardHeight - cache.lastHeight) < 0.5f &&
                abs(tiltDeg - cache.lastTilt) < 0.30f

            if (!unchanged) {
                val angleRad = ((tiltDeg - 32f) * PI / 180.0).toFloat()
                shader.setFloatUniform("cardSize", cardWidth, cardHeight)
                shader.setFloatUniform("cardOrigin", origin.x, origin.y)
                shader.setFloatUniform("cornerRadius", cornerRadiusPx.coerceAtLeast(4f))
                shader.setFloatUniform("bezelWidth", bezelWidthPx.coerceAtLeast(16f))
                shader.setFloatUniform("refractStrength", refractStrengthPx)
                shader.setFloatUniform("chromaOffset", chromaOffsetPx)
                shader.setFloatUniform("lightDir", sin(angleRad), -cos(angleRad))

                val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                cache.cachedComposeEffect = RenderEffect.createChainEffect(lensEffect, blurEffect)
                    .asComposeRenderEffect()
                cache.lastOriginX = origin.x
                cache.lastOriginY = origin.y
                cache.lastWidth = cardWidth
                cache.lastHeight = cardHeight
                cache.lastTilt = tiltDeg
            }
            renderEffect = cache.cachedComposeEffect
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val blur = remember {
            RenderEffect.createBlurEffect(16f, 16f, Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
        this.graphicsLayer {
            renderEffect = blur
        }
    } else {
        this
    }
}
