package com.pishi.iweather

import com.pishi.iweather.util.Jalali
import com.pishi.iweather.util.JalaliCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

/** AUD-001/R2: the audit-verified Gregorian→Jalali pairs, including leap boundaries. */
class PersianCalendarTest {

    private fun check(gy: Int, gm: Int, gd: Int, jy: Int, jm: Int, jd: Int) {
        assertEquals("$gy-$gm-$gd", Jalali(jy, jm, jd), JalaliCalendar.fromGregorian(gy, gm, gd))
    }

    @Test
    fun knownDates() {
        check(2024, 3, 20, 1403, 1, 1)   // Nowruz 1403 (anchor)
        check(2025, 3, 21, 1404, 1, 1)   // Nowruz 1404
        check(2025, 3, 20, 1403, 12, 30) // last day of leap year 1403
        check(2024, 2, 29, 1402, 12, 10) // Gregorian leap day
        check(2000, 3, 20, 1379, 1, 1)
        check(2021, 3, 21, 1400, 1, 1)
        check(2026, 11, 17, 1405, 8, 26)
    }

    @Test
    fun monthNames() {
        assertEquals("فروردین", Jalali(1403, 1, 1).monthName)
        assertEquals("اسفند", Jalali(1403, 12, 30).monthName)
    }

    // ENG-03: leap-year and month-boundary edges.
    @Test
    fun leapYearTable() {
        // 33-year cycle remainders 1,5,9,13,17,22,26,30 are leap.
        assertEquals(true, JalaliCalendar.isLeapJalali(1403))  // remainder 17
        assertEquals(false, JalaliCalendar.isLeapJalali(1404)) // remainder 18
        assertEquals(false, JalaliCalendar.isLeapJalali(1407)) // remainder 21
        assertEquals(true, JalaliCalendar.isLeapJalali(1408))  // remainder 22
        assertEquals(true, JalaliCalendar.isLeapJalali(1399))  // remainder 13
        assertEquals(false, JalaliCalendar.isLeapJalali(1400))
    }

    @Test
    fun esfandLengthFollowsLeap() {
        check(2025, 3, 20, 1403, 12, 30) // leap 1403: Esfand has 30 days
        check(2025, 3, 21, 1404, 1, 1)
        check(2026, 3, 20, 1404, 12, 29) // common 1404: Esfand ends on the 29th
        check(2026, 3, 21, 1405, 1, 1)
        check(2029, 3, 19, 1407, 12, 29) // common 1407 ends the day before Nowruz 1408
        check(2029, 3, 20, 1408, 1, 1)
        check(2030, 3, 20, 1408, 12, 30) // leap 1408
        check(2030, 3, 21, 1409, 1, 1)
    }

    @Test
    fun monthBoundaries() {
        // First six months have 31 days, next five 30.
        check(2024, 4, 19, 1403, 1, 31)  // last day of Farvardin
        check(2024, 4, 20, 1403, 2, 1)   // Ordibehesht 1
        check(2024, 9, 21, 1403, 6, 31)  // last day of Shahrivar
        check(2024, 9, 22, 1403, 7, 1)   // Mehr 1 (30-day months begin)
        check(2024, 10, 21, 1403, 7, 30) // last day of Mehr
        check(2024, 10, 22, 1403, 8, 1)  // Aban 1
        check(2024, 12, 31, 1403, 10, 11) // Gregorian year boundary mid-Jalali-month
        check(2025, 1, 1, 1403, 10, 12)
    }

    @Test
    fun beforeAnchorAndFarDates() {
        check(1979, 3, 21, 1358, 1, 1)
        check(2023, 3, 21, 1402, 1, 1)
        check(2023, 3, 20, 1401, 12, 29) // 1401 common
        check(2050, 3, 21, 1429, 1, 1)
    }
}
