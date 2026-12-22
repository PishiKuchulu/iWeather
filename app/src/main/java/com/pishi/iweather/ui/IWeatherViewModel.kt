package com.pishi.iweather.ui

import android.app.Application
import android.location.Geocoder
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pishi.iweather.data.Backup
import com.pishi.iweather.data.anchoredNowMillis
import com.pishi.iweather.data.needsDayRollover
import com.pishi.iweather.data.needsRefresh
import com.pishi.iweather.data.providerNowEpochMillis
import com.pishi.iweather.data.shouldRefetchForMove
import com.pishi.iweather.data.City
import com.pishi.iweather.data.FavoritesStore
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.WeatherProvider
import com.pishi.iweather.data.WeatherProviders
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.data.agedTo
import com.pishi.iweather.notify.AlertScheduler
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AppScreen { HOME, SETTINGS }
enum class TestState { IDLE, TESTING, OK, FAIL }

/** Cached snapshot of a saved city, shown on the "Cities" sheet (temperature + condition). */
data class FavInfo(val temperature: Double, val weatherCode: Int, val isDay: Boolean)

/** Single-sourced with the cache/notification identity (WeatherStore.cityKey). */
fun favKey(city: City): String = WeatherStore.cityKey(city)

data class IWeatherUiState(
    val loading: Boolean = true,
    val report: WeatherReport? = null,
    val hasError: Boolean = false,
    /** True when the shown report comes from the on-device cache (offline/stale). */
    val stale: Boolean = false,
    val showSearch: Boolean = false,
    val query: String = "",
    val searchResults: List<City> = emptyList(),
    val searching: Boolean = false,
    /** Online geocoding threw (network/HTTP) — distinct from "no matches". Offline results may still show. */
    val searchOnlineFailed: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val screen: AppScreen = AppScreen.HOME,
    val testState: TestState = TestState.IDLE,
    val favorites: List<City> = emptyList(),
    val favInfo: Map<String, FavInfo> = emptyMap(),
    /** One-shot transient message key for snackbars: cache_cleared | data_cleared | reset_done | fav_added | fav_removed | fav_limit | fav_exists | upd_uptodate | upd_error | upd_signer. */
    val message: String? = null,
    /** In-app updater state (GitHub Releases chain, Anvex-style). */
    val update: UpdateUi = UpdateUi.Idle,
    /** A fetch is running while a report is already on screen (pull-to-refresh spinner). */
    val refreshing: Boolean = false,
    val recent: List<City> = emptyList(),
    /** LOC-06: canonical key of the explicit default city, or null when none is set. */
    val defaultKey: String? = null,
    /** ALR-09: home section a notification/widget tap asked to open; consumed once scrolled. */
    val pendingSection: com.pishi.iweather.system.DeepSection? = null,
    /** City the pending section belongs to; the scroll waits for that city's report. */
    val pendingSectionCity: City? = null,
    /**
     * BHV-01: true until the user has a city (saved, default, picked or located).
     * First launch shows the choice screen instead of an invented default city.
     */
    val firstRun: Boolean = false,
    /** CUR-12: last known report per pager page, keyed by WeatherStore.cityKey. */
    val reports: Map<String, WeatherReport> = emptyMap(),
    /** DSG-08: pager pages with no cached report — explicit no-data state, not an endless skeleton. */
    val pageMisses: Set<String> = emptySet(),
    /** CUR-12: the city the pager is heading to (set before its fetch lands). */
    val targetCity: City? = null,
    /** BHV-11: the shown city is the device's current-location city. */
    val currentIsMyLocation: Boolean = false,
    /**
     * BHV-09: provider-time anchor for the city clock. [anchorEpochMillis] is the
     * provider's own current timestamp at fetch; [anchorElapsedMillis] the
     * monotonic clock at the same moment. Null until the first fetch this session.
     */
    val anchorEpochMillis: Long? = null,
    val anchorElapsedMillis: Long = 0L,
)

/** Updater UI state machine: silent auto-check on launch, explicit flow once an update exists. */
sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val info: com.pishi.iweather.data.UpdateManager.UpdateInfo) : UpdateUi
    data class Downloading(val info: com.pishi.iweather.data.UpdateManager.UpdateInfo, val percent: Int) : UpdateUi
    data class Ready(val info: com.pishi.iweather.data.UpdateManager.UpdateInfo, val apkPath: String) : UpdateUi
}

class IWeatherViewModel(
    app: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(app) {
    private val api: WeatherProvider = WeatherProviders.default()
    private val settingsStore = SettingsStore(app)
    private val _state = MutableStateFlow(
        IWeatherUiState(
            settings = settingsStore.load(),
            favorites = FavoritesStore.load(app),
            recent = FavoritesStore.loadRecent(app),
            defaultKey = FavoritesStore.defaultKey(app),
            // BHV-10: screen, search overlay and query survive process death.
            screen = savedState.get<String>("screen")
                ?.let { name -> AppScreen.entries.firstOrNull { it.name == name } } ?: AppScreen.HOME,
            showSearch = savedState.get<Boolean>("show_search") ?: false,
            query = savedState.get<String>("query") ?: "",
        ),
    )
    val state: StateFlow<IWeatherUiState> = _state.asStateFlow()
    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var lastRemoved: Pair<Int, City>? = null
    private var lastRemovedWasDefault: Boolean = false
    /** BHV-11: coordinates the current-location city was resolved at (persisted). */
    private var myLocationCoords: Pair<Double, Double>? = WeatherStore.myLocation(app)

    companion object {
        val factory = viewModelFactory {
            initializer {
                val app = this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    ?: error("Application missing from CreationExtras")
                IWeatherViewModel(app, createSavedStateHandle())
            }
        }
    }

    /** BHV-09: session "now" — provider-anchored once a fetch landed, wall clock before. */
    fun nowMillis(): Long = anchoredNowMillis(
        anchorEpochMillis = _state.value.anchorEpochMillis,
        anchorElapsedMillis = _state.value.anchorElapsedMillis,
        elapsedNowMillis = SystemClock.elapsedRealtime(),
        wallNowMillis = System.currentTimeMillis(),
    )

    private fun isMyLocation(city: City): Boolean {
        val coords = myLocationCoords ?: return false
        return WeatherStore.samePlace(coords.first, coords.second, city.latitude, city.longitude)
    }

    init {
        AlertScheduler.reschedule(app, _state.value.settings)
        // LOC-06: an explicit default city is what the app opens on; without one the
        // previous behaviour stands (last viewed city, else Tehran). A default whose
        // city is no longer saved is stale and cleared.
        val defaultCity = FavoritesStore.resolveDefault(_state.value.favorites, _state.value.defaultKey)
        if (_state.value.defaultKey != null && defaultCity == null) {
            FavoritesStore.setDefaultKey(app, null)
            _state.update { it.copy(defaultKey = null) }
        }
        val lastViewed = WeatherStore.savedCity(app)
        // BHV-01: nothing saved, nothing viewed, no default -> first launch. Offer
        // location or search; never silently invent a city the user did not choose.
        if (defaultCity == null && lastViewed == null && _state.value.favorites.isEmpty()) {
            _state.update { it.copy(firstRun = true, loading = false) }
        } else {
            val saved = defaultCity ?: lastViewed ?: _state.value.favorites.first()
            val cached = WeatherStore.cachedReport(app, saved, api)
            _state.update {
                it.copy(
                    targetCity = saved,
                    currentIsMyLocation = isMyLocation(saved),
                    loading = cached == null,
                    report = cached,
                    stale = cached != null,
                    reports = if (cached != null) mapOf(favKey(saved) to cached) else emptyMap(),
                )
            }
            load(saved, showLoading = cached == null, isMyLocation = isMyLocation(saved))
        }
        publishFavInfo()
        checkForUpdate(manual = false)
        // BHV-10: a restored search query re-runs its search instead of showing blank.
        if (_state.value.showSearch && _state.value.query.trim().length >= 2) {
            onQueryChange(_state.value.query)
        }
    }

    // ---------- in-app updater (GitHub Releases) ----------

    private fun installedVersion(): String = try {
        val ctx = getApplication<Application>()
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0.0.0"
    } catch (e: Exception) {
        "0.0.0"
    }

    /**
     * Checks the latest GitHub release. Automatic checks (launch) stay silent: they only
     * surface the Available state. Manual checks also report "up to date" / failures.
     */
    fun checkForUpdate(manual: Boolean) {
        val cur = _state.value.update
        if (cur is UpdateUi.Checking || cur is UpdateUi.Downloading) return
        _state.update { it.copy(update = UpdateUi.Checking) }
        viewModelScope.launch {
            runCatching { com.pishi.iweather.data.UpdateManager.check(installedVersion()) }
                .onSuccess { info ->
                    _state.update { st ->
                        when {
                            info != null -> st.copy(update = UpdateUi.Available(info))
                            manual -> st.copy(update = UpdateUi.UpToDate, message = "upd_uptodate")
                            else -> st.copy(update = UpdateUi.Idle)
                        }
                    }
                }
                .onFailure {
                    _state.update { st ->
                        if (manual) st.copy(update = UpdateUi.Idle, message = "upd_error")
                        else st.copy(update = UpdateUi.Idle)
                    }
                }
        }
    }

    /** Downloads the offered update, verifies SHA-256 (inside the manager) + signer, then offers install. */
    fun downloadUpdate() {
        val avail = _state.value.update as? UpdateUi.Available ?: return
        _state.update { it.copy(update = UpdateUi.Downloading(avail.info, 0)) }
        viewModelScope.launch {
            runCatching {
                val file = com.pishi.iweather.data.UpdateManager.download(getApplication(), avail.info) { pct ->
                    _state.update { st ->
                        val d = st.update as? UpdateUi.Downloading
                        if (d != null) st.copy(update = d.copy(percent = pct)) else st
                    }
                }
                if (!com.pishi.iweather.data.UpdateManager.verifySigner(getApplication(), file)) {
                    file.delete()
                    throw com.pishi.iweather.data.UpdateManager.SignerMismatchException()
                }
                file
            }.onSuccess { file ->
                _state.update { it.copy(update = UpdateUi.Ready(avail.info, file.absolutePath)) }
            }.onFailure { e ->
                _state.update {
                    it.copy(
                        update = UpdateUi.Idle,
                        message = if (e is com.pishi.iweather.data.UpdateManager.SignerMismatchException) "upd_signer" else "upd_error",
                    )
                }
            }
        }
    }

    fun installUpdate() {
        val ready = _state.value.update as? UpdateUi.Ready ?: return
        val ctx = getApplication<Application>()
        runCatching {
            ctx.startActivity(
                com.pishi.iweather.data.UpdateManager.installIntent(ctx, java.io.File(ready.apkPath)),
            )
        }
    }

    fun dismissUpdate() {
        val cur = _state.value.update
        if (cur is UpdateUi.Available || cur is UpdateUi.Ready || cur is UpdateUi.UpToDate) {
            _state.update { it.copy(update = UpdateUi.Idle) }
        }
    }

    // ---------- settings ----------

    fun chooseLanguage(lang: Lang) {
        // First explicit choice also seeds the SET-04 defaults for that language;
        // later language switches keep the user's calendar/digit choices.
        updateSettings {
            it.copy(
                lang = lang, langChosen = true,
                calendar = if (lang == Lang.FA) com.pishi.iweather.util.CalendarKind.JALALI
                else com.pishi.iweather.util.CalendarKind.GREGORIAN,
                digits = if (lang == Lang.FA) com.pishi.iweather.util.DigitKind.PERSIAN
                else com.pishi.iweather.util.DigitKind.LATIN,
            )
        }
    }

    /**
     * SET-03: adopt a language picked in system Settings (Android 13+ per-app
     * language). Runs on start/resume; a no-op when the system has no choice
     * or it already matches the in-app one.
     */
    fun adoptSystemLanguage() {
        val system = com.pishi.iweather.util.AppLocale.systemLang(getApplication()) ?: return
        val current = _state.value.settings
        if (system == current.lang && current.langChosen) return
        if (!current.langChosen) {
            chooseLanguage(system)
        } else {
            updateSettings { it.copy(lang = system) }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_state.value.settings)
        settingsStore.save(next)
        _state.update { it.copy(settings = next) }
        applySystemSettings(next)
    }

    /** Schedules and widgets follow the settings immediately, without refetching. */
    private fun applySystemSettings(settings: AppSettings) {
        val app = getApplication<Application>()
        // SET-03: keep the system per-app language equal to the in-app choice.
        com.pishi.iweather.util.AppLocale.apply(app, settings.lang)
        AlertScheduler.reschedule(app, settings)
        com.pishi.iweather.widget.WidgetUpdater.schedulePeriodic(app)
        com.pishi.iweather.widget.WidgetUpdater.requestUpdate(app)
    }

    fun resetSettings() {
        val lang = _state.value.settings.lang
        val fresh = AppSettings(lang = lang, langChosen = true)
        settingsStore.save(fresh)
        _state.update { it.copy(settings = fresh, message = "reset_done") }
        applySystemSettings(fresh)
    }

    fun openSettings() {
        savedState["screen"] = AppScreen.SETTINGS.name
        _state.update { it.copy(screen = AppScreen.SETTINGS, testState = TestState.IDLE) }
    }

    fun closeSettings() {
        savedState["screen"] = AppScreen.HOME.name
        _state.update { it.copy(screen = AppScreen.HOME) }
    }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun testConnection() {
        _state.update { it.copy(testState = TestState.TESTING) }
        viewModelScope.launch {
            val city = _state.value.report?.city ?: WeatherStore.savedCity(getApplication()) ?: POPULAR_IRAN_CITIES.first()
            val ok = runCatching { api.fetchPayload(city) }.isSuccess
            _state.update { it.copy(testState = if (ok) TestState.OK else TestState.FAIL) }
        }
    }

    fun clearCache() {
        WeatherStore.clearCache(getApplication())
        _state.update { it.copy(message = "cache_cleared", favInfo = emptyMap()) }
    }

    fun clearAllData() {
        val app = getApplication<Application>()
        WeatherStore.clearCache(app)
        app.getSharedPreferences("iweather", android.content.Context.MODE_PRIVATE).edit().clear().apply()
        val fresh = AppSettings() // back to defaults + language gate
        settingsStore.save(fresh)
        myLocationCoords = null
        savedState["screen"] = AppScreen.HOME.name
        savedState["show_search"] = false
        savedState["query"] = ""
        _state.update {
            it.copy(
                settings = fresh, screen = AppScreen.HOME, report = null, favorites = emptyList(),
                favInfo = emptyMap(), stale = false, message = "data_cleared", recent = emptyList(),
                defaultKey = null, pendingSection = null, pendingSectionCity = null,
                // BHV-01: wiped data is a first launch again — choice screen, no invented city.
                firstRun = true, loading = false, reports = emptyMap(), targetCity = null,
                currentIsMyLocation = false, anchorEpochMillis = null,
                showSearch = false, query = "", searchResults = emptyList(),
            )
        }
        AlertScheduler.reschedule(app, fresh)
    }

    fun lastFetchMillis(): Long = WeatherStore.lastFetchMillis(getApplication())

    // ---------- weather ----------

    fun load(city: City, showLoading: Boolean = false, isMyLocation: Boolean = false) {
        _state.update {
            it.copy(
                loading = showLoading || it.report == null,
                refreshing = it.report != null, hasError = false,
                targetCity = city, firstRun = false,
                currentIsMyLocation = isMyLocation || isMyLocation(city),
            )
        }
        // A newer request always wins: cancel the previous one so a slow response for city A
        // can never overwrite the report the user already switched to city B for.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val raw = api.fetchPayload(city)
                val fetchedAt = System.currentTimeMillis()
                val report = api.parseReport(city, raw, fetchedAt)
                WeatherStore.saveCity(getApplication(), city)
                WeatherStore.saveCache(getApplication(), city, raw, fetchedAt, api)
                if (isMyLocation) {
                    myLocationCoords = city.latitude to city.longitude
                    WeatherStore.saveMyLocation(getApplication(), city.latitude, city.longitude)
                }
                _state.update {
                    it.copy(
                        loading = false, refreshing = false, report = report,
                        stale = false, hasError = false,
                        reports = it.reports + (favKey(city) to report),
                        currentIsMyLocation = isMyLocation || isMyLocation(city),
                        // BHV-09: anchor the city clock to the provider's own timestamp.
                        anchorEpochMillis = providerNowEpochMillis(report) ?: it.anchorEpochMillis,
                        anchorElapsedMillis = SystemClock.elapsedRealtime(),
                    )
                }
                com.pishi.iweather.widget.WidgetUpdater.requestUpdate(getApplication())
                publishFavInfo()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    if (it.report != null) {
                        // Keep the old data, but say so: the user may have asked for another city.
                        it.copy(loading = false, refreshing = false, stale = true, message = "load_failed")
                    } else {
                        it.copy(loading = false, refreshing = false, hasError = true)
                    }
                }
            }
        }
    }

    fun refresh() {
        val city = _state.value.targetCity ?: _state.value.report?.city
            ?: WeatherStore.savedCity(getApplication()) ?: return
        load(city, isMyLocation = _state.value.currentIsMyLocation)
    }

    /**
     * Called on resume and on reconnect (DAT-08): ages the cached report and refetches
     * only when some section passed its own TTL (current 15m, hourly 60m, daily 3h,
     * air 60m) or the last load failed. Sections inside their TTL stay untouched.
     * BHV-09: a city-midnight crossing also forces the re-derive + refetch.
     */
    fun refreshIfStale() {
        val report = _state.value.report ?: return
        if (loadJob?.isActive == true) return
        // BHV-09: rollover follows the provider-anchored city clock; TTL ages are
        // wall-clock differences (a constant clock error cancels out of them).
        if (report.needsDayRollover(nowMillis())) {
            onDayRollover()
            return
        }
        if (!report.needsRefresh(System.currentTimeMillis()) && !_state.value.stale) return
        val aged = report.agedTo(nowMillis())
        _state.update { it.copy(report = aged, reports = it.reports + (favKey(aged.city) to aged)) }
        load(report.city, isMyLocation = _state.value.currentIsMyLocation)
    }

    /**
     * BHV-09: the shown city crossed midnight while the app was running. Age the
     * report forward (past hours/days drop, today re-derives) and refetch, so
     * date labels and yesterday comparisons never wait for a restart.
     */
    fun onDayRollover() {
        val report = _state.value.report ?: return
        if (loadJob?.isActive == true) return
        val aged = report.agedTo(nowMillis())
        _state.update { it.copy(report = aged, reports = it.reports + (favKey(aged.city) to aged)) }
        load(report.city, isMyLocation = _state.value.currentIsMyLocation)
    }

    /**
     * CUR-12: makes sure a pager page has its cached report to show while swiping.
     * Cache only — fetching stays with the settled page (selectCity), so a swipe
     * past three cities does not fire three network requests.
     */
    fun ensurePageReport(city: City) {
        val key = favKey(city)
        if (_state.value.reports.containsKey(key)) return
        viewModelScope.launch {
            val cached = withContext(Dispatchers.Default) {
                WeatherStore.cachedReport(getApplication(), city, api)
            }
            _state.update {
                when {
                    it.reports.containsKey(key) -> it
                    cached != null -> it.copy(
                        reports = it.reports + (key to cached),
                        pageMisses = it.pageMisses - key,
                    )
                    // DSG-08: known cache miss — the page shows its no-data
                    // state with a load action instead of loading forever.
                    else -> it.copy(pageMisses = it.pageMisses + key)
                }
            }
        }
    }

    /**
     * BHV-11: automatic location check on resume. Refetches only when the shown
     * city is the current-location city and the device moved beyond ~5 km.
     */
    fun onResumeLocation(lat: Double, lon: Double) {
        val s = _state.value
        if (shouldRefetchForMove(s.report?.city, s.currentIsMyLocation, lat, lon)) {
            onMyLocation(lat, lon)
        }
    }

    fun onMyLocation(lat: Double, lon: Double) {
        val lang = _state.value.settings.lang
        val fallback = City(name = if (lang == Lang.FA) "موقعیت من" else "My location", latitude = lat, longitude = lon)
        _state.update { it.copy(loading = it.report == null, hasError = false, firstRun = false) }
        // Shares loadJob so that a city picked while geocoding runs cannot be overwritten afterwards.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Best-effort reverse geocoding so the city shows a real name; falls back to "My location".
            val named = withContext(Dispatchers.IO) { reverseGeocode(lat, lon, lang) } ?: fallback
            load(named, isMyLocation = true)
        }
    }

    private fun reverseGeocode(lat: Double, lon: Double, lang: Lang): City? = runCatching {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(getApplication<Application>(), Locale(if (lang == Lang.FA) "fa" else "en"))
        @Suppress("DEPRECATION")
        val address = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() ?: return null
        val name = address.locality ?: address.subAdminArea ?: address.adminArea ?: return null
        City(
            name = name,
            country = address.countryName ?: "",
            admin1 = address.adminArea?.takeIf { it != name } ?: "",
            latitude = lat,
            longitude = lon,
        )
    }.getOrNull()

    fun setShowSearch(show: Boolean) {
        savedState["show_search"] = show
        if (!show) savedState["query"] = ""
        _state.update { it.copy(showSearch = show, query = if (show) it.query else "", searchResults = emptyList(), searchOnlineFailed = false) }
    }

    fun onQueryChange(q: String) {
        savedState["query"] = q
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        if (q.trim().length < 2) {
            _state.update { it.copy(searchResults = emptyList(), searching = false, searchOnlineFailed = false) }
            return
        }
        val fa = _state.value.settings.lang == Lang.FA
        // Bundled cities answer at once and keep search usable offline.
        val offline = IranCities.search(q, fa)
        _state.update { it.copy(searchResults = offline, searchOnlineFailed = false) }
        searchJob = viewModelScope.launch {
            delay(350)
            _state.update { it.copy(searching = true) }
            val onlineResult = runCatching { api.searchCities(q, if (fa) "fa" else "en") }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            val online = onlineResult.getOrDefault(emptyList())
            val merged = offline + online.filterNot { o ->
                offline.any { kotlin.math.abs(it.latitude - o.latitude) < 0.15 && kotlin.math.abs(it.longitude - o.longitude) < 0.15 }
            }
            _state.update {
                it.copy(searchResults = merged, searching = false, searchOnlineFailed = onlineResult.isFailure)
            }
        }
    }

    fun selectCity(city: City) {
        if (_state.value.showSearch) {
            val recent = FavoritesStore.addRecent(getApplication(), city)
            _state.update { it.copy(recent = recent) }
            setShowSearch(false)
        }
        // CUR-12: cache-first — the page shows its cached report at once, then the
        // fetch refreshes it (existing TTL/stale semantics unchanged).
        val cached = _state.value.reports[favKey(city)]
            ?: WeatherStore.cachedReport(getApplication(), city, api)
        _state.update {
            it.copy(
                report = cached ?: it.report,
                stale = if (cached != null) true else it.stale,
                reports = if (cached != null) it.reports + (favKey(city) to cached) else it.reports,
                targetCity = city, firstRun = false,
                currentIsMyLocation = isMyLocation(city),
                query = "", searchResults = emptyList(), searchOnlineFailed = false,
            )
        }
        load(city, showLoading = cached == null, isMyLocation = isMyLocation(city))
    }

    /** Opens the city carried by a widget or notification tap (ALR-09: plus its section). */
    fun openCity(city: City, section: com.pishi.iweather.system.DeepSection? = null) {
        _state.update {
            it.copy(screen = AppScreen.HOME, showSearch = false, pendingSection = section, pendingSectionCity = city)
        }
        selectCity(city)
    }

    /** Section-only deep link (no city carried): scroll the shown city to [section]. */
    fun openSection(section: com.pishi.iweather.system.DeepSection) {
        _state.update {
            it.copy(screen = AppScreen.HOME, showSearch = false, pendingSection = section, pendingSectionCity = null)
        }
    }

    fun consumeSection() = _state.update { it.copy(pendingSection = null, pendingSectionCity = null) }

    // ---------- saved cities ----------

    fun toggleFavorite() {
        val city = _state.value.report?.city ?: return
        toggleFavorite(city)
    }

    /** Adds [city] to the saved locations, or removes it when already saved. Used by the hero star and the search/city rows. */
    fun toggleFavorite(city: City) {
        val favs = _state.value.favorites
        val existing = favs.firstOrNull { FavoritesStore.same(it, city) }
        val (next, msg) = when {
            existing != null -> favs - existing to "fav_removed"
            favs.size >= FavoritesStore.MAX -> favs to "fav_limit"
            else -> favs + city to "fav_added"
        }
        FavoritesStore.save(getApplication(), next)
        // LOC-06: un-saving the default city clears the default.
        val nextDefault = if (existing != null) {
            FavoritesStore.keyAfterRemoval(_state.value.defaultKey, existing)
        } else {
            _state.value.defaultKey
        }
        if (nextDefault != _state.value.defaultKey) FavoritesStore.setDefaultKey(getApplication(), nextDefault)
        _state.update { it.copy(favorites = next, message = msg, defaultKey = nextDefault) }
        publishFavInfo()
    }

    /** Adds [city] without switching to it (search results, popular list). No-op with a hint when already saved. */
    fun addFavorite(city: City) {
        val favs = _state.value.favorites
        val msg = when {
            favs.any { FavoritesStore.same(it, city) } -> "fav_exists"
            favs.size >= FavoritesStore.MAX -> "fav_limit"
            else -> {
                val next = favs + city
                FavoritesStore.save(getApplication(), next)
                _state.update { it.copy(favorites = next) }
                publishFavInfo()
                "fav_added"
            }
        }
        _state.update { it.copy(message = msg) }
    }

    /** Moves a saved location one step up/down in the list; the order is persisted and drives the Cities sheet. */
    fun moveFavorite(city: City, up: Boolean) {
        val favs = _state.value.favorites
        val idx = favs.indexOfFirst { FavoritesStore.same(it, city) }
        if (idx < 0) return
        val target = if (up) idx - 1 else idx + 1
        if (target !in favs.indices) return
        val next = favs.toMutableList().also { it[idx] = favs[target]; it[target] = favs[idx] }
        FavoritesStore.save(getApplication(), next)
        _state.update { it.copy(favorites = next) }
    }

    fun removeFavorite(city: City) {
        val favs = _state.value.favorites
        val index = favs.indexOfFirst { FavoritesStore.same(it, city) }
        if (index < 0) return
        lastRemoved = index to favs[index]
        // LOC-06: deleting the default city clears it (Undo restores it too).
        val nextDefault = FavoritesStore.keyAfterRemoval(_state.value.defaultKey, favs[index])
        lastRemovedWasDefault = nextDefault == null && _state.value.defaultKey != null
        if (lastRemovedWasDefault) FavoritesStore.setDefaultKey(getApplication(), null)
        val next = favs.filterIndexed { i, _ -> i != index }
        FavoritesStore.save(getApplication(), next)
        _state.update { it.copy(favorites = next, message = "fav_removed_undo", defaultKey = nextDefault) }
    }

    /** LOC-06: marks a saved city as the default the app opens on; tapping again clears it. */
    fun setDefaultCity(city: City) {
        if (_state.value.favorites.none { FavoritesStore.same(it, city) }) return
        val key = WeatherStore.cityKey(city)
        val next = if (_state.value.defaultKey == key) null else key
        FavoritesStore.setDefaultKey(getApplication(), next)
        _state.update {
            it.copy(defaultKey = next, message = if (next == null) "default_cleared" else "default_set")
        }
    }

    fun undoRemove() {
        val (index, city) = lastRemoved ?: return
        lastRemoved = null
        val favs = _state.value.favorites
        if (favs.size >= FavoritesStore.MAX || favs.any { FavoritesStore.same(it, city) }) return
        val next = favs.toMutableList().also { it.add(index.coerceAtMost(it.size), city) }
        FavoritesStore.save(getApplication(), next)
        val restoredDefault = if (lastRemovedWasDefault) WeatherStore.cityKey(city) else _state.value.defaultKey
        lastRemovedWasDefault = false
        if (restoredDefault != _state.value.defaultKey) {
            FavoritesStore.setDefaultKey(getApplication(), restoredDefault)
        }
        _state.update { it.copy(favorites = next, defaultKey = restoredDefault) }
        publishFavInfo()
    }

    fun renameFavorite(city: City, name: String) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return
        val next = _state.value.favorites.map { if (FavoritesStore.same(it, city)) it.copy(name = clean) else it }
        FavoritesStore.save(getApplication(), next)
        _state.update { it.copy(favorites = next) }
    }

    // ---------- backup ----------

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val text = Backup.export(app)
                    app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            _state.update { it.copy(message = if (ok) "exported" else "backup_failed") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = app.contentResolver.openInputStream(uri)!!.use { input ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            require(out.size() <= 1_000_000) { "file too large" }
                        }
                        out.toByteArray()
                    }
                    Backup.import(app, String(bytes, Charsets.UTF_8))
                }.isSuccess
            }
            if (ok) {
                val settings = settingsStore.load()
                val favorites = FavoritesStore.load(app)
                val defaultKey = FavoritesStore.defaultKey(app)
                _state.update {
                    it.copy(
                        settings = settings, favorites = favorites,
                        defaultKey = defaultKey, message = "imported",
                    )
                }
                applySystemSettings(settings)
                publishFavInfo()
                // BHV-01: importing cities onto a first launch ends the first run.
                if (_state.value.firstRun && favorites.isNotEmpty()) {
                    selectCity(FavoritesStore.resolveDefault(favorites, defaultKey) ?: favorites.first())
                }
            } else {
                _state.update { it.copy(message = "backup_failed") }
            }
        }
    }

    /** Reads each saved city's cached report into a light snapshot map (off the main thread). */
    private fun publishFavInfo() {
        val favs = _state.value.favorites
        if (favs.isEmpty()) return
        viewModelScope.launch {
            val info = withContext(Dispatchers.Default) {
                val out = HashMap<String, FavInfo>()
                for (c in favs) {
                    WeatherStore.cachedCityReport(getApplication(), c, api)?.let {
                        out[favKey(c)] = FavInfo(it.current.temperature, it.current.weatherCode, it.current.isDay)
                    }
                }
                out
            }
            _state.update { it.copy(favInfo = info) }
        }
    }

    /** Fetches fresh data for every saved city (called when the Cities sheet opens). */
    fun refreshFavorites() {
        val favs = _state.value.favorites
        if (favs.isEmpty()) return
        viewModelScope.launch {
            for (c in favs) {
                val raw = runCatching { api.fetchPayload(c) }.getOrNull() ?: continue
                WeatherStore.saveCityCache(getApplication(), c, raw, System.currentTimeMillis(), api)
                publishFavInfo()
            }
        }
    }
}

/** Which notice the search sheet shows under the field. */
enum class SearchNotice { NONE, ONLINE_UNAVAILABLE, NOT_FOUND, TYPE_MORE }

/**
 * A failed online call is never reported as "city not found": it surfaces as
 * ONLINE_UNAVAILABLE (offline results, if any, still list below it). NOT_FOUND
 * only when the online call completed with no matches anywhere.
 */
fun searchNotice(searching: Boolean, onlineFailed: Boolean, resultCount: Int, queryLength: Int): SearchNotice = when {
    searching -> SearchNotice.NONE
    queryLength < 2 -> if (queryLength == 1) SearchNotice.TYPE_MORE else SearchNotice.NONE
    onlineFailed -> SearchNotice.ONLINE_UNAVAILABLE
    resultCount == 0 -> SearchNotice.NOT_FOUND
    else -> SearchNotice.NONE
}
