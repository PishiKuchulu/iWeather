package com.pishi.iweather

import com.pishi.iweather.data.City
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.ui.SearchNotice
import com.pishi.iweather.ui.searchNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.7.1: localized bundled-city names + honest online-search failure notice. */
class Bugfix171Test {

    @Test
    fun popularCitiesLocalizeToEnglish() {
        val en = POPULAR_IRAN_CITIES.map { IranCities.displayName(it, fa = false) }
        assertEquals(
            listOf("Tehran", "Mashhad", "Isfahan", "Shiraz", "Tabriz", "Rasht", "Karaj", "Ahvaz", "Kish", "Yazd"),
            en,
        )
        // No Persian script leaks into the English UI.
        assertTrue(en.none { name -> name.any { it in '؀'..'ۿ' } })
    }

    @Test
    fun popularCitiesStayPersianInFaUi() {
        assertEquals("تهران", IranCities.displayName(POPULAR_IRAN_CITIES[0], fa = true))
        assertEquals("تهران، ایران", IranCities.displaySubtitle(POPULAR_IRAN_CITIES[0], fa = true))
    }

    @Test
    fun englishSubtitleHasProvinceAndCountry() {
        assertEquals("Tehran, Iran", IranCities.displaySubtitle(POPULAR_IRAN_CITIES[0], fa = false))
        assertEquals("Razavi Khorasan, Iran", IranCities.displaySubtitle(POPULAR_IRAN_CITIES[1], fa = false))
        assertEquals("Hormozgan, Iran", IranCities.displaySubtitle(POPULAR_IRAN_CITIES[8], fa = false))
    }

    @Test
    fun englishStoredNameLocalizesBackToPersian() {
        // Saved while the UI was English (offline search / geocoding), shown in FA UI.
        val tehranEn = City("Tehran", "Iran", "Tehran", 35.69, 51.39)
        assertEquals("تهران", IranCities.displayName(tehranEn, fa = true))
        assertEquals("تهران، ایران", IranCities.displaySubtitle(tehranEn, fa = true))
    }

    @Test
    fun coordsMatchLocalizesVariantName() {
        val variant = City("Tehran Province", "Iran", "", 35.70, 51.40)
        assertEquals("تهران", IranCities.displayName(variant, fa = true))
        assertEquals("Tehran", IranCities.displayName(variant, fa = false))
    }

    @Test
    fun unmatchedCityPassesThroughUnchanged() {
        val paris = City("Paris", "France", "Île-de-France", 48.85, 2.35)
        assertEquals("Paris", IranCities.displayName(paris, fa = true))
        assertEquals("Paris", IranCities.displayName(paris, fa = false))
        assertEquals("Île-de-France، France", IranCities.displaySubtitle(paris, fa = true))
        assertEquals("Île-de-France, France", IranCities.displaySubtitle(paris, fa = false))
        assertFalse(IranCities.hasBundledName(paris))
    }

    @Test
    fun renamedFavoriteKeepsCustomName() {
        val renamed = POPULAR_IRAN_CITIES[0].copy(name = "خونه")
        assertEquals("خونه", IranCities.displayName(renamed, fa = false, keepCustomName = true))
        assertEquals("خونه", IranCities.displayName(renamed, fa = true, keepCustomName = true))
        // Subtitle still localizes (stored province/country are Persian).
        assertEquals("Tehran, Iran", IranCities.displaySubtitle(renamed, fa = false))
        // Without the flag the bundled name wins (popular/search rows).
        assertEquals("Tehran", IranCities.displayName(renamed, fa = false))
    }

    @Test
    fun offlineSearchEnglishCarriesProvince() {
        val hits = IranCities.search("mashhad", fa = false)
        assertEquals(1, hits.size)
        assertEquals("Mashhad", hits[0].name)
        assertEquals("Razavi Khorasan", hits[0].admin1)
        assertEquals("Iran", hits[0].country)
    }

    @Test
    fun searchFailureIsNotReportedAsNotFound() {
        // Online call threw, no results: unavailable, never "city not found".
        assertEquals(SearchNotice.ONLINE_UNAVAILABLE, searchNotice(false, true, 0, 5))
        // Online call threw but offline results exist: still surface the failure.
        assertEquals(SearchNotice.ONLINE_UNAVAILABLE, searchNotice(false, true, 3, 5))
        // Online call completed empty: genuine not-found.
        assertEquals(SearchNotice.NOT_FOUND, searchNotice(false, false, 0, 5))
        // Results present, no failure: no notice.
        assertEquals(SearchNotice.NONE, searchNotice(false, false, 2, 5))
        // While searching: no notice yet, even if a previous query failed.
        assertEquals(SearchNotice.NONE, searchNotice(true, true, 0, 5))
        // Short queries keep their own hint.
        assertEquals(SearchNotice.TYPE_MORE, searchNotice(false, false, 0, 1))
        assertEquals(SearchNotice.NONE, searchNotice(false, false, 0, 0))
    }
}
