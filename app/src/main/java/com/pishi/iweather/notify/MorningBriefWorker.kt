package com.pishi.iweather.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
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
import com.pishi.iweather.util.xs
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.WeatherProvider
import com.pishi.iweather.data.WeatherProviders
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.SettingsStore
import com.pishi.iweather.util.strings

/**
 * Daily "morning brief": one notification at the user's chosen hour with today's conditions,
 * what to wear and the rain window — built from the same on-device rules as the app, no AI call.
 * WorkManager timing is approximate (the OS may shift it by minutes under Doze / battery saver).
 */
class MorningBriefWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val st = SettingsStore(ctx).load()
        // The same worker sends the morning brief (today) and the evening brief (tomorrow).
        val evening = inputData.getBoolean(KEY_EVENING, false)
        if (if (evening) !st.eveningEnabled else !st.briefEnabled) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val city = WeatherStore.savedCity(ctx) ?: POPULAR_IRAN_CITIES.first()
        val api: WeatherProvider = WeatherProviders.default()
        val report = try {
            val raw = api.fetchPayload(city)
            val now = System.currentTimeMillis()
            api.parseReport(city, raw, now).also { WeatherStore.saveCache(ctx, city, raw, now, api) }
        } catch (e: Exception) {
            WeatherStore.cachedReport(ctx, city, api) ?: return Result.retry()
        }

        val s = strings(st)
        if (evening) {
            val tomorrow = report.daily.getOrNull(1) ?: return Result.success()
            val emoji = wmoInfo(tomorrow.weatherCode).emoji
            post(
                ctx, city, s.chBrief,
                "$emoji ${xs(st).tomorrowTitle(IranCities.displayName(city, st.isFa, keepCustomName = true))}",
                Insights.daySummary(tomorrow, st),
                EVENING_ID,
                DeepSection.DAILY,
            )
            return Result.success()
        }
        val cur = report.current
        val info = wmoInfo(cur.weatherCode, cur.isDay)
        val label = if (st.isFa) info.labelFa else info.labelEn
        val today = report.daily.firstOrNull()

        val title = "${info.emoji} ${IranCities.displayName(city, st.isFa, keepCustomName = true)} · ${Fmt.temp(cur.temperature, st)}"
        val lines = ArrayList<String>()
        lines += buildString {
            append(label)
            cur.feelsLike?.let { append(" · ").append(s.feelsLike).append(' ').append(Fmt.temp(it, st)) }
            if (today != null) append(" · ").append(Fmt.temp(today.tempMin, st)).append(" / ").append(Fmt.temp(today.tempMax, st))
        }
        val clothing = Insights.clothing(report, st)
        lines += "${clothing.emoji} ${clothing.text}"
        Insights.rainWindow(report, st)?.let { lines += "${it.emoji} ${it.text}" }
        val body = lines.joinToString("\n")

        post(ctx, city, s.chBrief, title, body, NOTIFICATION_ID, DeepSection.SUMMARY)
        return Result.success()
    }

    private fun post(
        context: Context, city: City, channelName: String, title: String, body: String,
        id: Int, section: DeepSection,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, channelName, NotificationManager.IMPORTANCE_DEFAULT))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_weather)
            .setContentTitle(title)
            .setContentText(body.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(DeepLink.pendingIntent(context, city, "brief-$id", id, section))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the post; nothing to do.
        }
    }

    companion object {
        const val CHANNEL_ID = "iweather_brief"
        const val KEY_EVENING = "evening"
        private const val NOTIFICATION_ID = 7001
        private const val EVENING_ID = 7002
    }
}
