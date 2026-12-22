package com.pishi.iweather.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pishi.iweather.data.City
import com.pishi.iweather.data.FavoritesStore
import com.pishi.iweather.data.HourPoint
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.ui.theme.lunaGlass
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.AppStrings
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.strings
import com.pishi.iweather.util.xs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// ============================ Luna sections ============================

@Composable
internal fun LunaHero(
    report: WeatherReport,
    scene: SceneKind,
    st: AppSettings,
    s: AppStrings,
    cityLocal: java.time.LocalDateTime,
    mood: String,
    isFav: Boolean,
    hasAlerts: Boolean,
    stale: Boolean,
    loading: Boolean,
    onMyLocation: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAlertsClick: () -> Unit,
    onSearchClick: () -> Unit = {},
    onOpenCities: () -> Unit = {},
    /** False when the CUR-08 alert banner above already applied the status-bar inset. */
    applyStatusBarPadding: Boolean = true,
) {
    val cur = report.current
    val info = wmoInfo(cur.weatherCode, cur.isDay)
    val condition = if (st.isFa) info.labelFa else info.labelEn
    val today = report.daily.firstOrNull()
    val shownTemp by androidx.compose.animation.core.animateFloatAsState(
        targetValue = cur.temperature.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(if (st.animations) 500 else 0),
        label = "heroTemperature",
    )
    val scrimAlpha = if (st.dynamicSky) Scrim.alphaFor(scene, night = !cur.isDay) else Scrim.FLOOR_ALPHA
    val veil = (0.48f + scrimAlpha * 0.45f).coerceIn(0.62f, 0.88f)

    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Luna.BgGlow.copy(alpha = 0.66f), Luna.Bg, Luna.BgDeep))),
    ) {
        if (st.dynamicSky) {
            // Illustrated scene + particles remain the identity, now as a dimmed
            // ambient backdrop under the reference image's navy glass system.
            Box(Modifier.matchParentSize().graphicsLayer { alpha = 0.40f }) {
                SceneArt(
                    scene = scene,
                    night = !cur.isDay,
                    animated = st.animations,
                    thunder = cur.weatherCode >= 95,
                    windKmh = (cur.windSpeed ?: 0.0).toFloat(),
                    particleAmount = if (st.reducedMotion) 0.5f else 1f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Luna.Bg.copy(alpha = veil * 0.72f),
                            0.52f to Luna.Bg.copy(alpha = veil),
                            1f to Luna.Bg,
                        ),
                    ),
                ),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "iWeather",
                    color = Luna.TextSoft, fontSize = 17.sp, fontWeight = FontWeight.Light,
                    letterSpacing = 1.6.sp, modifier = Modifier.weight(1f),
                )
                LunaRoundButton(LunaPaths.SEARCH, s.searchTitle, onSearchClick)
                Spacer(Modifier.width(8.dp))
                LunaRoundButton(LunaPaths.BELL, s.alertsTitle, onAlertsClick, badge = hasAlerts)
            }
            Spacer(Modifier.height(14.dp))

            // Reference location row: pin + city + chevron, wired to the cities sheet.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .lunaGlass(radius = 999.dp)
                        .semantics { contentDescription = s.navCities }
                        .clickable(onClick = onOpenCities)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LIcon(LunaPaths.PIN, Luna.Accent, iconSize = 18.dp, strokeWidth = 1.8f)
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            IranCities.displayName(report.city, st.isFa, keepCustomName = true),
                            color = Luna.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = IranCities.displaySubtitle(report.city, st.isFa)
                        if (subtitle.isNotBlank()) {
                            Text(
                                subtitle, color = Luna.TextMuted, fontSize = 11.5.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    LIcon(LunaPaths.CHEVRON_DOWN, Luna.TextMuted, iconSize = 18.dp, strokeWidth = 1.8f)
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(48.dp)
                        .semantics { contentDescription = if (isFav) s.favActionRemove else s.favActionAdd }
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    LIcon(
                        LunaPaths.STAR,
                        tint = if (isFav) Luna.Gold else Luna.TextMuted,
                        iconSize = 23.dp, strokeWidth = 1.6f,
                        fill = if (isFav) Luna.Gold else null,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                Dates.dual(cityLocal, st, Fmt.clock(cityLocal.hour * 60 + cityLocal.minute, st)),
                color = Luna.TextMuted, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                greetingFor(cityLocal.hour, s),
                color = Luna.TextSoft, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        Fmt.temp(shownTemp.toDouble(), st),
                        color = Luna.Text, fontSize = 84.sp, lineHeight = 88.sp,
                        fontWeight = FontWeight.Light, maxLines = 1, softWrap = false,
                    )
                    Text(
                        condition,
                        color = Luna.Text, fontSize = 21.sp, lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val feels = cur.feelsLike?.let { "${s.feelsLike} ${Fmt.temp(it, st)}" }
                    val range = today?.let { "H: ${Fmt.temp(it.tempMax, st)}  L: ${Fmt.temp(it.tempMin, st)}" }
                    val meta = listOfNotNull(feels, range).joinToString("  ·  ")
                    if (meta.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(meta, color = Luna.TextSoft, fontSize = 13.5.sp, lineHeight = 18.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .background(
                            Brush.radialGradient(listOf(Luna.GlassHighlight, Luna.AccentSoft, Color.Transparent)),
                            CircleShape,
                        )
                        .border(1.dp, Luna.StrokeC, CircleShape)
                        .semantics { contentDescription = condition },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(info.emoji, fontSize = 58.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                mood,
                color = Luna.TextSoft, fontSize = 13.5.sp, lineHeight = 19.sp,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LunaPillButton(
                    text = s.myLocation.removePrefix("📍").trim(),
                    onClick = onMyLocation,
                    leadingPath = LunaPaths.PIN,
                )
                if (loading) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(color = Luna.Accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                if (stale) {
                    Spacer(Modifier.width(10.dp))
                    Chip(s.staleBanner, Luna.Warning)
                }
            }
        }
    }
}

@Composable
internal fun LunaScoreCard(report: WeatherReport, st: AppSettings, s: AppStrings, comfort: Int, label: String) {
    val cur = report.current
    val today = report.daily.firstOrNull()
    Row(
        modifier = Modifier.fillMaxWidth().lunaGlass(24.dp).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LunaRing(progress = comfort / 100f, animated = st.animations, modifier = Modifier.size(116.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    Fmt.percent(comfort, st),
                    color = Luna.Content, fontSize = 32.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false,
                )
                if (cur.feelsLike != null) {
                    Text(
                        "${s.feelsLike} ${Fmt.temp(cur.feelsLike, st)}",
                        color = Luna.TextSoft, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    val x = xs(st)
                    val reasonText = when (Derived.feelsLikeReason(cur, report.hourly.firstOrNull()?.uvIndex)) {
                        Derived.FeelsReason.WIND -> x.feelsReasonWind
                        Derived.FeelsReason.HUMIDITY ->
                            if ((cur.feelsLike ?: cur.temperature) < cur.temperature) {
                                x.feelsReasonHumidityCold
                            } else {
                                x.feelsReasonHumidityWarm
                            }
                        Derived.FeelsReason.SUN -> x.feelsReasonSun
                        Derived.FeelsReason.NONE -> null
                    }
                    if (reasonText != null) {
                        Text(
                            reasonText, color = Luna.TextDim, fontSize = 10.sp, lineHeight = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
                if (comfort >= 85) {
                    Spacer(Modifier.height(2.dp))
                    LIcon(LunaPaths.CROWN, Luna.Gold, iconSize = 16.dp, strokeWidth = 1.5f, fill = Luna.Gold.copy(alpha = 0.55f))
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Luna.Text, fontSize = 21.sp, fontWeight = FontWeight.Medium, lineHeight = 25.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "${s.comfortTitle}: ${Insights.comfortLabel(comfort, st.lang)} (${Fmt.percent(comfort, st)})",
                color = Luna.TextMuted, fontSize = 14.sp, lineHeight = 20.sp,
            )
            if (today != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "${Fmt.temp(today.tempMin, st)} / ${Fmt.temp(today.tempMax, st)}",
                    color = Luna.TextDim, fontSize = 13.sp,
                )
            }
        }
        LunaStar(Modifier.align(Alignment.Top))
    }
}

@Composable
internal fun LunaStatRow(report: WeatherReport, st: AppSettings, s: AppStrings) {
    val cur = report.current
    val first = report.hourly.firstOrNull()
    val today = report.daily.firstOrNull()
    val pressureDiff = if (report.hourly.size >= 7) {
        val p0 = report.hourly[0].pressure
        val p6 = report.hourly[6].pressure
        if (p0 != null && p6 != null) p6 - p0 else 0.0
    } else {
        0.0
    }
    val trendArrow = when {
        pressureDiff >= 1.5 -> "↗"
        pressureDiff <= -1.5 -> "↘"
        else -> "→"
    }
    val dewLabel = if (st.isFa) "شبنم" else "Dew"
    val uv = first?.uvIndex
    val sunrise = today?.let { Fmt.isoHm(it.sunriseIso)?.let { hm -> Fmt.clock(hm, st) } } ?: "—"

    // Reference metric grid: three tiles across, icon + muted label over a bold value.
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LunaStat(
                LunaPaths.DROPLET, s.dHumidity, Fmt.percent(cur.humidity, st),
                "$dewLabel ${Fmt.temp(cur.dewPoint, st)}", Luna.Teal, Modifier.weight(1f),
            )
            LunaStat(
                LunaPaths.WIND, s.dWind, Fmt.wind(cur.windSpeed, st),
                Insights.windDirection(cur.windDirection, st.lang), Luna.Accent, Modifier.weight(1f),
            )
            LunaStat(
                LunaPaths.SUN, s.ddUv,
                uv?.let { Fmt.num(it.roundToInt(), st) } ?: "—",
                uv?.let { Insights.uvLabel(it, st.lang) } ?: "—",
                Luna.Gold, Modifier.weight(1f), highlight = true,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LunaStat(
                LunaPaths.EYE, s.dVisibility, Fmt.visibility(first?.visibilityM, st),
                "☁ ${Fmt.percent(cur.cloudCover, st)}", Luna.Accent, Modifier.weight(1f),
            )
            LunaStat(
                LunaPaths.SUN, s.sunrise, sunrise,
                today?.let { Fmt.isoHm(it.sunsetIso)?.let { hm -> Fmt.clock(hm, st) } } ?: "—",
                Luna.Gold, Modifier.weight(1f),
            )
            LunaStat(
                LunaPaths.GAUGE, s.dPressure, Fmt.pressure(cur.pressure, st),
                trendArrow, if (pressureDiff <= -1.5) Luna.Pink else Luna.Teal, Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun LunaStat(
    path: String,
    label: String,
    value: String,
    sub: String,
    subColor: Color,
    modifier: Modifier,
    highlight: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .lunaGlass(18.dp, cyan = highlight)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LIcon(path, Luna.Accent, iconSize = 18.dp, strokeWidth = 1.7f)
            Spacer(Modifier.width(6.dp))
            Text(
                label, color = Luna.TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            value, color = Luna.Content, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(sub, color = subColor, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal val WAVE_GUIDES = listOf(0.125f, 0.375f, 0.625f, 0.875f)

@Composable
internal fun LunaWaveCard(report: WeatherReport, st: AppSettings, s: AppStrings) {
    // BHV-10: the 24/48h choice survives rotation and process death.
    var long by rememberSaveable { mutableStateOf(false) }
    val hours = remember(report, long) { report.hourly.take(if (long) 48 else 24) }
    if (hours.size < 2) return
    val temps = hours.map { it.temperature }
    val lo = temps.min()
    val hi = temps.max()
    val maxRain = hours.mapNotNull { it.precipProbability }.maxOrNull()

    Column(Modifier.fillMaxWidth().lunaGlass(24.dp).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LunaIconBox(boxSize = 44.dp) {
                LIcon(LunaPaths.SPARKLES, Luna.Lavender, iconSize = 24.dp, strokeWidth = 1.5f, fill = Luna.Lavender.copy(alpha = 0.25f))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    s.waveTitle, color = Luna.Text, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (long) s.waveNext48 else s.waveNext24, color = Luna.TextDim, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${Fmt.temp(lo, st)} – ${Fmt.temp(hi, st)}",
                color = Luna.Content, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, softWrap = false,
            )
            Box(
                Modifier
                    .size(48.dp)
                    .semantics { contentDescription = if (long) s.waveNext24 else s.waveNext48 }
                    .clickable { long = !long },
                contentAlignment = Alignment.Center,
            ) {
                LIcon(LunaPaths.EXPAND, Luna.Lavender, iconSize = 20.dp, strokeWidth = 1.8f)
            }
        }
        Spacer(Modifier.height(10.dp))
        val summary = curveSummary(hours, st, s)
        WaveCanvas(hours, Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = summary })
        Row(Modifier.fillMaxWidth()) {
            for (f in WAVE_GUIDES) {
                val idx = (f * (hours.size - 1)).roundToInt().coerceIn(0, hours.size - 1)
                Text(
                    Fmt.clock(hours[idx].hourLabel, st),
                    color = Luna.TextDim, fontSize = 11.5.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f), maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WaveLegend(Luna.Pink, s.chartMax, Fmt.temp(hi, st), Modifier.weight(1f))
            WaveLegend(Luna.Cyan, s.chartMin, Fmt.temp(lo, st), Modifier.weight(1f))
            WaveLegend(Luna.Lilac, s.legendFeels, Fmt.temp(hours.first().feelsLike, st), Modifier.weight(1f))
            WaveLegend(Luna.Blue, s.legendRain, Fmt.percent(maxRain, st), Modifier.weight(1f))
        }
    }
}

@Composable
internal fun WaveLegend(color: Color, label: String, value: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, color = Luna.TextSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = Luna.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Smooth temperature curve with gradient stroke, feels-like dashes, rain bars and time guides. */
@Composable
internal fun WaveCanvas(hours: List<HourPoint>, modifier: Modifier) {
    val temps = hours.map { it.temperature }
    // DAT-09: unknown feels-like points fall back to the measured curve position
    // only for drawing continuity; no invented value is ever labelled.
    val feels = hours.map { it.feelsLike ?: it.temperature }
    val lo = minOf(temps.min(), feels.min())
    val hi = maxOf(temps.max(), feels.max())
    val range = (hi - lo).coerceAtLeast(1.0)
    val n = hours.size
    Canvas(modifier) {
        val mirror = layoutDirection == LayoutDirection.Rtl
        val w = size.width
        val h = size.height
        val topPad = 16.dp.toPx()
        val botPad = 8.dp.toPx()
        val ch = h - topPad - botPad
        fun px(i: Int): Float {
            val x = w * i / (n - 1)
            return if (mirror) w - x else x
        }
        fun py(v: Double): Float = topPad + ((hi - v) / range * ch).toFloat()
        fun curve(values: List<Double>, closeToBottom: Boolean): Path {
            val p = Path()
            p.moveTo(px(0), py(values[0]))
            for (i in 1 until n) {
                val mx = (px(i - 1) + px(i)) / 2f
                p.cubicTo(mx, py(values[i - 1]), mx, py(values[i]), px(i), py(values[i]))
            }
            if (closeToBottom) {
                p.lineTo(px(n - 1), h)
                p.lineTo(px(0), h)
                p.close()
            }
            return p
        }

        // time guides
        for (f in WAVE_GUIDES) {
            drawLine(
                Luna.Content.copy(alpha = 0.18f),
                Offset(w * f, 0f), Offset(w * f, h),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
            )
        }
        // rain-chance bars
        val barW = (w / n) * 0.5f
        hours.forEachIndexed { i, hp ->
            val bh = (hp.precipProbability ?: 0) / 100f * (ch * 0.4f)
            if (bh > 1f) {
                drawLine(
                    Luna.Blue.copy(alpha = 0.35f),
                    Offset(px(i), h), Offset(px(i), h - bh),
                    strokeWidth = barW, cap = StrokeCap.Butt,
                )
            }
        }
        // filled area
        drawPath(
            curve(temps, closeToBottom = true),
            Brush.verticalGradient(listOf(Luna.Accent.copy(alpha = 0.34f), Color.Transparent)),
        )
        val line = curve(temps, closeToBottom = false)
        val strokeBrush = Brush.horizontalGradient(listOf(Luna.Cyan, Luna.Accent, Luna.Blue))
        drawPath(line, strokeBrush, alpha = 0.28f, style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(line, strokeBrush, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        // feels-like (dashed)
        drawPath(
            curve(feels, closeToBottom = false),
            Luna.Pink.copy(alpha = 0.75f),
            style = Stroke(
                width = 1.6.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 7.dp.toPx())),
            ),
        )
        // extremes + "now" marker
        val maxIdx = temps.indexOf(temps.max())
        val minIdx = temps.indexOf(temps.min())
        drawCircle(Luna.Pink, 4.dp.toPx(), Offset(px(maxIdx), py(temps[maxIdx])))
        drawCircle(Luna.Cyan, 4.dp.toPx(), Offset(px(minIdx), py(temps[minIdx])))
        drawCircle(Luna.Content, 5.dp.toPx(), Offset(px(0), py(temps[0])))
        drawCircle(Luna.Violet, 5.dp.toPx(), Offset(px(0), py(temps[0])), style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
internal fun LunaFeatureRow(
    s: AppStrings,
    clothing: String,
    insight: String,
    onClothing: () -> Unit,
    onInsight: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LunaFeature(LunaPaths.SHIRT, s.featClothTitle, clothing, onClothing, Modifier.weight(1f))
        LunaFeature(LunaPaths.INSIGHTS, s.featInsightTitle, insight, onInsight, Modifier.weight(1f))
    }
}

@Composable
internal fun LunaFeature(path: String, title: String, desc: String, onClick: () -> Unit, modifier: Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(
        modifier = modifier
            .fillMaxHeight()
            .lunaGlass(24.dp)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LunaIconBox(boxSize = 42.dp) { LIcon(path, Luna.Accent, iconSize = 22.dp, strokeWidth = 1.5f) }
            Spacer(Modifier.width(10.dp))
            Text(title, color = Luna.Text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 2)
            LIcon(
                LunaPaths.CHEVRON, Luna.TextMuted,
                modifier = Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f },
                iconSize = 18.dp, strokeWidth = 2f,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(desc, color = Luna.TextMuted, fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}
