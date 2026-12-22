package com.pishi.iweather.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pishi.iweather.data.City
import com.pishi.iweather.data.DayPart
import com.pishi.iweather.data.HourPoint
import com.pishi.iweather.data.OLD_DATA_MILLIS
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.AppStrings
import com.pishi.iweather.util.AqiStandard
import com.pishi.iweather.util.Astronomy
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.XStrings
import com.pishi.iweather.util.xs
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

// ---------- motion ----------

/** False when the system has animations removed or Battery Saver is on. Re-read on every resume. */
@Composable
internal fun rememberMotionAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(motionAllowed(context)) }
    LifecycleResumeEffect(context) {
        allowed = motionAllowed(context)
        onPauseOrDispose { }
    }
    return allowed
}

private fun motionAllowed(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val saver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    return scale != 0f && !saver
}

// ---------- shared pieces ----------

@Composable
private fun ValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics(mergeDescendants = true) {}) {
        Text(label, color = Luna.Content.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Luna.Content, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
    }
}

private fun clockOf(t: LocalDateTime?, st: AppSettings): String =
    if (t == null) "—" else Fmt.clock(t.hour * 60 + t.minute, st)

// ---------- summary ----------

@Composable
internal fun SummaryBody(report: WeatherReport, st: AppSettings, s: AppStrings) {
    val x = xs(st)
    SectionTitle(x.summaryTitle)
    val lines = ArrayList<String>()
    // DAT-08: staleness is judged on the current section's own fetch time.
    val currentAge = System.currentTimeMillis() - report.sectionFetchedAt.current
    if (currentAge > OLD_DATA_MILLIS) lines += x.oldData
    Derived.yesterdayLine(report, st)?.let { lines += "🌡️ $it" }
    Derived.nowcastText(report.nowcast, st)?.let { lines += "🌧️ $it" }
    Derived.bestOutdoorHour(report)?.let { best ->
        val today = report.hourly.firstOrNull()?.timeIso?.take(10)
        val day = if (best.timeIso.take(10) == today) "" else "${s.tomorrow} "
        lines += "🚶 ${x.bestTime(day + Fmt.clock(best.hourLabel, st))}"
    }
    lines += "🚗 ${x.carWash}: ${Fmt.percent(Derived.carWashScore(report), st)}"
    for (line in lines) {
        Text(line, color = Luna.Content, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 2.dp))
    }
}

// ---------- next two hours ----------

@Composable
internal fun NowcastBody(report: WeatherReport, st: AppSettings) {
    val x = xs(st)
    val steps = report.nowcast
    SectionTitle(x.nowcastTitle)
    val text = Derived.nowcastText(steps, st) ?: return
    Text(text, color = Luna.Content, fontSize = 14.sp)
    Spacer(Modifier.height(8.dp))
    val top = steps.maxOf { it.precipMm }.coerceAtLeast(1.0)
    Canvas(Modifier.fillMaxWidth().height(56.dp).semantics { contentDescription = text }) {
        val mirror = layoutDirection == LayoutDirection.Rtl
        val slot = size.width / steps.size
        steps.forEachIndexed { i, step ->
            val height = (step.precipMm / top).toFloat() * size.height
            val left = if (mirror) size.width - (i + 1) * slot else i * slot
            drawRect(Luna.Content.copy(alpha = 0.10f), Offset(left + slot * 0.15f, 0f), Size(slot * 0.7f, size.height))
            if (height > 0f) drawRect(Luna.Blue, Offset(left + slot * 0.15f, size.height - height), Size(slot * 0.7f, height))
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(x.modelNote, color = Luna.TextMuted, fontSize = 11.sp)
    Precipitation24Chart(report, st)
}

/** Reference precipitation card content: 24 hourly probability bars + exact summary. */
@Composable
private fun Precipitation24Chart(report: WeatherReport, st: AppSettings) {
    val x = xs(st)
    val hours = report.hourly.take(24)
    if (hours.isEmpty()) return
    val probabilities = hours.map { it.precipProbability }
    val fractions = precipBarFractions(probabilities)
    val maxProbability = precipMaxProbability(probabilities)
    val expected = precipExpectedMm(hours.map { it.precipitationMm })
    val summary = listOfNotNull(
        maxProbability?.let { x.rainProbability(Fmt.percent(it, st)) },
        expected?.let { x.expectedPrecip(Fmt.precip(it, st)) },
    ).joinToString(" · ").ifBlank { x.dataUnavailable }

    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Luna.StrokeB))
    Spacer(Modifier.height(14.dp))
    Text(x.precip24Title, color = Luna.Content, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    if (maxProbability != null) {
        Text(
            x.rainProbability(Fmt.percent(maxProbability, st)),
            color = Luna.TextSoft, fontSize = 13.sp,
        )
    }
    Spacer(Modifier.height(10.dp))
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .semantics { contentDescription = summary },
    ) {
        val mirror = layoutDirection == LayoutDirection.Rtl
        val slot = size.width / fractions.size.coerceAtLeast(1)
        val baseline = size.height - 2.dp.toPx()
        drawLine(
            Luna.Content.copy(alpha = 0.18f),
            Offset(0f, baseline), Offset(size.width, baseline),
            strokeWidth = 1.dp.toPx(),
        )
        fractions.forEachIndexed { i, fraction ->
            val left = if (mirror) size.width - (i + 1) * slot else i * slot
            val barWidth = (slot * 0.52f).coerceAtLeast(2.dp.toPx())
            val x0 = left + (slot - barWidth) / 2f
            // Unknown probability is a gap above a faint baseline tick, not zero.
            drawRect(
                Luna.Content.copy(alpha = 0.10f),
                Offset(x0, baseline - 3.dp.toPx()),
                Size(barWidth, 3.dp.toPx()),
            )
            if (fraction != null && fraction > 0f) {
                val barHeight = (baseline - 6.dp.toPx()) * fraction
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Luna.Cyan, Luna.Accent),
                    ),
                    topLeft = Offset(x0, baseline - barHeight),
                    size = Size(barWidth, barHeight),
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        listOf(0, 6, 12, 18, hours.lastIndex).distinct().forEach { idx ->
            Text(
                Fmt.clock(hours[idx].hourLabel, st),
                color = Luna.TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f), maxLines = 1,
            )
        }
    }
    if (expected != null) {
        Spacer(Modifier.height(6.dp))
        Text(x.expectedPrecip(Fmt.precip(expected, st)), color = Luna.TextSoft, fontSize = 12.5.sp)
    }
}

// ---------- hourly ----------

private enum class Metric { TEMP, FEELS, RAIN, WIND, GUST, HUMIDITY, UV, PRESSURE, VISIBILITY }

private fun metricName(m: Metric, x: XStrings): String = when (m) {
    Metric.TEMP -> x.mTemp
    Metric.FEELS -> x.mFeels
    Metric.RAIN -> x.mRain
    Metric.WIND -> x.mWind
    Metric.GUST -> x.mGust
    Metric.HUMIDITY -> x.mHumidity
    Metric.UV -> x.mUv
    Metric.PRESSURE -> x.mPressure
    Metric.VISIBILITY -> x.mVisibility
}

private fun metricValue(h: HourPoint, m: Metric): Double? = when (m) {
    Metric.TEMP -> h.temperature
    Metric.FEELS -> h.feelsLike
    Metric.RAIN -> h.precipitationMm
    Metric.WIND -> h.windSpeed
    Metric.GUST -> h.windGusts
    Metric.HUMIDITY -> h.humidity?.toDouble()
    Metric.UV -> h.uvIndex
    Metric.PRESSURE -> h.pressure
    Metric.VISIBILITY -> h.visibilityM
}

private fun metricText(h: HourPoint, m: Metric, st: AppSettings): String = when (m) {
    Metric.TEMP -> Fmt.temp(h.temperature, st)
    Metric.FEELS -> Fmt.temp(h.feelsLike, st)
    Metric.RAIN -> Fmt.precip(h.precipitationMm, st)
    Metric.WIND -> Fmt.wind(h.windSpeed, st)
    Metric.GUST -> Fmt.wind(h.windGusts, st)
    Metric.HUMIDITY -> Fmt.percent(h.humidity, st)
    Metric.UV -> h.uvIndex?.let { Fmt.num(it.roundToInt(), st) } ?: "—"
    Metric.PRESSURE -> Fmt.pressure(h.pressure, st)
    Metric.VISIBILITY -> Fmt.visibility(h.visibilityM, st)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HourlyBody(report: WeatherReport, st: AppSettings, s: AppStrings) {
    val x = xs(st)
    val direction = LocalLayoutDirection.current
    var metric by rememberSaveable { mutableStateOf(Metric.TEMP) }
    var selected by remember { mutableStateOf<HourPoint?>(null) }
    SectionTitle(s.hourlyTitle)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(Metric.entries.toList()) { m ->
            FilterChip(selected = m == metric, onClick = { metric = m }, label = { Text(metricName(m, x)) })
        }
    }
    Spacer(Modifier.height(6.dp))
    val values = report.hourly.mapNotNull { metricValue(it, metric) }
    val zeroBased = metric == Metric.RAIN || metric == Metric.WIND || metric == Metric.GUST ||
        metric == Metric.HUMIDITY || metric == Metric.UV || metric == Metric.VISIBILITY
    val lo = if (zeroBased) 0.0 else values.minOrNull() ?: 0.0
    val range = ((values.maxOrNull() ?: 1.0) - lo).coerceAtLeast(0.1)
    val sunrises = report.daily.map { it.sunriseIso.take(13) }.toSet()
    val sunsets = report.daily.map { it.sunsetIso.take(13) }.toSet()
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(report.hourly) { idx, h ->
            val info = wmoInfo(h.weatherCode, h.isDay)
            val metricVal = metricValue(h, metric)
            val fraction = metricVal?.let { ((it - lo) / range).toFloat().coerceIn(0f, 1f) }
            val newDay = h.timeIso.length >= 13 && h.timeIso.substring(11, 13) == "00"
            val date = if (newDay) runCatching { LocalDate.parse(h.timeIso.take(10)) }.getOrNull() else null
            val marker = when (h.timeIso.take(13)) {
                in sunrises -> "🌅"
                in sunsets -> "🌇"
                else -> ""
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .background(
                        if (idx == 0) Luna.GlassPressed else Luna.Content.copy(alpha = 0.07f),
                        RoundedCornerShape(18.dp),
                    )
                    .border(
                        1.dp,
                        if (idx == 0) Luna.StrokeCyanA else Luna.StrokeB,
                        RoundedCornerShape(18.dp),
                    )
                    .clickable { selected = h }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Text(
                    when {
                        idx == 0 -> x.now
                        date != null -> Dates.weekday(date, st.lang)
                        else -> Fmt.clock(h.hourLabel, st)
                    },
                    color = when {
                        idx == 0 -> Luna.Accent
                        date != null -> Luna.Gold
                        else -> Luna.TextSoft
                    },
                    fontSize = 11.5.sp, fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(info.emoji, fontSize = 19.sp)
                Box(Modifier.size(width = 10.dp, height = 46.dp), contentAlignment = Alignment.BottomCenter) {
                    // DAT-09: no bar for an unknown value (the label below shows "—").
                    if (fraction != null) {
                        Box(
                            Modifier
                                .size(width = 10.dp, height = (6 + 40 * fraction).dp)
                                .background(if (metric == Metric.RAIN) Luna.Accent else Luna.Cyan, RoundedCornerShape(5.dp)),
                        )
                    }
                }
                Text(
                    metricText(h, metric, st), color = Luna.Content, fontSize = 12.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
                )
                if (h.precipProbability != null) {
                    Text("💧 ${Fmt.percent(h.precipProbability, st)}", color = Luna.Accent, fontSize = 10.5.sp)
                }
                Text(marker, fontSize = 11.sp)
            }
        }
    }
    Text(x.tapHour, color = Luna.Content.copy(alpha = 0.65f), fontSize = 11.sp)

    selected?.let { h ->
        ModalBottomSheet(onDismissRequest = { selected = null }, containerColor = Luna.Bg) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                Column(Modifier.fillMaxWidth().horizontalSafeInsets().padding(horizontal = 22.dp).navigationBarsPadding().padding(bottom = 18.dp)) {
                    val info = wmoInfo(h.weatherCode, h.isDay)
                    Text(
                        "${info.emoji} ${Fmt.clock(h.hourLabel, st)} · ${if (st.isFa) info.labelFa else info.labelEn}",
                        color = Luna.Content, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    for (m in Metric.entries) ValueRow(metricName(m, x), metricText(h, m, st))
                    ValueRow(x.precipChance, Fmt.percent(h.precipProbability, st))
                    ValueRow(s.dDewPoint, Fmt.temp(h.dewPoint, st))
                    ValueRow(s.dCloud, Fmt.percent(h.cloudCover, st))
                    ValueRow(s.dWind, Insights.windDirection(h.windDirection, st.lang))
                }
            }
        }
    }
}

// ---------- wind compass ----------

@Composable
internal fun WindBody(report: WeatherReport, st: AppSettings, s: AppStrings) {
    val x = xs(st)
    val cur = report.current
    // Accumulated angle so the needle always turns the short way round.
    var target by remember { mutableFloatStateOf((cur.windDirection ?: 0).toFloat()) }
    LaunchedEffect(cur.windDirection) {
        val dir = cur.windDirection ?: return@LaunchedEffect
        target += ((dir - target) % 360f + 540f) % 360f - 180f
    }
    val angle by animateFloatAsState(
        targetValue = target,
        animationSpec = if (st.animations) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        } else {
            snap()
        },
        label = "windNeedle",
    )
    SectionTitle(x.windTitle)
    val from = Insights.windDirection(cur.windDirection, st.lang)
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Geographic directions must never be mirrored.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.size(128.dp).semantics { contentDescription = "${s.dWind}: ${s.windFrom.format(from)}" }) {
                Canvas(Modifier.fillMaxSize().padding(16.dp)) {
                    val radius = size.minDimension / 2
                    drawCircle(Luna.Content.copy(alpha = 0.22f), radius, style = Stroke(width = 2.dp.toPx()))
                    // DAT-09: no needle when the direction is unknown (never fake north).
                    if (cur.windDirection != null) rotate(angle) {
                        val tip = Offset(center.x, center.y - radius * 0.82f)
                        drawLine(Luna.VioletLight, Offset(center.x, center.y + radius * 0.6f), tip, 4.dp.toPx(), StrokeCap.Round)
                        drawCircle(Luna.Pink, 6.dp.toPx(), tip)
                    }
                    drawCircle(Luna.Content, 4.dp.toPx(), center)
                }
                Text(x.north, Modifier.align(Alignment.TopCenter), color = Luna.Content, fontSize = 11.sp)
                Text(x.south, Modifier.align(Alignment.BottomCenter), color = Luna.Content, fontSize = 11.sp)
                Text(x.west, Modifier.align(Alignment.CenterStart), color = Luna.Content, fontSize = 11.sp)
                Text(x.east, Modifier.align(Alignment.CenterEnd), color = Luna.Content, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(Fmt.wind(cur.windSpeed, st), color = Luna.Content, fontSize = 26.sp, fontWeight = FontWeight.Medium)
            Text(s.windFrom.format(from), color = Luna.Content.copy(alpha = 0.9f), fontSize = 13.sp)
            Text("${s.dGusts}: ${Fmt.wind(cur.windGusts, st)}", color = Luna.Content.copy(alpha = 0.9f), fontSize = 13.sp)
            cur.windSpeed?.let { ws ->
                Text(x.beaufort(Fmt.num(Derived.beaufort(ws), st)), color = Luna.Lavender, fontSize = 13.sp)
            }
        }
    }
}

// ---------- advanced metrics ----------

@Composable
internal fun AdvancedBody(report: WeatherReport, st: AppSettings) {
    val x = xs(st)
    var open by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(x.advancedTitle, color = Luna.Content, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = { open = !open }) { Text(if (open) x.hide else x.show) }
    }
    if (!open) return
    val first = report.hourly.firstOrNull()
    if (first == null) {
        // DSG-08: expanded but no hourly data — explicit unavailable, not a blank card.
        Text(xs(st).dataUnavailable, color = Luna.Content.copy(alpha = 0.75f), fontSize = 13.5.sp)
        return
    }
    val next = report.hourly.take(24)
    ValueRow(x.comfortNote, Derived.dewComfort(report.current.dewPoint, st))
    report.past24hPrecipMm?.let { ValueRow(x.past24, Fmt.precip(it, st)) }
    if (next.isNotEmpty() && next.all { it.precipitationMm != null }) {
        ValueRow(x.next24, Fmt.precip(next.sumOf { it.precipitationMm ?: 0.0 }, st))
    }
    val snow = next.sumOf { it.snowfallCm ?: 0.0 }
    if (snow > 0.0) ValueRow(x.snowfall24, "${Fmt.num(snow.roundToInt(), st)} cm")
    Derived.uvPeakHour(report)?.let {
        ValueRow(x.uvPeak, "${Fmt.clock(it.hourLabel, st)} · ${Fmt.num(it.uvIndex?.roundToInt(), st)}")
        if ((it.uvIndex ?: 0.0) >= 3) Text(x.uvProtect, color = Luna.Content.copy(alpha = 0.7f), fontSize = 11.5.sp)
    }
    val low = first.cloudLow
    val mid = first.cloudMid
    val high = first.cloudHigh
    if (low != null && mid != null && high != null) {
        ValueRow(x.cloudLayers, "${Fmt.percent(low, st)} / ${Fmt.percent(mid, st)} / ${Fmt.percent(high, st)}")
    }
    first.snowDepthM?.takeIf { it > 0.0 }?.let { ValueRow(x.snowDepth, "${Fmt.num((it * 100).roundToInt(), st)} cm") }
    first.freezingLevelM?.let { ValueRow(x.freezing, "${Fmt.num(it.roundToInt(), st)} ${x.meters}") }
    first.soilTempC?.let { ValueRow(x.soil, Fmt.temp(it, st)) }
    first.cape?.let { ValueRow(x.cape, "${Fmt.num(it.roundToInt(), st)} J/kg") }

    val pressures = next.mapNotNull { it.pressure }.filter { it > 0 }
    if (pressures.size >= 2) {
        Spacer(Modifier.height(8.dp))
        Text(x.pressure24, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp)
        val lo = pressures.min()
        val hi = pressures.max()
        val range = (hi - lo).coerceAtLeast(2.0)
        val summary = "${x.pressure24}: ${Fmt.pressure(lo, st)} – ${Fmt.pressure(hi, st)}"
        Canvas(Modifier.fillMaxWidth().height(48.dp).padding(vertical = 4.dp).semantics { contentDescription = summary }) {
            val mirror = layoutDirection == LayoutDirection.Rtl
            val path = Path()
            pressures.forEachIndexed { i, p ->
                val raw = size.width * i / (pressures.size - 1)
                val px = if (mirror) size.width - raw else raw
                val py = size.height - ((p - lo) / range).toFloat() * size.height
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, Luna.Teal, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

// ---------- air quality extras ----------

@Composable
internal fun AirExtras(report: WeatherReport, st: AppSettings) {
    val x = xs(st)
    val air = report.air ?: return
    val us = st.aqiStandard == AqiStandard.US
    Spacer(Modifier.height(8.dp))
    Derived.dominantPollutant(air)?.let { ValueRow(x.dominant, it) }
    air.aerosolOpticalDepth?.let {
        ValueRow(x.aod, Fmt.num(String.format(java.util.Locale.US, "%.2f", it), st))
    }
    val hours = air.hourly.mapNotNull { h -> (if (us) h.usAqi else h.euAqi)?.let { h.timeIso to it } }
    if (hours.isNotEmpty()) {
        Text(x.aqiHourly, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(hours.take(24)) { (iso, value) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(Luna.Content.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).padding(8.dp),
                ) {
                    Text(Fmt.clock(iso.takeLast(5), st), color = Luna.Content.copy(alpha = 0.8f), fontSize = 11.sp)
                    Text(Fmt.num(value, st), color = aqiColor(value, us), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(x.aqiDaily, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp)
        for ((day, list) in hours.groupBy { it.first.take(10) }) {
            val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: continue
            val peak = list.maxOf { it.second }
            val band = if (us) Insights.aqiLabel(peak, st.lang) else Insights.aqiEuLabel(peak, st.lang)
            ValueRow(Dates.weekday(date, st.lang), "${Fmt.num(peak, st)} · $band")
        }
    }
    if (air.pollen.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Text(x.pollen, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp)
        for ((key, value) in air.pollen) {
            ValueRow(Derived.pollenName(key, st), Fmt.num(value.roundToInt(), st))
        }
    }
}

// ---------- sun and moon extras ----------

@Composable
internal fun SunExtras(report: WeatherReport, st: AppSettings) {
    val x = xs(st)
    val today = report.daily.firstOrNull() ?: return
    val date = runCatching { LocalDate.parse(today.dateIso) }.getOrNull() ?: return
    val progress = Derived.sunProgress(cityLocalNow(report), today.sunriseIso, today.sunsetIso)
    Spacer(Modifier.height(10.dp))
    Canvas(Modifier.fillMaxWidth().height(70.dp)) {
        val mirror = layoutDirection == LayoutDirection.Rtl
        val pad = 10.dp.toPx()
        val width = size.width - 2 * pad
        val height = size.height - 2 * pad
        fun point(f: Float): Offset {
            val px = pad + width * f
            val py = size.height - pad - height * 4f * f * (1f - f)
            return Offset(if (mirror) size.width - px else px, py)
        }
        val path = Path()
        path.moveTo(point(0f).x, point(0f).y)
        for (i in 1..40) point(i / 40f).let { path.lineTo(it.x, it.y) }
        drawPath(
            path, Luna.Content.copy(alpha = 0.35f),
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
        )
        drawLine(Luna.Content.copy(alpha = 0.25f), Offset(0f, size.height - pad), Offset(size.width, size.height - pad), 1.dp.toPx())
        if (progress != null) {
            drawCircle(Luna.Gold.copy(alpha = 0.3f), 11.dp.toPx(), point(progress))
            drawCircle(Luna.Gold, 6.dp.toPx(), point(progress))
        }
    }
    val lat = report.city.latitude
    val lon = report.city.longitude
    val offset = report.utcOffsetSec
    val high = Astronomy.sunCrossing(date, lat, lon, offset, 6.0).dusk
    val low = Astronomy.sunCrossing(date, lat, lon, offset, -4.0).dusk
    val civil = Astronomy.sunCrossing(date, lat, lon, offset, -6.0).dusk
    val moon = Astronomy.moonTimes(date, lat, lon, offset)
    ValueRow(x.golden, "${clockOf(high, st)} – ${clockOf(low, st)}")
    ValueRow(x.blue, "${clockOf(low, st)} – ${clockOf(civil, st)}")
    ValueRow(x.moonrise, clockOf(moon.first, st))
    ValueRow(x.moonset, clockOf(moon.second, st))
}

// ---------- parts of a day ----------

@Composable
internal fun DayPartsRow(parts: List<DayPart>, st: AppSettings) {
    val x = xs(st)
    Text(x.dayParts, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (part in parts) {
            val name = when (part.part) {
                0 -> x.night
                1 -> x.morning
                2 -> x.afternoon
                else -> x.evening
            }
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(name, color = Luna.Content.copy(alpha = 0.8f), fontSize = 11.sp)
                Text(wmoInfo(part.weatherCode, part.part == 1 || part.part == 2).emoji, fontSize = 18.sp)
                Text(Fmt.temp(part.temperature, st), color = Luna.Content, fontSize = 12.5.sp)
                Text("💧 ${Fmt.percent(part.precipProbability, st)}", color = Luna.Accent, fontSize = 10.5.sp)
            }
        }
    }
}

/** Accessible one-line description of the temperature curve. */
internal fun curveSummary(hours: List<HourPoint>, st: AppSettings, s: AppStrings): String =
    "${s.chartMin} ${Fmt.temp(hours.minOf { it.temperature }, st)}, ${s.chartMax} ${Fmt.temp(hours.maxOf { it.temperature }, st)}"

internal val WeekendColor = Color(0xFFF0A6B8)
