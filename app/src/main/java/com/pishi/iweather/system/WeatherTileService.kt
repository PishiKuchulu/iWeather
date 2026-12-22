package com.pishi.iweather.system

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pishi.iweather.MainActivity
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.SettingsStore

/** Quick Settings tile showing the cached temperature of the app's city. No network here. */
class WeatherTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val city = WeatherStore.savedCity(this) ?: POPULAR_IRAN_CITIES.first()
        val report = WeatherStore.cachedReport(this, city)
        if (report == null) {
            tile.label = "iWeather"
            tile.state = Tile.STATE_INACTIVE
        } else {
            val settings = SettingsStore(this).load()
            tile.label = "${Fmt.temp(report.current.temperature, settings)} ${IranCities.displayName(city, settings.isFa, keepCustomName = true)}"
            tile.state = Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
