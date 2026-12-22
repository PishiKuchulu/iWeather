package com.pishi.iweather

import com.pishi.iweather.data.City
import com.pishi.iweather.data.CurrentWeather
import com.pishi.iweather.data.DayForecast
import com.pishi.iweather.data.HourPoint
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.NowcastStep
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.agedTo
import com.pishi.iweather.util.AlertType
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.HomeCard
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.parseCardOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class NewLogicTest {

    private val offsetSec = 12_600

    private fun millis(iso: String) =
        LocalDateTime.parse(iso).toEpochSecond(ZoneOffset.ofTotalSeconds(offsetSec)) * 1000

    private fun report(todayCode: Int = 0): WeatherReport {
        val hours = (0 until 12).map { i ->
            HourPoint(
                timeIso = "2026-11-17T%02d:00".format(10 + i), hourLabel = "%02d:00".format(10 + i),
                temperature = 10.0 + i, precipProbability = 0, weatherCode = 0, isDay = true,
            )
        }
        fun day(date: String) = DayForecast(
            dateIso = date, weatherCode = todayCode, tempMax = 20.0, tempMin = 10.0,
            sunriseIso = "${date}T06:41", sunsetIso = "${date}T17:00", uvMax = 3.0, precipProbabilityMax = 0,
        )
        return WeatherReport(
            city = City("Tehran", "Iran", "Tehran", 35.69, 51.39),
            current = CurrentWeather(
                temperature = 10.0, feelsLike = 10.0, humidity = 40, isDay = true, weatherCode = 0,
                windSpeed = 5.0, windDirection = 0, pressure = 1013.0, precipitation = 0.0,
                timeIso = "2026-11-17T10:00",
            ),
            hourly = hours,
            daily = listOf(day("2026-11-17"), day("2026-11-18")),
            utcOffsetSec = offsetSec,
            fetchedAtMillis = millis("2026-11-17T10:00"),
            yesterdayTemp = 8.0,
        )
    }

    @Test
    fun agingDropsPastHoursAndMovesCurrent() {
        val aged = report().agedTo(millis("2026-11-17T12:30"))
        assertEquals("2026-11-17T12:00", aged.hourly.first().timeIso)
        assertEquals(12.0, aged.current.temperature, 0.001)
        assertEquals(null, aged.yesterdayTemp)
    }

    @Test
    fun agingIsANoOpForFreshData() {
        val fresh = report()
        assertEquals(fresh, fresh.agedTo(millis("2026-11-17T10:05")))
    }

    @Test
    fun agingDropsPastDays() {
        val aged = report().agedTo(millis("2026-11-18T01:00"))
        assertEquals("2026-11-18", aged.daily.first().dateIso)
    }

    @Test
    fun rainShowersDoNotRaiseASnowAlert() {
        val alerts = Insights.alerts(report(todayCode = 81), AppSettings(lang = Lang.EN))
        assertFalse(alerts.any { it.type == AlertType.SNOW })
        assertTrue(Insights.alerts(report(todayCode = 85), AppSettings(lang = Lang.EN)).any { it.type == AlertType.SNOW })
    }

    @Test
    fun negativePersianTemperatureKeepsItsSignOnTheLeft() {
        assertEquals("\u200E-۳°", Fmt.temp(-3.0, AppSettings(lang = Lang.FA)))
    }

    @Test
    fun nowcastFindsTheChange() {
        val steps = listOf(0.0, 0.0, 0.5, 0.5).mapIndexed { i, mm -> NowcastStep("2026-11-17T10:${i * 15}", mm) }
        assertEquals(false to 30, Derived.nowcastChange(steps))
    }

    @Test
    fun beaufortBoundaries() {
        assertEquals(0, Derived.beaufort(0.0))
        assertEquals(1, Derived.beaufort(1.0))
        assertEquals(12, Derived.beaufort(130.0))
    }

    @Test
    fun cardOrderKeepsSavedOrderAndAppendsNewCards() {
        val order = parseCardOrder("DAILY,SCORE,NOT_A_CARD")
        assertEquals(HomeCard.DAILY, order[0])
        assertEquals(HomeCard.SCORE, order[1])
        assertEquals(HomeCard.entries.size, order.size)
    }

    @Test
    fun offlineCitySearchFoldsArabicLetters() {
        assertEquals("کرمان", IranCities.search("كرمان", fa = true).first().name)
        assertEquals("Tehran", IranCities.search("tehr", fa = false).first().name)
    }
}
