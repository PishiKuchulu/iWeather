package com.pishi.iweather.util

import com.pishi.iweather.data.AirQuality
import com.pishi.iweather.data.CurrentWeather
import com.pishi.iweather.data.HourPoint
import com.pishi.iweather.data.NowcastStep
import com.pishi.iweather.data.WeatherReport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/** Small pure calculations derived from a report; no Android types, so they are unit-testable. */
object Derived {
    private const val WET_MM = 0.1

    fun beaufort(kmh: Double): Int =
        listOf(1.0, 6.0, 12.0, 20.0, 29.0, 39.0, 50.0, 62.0, 75.0, 89.0, 103.0, 118.0).count { kmh >= it }

    fun dewComfort(dewC: Double?, st: AppSettings): String {
        val x = xs(st)
        if (dewC == null) return "—"
        return when {
            dewC < 10 -> x.dewDry
            dewC < 16 -> x.dewComfortable
            dewC < 21 -> x.dewHumid
            else -> x.dewMuggy
        }
    }

    /** Why the apparent temperature differs from the measured one (CUR-02). */
    enum class FeelsReason { WIND, HUMIDITY, SUN, NONE }

    /**
     * Dominant reason feels-like differs from the actual temperature, from real
     * current data only. NONE when feels-like is unknown or within 1° of actual
     * (nothing to explain). [uvIndex] is the current hour's UV when known.
     */
    fun feelsLikeReason(cur: CurrentWeather, uvIndex: Double?): FeelsReason {
        val feels = cur.feelsLike ?: return FeelsReason.NONE
        val diff = feels - cur.temperature
        if (abs(diff) < 1.0) return FeelsReason.NONE
        val wind = cur.windSpeed ?: 0.0
        val humidity = cur.humidity
        return if (diff <= -1.0) {
            // Feels colder: wind chill dominates; damp cold air is the other cause.
            when {
                wind >= 12.0 -> FeelsReason.WIND
                humidity != null && humidity >= 80 -> FeelsReason.HUMIDITY
                wind >= 6.0 -> FeelsReason.WIND
                else -> FeelsReason.NONE
            }
        } else {
            // Feels warmer: sun load in daytime, humidity otherwise.
            when {
                cur.isDay && uvIndex != null && uvIndex >= 5.0 && (humidity == null || humidity < 70) ->
                    FeelsReason.SUN
                humidity != null && humidity >= 60 -> FeelsReason.HUMIDITY
                cur.isDay -> FeelsReason.SUN
                humidity != null -> FeelsReason.HUMIDITY
                else -> FeelsReason.NONE
            }
        }
    }

    /** Minutes until the state flips, or null if it stays wet / dry for the whole window. */
    fun nowcastChange(steps: List<NowcastStep>): Pair<Boolean, Int?>? {
        if (steps.isEmpty()) return null
        val wetNow = steps.first().precipMm >= WET_MM
        val change = steps.indexOfFirst { (it.precipMm >= WET_MM) != wetNow }
        return wetNow to if (change < 0) null else change * 15
    }

    fun nowcastText(steps: List<NowcastStep>, st: AppSettings): String? {
        val (wet, minutes) = nowcastChange(steps) ?: return null
        val x = xs(st)
        val m = minutes?.let { Fmt.num(it, st) }
        return when {
            wet && m != null -> x.rainStops(m)
            wet -> x.rainContinues
            m != null -> x.rainStarts(m)
            else -> x.noRainSoon
        }
    }

    fun yesterdayLine(report: WeatherReport, st: AppSettings): String? {
        val yesterday = report.yesterdayTemp ?: return null
        val diff = report.current.temperature - yesterday
        val x = xs(st)
        if (abs(diff) < 1.0) return x.sameAsYesterday
        val amount = Fmt.tempDelta(abs(diff), st)
        return if (diff > 0) x.warmerThanYesterday(amount) else x.coolerThanYesterday(amount)
    }

    /** Higher is nicer to be outside; used to pick the best hour of the next day. */
    fun outdoorScore(h: HourPoint): Double =
        100.0 - abs((h.feelsLike ?: h.temperature) - 21.0) * 3 - (h.precipProbability ?: 0) * 0.5 -
            ((h.windSpeed ?: 0.0) - 20).coerceAtLeast(0.0) - (if ((h.uvIndex ?: 0.0) >= 7) 20 else 0) -
            (if (h.weatherCode >= 95) 60 else 0)

    fun bestOutdoorHour(report: WeatherReport): HourPoint? = report.hourly.take(24)
        .filter { it.timeIso.length >= 13 && (it.timeIso.substring(11, 13).toIntOrNull() ?: 0) in 6..21 }
        .maxByOrNull { outdoorScore(it) }

    fun carWashScore(report: WeatherReport): Int {
        val next = report.hourly.take(48)
        val rain = next.sumOf { it.precipitationMm ?: 0.0 }
        val prob = next.mapNotNull { it.precipProbability }.maxOrNull() ?: 0
        var score = 100 - prob / 2
        if (rain > 0.5) score -= 40
        if ((report.air?.dust ?: 0.0) >= 35) score -= 35
        return score.coerceIn(0, 100)
    }

    fun dominantPollutant(air: AirQuality): String? = air.subIndexUs.maxByOrNull { it.value }?.key

    fun isWeekend(date: LocalDate, lang: Lang): Boolean = if (lang == Lang.FA) {
        date.dayOfWeek == DayOfWeek.THURSDAY || date.dayOfWeek == DayOfWeek.FRIDAY
    } else {
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    }

    /** Hour with the highest UV among the remaining hours of the first forecast day. */
    fun uvPeakHour(report: WeatherReport): HourPoint? {
        val day = report.hourly.firstOrNull()?.timeIso?.take(10) ?: return null
        return report.hourly.filter { it.timeIso.startsWith(day) && it.uvIndex != null }
            .maxByOrNull { it.uvIndex ?: 0.0 }?.takeIf { (it.uvIndex ?: 0.0) > 0 }
    }

    /** 0..1 position of the sun between sunrise and sunset, or null outside daylight. */
    fun sunProgress(now: LocalDateTime, sunriseIso: String, sunsetIso: String): Float? {
        val rise = runCatching { LocalDateTime.parse(sunriseIso) }.getOrNull() ?: return null
        val set = runCatching { LocalDateTime.parse(sunsetIso) }.getOrNull() ?: return null
        if (!set.isAfter(rise) || now.isBefore(rise) || now.isAfter(set)) return null
        val total = java.time.Duration.between(rise, set).seconds.toFloat()
        return java.time.Duration.between(rise, now).seconds / total
    }

    fun pollenName(key: String, st: AppSettings): String = when (key) {
        "alder" -> if (st.isFa) "توسکا" else "Alder"
        "birch" -> if (st.isFa) "توس" else "Birch"
        "grass" -> if (st.isFa) "علف" else "Grass"
        "mugwort" -> if (st.isFa) "درمنه" else "Mugwort"
        "olive" -> if (st.isFa) "زیتون" else "Olive"
        else -> if (st.isFa) "آمبروزیا" else "Ragweed"
    }

    fun shareText(report: WeatherReport, st: AppSettings, condition: String): String {
        val x = xs(st)
        val today = report.daily.firstOrNull()
        return buildString {
            append(com.pishi.iweather.data.IranCities.displayName(report.city, st.isFa, keepCustomName = true)).append(": ").append(Fmt.temp(report.current.temperature, st))
            append(" · ").append(condition)
            if (today != null) {
                append("\n").append(Fmt.temp(today.tempMin, st)).append(" / ").append(Fmt.temp(today.tempMax, st))
                today.precipProbabilityMax?.let {
                    append(" · ").append(Fmt.percent(it, st)).append(' ').append(x.precipChance)
                }
            }
            report.aqiUs?.let { append("\nAQI ").append(Fmt.num(it, st)) }
            append("\niWeather · Open-Meteo")
        }
    }

}
