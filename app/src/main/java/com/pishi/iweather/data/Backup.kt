package com.pishi.iweather.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Export / import of settings and saved cities as one small JSON document. */
object Backup {
    private const val PREFS = "iweather"
    private const val VERSION = 1

    /** A validated backup document, ready to write (ENG-03: pure, unit-tested). */
    data class ParsedBackup(
        val settings: Map<String, Any>,
        val cities: List<City>,
        /** LOC-06 default-city key, already checked against [cities]; null when unset/stale. */
        val defaultKey: String?,
    )

    /**
     * Pure encoder: only `set_` keys with Boolean/Int/String values travel, so a
     * backup can never smuggle cache or identity state into another install.
     */
    fun encode(settings: Map<String, Any?>, cities: List<City>, defaultKey: String?): String {
        val settingsJson = JSONObject()
        for ((key, value) in settings) {
            if (!key.startsWith("set_")) continue
            when (value) {
                is Boolean, is Int, is String -> settingsJson.put(key, value)
            }
        }
        val citiesJson = JSONArray()
        for (c in cities) {
            citiesJson.put(
                JSONObject().put("name", c.name).put("country", c.country).put("admin1", c.admin1)
                    .put("lat", c.latitude).put("lon", c.longitude),
            )
        }
        val root = JSONObject().put("app", "iWeather").put("version", VERSION)
            .put("settings", settingsJson).put("cities", citiesJson)
        // LOC-06: the explicit default city travels with the backup (additive field).
        defaultKey?.let { root.put("defaultCityKey", it) }
        return root.toString(2)
    }

    /**
     * Pure decoder: validates the whole document before anything is written.
     * Throws when it is not an iWeather backup. Setting values whose type does
     * not match the key's writer are dropped, never coerced.
     */
    fun decode(text: String): ParsedBackup {
        val root = JSONObject(text)
        require(root.optString("app") == "iWeather" && root.optInt("version") == VERSION) { "not an iWeather backup" }
        val settings = root.getJSONObject("settings")
        val cities = root.getJSONArray("cities")
        val parsedCities = (0 until cities.length()).map { i ->
            val o = cities.getJSONObject(i)
            val lat = o.getDouble("lat")
            val lon = o.getDouble("lon")
            require(lat in -90.0..90.0 && lon in -180.0..180.0) { "bad coordinates" }
            City(o.getString("name"), o.optString("country"), o.optString("admin1"), lat, lon)
        }
        val parsedSettings = LinkedHashMap<String, Any>()
        val keys = settings.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!key.startsWith("set_")) continue
            // The expected type follows from the key's current writer; anything else is skipped.
            when (val value = settings.get(key)) {
                is Boolean -> if (key in BOOL_KEYS) parsedSettings[key] = value
                is Int -> if (key in INT_KEYS) parsedSettings[key] = value
                is String -> if (key !in BOOL_KEYS && key !in INT_KEYS) parsedSettings[key] = value
            }
        }
        // Restore the default only when it still points at an imported city.
        val importedKey = root.optString("defaultCityKey").takeIf { it.isNotBlank() }
        return ParsedBackup(
            settings = parsedSettings,
            cities = parsedCities,
            defaultKey = importedKey?.takeIf { FavoritesStore.resolveDefault(parsedCities, it) != null },
        )
    }

    fun export(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return encode(prefs.all, FavoritesStore.load(context), FavoritesStore.defaultKey(context))
    }

    /** Validates the whole document before writing anything. Throws when it is not an iWeather backup. */
    fun import(context: Context, text: String) {
        val parsed = decode(text)
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for ((key, value) in parsed.settings) {
            when (value) {
                is Boolean -> edit.putBoolean(key, value)
                is Int -> edit.putInt(key, value)
                is String -> edit.putString(key, value)
            }
        }
        edit.apply()
        FavoritesStore.save(context, parsed.cities)
        FavoritesStore.setDefaultKey(context, parsed.defaultKey)
    }

    private val BOOL_KEYS = setOf(
        "set_lang_chosen", "set_time24", "set_dynamic_sky", "set_animations", "set_compact",
        "set_health_advice", "set_notif_enabled", "set_quiet_enabled", "set_brief_enabled",
        "set_evening_enabled", "set_reduced_motion", "set_wifi_only",
    )
    private val INT_KEYS = setOf(
        "set_th_high", "set_th_low", "set_th_wind", "set_th_aqi", "set_notif_interval",
        "set_quiet_start", "set_quiet_end", "set_brief_hour", "set_evening_hour", "set_refresh_hours",
    )
}
