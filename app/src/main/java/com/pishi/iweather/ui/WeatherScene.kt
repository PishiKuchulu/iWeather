package com.pishi.iweather.ui

import android.app.ActivityManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import com.pishi.iweather.R
import com.pishi.iweather.data.WeatherReport
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/**
 * The 16 hero scenes of iWeather. Each one has a hand-built day and night illustration
 * (res/drawable-nodpi/scene_<kind>_<day|night>.webp); [SceneArt] lays the live particles
 * (rain, snow, hail, stars, wind streaks, lightning flash) on top of it.
 */
enum class SceneKind {
    CLEAR, PARTLY_CLOUDY, CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, HEAVY_RAIN,
    THUNDERSTORM, HAIL, SLEET, SNOW, BLIZZARD, WINDY, DUST, HOT,
}

/** WMO code (+ wind / heat / dust / cloud cover) -> scene. Mirrors the mapping documented in docs/WEATHER-SCENES.md. */
fun sceneFor(report: WeatherReport): SceneKind {
    val c = report.current
    val dust = report.air?.dust ?: 0.0
    val base = when (c.weatherCode) {
        0, 1 -> SceneKind.CLEAR
        2 -> SceneKind.PARTLY_CLOUDY
        3 -> if ((c.cloudCover ?: 100) < 80) SceneKind.CLOUDY else SceneKind.OVERCAST
        45, 48 -> SceneKind.FOG
        51, 53, 55 -> SceneKind.DRIZZLE
        56, 57, 66, 67 -> SceneKind.SLEET
        61 -> SceneKind.DRIZZLE
        63, 80, 81 -> SceneKind.RAIN
        65, 82 -> SceneKind.HEAVY_RAIN
        71, 73, 77, 85 -> SceneKind.SNOW
        75, 86 -> SceneKind.BLIZZARD
        95 -> SceneKind.THUNDERSTORM
        96, 99 -> SceneKind.HAIL
        else -> if ((c.cloudCover ?: 0) >= 80) SceneKind.OVERCAST else SceneKind.CLOUDY
    }
    val dry = base == SceneKind.CLEAR || base == SceneKind.PARTLY_CLOUDY || base == SceneKind.CLOUDY
    return when {
        dry && dust >= 120.0 -> SceneKind.DUST
        dry && (c.windSpeed ?: 0.0) >= 35.0 -> SceneKind.WINDY
        base == SceneKind.CLEAR && c.isDay && c.temperature >= 38.0 -> SceneKind.HOT
        else -> base
    }
}

@DrawableRes
fun sceneRes(kind: SceneKind, night: Boolean): Int = when (kind) {
        SceneKind.CLEAR -> if (night) R.drawable.scene_clear_night else R.drawable.scene_clear_day
        SceneKind.PARTLY_CLOUDY -> if (night) R.drawable.scene_partly_cloudy_night else R.drawable.scene_partly_cloudy_day
        SceneKind.CLOUDY -> if (night) R.drawable.scene_cloudy_night else R.drawable.scene_cloudy_day
        SceneKind.OVERCAST -> if (night) R.drawable.scene_overcast_night else R.drawable.scene_overcast_day
        SceneKind.FOG -> if (night) R.drawable.scene_fog_night else R.drawable.scene_fog_day
        SceneKind.DRIZZLE -> if (night) R.drawable.scene_drizzle_night else R.drawable.scene_drizzle_day
        SceneKind.RAIN -> if (night) R.drawable.scene_rain_night else R.drawable.scene_rain_day
        SceneKind.HEAVY_RAIN -> if (night) R.drawable.scene_heavy_rain_night else R.drawable.scene_heavy_rain_day
        SceneKind.THUNDERSTORM -> if (night) R.drawable.scene_thunderstorm_night else R.drawable.scene_thunderstorm_day
        SceneKind.HAIL -> if (night) R.drawable.scene_hail_night else R.drawable.scene_hail_day
        SceneKind.SLEET -> if (night) R.drawable.scene_sleet_night else R.drawable.scene_sleet_day
        SceneKind.SNOW -> if (night) R.drawable.scene_snow_night else R.drawable.scene_snow_day
        SceneKind.BLIZZARD -> if (night) R.drawable.scene_blizzard_night else R.drawable.scene_blizzard_day
        SceneKind.WINDY -> if (night) R.drawable.scene_windy_night else R.drawable.scene_windy_day
        SceneKind.DUST -> if (night) R.drawable.scene_dust_night else R.drawable.scene_dust_day
        SceneKind.HOT -> if (night) R.drawable.scene_clear_night else R.drawable.scene_hot_day
}

/** Scene illustration + animated particles. Mirrored in RTL so the sun/moon stays opposite the text column. */
@Composable
fun SceneArt(
    scene: SceneKind,
    night: Boolean,
    animated: Boolean,
    thunder: Boolean,
    modifier: Modifier = Modifier,
    windKmh: Float = 0f,
    particleAmount: Float = 1f,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.aspectRatio(1104f / 660f)) {
        Crossfade(
            targetState = sceneRes(scene, night),
            modifier = Modifier.fillMaxSize(),
            animationSpec = tween(if (animated) 600 else 0),
            label = "scene",
        ) { res ->
            Image(
                painter = painterResource(res),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = if (rtl) -1f else 1f },
            )
        }
        val context = LocalContext.current
        val lowRam = remember(context) {
            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        }
        SceneParticles(
            scene, night, animated, thunder, rtl,
            if (lowRam) particleAmount * 0.5f else particleAmount,
            (windKmh / 100f).coerceIn(0f, 0.45f),
            Modifier.fillMaxSize(),
        )
    }
}

private data class ParticleSpec(
    val rain: Int = 0,
    val snow: Int = 0,
    val hail: Int = 0,
    val stars: Int = 0,
    val streaks: Int = 0,
    val dust: Int = 0,
    val flash: Boolean = false,
    val slant: Float = 0.2f,
) {
    val any: Boolean get() = rain + snow + hail + stars + streaks + dust > 0 || flash
}

private fun specFor(scene: SceneKind, night: Boolean, thunder: Boolean): ParticleSpec = when (scene) {
    SceneKind.CLEAR -> ParticleSpec(stars = if (night) 40 else 0)
    SceneKind.PARTLY_CLOUDY -> ParticleSpec(stars = if (night) 16 else 0)
    SceneKind.CLOUDY -> ParticleSpec(stars = if (night) 6 else 0)
    SceneKind.DRIZZLE -> ParticleSpec(rain = 45, slant = 0.12f)
    SceneKind.RAIN -> ParticleSpec(rain = 90, slant = 0.2f)
    SceneKind.HEAVY_RAIN -> ParticleSpec(rain = 170, slant = 0.3f)
    SceneKind.THUNDERSTORM -> ParticleSpec(rain = 130, slant = 0.28f, flash = true)
    SceneKind.HAIL -> ParticleSpec(hail = 38, flash = thunder)
    SceneKind.SLEET -> ParticleSpec(rain = 60, snow = 35, slant = 0.18f)
    SceneKind.SNOW -> ParticleSpec(snow = 70)
    SceneKind.BLIZZARD -> ParticleSpec(snow = 140, streaks = 26)
    SceneKind.WINDY -> ParticleSpec(streaks = 22, stars = if (night) 24 else 0)
    SceneKind.DUST -> ParticleSpec(dust = 70, streaks = 18)
    SceneKind.FOG, SceneKind.OVERCAST, SceneKind.HOT -> ParticleSpec()
}

/**
 * PRF-02: one particle kind as a flat [x, y, v] FloatArray. The draw loop
 * indexes it directly — no per-frame iterators, no per-particle objects.
 */
private class ParticleField(val data: FloatArray) {
    val count: Int get() = data.size / 3
}

private class ParticleSet(
    val rain: ParticleField,
    val snow: ParticleField,
    val hail: ParticleField,
    val stars: ParticleField,
    val streaks: ParticleField,
    val dust: ParticleField,
)

@Composable
private fun SceneParticles(
    scene: SceneKind,
    night: Boolean,
    animated: Boolean,
    thunder: Boolean,
    rtl: Boolean,
    particleAmount: Float,
    windSlant: Float,
    modifier: Modifier,
) {
    val spec = remember(scene, night, thunder, particleAmount, windSlant) {
        val base = specFor(scene, night, thunder)
        base.copy(
            rain = (base.rain * particleAmount).toInt(), snow = (base.snow * particleAmount).toInt(),
            hail = (base.hail * particleAmount).toInt(), stars = (base.stars * particleAmount).toInt(),
            streaks = (base.streaks * particleAmount).toInt(), dust = (base.dust * particleAmount).toInt(),
            slant = base.slant + windSlant,
        )
    }
    if (!spec.any) return

    // The frame clock is only READ inside the draw lambda, so a new frame invalidates drawing
    // but never triggers recomposition of this composable.
    var frameMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(animated, spec) {
        if (animated) {
            while (true) {
                withFrameMillis { frameMs = it }
                // AUD-007: ambient particles do not need display rate — capping the
                // redraw cadence at ~30 fps halves the hero's idle GPU/CPU wakeups.
                // Motion still derives from the frame clock, so speeds are unchanged.
                delay(32)
            }
        }
    }
    val motes = remember(scene, night, particleAmount) {
        val r = Random(scene.ordinal * 31 + if (night) 7 else 3)
        fun field(n: Int): ParticleField {
            val data = FloatArray(n * 3)
            var i = 0
            repeat(n) {
                data[i] = r.nextFloat()
                data[i + 1] = r.nextFloat()
                data[i + 2] = 0.6f + r.nextFloat() * 0.8f
                i += 3
            }
            return ParticleField(data)
        }
        // Same build order as before, so the seeded field is unchanged.
        ParticleSet(field(spec.rain), field(spec.snow), field(spec.hail),
            field(spec.stars), field(spec.streaks), field(spec.dust))
    }
    val rainColor = if (night) Color(0xFF7DD3FC) else Color(0xFFC4D8FF)

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = frameMs / 1000f
        val dir = if (rtl) 1f else -1f // the art leans its rain toward the sun's opposite side; mirror in RTL
        val dens = density

        // PRF-02: index loops over flat arrays; colors hoisted out of the
        // per-particle path (Color/Offset are value classes, but the alpha
        // math and constructor calls still ran per particle per frame).
        val rain = motes.rain.data
        var i = 0
        while (i < rain.size) {
            val x0 = rain[i]; val y0 = rain[i + 1]; val v = rain[i + 2]; i += 3
            val prog = (y0 + t * v * 0.9f) % 1f
            val y = prog * h
            val len = h * (0.045f + 0.035f * v)
            val x = (((x0 * w + dir * spec.slant * y) % w) + w) % w
            drawLine(
                color = rainColor.copy(alpha = 0.35f + 0.3f * v / 1.4f),
                start = Offset(x, y),
                end = Offset(x + dir * spec.slant * len, y + len),
                strokeWidth = (0.7f + v) * dens,
                cap = StrokeCap.Round,
            )
        }
        val hailTrail = HAIL_TRAIL
        val hailCore = HAIL_CORE
        val hail = motes.hail.data
        i = 0
        while (i < hail.size) {
            val x0 = hail[i]; val y0 = hail[i + 1]; val v = hail[i + 2]; i += 3
            val prog = (y0 + t * v * 1.1f) % 1f
            val y = prog * h
            val x = (((x0 * w + dir * 0.25f * y) % w) + w) % w
            drawLine(
                hailTrail,
                Offset(x, y), Offset(x - dir * 0.3f * 22f * dens, y - 22f * dens),
                strokeWidth = 2f * dens, cap = StrokeCap.Round,
            )
            drawCircle(hailCore, radius = (2.2f + v * 1.6f) * dens, center = Offset(x, y))
        }
        val snow = motes.snow.data
        i = 0
        while (i < snow.size) {
            val x0 = snow[i]; val y0 = snow[i + 1]; val v = snow[i + 2]; i += 3
            val prog = (y0 + t * v * 0.07f) % 1f
            val y = prog * h
            val x = x0 * w + sin(t * 0.9f + y0 * 20f) * 9f * dens
            drawCircle(Color.White.copy(alpha = 0.55f + 0.35f * (v / 1.4f)), radius = (1.1f + v * 1.5f) * dens, center = Offset(x, y))
        }
        val starColor = STAR_COLOR
        val stars = motes.stars.data
        i = 0
        while (i < stars.size) {
            val x0 = stars[i]; val y0 = stars[i + 1]; val v = stars[i + 2]; i += 3
            val twinkle = 0.3f + 0.7f * (0.5f + 0.5f * sin(t * (1f + v * 1.6f) + x0 * 40f))
            drawCircle(
                starColor.copy(alpha = 0.85f * twinkle),
                radius = (0.6f + v * 0.9f) * dens,
                center = Offset(x0 * w, y0 * h * 0.58f),
            )
        }
        val streakColor = STREAK_COLOR
        val streaks = motes.streaks.data
        i = 0
        while (i < streaks.size) {
            val x0 = streaks[i]; val y0 = streaks[i + 1]; val v = streaks[i + 2]; i += 3
            val travel = ((x0 + t * 0.09f * v) % 1.3f) - 0.15f
            val x = (if (rtl) 1f - travel else travel) * w
            val y = y0 * h * 0.85f
            val len = w * 0.07f * v * (if (rtl) -1f else 1f)
            drawLine(streakColor, Offset(x, y), Offset(x + len, y + h * 0.004f), strokeWidth = 1.2f * dens, cap = StrokeCap.Round)
        }
        val dustColor = DUST_COLOR
        val dust = motes.dust.data
        i = 0
        while (i < dust.size) {
            val x0 = dust[i]; val y0 = dust[i + 1]; val v = dust[i + 2]; i += 3
            val x = ((x0 + t * 0.05f * v) % 1f) * w
            val y = (y0 + sin(t * 0.4f + x0 * 9f) * 0.015f) * h
            drawCircle(dustColor, radius = (0.7f + v * 0.9f) * dens, center = Offset(x, y))
        }
        if (spec.flash && animated) {
            val cycle = t % 6f
            if (cycle < 0.12f || (cycle > 0.26f && cycle < 0.34f)) {
                drawRect(FLASH_COLOR)
            }
        }
    }
}

// PRF-02: particle colors as constants, built once — not per particle per frame.
private val HAIL_TRAIL = Color(0xFFCFE0FF).copy(alpha = 0.25f)
private val HAIL_CORE = Color(0xFFF2F7FF)
private val STAR_COLOR = Color(0xFFE0F2FE)
private val STREAK_COLOR = Color.White.copy(alpha = 0.22f)
private val DUST_COLOR = Color(0xFFF2CF98).copy(alpha = 0.55f)
private val FLASH_COLOR = Color.White.copy(alpha = 0.16f)
