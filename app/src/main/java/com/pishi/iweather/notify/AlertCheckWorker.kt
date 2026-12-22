package com.pishi.iweather.notify

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pishi.iweather.R
import com.pishi.iweather.data.City
import com.pishi.iweather.system.DeepLink
import com.pishi.iweather.system.DeepSection
import com.pishi.iweather.util.AlertItem
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.xs
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.WeatherProvider
import com.pishi.iweather.data.WeatherProviders
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.SettingsStore
import java.time.LocalDate
import java.time.LocalTime

/**
 * Periodic background check: fetches fresh weather for the saved city and posts
 * notifications for newly-appearing alerts of the user-enabled types only.
 * Honest limits: WorkManager timing is approximate (OS-controlled), quiet hours
 * are respected, and each alert type notifies at most once per day per city.
 */
class AlertCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val settings = SettingsStore(ctx).load()
        if (!settings.notifEnabled) return Result.success()
        if (settings.quietEnabled && inQuietHours(settings.quietStart, settings.quietEnd)) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val city = WeatherStore.savedCity(ctx) ?: POPULAR_IRAN_CITIES.first()
        val api: WeatherProvider = WeatherProviders.default()
        val raw = try {
            api.fetchPayload(city)
        } catch (e: Exception) {
            return Result.retry()
        }
        val fetchedAt = System.currentTimeMillis()
        val report = try {
            api.parseReport(city, raw, fetchedAt)
        } catch (e: Exception) {
            return Result.failure()
        }
        WeatherStore.saveCache(ctx, city, raw, fetchedAt, api)

        val fresh = Insights.alerts(report, settings)
            .filter { it.type in settings.notifTypes }
        if (fresh.isEmpty()) return Result.success()

        val prefs = ctx.getSharedPreferences("iweather_alerts_seen", Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        val seen = prefs.getStringSet("seen", emptySet()) ?: emptySet()
        val newSeen = seen.toMutableSet()
        var posted = 0
        for (alert in fresh) {
            if (posted >= 3) break
            // Identity from coordinates, not the display name (AUD-006): a renamed city
            // keeps its dedupe, and two same-named cities never share one.
            val key = "$today|${WeatherStore.cityKey(city)}|${alert.type.name}"
            if (key in seen) continue
            post(ctx, city, alert, alertNotificationId(key), settings)
            newSeen += key
            posted++
        }
        // Keep the seen-set bounded: drop keys older than today.
        val pruned = newSeen.filter { it.startsWith(today) }.toSet()
        prefs.edit().putStringSet("seen", pruned).apply()
        return Result.success()
    }

    private fun inQuietHours(start: Int, end: Int): Boolean {
        val h = LocalTime.now().hour
        return if (start <= end) h in start until end else h >= start || h < end
    }

    private fun post(context: Context, city: City, alert: AlertItem, id: Int, settings: AppSettings) {
        Channels.ensure(context, settings)
        val notification = NotificationCompat.Builder(context, Channels.idFor(alert.type))
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle("${alert.emoji} ${IranCities.displayName(city, settings.isFa, keepCustomName = true)}")
            .setContentText(alert.text)
            .setSubText(xs(settings).appEstimate)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setContentIntent(DeepLink.pendingIntent(context, city, "alert-$id", id, DeepSection.ALERTS))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between check and post; nothing to do.
        }
    }
}
