package com.pishi.iweather.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.pishi.iweather.util.AlertType
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.xs

/** One channel per alert family so each can be tuned or muted in system settings. */
internal object Channels {
    private const val SEVERE = "iweather_severe"
    private const val RAIN = "iweather_rain"
    private const val AIR = "iweather_air"
    private const val UV = "iweather_uv"
    private const val LEGACY = "iweather_alerts"

    fun idFor(type: AlertType): String = when (type) {
        AlertType.RAIN -> RAIN
        AlertType.AQI, AlertType.DUST -> AIR
        AlertType.UV -> UV
        AlertType.SNOW, AlertType.STORM, AlertType.HEAT, AlertType.COLD, AlertType.WIND -> SEVERE
    }

    fun ensure(context: Context, st: AppSettings) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val x = xs(st)
        nm.createNotificationChannel(NotificationChannel(SEVERE, x.chSevere, NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(RAIN, x.chRain, NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(AIR, x.chAir, NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(UV, x.chUv, NotificationManager.IMPORTANCE_DEFAULT))
        nm.deleteNotificationChannel(LEGACY)
    }
}
