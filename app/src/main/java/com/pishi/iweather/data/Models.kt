package com.pishi.iweather.data

data class City(
    val name: String,
    val country: String = "",
    val admin1: String = "",
    val latitude: Double,
    val longitude: Double,
) {
    val subtitle: String get() = listOf(admin1, country).filter { it.isNotBlank() }.joinToString("، ")
}

/**
 * DAT-09: optional metrics are nullable end to end. A missing provider value stays
 * null (the UI hides it or shows "—"); it is never replaced by an invented 0.
 * Only identity fields (temperature, weather code, day flag) stay non-null, and
 * parsing refuses a report that has no real temperature at all.
 */
data class CurrentWeather(
    val temperature: Double,
    val feelsLike: Double? = null,
    val humidity: Int? = null,
    val isDay: Boolean,
    val weatherCode: Int,
    val windSpeed: Double? = null,
    val windDirection: Int? = null,
    val windGusts: Double? = null,
    val cloudCover: Int? = null,
    val dewPoint: Double? = null,
    val pressure: Double? = null,
    val precipitation: Double? = null,
    val timeIso: String,
)

data class HourPoint(
    val timeIso: String,
    val hourLabel: String,
    val temperature: Double,
    val feelsLike: Double? = null,
    val precipProbability: Int? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int,
    val isDay: Boolean,
    val humidity: Int? = null,
    val windSpeed: Double? = null,
    val windDirection: Int? = null,
    val windGusts: Double? = null,
    val uvIndex: Double? = null,
    val cloudCover: Int? = null,
    val visibilityM: Double? = null,
    val dewPoint: Double? = null,
    val pressure: Double? = null,
    val snowfallCm: Double? = null,
    val snowDepthM: Double? = null,
    val freezingLevelM: Double? = null,
    val soilTempC: Double? = null,
    val cape: Double? = null,
    val cloudLow: Int? = null,
    val cloudMid: Int? = null,
    val cloudHigh: Int? = null,
)

/** One 15-minute precipitation step (model output; interpolated in most of the world). */
data class NowcastStep(val timeIso: String, val precipMm: Double)

/** Part of a forecast day: 0 night (00-06), 1 morning, 2 afternoon, 3 evening. */
data class DayPart(val part: Int, val temperature: Double, val precipProbability: Int?, val weatherCode: Int)

data class AqiHour(val timeIso: String, val usAqi: Int?, val euAqi: Int?)
data class DayForecast(
    val dateIso: String,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val uvMax: Double? = null,
    val precipProbabilityMax: Int? = null,
    val precipSumMm: Double? = null,
    val windSpeedMax: Double? = null,
    val windGustsMax: Double? = null,
    val windDirectionDominant: Int? = null,
    val daylightSeconds: Int? = null,
    val sunshineSeconds: Int? = null,
)

/** CAMS air-quality snapshot (Open-Meteo air-quality API). Values in µg/m³ except CO (µg/m³ as reported). */
data class AirQuality(
    val usAqi: Int? = null,
    val euAqi: Int? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val carbonMonoxide: Double? = null,
    val nitrogenDioxide: Double? = null,
    val sulphurDioxide: Double? = null,
    val ozone: Double? = null,
    val dust: Double? = null,
    val aerosolOpticalDepth: Double? = null,
    /** US AQI sub-index per pollutant; the largest one is the dominant pollutant. */
    val subIndexUs: Map<String, Int> = emptyMap(),
    /** Grains/m3, only present where CAMS Europe has data. */
    val pollen: Map<String, Double> = emptyMap(),
    val hourly: List<AqiHour> = emptyList(),
)

/**
 * DAT-07: provenance stored WITH every cached dataset — when each section was
 * fetched, which provider it came from, and the location's time zone.
 * [air] is null when no air-quality payload was stored.
 */
data class SectionFetchTimes(
    val current: Long,
    val hourly: Long,
    val daily: Long,
    val air: Long? = null,
) {
    companion object {
        fun all(fetchedAtMillis: Long, hasAir: Boolean): SectionFetchTimes =
            SectionFetchTimes(fetchedAtMillis, fetchedAtMillis, fetchedAtMillis, if (hasAir) fetchedAtMillis else null)
    }
}

data class WeatherReport(
    val city: City,
    val current: CurrentWeather,
    val hourly: List<HourPoint>,
    val daily: List<DayForecast>,
    val air: AirQuality? = null,
    val utcOffsetSec: Int = 12_600,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
    val nowcast: List<NowcastStep> = emptyList(),
    val dayParts: Map<String, List<DayPart>> = emptyMap(),
    /** Temperature at this same hour yesterday; null when unknown. */
    val yesterdayTemp: Double? = null,
    val past24hPrecipMm: Double? = null,
    /** Provider/source name this dataset came from (DAT-07). */
    val source: String = WeatherProviders.DEFAULT_SOURCE,
    /** IANA time-zone id of the location as reported by the provider; null for old caches. */
    val timeZoneId: String? = null,
    /** Per-section fetch times (DAT-07/DAT-08); defaults to the single fetch moment. */
    val sectionFetchedAt: SectionFetchTimes = SectionFetchTimes.all(fetchedAtMillis, air != null),
) {
    val aqiUs: Int? get() = air?.usAqi
    val pm25: Double? get() = air?.pm25
}

/** WMO weather-code -> FA/EN label, emoji and sky kind. */
enum class SkyKind { CLEAR_DAY, CLEAR_NIGHT, CLOUDY, RAIN, SNOW, FOG, STORM }

data class WmoInfo(val labelFa: String, val labelEn: String, val emoji: String, val kind: SkyKind)

fun wmoInfo(code: Int, isDay: Boolean = true): WmoInfo = when (code) {
    0 -> if (isDay) WmoInfo("آفتابی و صاف", "Sunny & clear", "☀️", SkyKind.CLEAR_DAY)
         else WmoInfo("صاف و پرستاره", "Clear & starry", "🌙", SkyKind.CLEAR_NIGHT)
    1 -> WmoInfo("عمدتاً صاف", "Mostly clear", if (isDay) "🌤️" else "🌙", if (isDay) SkyKind.CLEAR_DAY else SkyKind.CLEAR_NIGHT)
    2 -> WmoInfo("نیمه‌ابری", "Partly cloudy", "⛅", SkyKind.CLOUDY)
    3 -> WmoInfo("ابری", "Overcast", "☁️", SkyKind.CLOUDY)
    45, 48 -> WmoInfo("مه‌آلود", "Foggy", "🌫️", SkyKind.FOG)
    51, 53, 55 -> WmoInfo("نم‌نم باران", "Drizzle", "🌦️", SkyKind.RAIN)
    56, 57 -> WmoInfo("باران یخ‌زدهٔ خفیف", "Light freezing drizzle", "🌦️", SkyKind.RAIN)
    61 -> WmoInfo("باران خفیف", "Light rain", "🌧️", SkyKind.RAIN)
    63 -> WmoInfo("بارانی", "Rain", "🌧️", SkyKind.RAIN)
    65 -> WmoInfo("باران شدید", "Heavy rain", "🌧️", SkyKind.RAIN)
    66, 67 -> WmoInfo("باران یخ‌زده", "Freezing rain", "🌧️", SkyKind.RAIN)
    71 -> WmoInfo("برف خفیف", "Light snow", "🌨️", SkyKind.SNOW)
    73 -> WmoInfo("برفی", "Snow", "❄️", SkyKind.SNOW)
    75 -> WmoInfo("برف شدید", "Heavy snow", "❄️", SkyKind.SNOW)
    77 -> WmoInfo("دانه‌های برف", "Snow grains", "🌨️", SkyKind.SNOW)
    80, 81, 82 -> WmoInfo("رگبار باران", "Rain showers", "🌦️", SkyKind.RAIN)
    85, 86 -> WmoInfo("رگبار برف", "Snow showers", "🌨️", SkyKind.SNOW)
    95 -> WmoInfo("رعدوبرق", "Thunderstorm", "⛈️", SkyKind.STORM)
    96, 99 -> WmoInfo("رعدوبرق با تگرگ", "Thunderstorm with hail", "⛈️", SkyKind.STORM)
    else -> WmoInfo("نامشخص", "Unknown", "🌡️", SkyKind.CLOUDY)
}
