package com.pishi.iweather.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** The user's saved cities (max [MAX]) — plain JSON in the app's private preferences. */
object FavoritesStore {
    private const val PREFS = "iweather"
    private const val KEY = "favorites_json"
    const val MAX = 12

    private const val RECENT_KEY = "recent_json"
    private const val MAX_RECENT = 5

    fun load(context: Context): List<City> = read(context, KEY)

    fun loadRecent(context: Context): List<City> = read(context, RECENT_KEY)

    fun addRecent(context: Context, city: City): List<City> {
        val next = (listOf(city) + loadRecent(context).filterNot { same(it, city) }).take(MAX_RECENT)
        write(context, RECENT_KEY, next)
        return next
    }

    private fun read(context: Context, key: String): List<City> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val lat = o.optDouble("lat", Double.NaN)
                val lon = o.optDouble("lon", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) null
                else City(
                    name = o.optString("name"),
                    country = o.optString("country"),
                    admin1 = o.optString("admin1"),
                    latitude = lat,
                    longitude = lon,
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, cities: List<City>) = write(context, KEY, cities.take(MAX))

    private fun write(context: Context, key: String, cities: List<City>) {
        val arr = JSONArray()
        for (c in cities) {
            arr.put(
                JSONObject()
                    .put("name", c.name).put("country", c.country).put("admin1", c.admin1)
                    .put("lat", c.latitude).put("lon", c.longitude),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, arr.toString()).apply()
    }

    // ---- LOC-06: explicit default city (stored as its canonical cityKey) ----

    private const val DEFAULT_KEY = "default_city_key"

    fun defaultKey(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(DEFAULT_KEY, null)?.takeIf { it.isNotBlank() }

    fun setDefaultKey(context: Context, key: String?) {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (key == null) edit.remove(DEFAULT_KEY) else edit.putString(DEFAULT_KEY, key)
        edit.apply()
    }

    /** Pure: the saved city [key] points at, or null when unset / no longer saved. */
    fun resolveDefault(favorites: List<City>, key: String?): City? =
        key?.let { k -> favorites.firstOrNull { WeatherStore.cityKey(it) == k } }

    /** Pure: deleting the default city clears the default; deleting any other keeps it. */
    fun keyAfterRemoval(currentKey: String?, removed: City): String? =
        if (currentKey != null && currentKey == WeatherStore.cityKey(removed)) null else currentKey

    /** Two cities are "the same place" within ~200 m (AUD-010) — nearby towns stay distinct favorites. */
    fun same(a: City, b: City): Boolean =
        WeatherStore.samePlace(a.latitude, a.longitude, b.latitude, b.longitude)
}
