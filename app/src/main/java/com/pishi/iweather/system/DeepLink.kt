package com.pishi.iweather.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.pishi.iweather.MainActivity
import com.pishi.iweather.data.City

/**
 * ALR-09: the home-screen section a notification tap should land on, so the tap
 * opens the right city AND the right section (alerts / hourly / air / daily / summary).
 */
enum class DeepSection { ALERTS, HOURLY, AIR, DAILY, SUMMARY }

/** Pure parse of the section extra; anything unknown is ignored (opens the city top). */
fun parseDeepSection(name: String?): DeepSection? =
    name?.let { n -> DeepSection.entries.firstOrNull { it.name == n } }

/** Intents that open the app on a given city (widgets, notifications, shortcuts). */
object DeepLink {
    const val ACTION_SEARCH = "com.pishi.iweather.action.SEARCH"
    const val ACTION_SETTINGS = "com.pishi.iweather.action.SETTINGS"
    private const val NAME = "iw_city_name"
    private const val COUNTRY = "iw_city_country"
    private const val ADMIN = "iw_city_admin"
    private const val LAT = "iw_city_lat"
    private const val LON = "iw_city_lon"
    private const val SECTION = "iw_section"

    /** [slot] keeps PendingIntents of different widgets / notifications from overwriting each other. */
    fun pendingIntent(
        context: Context,
        city: City?,
        slot: String,
        requestCode: Int,
        section: DeepSection? = null,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.parse("iweather://open/" + Uri.encode(slot)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (city != null) {
            intent.putExtra(NAME, city.name)
                .putExtra(COUNTRY, city.country)
                .putExtra(ADMIN, city.admin1)
                .putExtra(LAT, city.latitude)
                .putExtra(LON, city.longitude)
        }
        if (section != null) intent.putExtra(SECTION, section.name)
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The activity is exported, so extras are validated before use. */
    fun cityFrom(intent: Intent?): City? {
        val name = intent?.getStringExtra(NAME)?.take(80)?.takeIf { it.isNotBlank() } ?: return null
        val lat = intent.getDoubleExtra(LAT, Double.NaN)
        val lon = intent.getDoubleExtra(LON, Double.NaN)
        if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return City(
            name = name,
            country = intent.getStringExtra(COUNTRY).orEmpty().take(80),
            admin1 = intent.getStringExtra(ADMIN).orEmpty().take(80),
            latitude = lat,
            longitude = lon,
        )
    }

    /** The section the tap asked for, validated like the city extras. */
    fun sectionFrom(intent: Intent?): DeepSection? =
        parseDeepSection(intent?.getStringExtra(SECTION)?.take(16))
}
