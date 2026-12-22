package com.pishi.iweather

import com.pishi.iweather.data.City
import com.pishi.iweather.data.CurrentWeather
import com.pishi.iweather.data.DayForecast
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.anchoredNowMillis
import com.pishi.iweather.data.cityLocalAt
import com.pishi.iweather.data.distanceKm
import com.pishi.iweather.data.needsDayRollover
import com.pishi.iweather.data.providerNowEpochMillis
import com.pishi.iweather.data.shouldRefetchForMove
import com.pishi.iweather.data.zone
import com.pishi.iweather.ui.pagerPages
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pack 3a pure logic: CUR-12 pages, BHV-09 clock/rollover/DST, BHV-11 move threshold. */
class Pack3LogicTest {

    private val tehran = City("Tehran", "Iran", "Tehran", 35.6892, 51.3890)
    private val mashhad = City("Mashhad", "Iran", "Khorasan", 36.2972, 59.6067)
    private val karaj = City("Karaj", "Iran", "Alborz", 35.8327, 50.9915)

    private fun report(
        currentIso: String = "2026-11-17T23:30",
        dailyFirst: String = "2026-11-17",
        timeZoneId: String? = "Asia/Tehran",
        utcOffsetSec: Int = 12_600,
    ) = WeatherReport(
        city = tehran,
        current = CurrentWeather(
            temperature = 10.0, isDay = false, weatherCode = 0, timeIso = currentIso,
        ),
        hourly = emptyList(),
        daily = listOf(
            DayForecast(
                dateIso = dailyFirst, weatherCode = 0, tempMax = 15.0, tempMin = 5.0,
                sunriseIso = "${dailyFirst}T06:41", sunsetIso = "${dailyFirst}T17:12",
            ),
        ),
        utcOffsetSec = utcOffsetSec,
        timeZoneId = timeZoneId,
    )

    // ---------- CUR-12 pager pages ----------

    @Test
    fun pagerPagesKeepSavedOrder() {
        assertEquals(listOf(tehran, mashhad), pagerPages(listOf(tehran, mashhad), mashhad))
        assertEquals(listOf(tehran, mashhad), pagerPages(listOf(tehran, mashhad), tehran))
    }

    @Test
    fun pagerPagesPutUnsavedCurrentFirst() {
        assertEquals(listOf(karaj, tehran, mashhad), pagerPages(listOf(tehran, mashhad), karaj))
        assertEquals(listOf(karaj), pagerPages(emptyList(), karaj))
        assertEquals(listOf(tehran), pagerPages(listOf(tehran), null))
    }

    // ---------- BHV-11 distance + threshold ----------

    @Test
    fun distanceKmKnownPairs() {
        assertEquals(0.0, distanceKm(35.6892, 51.3890, 35.6892, 51.3890), 0.001)
        // Tehran -> Mashhad is ~742 km great-circle.
        assertEquals(742.0, distanceKm(tehran, mashhad.latitude, mashhad.longitude), 8.0)
        // 0.045 degrees of latitude is ~5.0 km.
        assertEquals(5.0, distanceKm(35.0, 51.0, 35.045, 51.0), 0.05)
    }

    @Test
    fun moveThresholdDecision() {
        // ~1.1 km north: no refetch. ~11 km north: refetch.
        assertFalse(shouldRefetchForMove(tehran, true, tehran.latitude + 0.01, tehran.longitude))
        assertTrue(shouldRefetchForMove(tehran, true, tehran.latitude + 0.10, tehran.longitude))
        // A manually picked city is never yanked, however far the device moved.
        assertFalse(shouldRefetchForMove(tehran, false, mashhad.latitude, mashhad.longitude))
        assertFalse(shouldRefetchForMove(null, true, mashhad.latitude, mashhad.longitude))
    }

    // ---------- BHV-09 anchored clock ----------

    @Test
    fun anchoredNowIgnoresWallClock() {
        val anchorEpoch = 1_700_000_000_000L
        // Wall clock jumped +2 h after the fetch; anchored now only advances by elapsed.
        val now = anchoredNowMillis(
            anchorEpochMillis = anchorEpoch,
            anchorElapsedMillis = 100_000L,
            elapsedNowMillis = 100_000L + 30 * 60_000L,
            wallNowMillis = anchorEpoch + 2 * 3_600_000L,
        )
        assertEquals(anchorEpoch + 30 * 60_000L, now)
    }

    @Test
    fun anchoredNowFallsBackWithoutAnchor() {
        assertEquals(42L, anchoredNowMillis(null, 0L, 10L, 42L))
        // Monotonic reset (reboot): anchor meaningless, wall clock wins.
        assertEquals(42L, anchoredNowMillis(1_000L, 500L, 10L, 42L))
    }

    @Test
    fun providerNowEpochUsesCityZone() {
        val r = report(currentIso = "2026-11-17T10:00")
        val expected = LocalDateTime.of(2026, 11, 17, 10, 0)
            .atZone(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
        assertEquals(expected, providerNowEpochMillis(r))
        assertNull(providerNowEpochMillis(report(currentIso = "not-a-time")))
    }

    // ---------- BHV-09 midnight rollover + DST ----------

    @Test
    fun dayRolloverAtCityMidnight() {
        val r = report(currentIso = "2026-11-17T23:30", dailyFirst = "2026-11-17")
        val beforeMidnight = LocalDateTime.of(2026, 11, 17, 23, 59)
            .atZone(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
        val afterMidnight = LocalDateTime.of(2026, 11, 18, 0, 1)
            .atZone(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
        assertFalse(r.needsDayRollover(beforeMidnight))
        assertTrue(r.needsDayRollover(afterMidnight))
    }

    @Test
    fun zoneFollowsDstWhenZoneIdKnown() {
        // Europe/Berlin: CET (+1) in winter, CEST (+2) in summer. The fetch-time
        // offset stored in the report is the winter one; summer "now" must still
        // land on the DST-correct local time.
        val berlin = report(timeZoneId = "Europe/Berlin", utcOffsetSec = 3_600)
        assertEquals(ZoneId.of("Europe/Berlin"), berlin.zone())
        val summerNoonUtc = Instant.parse("2026-07-01T10:00:00Z").toEpochMilli()
        assertEquals(12, berlin.cityLocalAt(summerNoonUtc).hour)
        val winterNoonUtc = Instant.parse("2026-01-15T10:00:00Z").toEpochMilli()
        assertEquals(11, berlin.cityLocalAt(winterNoonUtc).hour)
    }

    @Test
    fun zoneFallsBackToStoredOffset() {
        assertEquals(ZoneOffset.ofTotalSeconds(12_600), report(timeZoneId = null).zone())
        assertEquals(ZoneOffset.ofTotalSeconds(12_600), report(timeZoneId = "Not/AZone").zone())
    }
}
