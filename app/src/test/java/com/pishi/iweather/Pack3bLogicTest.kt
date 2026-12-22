package com.pishi.iweather

import com.pishi.iweather.ui.SceneKind
import com.pishi.iweather.ui.Scrim
import com.pishi.iweather.ui.WidthClass
import com.pishi.iweather.ui.contentMaxWidthDp
import com.pishi.iweather.ui.gridColumnsFor
import com.pishi.iweather.ui.heroMaxWidthDp
import com.pishi.iweather.ui.widthClassFor
import com.pishi.iweather.util.AppLocale
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.CalendarKind
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.DigitKind
import com.pishi.iweather.util.Digits
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Lang
import com.pishi.iweather.widget.WidgetDataState
import com.pishi.iweather.widget.WidgetLayoutKind
import com.pishi.iweather.widget.WidgetSize
import com.pishi.iweather.widget.widgetAgeText
import com.pishi.iweather.widget.widgetDataState
import com.pishi.iweather.widget.widgetLayoutFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Pack 3b pure logic: WDG-05/07, SET-03/04, DSG-02/06. */
class Pack3bLogicTest {

    // ---- WDG-05 responsive widget layout ----

    @Test
    fun widgetLayoutFollowsRealSize() {
        // Placed sizes render their own layout.
        assertEquals(WidgetLayoutKind.SMALL, widgetLayoutFor(WidgetSize.SMALL, 110, 110))
        assertEquals(WidgetLayoutKind.MEDIUM, widgetLayoutFor(WidgetSize.MEDIUM, 250, 110))
        assertEquals(WidgetLayoutKind.LARGE_TALL, widgetLayoutFor(WidgetSize.LARGE, 250, 250))
        // Resized instances reflow instead of stretching.
        assertEquals(WidgetLayoutKind.MEDIUM, widgetLayoutFor(WidgetSize.SMALL, 250, 110))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(WidgetSize.MEDIUM, 250, 170))
        assertEquals(WidgetLayoutKind.SMALL, widgetLayoutFor(WidgetSize.LARGE, 140, 110))
        assertEquals(WidgetLayoutKind.MEDIUM, widgetLayoutFor(WidgetSize.LARGE, 200, 110))
    }

    @Test
    fun widgetLayoutUnknownSizeFallsBackToProvider() {
        assertEquals(WidgetLayoutKind.SMALL, widgetLayoutFor(WidgetSize.SMALL, 0, 0))
        assertEquals(WidgetLayoutKind.MEDIUM, widgetLayoutFor(WidgetSize.MEDIUM, 0, 110))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(WidgetSize.LARGE, 250, 0))
    }

    // ---- WDG-07 widget data state ----

    @Test
    fun widgetDataStateThresholds() {
        val now = 1_000_000_000L
        assertEquals(WidgetDataState.NO_DATA, widgetDataState(false, now, now))
        assertEquals(WidgetDataState.FRESH, widgetDataState(true, now - 10 * 60_000L, now))
        assertEquals(WidgetDataState.STALE, widgetDataState(true, now - 60 * 60_000L, now))
        assertEquals(WidgetDataState.OLD, widgetDataState(true, now - 7 * 60 * 60_000L, now))
    }

    @Test
    fun widgetAgeTextUnitsAndDigits() {
        val fa = AppSettings(lang = Lang.FA, digits = DigitKind.PERSIAN)
        val latin = AppSettings(lang = Lang.FA, digits = DigitKind.LATIN)
        assertEquals("۴۵m", widgetAgeText(45 * 60_000L, fa))
        assertEquals("3h", widgetAgeText(3 * 60 * 60_000L, latin))
        assertEquals("۲d", widgetAgeText(50 * 60 * 60_000L, fa))
    }

    // ---- SET-03 per-app language mapping ----

    @Test
    fun appLocaleTagMapping() {
        assertEquals("fa", AppLocale.tagFor(Lang.FA))
        assertEquals("en", AppLocale.tagFor(Lang.EN))
        assertEquals(Lang.FA, AppLocale.langForTag("fa"))
        assertEquals(Lang.FA, AppLocale.langForTag("fa-IR"))
        assertEquals(Lang.EN, AppLocale.langForTag("en-US"))
        assertEquals(null, AppLocale.langForTag("de"))
        assertEquals(null, AppLocale.langForTag(""))
        assertEquals(null, AppLocale.langForTag(null))
    }

    // ---- SET-04 digits + calendar ----

    @Test
    fun digitsFollowSettingNotLanguage() {
        val faLatin = AppSettings(lang = Lang.FA, digits = DigitKind.LATIN)
        val enPersian = AppSettings(lang = Lang.EN, digits = DigitKind.PERSIAN)
        assertEquals("12", Fmt.num(12, faLatin))
        assertEquals("۱۲", Fmt.num(12, enPersian))
        assertEquals("50%", Fmt.percent(50, faLatin))
        assertEquals("۵۰٪", Fmt.percent(50, enPersian))
        assertEquals("—", Fmt.percent(null, faLatin))
    }

    @Test
    fun digitsApplyBothWays() {
        assertEquals("48 ساعت", Digits.apply("۴۸ ساعت", DigitKind.LATIN))
        assertEquals("۴۸ ساعت", Digits.apply("48 ساعت", DigitKind.PERSIAN))
        assertEquals("Next 24 h", Digits.apply("Next 24 h", DigitKind.LATIN))
    }

    @Test
    fun dualDateRespectsPrimaryCalendar() {
        val dt = LocalDateTime.of(2025, 11, 15, 14, 30) // 24 Aban 1404, Saturday
        val jalaliFirst = AppSettings(
            lang = Lang.FA, calendar = CalendarKind.JALALI, digits = DigitKind.PERSIAN,
        )
        val gregorianFirst = AppSettings(
            lang = Lang.FA, calendar = CalendarKind.GREGORIAN, digits = DigitKind.LATIN,
        )
        val a = Dates.dual(dt, jalaliFirst, "۱۴:۳۰")
        assertTrue(a, a.startsWith("شنبه ۲۴ آبان ۱۴۰۴"))
        assertTrue(a, a.contains("November 15, 2025") || a.contains("November ۱۵"))
        val b = Dates.dual(dt, gregorianFirst, "14:30")
        assertTrue(b, b.startsWith("Saturday, November 15, 2025"))
        assertTrue(b, b.contains("24 آبان 1404"))
    }

    @Test
    fun shortDateRespectsCalendarAndDigits() {
        val date = LocalDate.of(2025, 11, 15)
        assertEquals(
            "۲۴ آبان",
            Dates.short(date, AppSettings(calendar = CalendarKind.JALALI, digits = DigitKind.PERSIAN)),
        )
        assertEquals(
            "Nov 15",
            Dates.short(date, AppSettings(calendar = CalendarKind.GREGORIAN, digits = DigitKind.LATIN)),
        )
        assertEquals(
            "Nov ۱۵",
            Dates.short(date, AppSettings(calendar = CalendarKind.GREGORIAN, digits = DigitKind.PERSIAN)),
        )
    }

    // ---- DSG-02 adaptive scrim ----

    @Test
    fun scrimAlphaFloorCapAndMonotonic() {
        assertEquals(Scrim.FLOOR_ALPHA, Scrim.scrimAlpha(0f), 0.0001f)
        assertEquals(Scrim.CAP_ALPHA, Scrim.scrimAlpha(1f), 0.0001f)
        assertEquals(Scrim.FLOOR_ALPHA, Scrim.scrimAlpha(-1f), 0.0001f)
        assertEquals(Scrim.CAP_ALPHA, Scrim.scrimAlpha(2f), 0.0001f)
        var prev = 0f
        for (step in 0..20) {
            val alpha = Scrim.scrimAlpha(step / 20f)
            assertTrue("alpha $alpha below floor", alpha >= Scrim.FLOOR_ALPHA)
            assertTrue("alpha $alpha above cap", alpha <= Scrim.CAP_ALPHA)
            assertTrue("not monotonic at $step", alpha >= prev)
            prev = alpha
        }
    }

    @Test
    fun scrimBrightDayStrongerThanDarkNight() {
        val hotDay = Scrim.alphaFor(SceneKind.HOT, night = false)
        val stormNight = Scrim.alphaFor(SceneKind.THUNDERSTORM, night = true)
        assertTrue(hotDay > stormNight)
        assertTrue(stormNight >= Scrim.FLOOR_ALPHA)
        for (scene in SceneKind.entries) {
            assertTrue(Scrim.alphaFor(scene, night = false) >= Scrim.alphaFor(scene, night = true))
        }
    }

    // ---- DSG-06 adaptive layout decisions ----

    @Test
    fun widthClassesAndColumns() {
        assertEquals(WidthClass.COMPACT, widthClassFor(360))
        assertEquals(WidthClass.COMPACT, widthClassFor(599))
        assertEquals(WidthClass.MEDIUM, widthClassFor(600))
        assertEquals(WidthClass.MEDIUM, widthClassFor(839))
        assertEquals(WidthClass.EXPANDED, widthClassFor(840))
        assertEquals(1, gridColumnsFor(WidthClass.COMPACT))
        assertEquals(1, gridColumnsFor(WidthClass.MEDIUM))
        assertEquals(2, gridColumnsFor(WidthClass.EXPANDED))
        assertTrue(contentMaxWidthDp(WidthClass.EXPANDED) > contentMaxWidthDp(WidthClass.MEDIUM))
        assertTrue(contentMaxWidthDp(WidthClass.MEDIUM) > contentMaxWidthDp(WidthClass.COMPACT))
    }

    @Test
    fun heroMeasureCapsOnShortLandscape() {
        // Phone portrait: full measure.
        assertEquals(640, heroMaxWidthDp(360, 800).coerceAtMost(640))
        // Landscape phone: height term caps the hero below the class measure.
        assertTrue(heroMaxWidthDp(800, 360) < 720)
        assertEquals((360 * 1.35f).toInt(), heroMaxWidthDp(800, 360))
        // Tablet: capped at 720 even though content may go to 1100.
        assertEquals(720, heroMaxWidthDp(1280, 800))
    }
}
