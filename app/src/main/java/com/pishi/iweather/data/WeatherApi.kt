package com.pishi.iweather.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Open-Meteo — free, no API key, no account.
 * Forecast:  api.open-meteo.com/v1/forecast
 * Geocoding: geocoding-api.open-meteo.com/v1/search
 * Air:       air-quality-api.open-meteo.com/v1/air-quality (CAMS)
 *
 * This is the one concrete [WeatherProvider] (DAT-01): raw JSON is fetched once
 * and parsed into provider-neutral models. Consumers never reference this class;
 * they go through the interface handed out by [WeatherProviders.default].
 */
class WeatherApi : WeatherProvider {

    override val sourceName: String = SOURCE_NAME

    private class HttpStatusException(val status: Int, val retryAfterSec: Long? = null) :
        IllegalStateException("HTTP $status")

    /**
     * DAT-10: exponential backoff with jitter for transient failures (network / 5xx)
     * and for 429, honouring Retry-After. Other 4xx are never retried. Attempts and
     * total wait are capped by [RetryPolicy].
     */
    private suspend fun getText(url: String): String {
        var waited = 0L
        var attempt = 0
        while (true) {
            try {
                return getOnce(url)
            } catch (e: HttpStatusException) {
                if (!RetryPolicy.isRetryableStatus(e.status)) throw e
                val wait = RetryPolicy.nextDelayMillis(
                    attempt, waited, e.retryAfterSec, Random.nextDouble(-0.2, 0.2),
                ) ?: throw e
                delay(wait)
                waited += wait
                attempt++
            } catch (e: IOException) {
                val wait = RetryPolicy.nextDelayMillis(
                    attempt, waited, null, Random.nextDouble(-0.2, 0.2),
                ) ?: throw e
                delay(wait)
                waited += wait
                attempt++
            }
        }
    }

    private suspend fun getOnce(url: String): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "iWeather/1.7 (Android)")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val retryAfter = RetryPolicy.parseRetryAfterSec(conn.getHeaderField("Retry-After"))
                // errorStream can be null (e.g. 204 / dropped connection) — never feed it to a reader blindly.
                runCatching { conn.errorStream?.close() }
                throw HttpStatusException(code, retryAfter)
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * DAT-10: in-flight de-duplication per city. Concurrent fetches for the same
     * city share one network request; a caller cancelling its wait does not cancel
     * the shared request for the others.
     */
    override suspend fun fetchPayload(city: City): ProviderPayload {
        val key = dedupeKey(city)
        val deferred = synchronized(inFlight) {
            inFlight[key] ?: dedupeScope.async { fetchPayloadNetwork(city) }.also { created ->
                inFlight[key] = created
                created.invokeOnCompletion {
                    synchronized(inFlight) { if (inFlight[key] === created) inFlight.remove(key) }
                }
            }
        }
        return deferred.await()
    }

    private suspend fun fetchPayloadNetwork(city: City): ProviderPayload {
        // Two decimals (~1 km) is enough for any forecast model and avoids sending a precise position.
        val lat = String.format(Locale.US, "%.2f", city.latitude)
        val lon = String.format(Locale.US, "%.2f", city.longitude)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure,cloud_cover,dew_point_2m" +
            "&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,is_day,relative_humidity_2m,dew_point_2m,visibility,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,surface_pressure,snowfall,snow_depth,freezing_level_height,soil_temperature_0cm,cape,cloud_cover_low,cloud_cover_mid,cloud_cover_high" +
            "&minutely_15=precipitation&forecast_minutely_15=9" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,precipitation_sum,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant,daylight_duration,sunshine_duration" +
            "&timezone=auto&forecast_days=16&past_days=1"
        val forecast = getText(url)
        // Air quality is best-effort: never fail the whole report for it.
        val air = runCatching {
            getText("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi,european_aqi,pm2_5,pm10,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone,dust,aerosol_optical_depth,us_aqi_pm2_5,us_aqi_pm10,us_aqi_nitrogen_dioxide,us_aqi_ozone,us_aqi_sulphur_dioxide,us_aqi_carbon_monoxide,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen&hourly=us_aqi,european_aqi&forecast_days=4&timezone=auto")
        }.getOrNull()
        return ProviderPayload(forecast, air)
    }

    /**
     * Pure parse of previously fetched raw JSON (also used for the offline cache).
     * [meta] carries the provenance stored with the cache (DAT-07); when absent
     * (fresh fetch or a pre-DAT-07 cache file) it is derived from the payload itself,
     * so old cache files keep loading unchanged.
     */
    override fun parseReport(
        city: City,
        payload: ProviderPayload,
        fetchedAtMillis: Long,
        meta: CacheMeta?,
    ): WeatherReport {
        val root = JSONObject(payload.forecastJson)

        // Tolerance policy (AUD-015): only the current block's `time` stays strict — the
        // hourly window logic depends on it. Every other current field degrades to the
        // first hourly point (or a neutral default) instead of discarding a whole report.
        val c = root.optJSONObject("current") ?: JSONObject()
        val timeIso = c.getString("time")

        val h = root.optJSONObject("hourly") ?: JSONObject()
        val hTimes = h.optJSONArray("time") ?: JSONArray()
        val now = LocalDateTime.parse(timeIso, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val hourStart = now.truncatedTo(ChronoUnit.HOURS)
        val all = ArrayList<Pair<LocalDateTime, HourPoint>>()
        for (i in 0 until hTimes.length()) {
            val iso = hTimes.getString(i)
            val dt = parseLocal(iso) ?: continue
            // DAT-09: an hour without a real temperature is dropped, never shown as 0°.
            val temp = h.dblOrNull("temperature_2m", i) ?: continue
            all += dt to HourPoint(
                timeIso = iso,
                hourLabel = String.format(Locale.US, "%02d:00", dt.hour),
                temperature = temp,
                feelsLike = h.dblOrNull("apparent_temperature", i),
                precipProbability = h.intOrNull("precipitation_probability", i),
                precipitationMm = h.dblOrNull("precipitation", i),
                weatherCode = h.intg("weather_code", i, -1),
                isDay = h.intg("is_day", i, 1) == 1,
                humidity = h.intOrNull("relative_humidity_2m", i),
                windSpeed = h.dblOrNull("wind_speed_10m", i),
                windDirection = h.intOrNull("wind_direction_10m", i),
                windGusts = h.dblOrNull("wind_gusts_10m", i),
                uvIndex = h.dblOrNull("uv_index", i),
                cloudCover = h.intOrNull("cloud_cover", i),
                visibilityM = h.dblOrNull("visibility", i),
                dewPoint = h.dblOrNull("dew_point_2m", i),
                pressure = h.dblOrNull("surface_pressure", i),
                snowfallCm = h.dblOrNull("snowfall", i),
                snowDepthM = h.dblOrNull("snow_depth", i),
                freezingLevelM = h.dblOrNull("freezing_level_height", i),
                soilTempC = h.dblOrNull("soil_temperature_0cm", i),
                cape = h.dblOrNull("cape", i),
                cloudLow = h.dblOrNull("cloud_cover_low", i)?.toInt(),
                cloudMid = h.dblOrNull("cloud_cover_mid", i)?.toInt(),
                cloudHigh = h.dblOrNull("cloud_cover_high", i)?.toInt(),
            )
        }
        val hourly = all.filter { !it.first.isBefore(hourStart) }.take(48).map { it.second }
        val past24 = all.filter { it.first.isBefore(hourStart) && !it.first.isBefore(hourStart.minusHours(24)) }
        val past24hPrecip = if (past24.size >= 24 && past24.all { it.second.precipitationMm != null }) {
            past24.sumOf { it.second.precipitationMm ?: 0.0 }
        } else {
            null
        }
        val yesterdayIso = hourStart.minusDays(1)
        val yesterdayIndex = (0 until hTimes.length()).firstOrNull { parseLocal(hTimes.getString(it)) == yesterdayIso }
        val yesterdayTemp = yesterdayIndex?.let { h.dblOrNull("temperature_2m", it) }
        val dayParts = all.filter { !it.first.toLocalDate().isBefore(now.toLocalDate()) }
            .groupBy { it.first.toLocalDate().toString() }
            .mapValues { (_, list) ->
                list.groupBy { it.first.hour / 6 }.map { (part, hours) ->
                    DayPart(
                        part = part,
                        temperature = hours.map { it.second.temperature }.average(),
                        precipProbability = hours.mapNotNull { it.second.precipProbability }.maxOrNull(),
                        weatherCode = hours.maxOf { it.second.weatherCode },
                    )
                }.sortedBy { it.part }
            }

        val m = root.optJSONObject("minutely_15") ?: JSONObject()
        val mTimes = m.optJSONArray("time") ?: JSONArray()
        val nowcast = ArrayList<NowcastStep>()
        for (i in 0 until mTimes.length()) {
            val iso = mTimes.getString(i)
            val dt = parseLocal(iso) ?: continue
            val mm = m.dblOrNull("precipitation", i) ?: continue
            if (dt.isBefore(now.minusMinutes(14))) continue
            nowcast += NowcastStep(iso, mm)
            if (nowcast.size >= 8) break
        }

        val firstHour = hourly.firstOrNull()
        // DAT-09: degrade to the first hourly point, then to null (hidden) — never to 0.
        // The one exception is temperature: with no real temperature anywhere there is
        // no honest report to show, so parsing fails and the caller keeps its cache.
        val currentTemp = c.dblOrNull("temperature_2m") ?: firstHour?.temperature
            ?: throw IllegalStateException("weather payload has no temperature data")
        val current = CurrentWeather(
            temperature = currentTemp,
            feelsLike = c.dblOrNull("apparent_temperature") ?: firstHour?.feelsLike,
            humidity = c.intOrNull("relative_humidity_2m") ?: firstHour?.humidity,
            isDay = c.optInt("is_day", if (firstHour?.isDay == false) 0 else 1) == 1,
            weatherCode = c.intOrNull("weather_code") ?: firstHour?.weatherCode ?: -1,
            windSpeed = c.dblOrNull("wind_speed_10m") ?: firstHour?.windSpeed,
            windDirection = c.intOrNull("wind_direction_10m") ?: firstHour?.windDirection,
            windGusts = c.dblOrNull("wind_gusts_10m") ?: firstHour?.windGusts,
            cloudCover = c.intOrNull("cloud_cover") ?: firstHour?.cloudCover,
            dewPoint = c.dblOrNull("dew_point_2m") ?: firstHour?.dewPoint,
            pressure = c.dblOrNull("surface_pressure") ?: firstHour?.pressure,
            precipitation = c.dblOrNull("precipitation") ?: firstHour?.precipitationMm,
            timeIso = timeIso,
        )

        val d = root.optJSONObject("daily") ?: JSONObject()
        val dTimes = d.optJSONArray("time") ?: JSONArray()
        val daily = ArrayList<DayForecast>()
        val todayIso = now.toLocalDate().toString()
        for (i in 0 until dTimes.length()) {
            // past_days=1 returns yesterday first; the list shown to the user starts today.
            if (dTimes.getString(i) < todayIso) continue
            // DAT-09: a day without real min/max temperatures is dropped, not shown as 0°/0°.
            val tempMax = d.dblOrNull("temperature_2m_max", i) ?: continue
            val tempMin = d.dblOrNull("temperature_2m_min", i) ?: continue
            daily += DayForecast(
                dateIso = dTimes.getString(i),
                weatherCode = d.intg("weather_code", i, -1),
                tempMax = tempMax,
                tempMin = tempMin,
                sunriseIso = d.str("sunrise", i),
                sunsetIso = d.str("sunset", i),
                uvMax = d.dblOrNull("uv_index_max", i),
                precipProbabilityMax = d.intOrNull("precipitation_probability_max", i),
                precipSumMm = d.dblOrNull("precipitation_sum", i),
                windSpeedMax = d.dblOrNull("wind_speed_10m_max", i),
                windGustsMax = d.dblOrNull("wind_gusts_10m_max", i),
                windDirectionDominant = d.intOrNull("wind_direction_10m_dominant", i),
                daylightSeconds = d.dblOrNull("daylight_duration", i)?.toInt(),
                sunshineSeconds = d.dblOrNull("sunshine_duration", i)?.toInt(),
            )
        }

        val air = payload.airJson?.let { text -> runCatching { parseAir(text, hourStart) }.getOrNull() }

        // DAT-07 provenance: stored cache metadata wins; otherwise derive from the
        // payload (provider name is ours, time zone is in the JSON, every section
        // shares the single fetch moment).
        val timeZoneId = meta?.timeZoneId ?: root.optString("timezone").takeIf { it.isNotBlank() }
        return WeatherReport(
            city = city,
            current = current,
            hourly = hourly,
            daily = daily,
            air = air,
            utcOffsetSec = root.optInt("utc_offset_seconds", 12_600),
            fetchedAtMillis = fetchedAtMillis,
            nowcast = nowcast,
            dayParts = dayParts,
            yesterdayTemp = yesterdayTemp,
            past24hPrecipMm = past24hPrecip,
            source = meta?.source ?: SOURCE_NAME,
            timeZoneId = timeZoneId,
            sectionFetchedAt = meta?.sections
                ?: SectionFetchTimes.all(fetchedAtMillis, payload.airJson != null),
        )
    }

    private fun parseLocal(iso: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(iso, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }.getOrNull()

    private fun parseAir(text: String, hourStart: LocalDateTime): AirQuality? {
        val root = JSONObject(text)
        val a = root.getJSONObject("current")
        fun dv(name: String): Double? = if (a.isNull(name)) null else a.optDouble(name).takeIf { !it.isNaN() }
        fun iv(name: String): Int? = dv(name)?.toInt()
        val subIndex = LinkedHashMap<String, Int>()
        for ((key, label) in listOf(
            "us_aqi_pm2_5" to "PM2.5", "us_aqi_pm10" to "PM10", "us_aqi_ozone" to "O₃",
            "us_aqi_nitrogen_dioxide" to "NO₂", "us_aqi_sulphur_dioxide" to "SO₂", "us_aqi_carbon_monoxide" to "CO",
        )) iv(key)?.let { subIndex[label] = it }
        val pollen = LinkedHashMap<String, Double>()
        for (name in listOf("alder", "birch", "grass", "mugwort", "olive", "ragweed")) {
            dv("${name}_pollen")?.let { pollen[name] = it }
        }
        val h = root.optJSONObject("hourly") ?: JSONObject()
        val times = h.optJSONArray("time") ?: JSONArray()
        val hours = ArrayList<AqiHour>()
        for (i in 0 until times.length()) {
            val iso = times.getString(i)
            val dt = parseLocal(iso) ?: continue
            if (dt.isBefore(hourStart)) continue
            val us = h.dblOrNull("us_aqi", i)?.toInt()
            val eu = h.dblOrNull("european_aqi", i)?.toInt()
            if (us != null || eu != null) hours += AqiHour(iso, us, eu)
        }
        return AirQuality(
            usAqi = iv("us_aqi"), euAqi = iv("european_aqi"),
            pm25 = dv("pm2_5"), pm10 = dv("pm10"),
            carbonMonoxide = dv("carbon_monoxide"),
            nitrogenDioxide = dv("nitrogen_dioxide"),
            sulphurDioxide = dv("sulphur_dioxide"),
            ozone = dv("ozone"), dust = dv("dust"),
            aerosolOpticalDepth = dv("aerosol_optical_depth"),
            subIndexUs = subIndex, pollen = pollen, hourly = hours,
        ).takeIf { it.usAqi != null || it.pm25 != null || it.pm10 != null }
    }

    override suspend fun searchCities(query: String, language: String): List<City> {
        if (query.isBlank()) return emptyList()
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$q&count=8&language=$language&format=json"
        val root = JSONObject(getText(url))
        if (!root.has("results")) return emptyList()
        val arr = root.getJSONArray("results")
        val out = ArrayList<City>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out += City(
                name = o.optString("name"),
                country = o.optString("country"),
                admin1 = o.optString("admin1"),
                latitude = o.getDouble("latitude"),
                longitude = o.getDouble("longitude"),
            )
        }
        return out
    }

    // Null-safe array accessors: a variable missing for a region must never crash parsing.
    private fun JSONObject.arr(name: String): JSONArray? = if (has(name) && !isNull(name)) getJSONArray(name) else null
    private fun JSONObject.dblOrNull(name: String, i: Int): Double? {
        val a = arr(name) ?: return null
        return if (i < a.length() && !a.isNull(i)) a.optDouble(i).takeIf { !it.isNaN() } else null
    }
    private fun JSONObject.intg(name: String, i: Int, def: Int = 0): Int {
        val a = arr(name) ?: return def
        return if (i < a.length() && !a.isNull(i)) a.optInt(i, def) else def
    }
    private fun JSONObject.intOrNull(name: String, i: Int): Int? {
        val a = arr(name) ?: return null
        return if (i < a.length() && !a.isNull(i)) a.optInt(i) else null
    }
    private fun JSONObject.dblOrNull(name: String): Double? =
        if (has(name) && !isNull(name)) optDouble(name).takeIf { !it.isNaN() } else null
    private fun JSONObject.intOrNull(name: String): Int? =
        if (has(name) && !isNull(name)) optInt(name) else null
    private fun JSONObject.str(name: String, i: Int, def: String = ""): String {
        val a = arr(name) ?: return def
        return if (i < a.length() && !a.isNull(i)) a.optString(i, def) else def
    }

    companion object {
        /** Provider name stored with every dataset (DAT-07). */
        const val SOURCE_NAME = WeatherProviders.DEFAULT_SOURCE

        private val dedupeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val inFlight = HashMap<String, Deferred<ProviderPayload>>()

        /** Same rounding the request itself uses (~1 km), so identical requests share a key. */
        fun dedupeKey(city: City): String =
            String.format(Locale.US, "%.2f,%.2f", city.latitude, city.longitude)
    }
}

val POPULAR_IRAN_CITIES = listOf(
    City("تهران", "ایران", "تهران", 35.6892, 51.3890),
    City("مشهد", "ایران", "خراسان رضوی", 36.2972, 59.6067),
    City("اصفهان", "ایران", "اصفهان", 32.6539, 51.6660),
    City("شیراز", "ایران", "فارس", 29.5918, 52.5837),
    City("تبریز", "ایران", "آذربایجان شرقی", 38.0962, 46.2738),
    City("رشت", "ایران", "گیلان", 37.2761, 49.5886),
    City("کرج", "ایران", "البرز", 35.8327, 50.9915),
    City("اهواز", "ایران", "خوزستان", 31.3183, 48.6706),
    City("کیش", "ایران", "هرمزگان", 26.5380, 53.9800),
    City("یزد", "ایران", "یزد", 31.8974, 54.3569),
)

/**
 * DAT-07 provenance persisted alongside a cached dataset. [sections] holds the
 * per-section fetch moments; [source] the provider name; [timeZoneId] the
 * location's IANA zone as reported by the provider.
 */
data class CacheMeta(
    val source: String,
    val timeZoneId: String?,
    val sections: SectionFetchTimes,
)
