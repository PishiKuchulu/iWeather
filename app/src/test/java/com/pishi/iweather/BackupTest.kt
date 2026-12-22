package com.pishi.iweather

import com.pishi.iweather.data.Backup
import com.pishi.iweather.data.City
import com.pishi.iweather.data.WeatherStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** ENG-03: backup export/import round-trip and malformed-input rejection (pure codec). */
class BackupTest {

    private val tehran = City("تهران", "ایران", "تهران", 35.6892, 51.3890)
    private val mashhad = City("مشهد", "ایران", "خراسان رضوی", 36.2972, 59.6067)

    @Test
    fun roundTripPreservesSettingsCitiesAndDefault() {
        val settings = mapOf<String, Any?>(
            "set_lang" to "FA",
            "set_lang_chosen" to true,
            "set_th_high" to 40,
            "set_card_order" to "SCORE,HOURLY,DAILY",
        )
        val text = Backup.encode(settings, listOf(tehran, mashhad), WeatherStore.cityKey(mashhad))
        val parsed = Backup.decode(text)
        assertEquals(listOf(tehran, mashhad), parsed.cities)
        assertEquals(WeatherStore.cityKey(mashhad), parsed.defaultKey)
        assertEquals("FA", parsed.settings["set_lang"])
        assertEquals(true, parsed.settings["set_lang_chosen"])
        assertEquals(40, parsed.settings["set_th_high"])
        assertEquals("SCORE,HOURLY,DAILY", parsed.settings["set_card_order"])
    }

    @Test
    fun encodeDropsNonSettingKeysAndUnsupportedTypes() {
        val text = Backup.encode(
            mapOf(
                "set_lang" to "EN",
                "favorites_json" to "[]",
                "cache_fetched_at" to 123L,
                "set_ratio" to 1.5,
            ),
            emptyList(), null,
        )
        val parsed = Backup.decode(text)
        assertEquals(mapOf<String, Any>("set_lang" to "EN"), parsed.settings)
        assertTrue(parsed.cities.isEmpty())
        assertNull(parsed.defaultKey)
    }

    @Test
    fun decodeDropsTypeMismatchedSettings() {
        // A hand-edited backup: boolean key as string, int key as boolean,
        // string key as int — all dropped, never coerced.
        val text = """
            {"app":"iWeather","version":1,
             "settings":{"set_animations":"yes","set_th_high":true,"set_lang":3,"set_compact":true},
             "cities":[]}
        """.trimIndent()
        val parsed = Backup.decode(text)
        assertEquals(mapOf<String, Any>("set_compact" to true), parsed.settings)
    }

    @Test
    fun staleDefaultKeyIsDropped() {
        val text = Backup.encode(emptyMap(), listOf(tehran), WeatherStore.cityKey(mashhad))
        assertNull(Backup.decode(text).defaultKey)
    }

    @Test
    fun rejectsNonBackupDocuments() {
        assertThrows(Exception::class.java) { Backup.decode("not json at all") }
        assertThrows(Exception::class.java) {
            Backup.decode("""{"app":"OtherApp","version":1,"settings":{},"cities":[]}""")
        }
        assertThrows(Exception::class.java) {
            Backup.decode("""{"app":"iWeather","version":99,"settings":{},"cities":[]}""")
        }
        assertThrows(Exception::class.java) {
            Backup.decode("""{"app":"iWeather","version":1,"cities":[]}""")
        }
        assertThrows(Exception::class.java) {
            Backup.decode("""{"app":"iWeather","version":1,"settings":{}}""")
        }
    }

    @Test
    fun rejectsOutOfRangeCoordinates() {
        assertThrows(Exception::class.java) {
            Backup.decode(
                """{"app":"iWeather","version":1,"settings":{},
                    "cities":[{"name":"X","lat":91.0,"lon":0.0}]}""",
            )
        }
        assertThrows(Exception::class.java) {
            Backup.decode(
                """{"app":"iWeather","version":1,"settings":{},
                    "cities":[{"name":"X","lat":0.0,"lon":-181.0}]}""",
            )
        }
        assertThrows(Exception::class.java) {
            Backup.decode(
                """{"app":"iWeather","version":1,"settings":{},
                    "cities":[{"name":"X","lon":10.0}]}""",
            )
        }
    }
}
