package com.pishi.iweather.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pishi.iweather.data.DayForecast
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.cityLocalAt
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.AppStrings
import com.pishi.iweather.util.Astronomy
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.xs
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.strings
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

// Shared building blocks of the home screen (air quality, sun & moon, 16-day list, score rings…).
// Extracted from the original single-file HomeScreen; layout/logic unchanged except where noted.

/** Staggered fade/slide entrance for cards; instant when animations are off. */
@Composable
internal fun AnimatedCard(index: Int, enabled: Boolean, content: @Composable () -> Unit) {
    // Saveable, so a card scrolled back into view does not replay its entrance.
    var shown by rememberSaveable { mutableStateOf(!enabled) }
    LaunchedEffect(Unit) {
        if (enabled && !shown) {
            kotlinx.coroutines.delay(index * 40L)
            shown = true
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(450),
        label = "cardIn",
    )
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = if (enabled) progress else 1f
            translationY = if (enabled) (1f - progress) * 36f else 0f
        },
    ) { content() }
}

/** Time-of-day greeting in the city's local time (Eclipse hero). */
internal fun greetingFor(hour: Int, s: AppStrings): String = when (hour) {
    in 5..10 -> s.greetMorning
    in 11..14 -> s.greetNoon
    in 15..18 -> s.greetAfternoon
    else -> s.greetNight
}

@Composable
internal fun AirCard(report: WeatherReport, st: AppSettings) {
    val s = strings(st)
    val air = report.air ?: return
    val usPrimary = st.aqiStandard == com.pishi.iweather.util.AqiStandard.US
    val primaryValue = if (usPrimary) air.usAqi else air.euAqi
    val primaryLabel = if (usPrimary) s.aqiUs else s.aqiEu
    val primaryBand = primaryValue?.let {
        if (usPrimary) Insights.aqiLabel(it, st.lang) else Insights.aqiEuLabel(it, st.lang)
    }
    if (primaryValue != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AqiGauge(
                value = primaryValue,
                us = usPrimary,
                band = primaryBand ?: "",
                st = st,
                description = "$primaryLabel ${Fmt.num(primaryValue, st)} ${primaryBand ?: ""}",
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    primaryLabel, color = Luna.Content, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    primaryBand ?: "", color = aqiColor(primaryValue, usPrimary),
                    fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                air.usAqi?.let { Text("${s.aqiUs}: ${Fmt.num(it, st)}", color = Luna.TextSoft, fontSize = 12.5.sp) }
                air.euAqi?.let { Text("${s.aqiEu}: ${Fmt.num(it, st)}", color = Luna.TextSoft, fontSize = 12.5.sp) }
                air.pm25?.let {
                    Text(
                        "PM2.5: ${Fmt.num(it.roundToInt(), st)} µg/m³",
                        color = Luna.TextMuted, fontSize = 12.5.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    val pollutants = listOfNotNull(
        air.pm25?.let { "PM2.5" to it },
        air.pm10?.let { "PM10" to it },
        air.ozone?.let { "O₃" to it },
        air.nitrogenDioxide?.let { "NO₂" to it },
        air.sulphurDioxide?.let { "SO₂" to it },
        air.carbonMonoxide?.let { "CO" to it },
        air.dust?.let { s.dust to it },
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in pollutants.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((name, v) in row) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Luna.Content.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(name, color = Luna.Content.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            Fmt.num(v.roundToInt(), st), color = Luna.Content, fontSize = 14.sp,
                            fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (st.healthAdvice) {
        val advice = Insights.healthAdvice(report, st.lang)
        if (advice.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            for (line in advice) {
                Text("🩺 $line", color = Luna.Content.copy(alpha = 0.95f), fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 1.dp))
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(s.camsNote, color = Luna.Content.copy(alpha = 0.65f), fontSize = 11.sp)
}

@Composable
internal fun SunMoonCard(report: WeatherReport, st: AppSettings) {
    val s = strings(st)
    val today = report.daily.firstOrNull() ?: return
    // Polar day/night or missing data gives an empty string; never substring blindly.
    val rise = Fmt.isoHm(today.sunriseIso)?.let { Fmt.clock(it, st) } ?: "—"
    val set = Fmt.isoHm(today.sunsetIso)?.let { Fmt.clock(it, st) } ?: "—"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SunCell("🌅", s.sunrise, rise)
        SunCell("🌇", s.sunset, set)
        SunCell("🕐", s.dayLength, Fmt.duration(today.daylightSeconds, st))
        SunCell("🔆", s.sunshine, Fmt.duration(today.sunshineSeconds, st))
    }
    val localDate = runCatching { LocalDate.parse(today.dateIso) }.getOrNull()
    if (localDate != null) {
        val twilight = Astronomy.civilTwilight(localDate, report.city.latitude, report.city.longitude, report.utcOffsetSec)
        val moon = Astronomy.moonPhase(localDate)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SunCell("🌄", s.twilightDawn, twilight.dawn?.let { Fmt.clock(it.hour * 60 + it.minute, st) } ?: "—")
            SunCell("🌆", s.twilightDusk, twilight.dusk?.let { Fmt.clock(it.hour * 60 + it.minute, st) } ?: "—")
            SunCell(
                moon.emoji,
                "${s.moon}: ${if (st.isFa) moon.nameFa else moon.nameEn}",
                "${s.moonIllum} ${Fmt.percent(moon.illuminationPercent, st)}",
            )
            SunCell("📆", Fmt.num(String.format(java.util.Locale.US, s.moonAge, moon.ageDays.toInt()), st.lang), "")
        }
    }
}

@Composable
internal fun RowScope.SunCell(emoji: String, label: String, value: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .background(Luna.Content.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .border(1.dp, Luna.StrokeB, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            label, color = Luna.TextMuted, fontSize = 11.sp,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (value.isNotBlank()) {
            Text(
                value, color = Luna.Content, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, softWrap = false,
            )
        }
    }
}

@Composable
internal fun DailyList(report: WeatherReport, st: AppSettings) {
    val s = strings(st)
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    // BHV-12: back collapses the open day detail before it can leave the app.
    BackHandler(enabled = expanded != null) { expanded = null }
    Column {
        report.daily.forEachIndexed { idx, day ->
            val di = wmoInfo(day.weatherCode)
            val date = runCatching { LocalDate.parse(day.dateIso) }.getOrNull()
            val dayName = when (idx) {
                0 -> s.today
                1 -> s.tomorrow
                else -> date?.let { Dates.weekday(it, st.lang) } ?: ""
            }
            val dateText = date?.let { Dates.short(it, st) } ?: ""
            val isOpen = expanded == day.dateIso
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = if (isOpen) null else day.dateIso }
                    .padding(vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(78.dp)) {
                        val weekend = date != null && Derived.isWeekend(date, st.lang)
                        Text(
                            dayName, color = if (weekend) WeekendColor else Luna.Content,
                            fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            dateText, color = Luna.TextMuted, fontSize = 11.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (st.isFa) di.labelFa else di.labelEn, color = Luna.TextMuted, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(di.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        Fmt.temp(day.tempMin, st),
                        color = Luna.TextSoft, fontSize = 13.5.sp,
                        maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.width(8.dp))
                    TempBar(
                        day.tempMin, day.tempMax,
                        report.daily.minOf { it.tempMin }, report.daily.maxOf { it.tempMax },
                        Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        Fmt.temp(day.tempMax, st),
                        color = Luna.Content, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        day.precipProbabilityMax?.let { Fmt.percent(it, st) } ?: "—",
                        color = Luna.Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                        modifier = Modifier.width(42.dp),
                    )
                    Text(if (isOpen) " ▲" else " ▼", color = Luna.TextMuted, fontSize = 11.sp)
                }
                if (isOpen) {
                    DayDetail(day, st)
                    report.dayParts[day.dateIso]?.let { DayPartsRow(it, st) }
                    if (idx >= 7) Text(xs(st).lowConfidence, color = Luna.Content.copy(alpha = 0.65f), fontSize = 11.sp)
                }
            }
            if (idx < report.daily.lastIndex) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Luna.Content.copy(alpha = 0.14f)))
            }
        }
    }
}

@Composable
internal fun DayDetail(day: DayForecast, st: AppSettings) {
    val s = strings(st)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .background(Luna.Content.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(Insights.daySummary(day, st), color = Luna.Content, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        val rows = listOf(
            "🌧️ ${s.ddPrecip}" to Fmt.precip(day.precipSumMm, st),
            "💨 ${s.ddWindMax}" to Fmt.wind(day.windSpeedMax, st),
            "🌪️ ${s.ddGusts}" to Fmt.wind(day.windGustsMax, st),
            "☀️ ${s.ddUv}" to (day.uvMax?.let { "${Fmt.num(it.roundToInt(), st)} · ${Insights.uvLabel(it, st.lang)}" } ?: "—"),
            "🌅 ${s.sunrise}" to (Fmt.isoHm(day.sunriseIso)?.let { Fmt.clock(it, st) } ?: "—"),
            "🌇 ${s.sunset}" to (Fmt.isoHm(day.sunsetIso)?.let { Fmt.clock(it, st) } ?: "—"),
            "🕐 ${s.ddDayLength}" to Fmt.duration(day.daylightSeconds, st),
            "🧭 ${s.dWind}" to Insights.windDirection(day.windDirectionDominant, st.lang),
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (row in rows.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((k, v) in row) {
                        Text("$k: $v", color = Luna.Content.copy(alpha = 0.95f), fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun ScoreRing(score: Int, emoji: String, animated: Boolean) {
    val sweep by animateFloatAsState(
        targetValue = score / 100f,
        animationSpec = tween(if (animated) 900 else 0),
        label = "ring",
    )
    val color = when {
        score >= 70 -> if (Luna.isDark) Color(0xFF69F0AE) else Color(0xFF15803D)
        score >= 40 -> if (Luna.isDark) Color(0xFFFFD54F) else Color(0xFFB45309)
        else -> if (Luna.isDark) Color(0xFFFF8A80) else Color(0xFFB91C1C)
    }
    Box(Modifier.size(64.dp).semantics { contentDescription = "$emoji $score / 100" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = Luna.Content.copy(alpha = 0.18f),
                startAngle = -90f, sweepAngle = 360f, useCenter = false,
                style = Stroke(width = 7f, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f, sweepAngle = 360f * sweep, useCenter = false,
                style = Stroke(width = 7f, cap = StrokeCap.Round),
            )
        }
        Text(emoji, fontSize = 21.sp)
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(3.dp)
                .height(18.dp)
                .background(Luna.Accent, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(9.dp))
        Text(text, color = Luna.Content, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun Chip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun TempBar(
    min: Double,
    max: Double,
    globalMin: Double,
    globalMax: Double,
    modifier: Modifier = Modifier,
) {
    val segment = tempRangeSegment(min, max, globalMin, globalMax)
    Canvas(modifier.height(7.dp)) {
        val y = size.height / 2
        drawLine(
            Luna.Content.copy(alpha = 0.16f), Offset(0f, y), Offset(size.width, y),
            strokeWidth = size.height, cap = StrokeCap.Round,
        )
        val startX = size.width * segment.start
        val endX = (size.width * segment.end).coerceAtLeast(startX + size.height)
        drawLine(
            brush = Brush.horizontalGradient(listOf(Luna.Accent, Luna.Cyan, Luna.Gold)),
            start = Offset(startX, y),
            end = Offset(endX.coerceAtMost(size.width), y),
            strokeWidth = size.height, cap = StrokeCap.Round,
        )
    }
}

/** Semicircular AQI gauge from the reference card; exact value/band stay labelled. */
@Composable
internal fun AqiGauge(value: Int, us: Boolean, band: String, st: AppSettings, description: String) {
    val fraction = aqiGaugeFraction(value, us)
    val color = aqiColor(value, us)
    Box(
        modifier = Modifier
            .size(width = 154.dp, height = 96.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, (size.height - stroke) * 2f)
            drawArc(
                color = Luna.Content.copy(alpha = 0.14f),
                startAngle = 180f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.horizontalGradient(listOf(Luna.Accent, color)),
                startAngle = 180f, sweepAngle = 180f * fraction, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Fmt.num(value, st), color = Luna.Content, fontSize = 34.sp,
                lineHeight = 36.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, softWrap = false,
            )
            Text(band, color = Luna.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal fun aqiColor(aqi: Int, us: Boolean): Color {
    // Band hues stay recognizable; day values are darkened for contrast on light glass.
    val dark = Luna.isDark
    fun band(night: Long, day: Long) = Color(if (dark) night else day)
    if (us) {
        return when {
            aqi <= 50 -> band(0xFF69F0AE, 0xFF15803D)
            aqi <= 100 -> band(0xFFFFEE58, 0xFFA16207)
            aqi <= 150 -> band(0xFFFFB74D, 0xFFC2410C)
            aqi <= 200 -> band(0xFFFF8A80, 0xFFB91C1C)
            aqi <= 300 -> band(0xFFCE93D8, 0xFF7E22CE)
            else -> band(0xFFEF9A9A, 0xFF991B1B)
        }
    }
    return when {
        aqi <= 20 -> band(0xFF69F0AE, 0xFF15803D)
        aqi <= 40 -> band(0xFFFFEE58, 0xFFA16207)
        aqi <= 60 -> band(0xFFFFB74D, 0xFFC2410C)
        aqi <= 80 -> band(0xFFFF8A80, 0xFFB91C1C)
        aqi <= 100 -> band(0xFFCE93D8, 0xFF7E22CE)
        else -> band(0xFFEF9A9A, 0xFF991B1B)
    }
}

/**
 * BHV-09: city-local now in the city's real zone (DST-aware). Callers that have
 * the provider-anchored session clock pass it as [nowMillis]; the wall-clock
 * default is only for surfaces without access to the anchor.
 */
internal fun cityLocalNow(report: WeatherReport, nowMillis: Long = System.currentTimeMillis()): LocalDateTime =
    report.cityLocalAt(nowMillis)
