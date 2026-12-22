package com.pishi.iweather

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.location.LocationManagerCompat
import com.pishi.iweather.system.DeepLink
import com.pishi.iweather.ui.HomeActions
import com.pishi.iweather.ui.HomeScreen
import com.pishi.iweather.ui.IWeatherViewModel
import com.pishi.iweather.ui.theme.IWeatherTheme
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.SettingsStore
import com.pishi.iweather.util.xs
import com.pishi.iweather.widget.WidgetUpdater

class MainActivity : ComponentActivity() {

    private val viewModel: IWeatherViewModel by viewModels { IWeatherViewModel.factory }

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        when {
            granted -> fetchLocation()
            // No rationale after a refusal means the system will not show its prompt again.
            !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ->
                settingsDialog(currentStrings().locDenied, Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null),
                ))
            else -> toast(
                fa = "بدون دسترسی به موقعیت، شهر رو دستی انتخاب کن.",
                en = "Without location access, pick your city manually.",
            )
        }
    }

    private val createBackup = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }

    private val openBackup = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importBackup(uri) }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            // Don't leave the switches "on" when nothing can be delivered.
            viewModel.updateSettings { it.copy(notifEnabled = false, briefEnabled = false, eveningEnabled = false) }
            toast(
                fa = "بدون اجازهٔ اعلان، هشدارها و پیام صبحگاهی نمی‌تونن ارسال بشن.",
                en = "Without notification permission, alerts and the morning brief can't be delivered.",
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars (Android 15 enforces this anyway); the UI pads for the insets itself.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        viewModel.adoptSystemLanguage()
        WidgetUpdater.schedulePeriodic(this)
        // Only on a fresh start: a recreated activity must not replay an old widget or notification tap.
        if (savedInstanceState == null) handleIntent(intent)
        // longVersionCode needs API 28 but minSdk is 26 -> use the compat helper.
        val appVersion = runCatching {
            val info = packageManager.getPackageInfo(packageName, 0)
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("1.5.0")
        setContent {
            val state by viewModel.state.collectAsState()
            // Day/night for AUTO: the current location's own day flag; before the first report
            // lands, fall back to this device's clock (06:00–18:59 counts as day).
            val isDay = state.report?.current?.isDay ?: (java.time.LocalTime.now().hour in 6..18)
            val dark = com.pishi.iweather.ui.theme.themeIsDark(
                state.settings.themeMode, isDay, androidx.compose.foundation.isSystemInDarkTheme(),
            )
            androidx.compose.runtime.SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
            }
            IWeatherTheme(mode = state.settings.themeMode, isDay = isDay) {
                HomeScreen(
                    state = state,
                    onRefresh = { viewModel.refresh() },
                    onSearchToggle = { viewModel.setShowSearch(it) },
                    onQueryChange = { viewModel.onQueryChange(it) },
                    onSelectCity = { viewModel.selectCity(it) },
                    onMyLocation = { requestLocation() },
                    onOpenSettings = { viewModel.openSettings() },
                    onCloseSettings = { viewModel.closeSettings() },
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onChooseLanguage = { viewModel.chooseLanguage(it) },
                    onTestConnection = { viewModel.testConnection() },
                    onClearCache = { viewModel.clearCache() },
                    onClearAllData = { viewModel.clearAllData() },
                    onResetSettings = { viewModel.resetSettings() },
                    onConsumeMessage = { viewModel.consumeMessage() },
                    onNotifToggle = { enabled -> onNotifToggle(enabled) },
                    onBriefToggle = { enabled -> onBriefToggle(enabled) },
                    onToggleFavorite = { viewModel.toggleFavorite() },
                    onToggleFavoriteCity = { viewModel.toggleFavorite(it) },
                    onAddFavorite = { viewModel.addFavorite(it) },
                    onMoveFavorite = { city, up -> viewModel.moveFavorite(city, up) },
                    onRemoveFavorite = { viewModel.removeFavorite(it) },
                    onRefreshFavorites = { viewModel.refreshFavorites() },
                    onSetDefaultCity = { viewModel.setDefaultCity(it) },
                    onConsumeSection = { viewModel.consumeSection() },
                    onEnsurePageReport = { viewModel.ensurePageReport(it) },
                    onDayRollover = { viewModel.onDayRollover() },
                    onCheckUpdate = { viewModel.checkForUpdate(manual = true) },
                    onDownloadUpdate = { viewModel.downloadUpdate() },
                    onInstallUpdate = { viewModel.installUpdate() },
                    onDismissUpdate = { viewModel.dismissUpdate() },
                    actions = HomeActions(
                        onUndoRemove = { viewModel.undoRemove() },
                        onRename = { city, name -> viewModel.renameFavorite(city, name) },
                        onExport = { runCatching { createBackup.launch("iweather-backup.json") } },
                        onImport = { runCatching { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } },
                        onEveningToggle = { enabled -> onEveningToggle(enabled) },
                    ),
                    lastFetchMillis = state.report?.fetchedAtMillis ?: viewModel.lastFetchMillis(),
                    appVersion = appVersion,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread { viewModel.refreshIfStale() }
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }.onSuccess { networkCallback = callback }
    }

    override fun onResume() {
        super.onResume()
        viewModel.adoptSystemLanguage()
        viewModel.refreshIfStale()
        checkMovedLocation()
    }

    /**
     * BHV-11: on resume, compare a recent last-known fix with the shown
     * current-location city; the view model refetches only past ~5 km. No fresh
     * fix is requested and nothing happens without the permission already granted.
     */
    @Suppress("MissingPermission")
    private fun checkMovedLocation() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val lm = getSystemService(LocationManager::class.java) ?: return
        var best: Location? = null
        for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        val fix = best ?: return
        if (System.currentTimeMillis() - fix.time > 10 * 60_000L) return
        viewModel.onResumeLocation(fix.latitude, fix.longitude)
    }

    override fun onStop() {
        networkCallback?.let { callback ->
            runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback) }
        }
        networkCallback = null
        super.onStop()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            DeepLink.ACTION_SEARCH -> {
                viewModel.closeSettings()
                viewModel.setShowSearch(true)
            }
            DeepLink.ACTION_SETTINGS -> viewModel.openSettings()
            else -> {
                // ALR-09: city + section from a notification/widget tap, cold or warm start.
                val city = DeepLink.cityFrom(intent)
                val section = DeepLink.sectionFrom(intent)
                when {
                    city != null -> viewModel.openCity(city, section)
                    section != null -> viewModel.openSection(section)
                }
            }
        }
    }

    private fun currentStrings() = xs(SettingsStore(this).load())

    private fun settingsDialog(message: String, intent: Intent) {
        val x = currentStrings()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setMessage(message)
            .setPositiveButton(x.openSettings) { _, _ -> runCatching { startActivity(intent) } }
            .setNegativeButton(x.cancel, null)
            .show()
    }

    private fun onEveningToggle(enabled: Boolean) {
        ensureNotificationPermission(enabled)
        viewModel.updateSettings { it.copy(eveningEnabled = enabled) }
    }

    private fun ensureNotificationPermission(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun onNotifToggle(enabled: Boolean) {
        ensureNotificationPermission(enabled)
        viewModel.updateSettings { it.copy(notifEnabled = enabled) }
    }

    private fun onBriefToggle(enabled: Boolean) {
        ensureNotificationPermission(enabled)
        viewModel.updateSettings { it.copy(briefEnabled = enabled) }
    }

    private fun toast(fa: String, en: String) {
        val lang = SettingsStore(this).load().lang
        Toast.makeText(this, if (lang == Lang.FA) fa else en, Toast.LENGTH_LONG).show()
    }

    private fun requestLocation() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            fetchLocation()
            return
        }
        val x = currentStrings()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(x.locTitle)
            .setMessage(x.locRationale)
            .setPositiveButton(x.locContinue) { _, _ -> locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
            .setNegativeButton(x.cancel, null)
            .show()
    }

    /**
     * Uses a recent last-known fix when there is one (<= 30 min old); otherwise asks the system for a
     * fresh single fix. A stale last-known location is only the final fallback — the old code used any
     * cached fix, even one from another city.
     */
    @Suppress("MissingPermission")
    private fun fetchLocation() {
        val lm = getSystemService(LocationManager::class.java)
        if (lm == null) {
            notFound()
            return
        }
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            settingsDialog(currentStrings().locOff, Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            return
        }
        var stale: Location? = null
        for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (System.currentTimeMillis() - loc.time <= 30 * 60_000L) {
                viewModel.onMyLocation(loc.latitude, loc.longitude)
                return
            }
            if (stale == null || loc.time > stale.time) stale = loc
        }

        // COARSE is the only location permission the app declares/requests (AUD-004), and
        // it covers the network provider — city-level precision is all a weather app needs.
        val provider = when {
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            if (stale != null) viewModel.onMyLocation(stale.latitude, stale.longitude) else notFound()
            return
        }
        toast(fa = "در حال پیدا کردن موقعیت…", en = "Finding your location…")
        val fallback = stale
        // Watchdog (AUD-017): if the provider never calls back, cancel after 15 s and take
        // the same fallback path as a null fix, so the flow always terminates visibly.
        val cancelSignal = android.os.CancellationSignal()
        var settled = false
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val watchdog = Runnable {
            if (!settled) {
                settled = true
                runCatching { cancelSignal.cancel() }
                if (fallback != null) viewModel.onMyLocation(fallback.latitude, fallback.longitude) else notFound()
            }
        }
        mainHandler.postDelayed(watchdog, 15_000L)
        try {
            LocationManagerCompat.getCurrentLocation(lm, provider, cancelSignal, ContextCompat.getMainExecutor(this)) { loc ->
                if (settled) return@getCurrentLocation
                settled = true
                mainHandler.removeCallbacks(watchdog)
                when {
                    loc != null -> viewModel.onMyLocation(loc.latitude, loc.longitude)
                    fallback != null -> viewModel.onMyLocation(fallback.latitude, fallback.longitude)
                    else -> notFound()
                }
            }
        } catch (e: SecurityException) {
            mainHandler.removeCallbacks(watchdog)
            notFound()
        }
    }

    private fun notFound() = toast(
        fa = "موقعیت فعلی پیدا نشد؛ GPS رو روشن کن و دوباره تلاش کن.",
        en = "Couldn't find your location; turn on GPS and try again.",
    )
}
