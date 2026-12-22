package com.pishi.iweather

import com.pishi.iweather.data.AirQuality
import com.pishi.iweather.data.City
import com.pishi.iweather.data.CurrentWeather
import com.pishi.iweather.data.RetryPolicy
import com.pishi.iweather.data.SectionFetchTimes
import com.pishi.iweather.data.ProviderPayload
import com.pishi.iweather.data.WeatherApi
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.WeatherSection
import com.pishi.iweather.data.agedTo
import com.pishi.iweather.data.isSectionStale
import com.pishi.iweather.data.needsRefresh
import com.pishi.iweather.data.staleSections
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.Lang
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDateTime

/** Pack 1 P0 rows: DAT-07/08/09/10, CUR-02, CUR-05 pure-logic coverage. */
class Pack1LogicTest {

    private val tehran = City("تهران", "ایران", "تهران", 35.6892, 51.3890)
    private val now = 1_800_000_000_000L
    private val min = 60_000L

    private fun report(
        sections: SectionFetchTimes,
        air: AirQuality? = AirQuality(usAqi = 50),
    ): WeatherReport = WeatherReport(
        city = tehran,
        current = CurrentWeather(
            temperature = 10.0, isDay = true, weatherCode = 0, timeIso = "2026-11-17T10:00",
        ),
        hourly = emptyList(),
        daily = emptyList(),
        air = air,
        fetchedAtMillis = sections.current,
        sectionFetchedAt = sections,
    )

    // ---- DAT-08: per-section TTLs ----

    @Test
    fun eachSectionExpiresAtItsOwnTtl() {
        val r = report(
            SectionFetchTimes(
                current = now - 14 * min,
                hourly = now - 59 * min,
                daily = now - 179 * min,
                air = now - 59 * min,
            ),
        )
        assertFalse(r.needsRefresh(now))
        assertTrue(r.staleSections(now).isEmpty())

        val currentExpired = report(
            SectionFetchTimes(now - 15 * min, now, now, now),
        )
        assertEquals(setOf(WeatherSection.CURRENT), currentExpired.staleSections(now))

        val dailyExpired = report(
            SectionFetchTimes(now, now, now - 180 * min, now),
        )
        assertEquals(setOf(WeatherSection.DAILY), dailyExpired.staleSections(now))
        assertTrue(dailyExpired.isSectionStale(WeatherSection.DAILY, now))
        assertFalse(dailyExpired.isSectionStale(WeatherSection.HOURLY, now))
    }

    @Test
    fun missingAirSectionNeverForcesRefresh() {
        val r = report(SectionFetchTimes(now, now, now, air = null), air = null)
        assertFalse(r.isSectionStale(WeatherSection.AIR, now + 24 * 60 * min))
        assertFalse(r.needsRefresh(now))
    }

    @Test
    fun agedToDropsAirByItsOwnSectionAge() {
        // Overall fetch is fresh, but the air section is over 6 h old -> dropped.
        val staleAir = report(
            SectionFetchTimes(now, now, now, air = now - 7 * 60 * min),
        )
        assertNull(staleAir.agedTo(now).air)
        // Air section fresh -> kept even though "now" is far past the fetch moment
        // of the other sections.
        val freshAir = report(
            SectionFetchTimes(now - 7 * 60 * min, now - 7 * 60 * min, now - 7 * 60 * min, air = now),
        )
        assertEquals(50, freshAir.agedTo(now).air?.usAqi)
    }

    // ---- DAT-10: backoff, 429, Retry-After, dedupe key ----

    @Test
    fun backoffScheduleIsExponentialAndCapped() {
        assertEquals(900L, RetryPolicy.delayMillis(0, jitterFraction = 0.0))
        assertEquals(1_800L, RetryPolicy.delayMillis(1, jitterFraction = 0.0))
        assertEquals(3_600L, RetryPolicy.delayMillis(2, jitterFraction = 0.0))
        assertEquals(RetryPolicy.MAX_DELAY_MILLIS, RetryPolicy.delayMillis(10, jitterFraction = 0.0))
    }

    @Test
    fun retryAfterIsHonouredAndCapped() {
        assertEquals(5_000L, RetryPolicy.delayMillis(0, retryAfterSec = 5, jitterFraction = 0.0))
        assertEquals(
            RetryPolicy.MAX_RETRY_AFTER_MILLIS,
            RetryPolicy.delayMillis(0, retryAfterSec = 3_600, jitterFraction = 0.0),
        )
        assertEquals(120L, RetryPolicy.parseRetryAfterSec("120"))
        assertNull(RetryPolicy.parseRetryAfterSec(null))
        assertNull(RetryPolicy.parseRetryAfterSec("not-a-date"))
        // HTTP-date form: one minute ahead of the supplied "now".
        val httpDate = java.time.ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(now + 60_000), java.time.ZoneOffset.UTC,
        ).format(java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
        assertEquals(60L, RetryPolicy.parseRetryAfterSec(httpDate, now))
    }

    @Test
    fun retryBudgetIsLimited() {
        assertTrue(RetryPolicy.isRetryableStatus(429))
        assertTrue(RetryPolicy.isRetryableStatus(503))
        assertFalse(RetryPolicy.isRetryableStatus(404))
        assertFalse(RetryPolicy.isRetryableStatus(400))
        assertNull(RetryPolicy.nextDelayMillis(RetryPolicy.MAX_ATTEMPTS - 1, 0))
        assertNull(RetryPolicy.nextDelayMillis(0, RetryPolicy.MAX_TOTAL_WAIT_MILLIS))
        assertEquals(900L, RetryPolicy.nextDelayMillis(0, 0, jitterFraction = 0.0))
    }

    @Test
    fun dedupeKeyMatchesRequestRounding() {
        val a = City("A", latitude = 35.6892, longitude = 51.3890)
        val b = City("B", latitude = 35.6911, longitude = 51.3851)
        val c = City("C", latitude = 36.2972, longitude = 59.6067)
        assertEquals(WeatherApi.dedupeKey(a), WeatherApi.dedupeKey(b))
        assertFalse(WeatherApi.dedupeKey(a) == WeatherApi.dedupeKey(c))
    }

    // ---- CUR-02: feels-like reason ----

    private fun cur(
        temp: Double,
        feels: Double?,
        wind: Double? = null,
        humidity: Int? = null,
        isDay: Boolean = true,
    ) = CurrentWeather(
        temperature = temp, feelsLike = feels, humidity = humidity, isDay = isDay,
        weatherCode = 0, windSpeed = wind, timeIso = "2026-11-17T10:00",
    )

    @Test
    fun feelsLikeReasonPicksDominantCause() {
        assertEquals(
            Derived.FeelsReason.WIND,
            Derived.feelsLikeReason(cur(5.0, 0.0, wind = 30.0, humidity = 40), uvIndex = 1.0),
        )
        assertEquals(
            Derived.FeelsReason.HUMIDITY,
            Derived.feelsLikeReason(cur(32.0, 38.0, wind = 5.0, humidity = 75), uvIndex = 3.0),
        )
        assertEquals(
            Derived.FeelsReason.SUN,
            Derived.feelsLikeReason(cur(30.0, 34.0, wind = 5.0, humidity = 30), uvIndex = 8.0),
        )
        assertEquals(
            Derived.FeelsReason.HUMIDITY,
            Derived.feelsLikeReason(cur(5.0, 2.0, wind = 3.0, humidity = 90), uvIndex = 0.0),
        )
        assertEquals(
            Derived.FeelsReason.NONE,
            Derived.feelsLikeReason(cur(20.0, 20.4, wind = 30.0, humidity = 90), uvIndex = 9.0),
        )
        assertEquals(
            Derived.FeelsReason.NONE,
            Derived.feelsLikeReason(cur(20.0, null), uvIndex = 9.0),
        )
    }

    // ---- CUR-05: dual calendar ----

    @Test
    fun dualDateShowsBothCalendarsAndClock() {
        val dt = LocalDateTime.of(2026, 11, 17, 14, 30)
        val fa = Dates.dual(dt, Lang.FA, "۱۴:۳۰")
        assertTrue(fa, fa.contains("۲۶ آبان ۱۴۰۵"))
        assertTrue(fa, fa.contains("November 17, 2026"))
        assertTrue(fa, fa.contains("۱۴:۳۰"))
        val en = Dates.dual(dt, Lang.EN, "14:30")
        assertTrue(en, en.contains("November 17, 2026"))
        assertTrue(en, en.contains("۲۶ آبان ۱۴۰۵"))
        assertTrue(en, en.contains("14:30"))
    }

    // ---- DAT-07 + DAT-09: provenance and missing-field parsing ----

    private fun resource(name: String): String =
        javaClass.getResourceAsStream(name)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("missing test resource $name")

    @Test
    fun provenanceComesFromPayloadWhenNoStoredMeta() {
        val api = WeatherApi()
        val report = api.parseReport(
            tehran,
            ProviderPayload(resource("/forecast-tehran.json"), resource("/air-tehran.json")),
            now,
        )
        assertEquals("Open-Meteo", report.source)
        assertEquals("Asia/Tehran", report.timeZoneId)
        assertEquals(now, report.sectionFetchedAt.current)
        assertEquals(now, report.sectionFetchedAt.hourly)
        assertEquals(now, report.sectionFetchedAt.daily)
        assertEquals(now, report.sectionFetchedAt.air)
    }

    @Test
    fun missingOptionalFieldsStayNullNotZero() {
        val root = JSONObject(resource("/forecast-tehran.json"))
        val current = root.getJSONObject("current")
        current.remove("relative_humidity_2m")
        current.remove("wind_gusts_10m")
        current.remove("cloud_cover")
        current.remove("dew_point_2m")
        current.remove("apparent_temperature")
        val hourly = root.getJSONObject("hourly")
        hourly.remove("relative_humidity_2m")
        hourly.remove("wind_gusts_10m")
        hourly.remove("cloud_cover")
        hourly.remove("dew_point_2m")
        hourly.remove("apparent_temperature")
        hourly.remove("precipitation_probability")
        hourly.remove("uv_index")
        hourly.remove("visibility")
        val daily = root.getJSONObject("daily")
        daily.remove("uv_index_max")
        daily.remove("precipitation_probability_max")
        daily.remove("precipitation_sum")

        val report = WeatherApi().parseReport(
            tehran, ProviderPayload(root.toString(), null), now,
        )
        assertNull(report.current.humidity)
        assertNull(report.current.windGusts)
        assertNull(report.current.cloudCover)
        assertNull(report.current.dewPoint)
        assertNull(report.current.feelsLike)
        assertNull(report.hourly.first().precipProbability)
        assertNull(report.hourly.first().uvIndex)
        assertNull(report.hourly.first().visibilityM)
        assertNull(report.daily.first().uvMax)
        assertNull(report.daily.first().precipProbabilityMax)
        assertNull(report.daily.first().precipSumMm)
        assertNull(report.sectionFetchedAt.air)
    }

    @Test
    fun realZeroStaysZero() {
        val root = JSONObject(resource("/forecast-tehran.json"))
        root.getJSONObject("current").put("precipitation", 0.0)
        root.getJSONObject("current").put("cloud_cover", 0)
        val report = WeatherApi().parseReport(
            tehran, ProviderPayload(root.toString(), null), now,
        )
        assertEquals(0.0, report.current.precipitation!!, 0.001)
        assertEquals(0, report.current.cloudCover)
    }

    @Test
    fun noTemperatureAnywhereFailsInsteadOfInventingZero() {
        val root = JSONObject(resource("/forecast-tehran.json"))
        root.getJSONObject("current").remove("temperature_2m")
        root.getJSONObject("hourly").remove("temperature_2m")
        try {
            WeatherApi().parseReport(tehran, ProviderPayload(root.toString(), null), now)
            fail("expected parse to refuse a payload with no temperature")
        } catch (expected: IllegalStateException) {
            // honest failure: caller keeps its previous cache
        }
    }
}
