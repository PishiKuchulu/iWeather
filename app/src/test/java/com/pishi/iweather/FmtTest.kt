package com.pishi.iweather

import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.PrecipUnit
import com.pishi.iweather.util.PressureUnit
import com.pishi.iweather.util.TempUnit
import com.pishi.iweather.util.VisUnit
import com.pishi.iweather.util.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/** AUD-001/R4: golden-value formatting table in both languages. */
class FmtTest {

    private val en = AppSettings(lang = Lang.EN)
    private val fa = AppSettings(lang = Lang.FA)

    @Test
    fun numbers() {
        assertEquals("42", Fmt.num(42, Lang.EN))
        assertEquals("۴۲", Fmt.num(42, Lang.FA))
        assertEquals("—", Fmt.num(null, Lang.EN))
        assertEquals("35%", Fmt.percent(35, Lang.EN))
        assertEquals("۳۵٪", Fmt.percent(35, Lang.FA))
    }

    @Test
    fun temperatures() {
        assertEquals("20°C", Fmt.temp(20.0, en))
        assertEquals("۲۰°", Fmt.temp(20.0, fa))
        assertEquals("-3°C", Fmt.temp(-3.4, en))
    }

    @Test
    fun windConversions() {
        assertEquals("36 km/h", Fmt.wind(36.0, en))
        assertEquals("10 m/s", Fmt.wind(36.0, en.copy(windUnit = WindUnit.MS)))
        assertEquals("22 mph", Fmt.wind(36.0, en.copy(windUnit = WindUnit.MPH)))
    }

    @Test
    fun pressureConversions() {
        assertEquals("1013 hPa", Fmt.pressure(1013.0, en))
        assertEquals("760 mmHg", Fmt.pressure(1013.0, en.copy(pressureUnit = PressureUnit.MMHG)))
    }

    @Test
    fun visibility() {
        assertEquals("500 m", Fmt.visibility(500.0, en))
        assertEquals("10 km", Fmt.visibility(10_000.0, en))
        assertEquals("—", Fmt.visibility(0.0, en))
    }

    @Test
    fun clocks() {
        assertEquals("06:41", Fmt.clock("06:41", en))
        assertEquals("6:41 AM", Fmt.clock("06:41", en.copy(time24 = false)))
        assertEquals("1:05 PM", Fmt.clock("13:05", en.copy(time24 = false)))
        assertEquals("12:00 AM", Fmt.clock(0, en.copy(time24 = false)))
        assertEquals("12:00 PM", Fmt.clock(12 * 60, en.copy(time24 = false)))
        // Persian digits + ق.ظ/ب.ظ in 12-hour mode.
        assertEquals("۶:۴۱ ق.ظ", Fmt.clock("06:41", fa.copy(time24 = false)))
        assertEquals("۱:۰۵ ب.ظ", Fmt.clock("13:05", fa.copy(time24 = false)))
        assertEquals("۲۳:۵۹", Fmt.clock(23 * 60 + 59, fa))
    }

    // ENG-03: the remaining unit conversions, golden values.
    @Test
    fun fahrenheitAndDelta() {
        val f = en.copy(tempUnit = TempUnit.F)
        assertEquals("32°F", Fmt.temp(0.0, f))
        assertEquals("212°F", Fmt.temp(100.0, f))
        assertEquals("-40°F", Fmt.temp(-40.0, f))
        assertEquals("9°", Fmt.tempDelta(5.0, f))
        assertEquals("5°", Fmt.tempDelta(5.0, en))
    }

    @Test
    fun windKnotsAndPressureVariants() {
        assertEquals("19 kn", Fmt.wind(36.0, en.copy(windUnit = WindUnit.KN)))
        assertEquals("1013 mbar", Fmt.pressure(1013.0, en.copy(pressureUnit = PressureUnit.MBAR)))
        assertEquals("29.91 inHg", Fmt.pressure(1013.0, en.copy(pressureUnit = PressureUnit.INHG)))
    }

    @Test
    fun precipConversions() {
        assertEquals("2.5 mm", Fmt.precip(2.54, en))
        assertEquals("0.1 in", Fmt.precip(2.54, en.copy(precipUnit = PrecipUnit.IN)))
        assertEquals("1.0 in", Fmt.precip(25.4, en.copy(precipUnit = PrecipUnit.IN)))
        assertEquals("0 mm", Fmt.precip(0.0, en))
    }

    @Test
    fun visibilityMilesAndYards() {
        val mi = en.copy(visUnit = VisUnit.MI)
        assertEquals("6.2 mi", Fmt.visibility(10_000.0, mi))
        assertEquals("109 yd", Fmt.visibility(100.0, mi))
        assertEquals("۵۰۰ متر", Fmt.visibility(500.0, fa))
        assertEquals("۱۰ کیلومتر", Fmt.visibility(10_000.0, fa))
    }

    @Test
    fun durations() {
        assertEquals("1h 30m", Fmt.duration(5_400, en))
        assertEquals("2h", Fmt.duration(7_200, en))
        assertEquals("45m", Fmt.duration(2_700, en))
        assertEquals("۱ ساعت و ۳۰ دقیقه", Fmt.duration(5_400, fa))
        assertEquals("۴۵ دقیقه", Fmt.duration(2_700, fa))
    }

    @Test
    fun missingValuesAreUnavailableNeverZero() {
        assertEquals("—", Fmt.temp(null, en))
        assertEquals("—", Fmt.wind(null, en))
        assertEquals("—", Fmt.pressure(null, en))
        assertEquals("—", Fmt.precip(null, en))
        assertEquals("—", Fmt.visibility(null, en))
        assertEquals("—", Fmt.percent(null as Int?, Lang.EN))
        assertEquals("—", Fmt.duration(null, en))
    }
}
