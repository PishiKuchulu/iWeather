package com.pishi.iweather

import com.pishi.iweather.data.CacheMeta
import com.pishi.iweather.data.City
import com.pishi.iweather.data.CurrentWeather
import com.pishi.iweather.data.FavoritesStore
import com.pishi.iweather.data.ProviderPayload
import com.pishi.iweather.data.WeatherProvider
import com.pishi.iweather.data.WeatherProviders
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.system.DeepSection
import com.pishi.iweather.system.parseDeepSection
import com.pishi.iweather.util.AlertItem
import com.pishi.iweather.util.AlertType
import com.pishi.iweather.util.Insights
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pack 2 P0 logic: provider boundary (DAT-01), deep-link sections (ALR-09),
 *  default-city rules (LOC-06) and the alert-banner rule (CUR-08). */
class Pack2LogicTest {

    private val tehran = City("Tehran", "Iran", "Tehran", 35.6892, 51.3890)
    private val mashhad = City("Mashhad", "Iran", "Khorasan", 36.2972, 59.6067)

    /** A provider that is not Open-Meteo: proves consumers only need the interface. */
    private class FakeProvider : WeatherProvider {
        override val sourceName: String = "FakeProvider"
        var fetchedFor: City? = null

        override suspend fun fetchPayload(city: City): ProviderPayload {
            fetchedFor = city
            return ProviderPayload(forecastJson = "21.5", airJson = null)
        }

        override fun parseReport(
            city: City,
            payload: ProviderPayload,
            fetchedAtMillis: Long,
            meta: CacheMeta?,
        ): WeatherReport = WeatherReport(
            city = city,
            current = CurrentWeather(
                temperature = payload.forecastJson.toDouble(),
                isDay = true,
                weatherCode = 0,
                timeIso = "2026-12-22T10:00",
            ),
            hourly = emptyList(),
            daily = emptyList(),
            fetchedAtMillis = fetchedAtMillis,
            source = meta?.source ?: sourceName,
        )

        override suspend fun searchCities(query: String, language: String): List<City> = emptyList()
    }

    @Test
    fun fakeProviderFlowsThroughInterface() = runBlocking {
        val provider: WeatherProvider = FakeProvider()
        val report = provider.fetchReport(tehran)
        assertEquals(21.5, report.current.temperature, 0.0)
        // Provenance comes from the provider, not from a hard-coded service name.
        assertEquals("FakeProvider", report.source)
        assertEquals(tehran, (provider as FakeProvider).fetchedFor)
    }

    @Test
    fun defaultProviderIsOpenMeteoBehindInterface() {
        val provider: WeatherProvider = WeatherProviders.default()
        assertEquals("Open-Meteo", provider.sourceName)
        assertEquals(WeatherProviders.DEFAULT_SOURCE, provider.sourceName)
    }

    @Test
    fun deepSectionParsing() {
        assertEquals(DeepSection.ALERTS, parseDeepSection("ALERTS"))
        assertEquals(DeepSection.HOURLY, parseDeepSection("HOURLY"))
        assertEquals(DeepSection.AIR, parseDeepSection("AIR"))
        assertEquals(DeepSection.DAILY, parseDeepSection("DAILY"))
        assertEquals(DeepSection.SUMMARY, parseDeepSection("SUMMARY"))
        assertNull(parseDeepSection(null))
        assertNull(parseDeepSection(""))
        assertNull(parseDeepSection("alerts")) // exact names only; junk opens the city top
        assertNull(parseDeepSection("SETTINGS"))
    }

    @Test
    fun defaultCityResolution() {
        val favs = listOf(tehran, mashhad)
        assertSame(mashhad, FavoritesStore.resolveDefault(favs, WeatherStore.cityKey(mashhad)))
        assertNull(FavoritesStore.resolveDefault(favs, null))
        // A default pointing at a city that is no longer saved resolves to nothing.
        assertNull(FavoritesStore.resolveDefault(listOf(tehran), WeatherStore.cityKey(mashhad)))
    }

    @Test
    fun deletingDefaultClearsItDeletingOtherKeepsIt() {
        val key = WeatherStore.cityKey(tehran)
        assertNull(FavoritesStore.keyAfterRemoval(key, tehran))
        assertEquals(key, FavoritesStore.keyAfterRemoval(key, mashhad))
        assertNull(FavoritesStore.keyAfterRemoval(null, tehran))
    }

    @Test
    fun alertBannerVisibilityRule() {
        assertNull(Insights.bannerAlert(emptyList()))
        val rain = AlertItem(AlertType.RAIN, "☔", "rain")
        val heat = AlertItem(AlertType.HEAT, "🥵", "heat")
        assertSame(rain, Insights.bannerAlert(listOf(rain, heat)))
        assertTrue(Insights.bannerAlert(listOf(heat)) === heat)
    }
}
