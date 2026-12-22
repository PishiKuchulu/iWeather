package com.pishi.iweather.ui

import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pishi.iweather.data.City
import com.pishi.iweather.data.FavoritesStore
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.WeatherStore
import com.pishi.iweather.data.anchoredNowMillis
import com.pishi.iweather.data.cityLocalAt
import com.pishi.iweather.data.needsDayRollover
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.ui.theme.lunaBackdrop
import com.pishi.iweather.ui.theme.lunaGlass
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.AppStrings
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Derived
import com.pishi.iweather.util.HomeCard
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.strings
import com.pishi.iweather.util.xs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Actions that need the activity or the view model and are not part of the core screen state. */
data class HomeActions(
    val onUndoRemove: () -> Unit,
    val onRename: (City, String) -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit,
    val onEveningToggle: (Boolean) -> Unit,
)

@Composable
fun HomeScreen(
    state: IWeatherUiState,
    onRefresh: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCity: (City) -> Unit,
    onMyLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onChooseLanguage: (Lang) -> Unit,
    onTestConnection: () -> Unit,
    onClearCache: () -> Unit,
    onClearAllData: () -> Unit,
    onResetSettings: () -> Unit,
    onConsumeMessage: () -> Unit,
    onNotifToggle: (Boolean) -> Unit,
    onBriefToggle: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleFavoriteCity: (City) -> Unit,
    onAddFavorite: (City) -> Unit,
    onMoveFavorite: (City, Boolean) -> Unit,
    onRemoveFavorite: (City) -> Unit,
    onRefreshFavorites: () -> Unit,
    onSetDefaultCity: (City) -> Unit,
    onConsumeSection: () -> Unit,
    onEnsurePageReport: (City) -> Unit,
    onDayRollover: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    actions: HomeActions,
    lastFetchMillis: Long,
    appVersion: String,
) {
    val st = state.settings
    val s = strings(st)
    val x = xs(st)
    val direction = if (st.isFa) LayoutDirection.Rtl else LayoutDirection.Ltr
    val motion = rememberMotionAllowed()
    val shownState = if (motion) state else state.copy(settings = st.copy(animations = false))
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        BackHandler(enabled = st.langChosen && state.screen == AppScreen.SETTINGS) { onCloseSettings() }
        Box(Modifier.fillMaxSize().lunaBackdrop()) {
            when {
                !st.langChosen -> LanguageGate(onChooseLanguage)
                state.screen == AppScreen.SETTINGS -> SettingsScreen(
                    state = state,
                    onBack = onCloseSettings,
                    onUpdateSettings = onUpdateSettings,
                    onTestConnection = onTestConnection,
                    onClearCache = onClearCache,
                    onClearAllData = onClearAllData,
                    onResetSettings = onResetSettings,
                    onNotifToggle = onNotifToggle,
                    onBriefToggle = onBriefToggle,
                    actions = actions,
                    onCheckUpdate = onCheckUpdate,
                    lastFetchMillis = lastFetchMillis,
                    appVersion = appVersion,
                )
                else -> HomeContent(
                    state = shownState,
                    onRename = actions.onRename,
                    onRefresh = onRefresh,
                    onSearchToggle = onSearchToggle,
                    onQueryChange = onQueryChange,
                    onSelectCity = onSelectCity,
                    onMyLocation = onMyLocation,
                    onOpenSettings = onOpenSettings,
                    onToggleFavorite = onToggleFavorite,
                    onToggleFavoriteCity = onToggleFavoriteCity,
                    onMoveFavorite = onMoveFavorite,
                    onRemoveFavorite = onRemoveFavorite,
                    onRefreshFavorites = onRefreshFavorites,
                    onSetDefaultCity = onSetDefaultCity,
                    onConsumeSection = onConsumeSection,
                    onEnsurePageReport = onEnsurePageReport,
                    onDayRollover = onDayRollover,
                )
            }
            // One-shot messages (cache cleared / data cleared / settings reset / saved cities)
            val snackbar = remember { SnackbarHostState() }
            val messageText = when (state.message) {
                "cache_cleared" -> s.sCacheCleared
                "data_cleared" -> s.sDataCleared
                "reset_done" -> s.sResetDone
                "fav_added" -> s.favAdded
                "fav_removed" -> s.favRemoved
                "fav_limit" -> s.favLimit
                "fav_exists" -> s.favExists
                "upd_uptodate" -> s.updUpToDate
                "upd_error" -> s.updError
                "upd_signer" -> s.updSignerError
                "fav_removed_undo" -> s.favRemoved
                "load_failed" -> x.loadFailed
                "default_set" -> x.defaultSet
                "default_cleared" -> x.defaultCleared
                "exported" -> x.exported
                "imported" -> x.imported
                "backup_failed" -> x.backupFailed
                else -> null
            }
            val actionLabel = when (state.message) {
                "fav_removed_undo" -> x.undo
                "load_failed" -> x.retry
                else -> null
            }
            LaunchedEffect(state.message) {
                val key = state.message
                if (messageText != null) {
                    val result = snackbar.showSnackbar(
                        message = messageText,
                        actionLabel = actionLabel,
                        duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    onConsumeMessage()
                    if (result == SnackbarResult.ActionPerformed) {
                        if (key == "fav_removed_undo") actions.onUndoRemove() else if (key == "load_failed") onRefresh()
                    }
                }
            }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp),
            )
            // In-app updater dialog (appears over home and settings alike).
            when (val upd = state.update) {
                is UpdateUi.Available -> AlertDialog(
                    onDismissRequest = onDismissUpdate,
                    title = { Text(s.updTitle) },
                    text = { Text("${s.updNewVersion}: ${upd.info.version}") },
                    confirmButton = { TextButton(onClick = onDownloadUpdate) { Text(s.updDownload) } },
                    dismissButton = { TextButton(onClick = onDismissUpdate) { Text(s.updLater) } },
                )
                is UpdateUi.Downloading -> AlertDialog(
                    onDismissRequest = { },
                    title = { Text(s.updTitle) },
                    text = {
                        Column {
                            Text("${s.updNewVersion}: ${upd.info.version}")
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(progress = { upd.percent / 100f }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Text(Fmt.percent(upd.percent, st), fontSize = 13.sp)
                        }
                    },
                    confirmButton = { },
                )
                is UpdateUi.Ready -> AlertDialog(
                    onDismissRequest = onDismissUpdate,
                    title = { Text(s.updTitle) },
                    text = { Text("${s.updNewVersion}: ${upd.info.version}") },
                    confirmButton = { TextButton(onClick = onInstallUpdate) { Text(s.updInstall) } },
                    dismissButton = { TextButton(onClick = onDismissUpdate) { Text(s.updLater) } },
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun LanguageGate(onChooseLanguage: (Lang) -> Unit) {
    Box(Modifier.fillMaxSize().lunaBackdrop()) {
        SceneArt(SceneKind.CLEAR, night = true, animated = true, thunder = false, modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = 0.38f })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .horizontalSafeInsets()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "iWeather",
                color = Luna.TextSoft, fontSize = 44.sp, fontWeight = FontWeight.ExtraLight,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "زبان برنامه رو انتخاب کن · Choose your language",
                color = Luna.TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            LunaPillButton("فارسی", onClick = { onChooseLanguage(Lang.FA) })
            Spacer(Modifier.height(14.dp))
            LunaPillButton("English", onClick = { onChooseLanguage(Lang.EN) })
            Spacer(Modifier.height(18.dp))
            Text(
                "بعداً از تنظیمات هم می‌تونی عوضش کنی · You can change it later in Settings",
                color = Luna.TextMuted.copy(alpha = 0.8f), fontSize = 12.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * CUR-12: the pager pages — saved cities in their saved order. A shown city that
 * is not saved yet (current location, a search pick) becomes the first page so it
 * is never lost by swiping; starring it moves it into the saved order.
 */
internal fun pagerPages(favorites: List<City>, current: City?): List<City> = when {
    current == null -> favorites
    favorites.any { FavoritesStore.same(it, current) } -> favorites
    else -> listOf(current) + favorites
}

@Composable
private fun HomeContent(
    state: IWeatherUiState,
    onRefresh: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCity: (City) -> Unit,
    onMyLocation: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleFavoriteCity: (City) -> Unit,
    onMoveFavorite: (City, Boolean) -> Unit,
    onRemoveFavorite: (City) -> Unit,
    onRefreshFavorites: () -> Unit,
    onRename: (City, String) -> Unit,
    onSetDefaultCity: (City) -> Unit,
    onConsumeSection: () -> Unit,
    onEnsurePageReport: (City) -> Unit,
    onDayRollover: () -> Unit,
) {
    val st = state.settings
    val s = strings(st)
    val x = xs(st)
    val report = state.report
    // BHV-10: the cities sheet survives rotation and process death.
    var showCities by rememberSaveable { mutableStateOf(false) }

    // Back closes the topmost overlay instead of leaving the app.
    BackHandler(enabled = showCities) { showCities = false }
    BackHandler(enabled = state.showSearch) { onSearchToggle(false) }

    Box(Modifier.fillMaxSize().lunaBackdrop()) {
        when {
            // BHV-01: first launch offers location or search; no invented city.
            state.firstRun && report == null -> FirstRunContent(
                state = state,
                onMyLocation = onMyLocation,
                onSearchClick = { onSearchToggle(true) },
                onSelectCity = onSelectCity,
            )

            state.loading && report == null -> LoadingSkeleton(state)

            state.hasError && report == null -> Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .horizontalSafeInsets().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("📡", fontSize = 44.sp)
                Spacer(Modifier.height(10.dp))
                Text(s.errorTitle, color = Luna.Content, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(s.errorBody, color = Luna.TextSoft, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                LunaPillButton(s.retry, onClick = onRefresh)
                Spacer(Modifier.height(12.dp))
                LunaPillButton(x.errorChooseCity, onClick = { onSearchToggle(true) })
            }

            report != null -> CityPager(
                state = state,
                onRefresh = onRefresh,
                onSelectCity = onSelectCity,
                onMyLocation = onMyLocation,
                onSearchClick = { onSearchToggle(true) },
                onOpenCities = { showCities = true },
                onOpenSettings = onOpenSettings,
                onToggleFavorite = onToggleFavorite,
                onConsumeSection = onConsumeSection,
                onEnsurePageReport = onEnsurePageReport,
                onDayRollover = onDayRollover,
            )
        }

        if (showCities && report != null) {
            CitiesOverlay(
                state = state,
                currentCityName = IranCities.displayName(report.city, state.settings.isFa, keepCustomName = true),
                onSelectCity = { city ->
                    showCities = false
                    onSelectCity(city)
                },
                onToggleFavoriteCity = onToggleFavoriteCity,
                onMoveFavorite = onMoveFavorite,
                onRemoveFavorite = onRemoveFavorite,
                onRefreshFavorites = onRefreshFavorites,
                onRename = onRename,
                onSetDefaultCity = onSetDefaultCity,
                onOpenSearch = {
                    showCities = false
                    onSearchToggle(true)
                },
                onClose = { showCities = false },
            )
        }

        if (state.showSearch) {
            SearchOverlay(
                state = state,
                onQueryChange = onQueryChange,
                onSelectCity = onSelectCity,
                onToggleFavoriteCity = onToggleFavoriteCity,
                onClose = { onSearchToggle(false) },
            )
        }
    }
}

/**
 * CUR-12: horizontal pager over the saved cities (+ current location when it is
 * not saved). Each page is that city's full report — cache-first, fetched when
 * the page settles. In Persian the first city sits at the start (right) edge and
 * pages follow the layout direction, like the rest of the UI.
 */
@Composable
private fun CityPager(
    state: IWeatherUiState,
    onRefresh: () -> Unit,
    onSelectCity: (City) -> Unit,
    onMyLocation: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onConsumeSection: () -> Unit,
    onEnsurePageReport: (City) -> Unit,
    onDayRollover: () -> Unit,
) {
    val st = state.settings
    val s = strings(st)
    val x = xs(st)
    val scope = rememberCoroutineScope()
    val pages = pagerPages(state.favorites, state.targetCity ?: state.report?.city)
    val targetKey = state.targetCity?.let { WeatherStore.cityKey(it) }
    val targetIndex = pages.indexOfFirst { WeatherStore.cityKey(it) == targetKey }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = targetIndex) { pages.size }
    // Per-page scroll states, registered by each page so the nav Home button can
    // scroll the visible page to its top (BHV-10 keeps them saveable per page).
    val listStates = remember { mutableMapOf<String, suspend () -> Unit>() }

    // A city chosen elsewhere (search, cities sheet, deep link, my location)
    // moves the pager to its page.
    LaunchedEffect(targetKey, pages.map { WeatherStore.cityKey(it) }) {
        if (targetKey != null && pagerState.currentPage != targetIndex && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(targetIndex)
        }
    }
    // A settled swipe selects that city (cache-first, then fetch — selectCity).
    LaunchedEffect(pagerState, pages.map { WeatherStore.cityKey(it) }) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val city = pages.getOrNull(page) ?: return@collect
            if (WeatherStore.cityKey(city) != targetKey) onSelectCity(city)
        }
    }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { WeatherStore.cityKey(pages[it]) },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val city = pages[page]
            val key = WeatherStore.cityKey(city)
            val pageReport = state.reports[key]
                ?: state.report?.takeIf { WeatherStore.cityKey(it.city) == key }
            if (pageReport == null) {
                LaunchedEffect(key) { onEnsurePageReport(city) }
                if (key in state.pageMisses) {
                    PageNoData(city, state) { onSelectCity(city) }
                } else {
                    PageSkeleton(city, state)
                }
            } else {
                val isCurrent = key == targetKey
                ReportContent(
                    report = pageReport,
                    state = state,
                    isCurrentPage = isCurrent,
                    onOpenSettings = onOpenSettings,
                    onMyLocation = onMyLocation,
                    onSearchClick = onSearchClick,
                    onOpenCities = onOpenCities,
                    onToggleFavorite = onToggleFavorite,
                    // Pull-to-refresh on a neighbour page makes it the current city.
                    onRefresh = if (isCurrent) onRefresh else ({ onSelectCity(city) }),
                    onConsumeSection = onConsumeSection,
                    onDayRollover = onDayRollover,
                    onScrollTop = { listStates[key] = it },
                )
            }
        }

        // Page indicator (CUR-12): only when there is somewhere to swipe to.
        if (pages.size > 1) {
            val current = pagerState.currentPage.coerceIn(0, pages.lastIndex)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp)
                    .semantics {
                        contentDescription = x.pageIndicator(
                            pages[current].name,
                            Fmt.num(current + 1, st),
                            Fmt.num(pages.size, st),
                        )
                    },
                horizontalArrangement = Arrangement.Center,
            ) {
                for (i in pages.indices) {
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (i == current) 8.dp else 6.dp)
                            .background(
                                if (i == current) Luna.Accent else Luna.Content.copy(alpha = 0.35f),
                                CircleShape,
                            ),
                    )
                }
            }
        }

        // Floating pill navigation — every item is wired.
        LunaNav(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            LunaNavItem(Icons.Filled.Home, s.navHome, active = true) {
                val key = pages.getOrNull(pagerState.currentPage)?.let { WeatherStore.cityKey(it) }
                val scrollTop = key?.let { listStates[it] }
                if (scrollTop != null) scope.launch { scrollTop() }
            }
            LunaNavItem(Icons.Filled.LocationOn, s.navCities, active = false, onClick = onOpenCities)
            LunaNavItem(Icons.Filled.Search, s.searchTitle, active = false, onClick = onSearchClick)
            LunaNavItem(Icons.Filled.Settings, s.settings, active = false, onClick = onOpenSettings)
        }
    }
}

/**
 * BHV-01: first launch. The app never opens on an invented city and never on a
 * blank screen: location (with its rationale, shown by the activity flow) or
 * city search — including the offline Iranian list and popular cities below.
 */
@Composable
private fun FirstRunContent(
    state: IWeatherUiState,
    onMyLocation: () -> Unit,
    onSearchClick: () -> Unit,
    onSelectCity: (City) -> Unit,
) {
    val st = state.settings
    val x = xs(st)
    Box(Modifier.fillMaxSize()) {
        SceneArt(SceneKind.CLEAR, night = true, animated = st.animations, thunder = false, modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = 0.38f })
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .horizontalSafeInsets(),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Spacer(Modifier.height(36.dp))
                Text(
                    "iWeather",
                    color = Luna.TextSoft, fontSize = 40.sp, fontWeight = FontWeight.ExtraLight,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    x.firstRunTitle, color = Luna.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    x.firstRunBody, color = Luna.TextSoft, fontSize = 14.sp, lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                LunaPillButton(x.firstRunLocation, onClick = onMyLocation)
                Spacer(Modifier.height(12.dp))
                LunaPillButton(x.firstRunSearch, onClick = onSearchClick)
                Spacer(Modifier.height(28.dp))
                Text(x.firstRunPopular, color = Luna.TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
            }
            items(POPULAR_IRAN_CITIES) { city ->
                Box(Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
                    CityRow(city = city, st = st) { onSelectCity(city) }
                }
            }
        }
    }
}

/** BHV-01/DSG-08: skeleton while the first fetch runs — shape of the home screen, no invented values. */
@Composable
private fun LoadingSkeleton(state: IWeatherUiState) {
    val st = state.settings
    val s = strings(st)
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .horizontalSafeInsets().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(34.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.38f).height(20.dp))
        Spacer(Modifier.height(28.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(150.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp))
        Spacer(Modifier.height(26.dp))
        CircularProgressIndicator(color = Luna.Accent)
        Spacer(Modifier.height(12.dp))
        Text(s.loading, color = Luna.TextSoft, fontSize = 15.sp)
    }
}

/** CUR-12: a pager page whose report is not cached yet — city name + skeleton, never fake weather. */
@Composable
private fun PageSkeleton(city: City, state: IWeatherUiState) {
    val st = state.settings
    val s = strings(st)
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .horizontalSafeInsets().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Text(IranCities.displayName(city, st.isFa, keepCustomName = true), color = Luna.TextSoft, fontSize = 30.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(24.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(150.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp))
        Spacer(Modifier.height(14.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp))
        Spacer(Modifier.height(26.dp))
        CircularProgressIndicator(color = Luna.Accent)
        Spacer(Modifier.height(12.dp))
        Text(s.loading, color = Luna.TextSoft, fontSize = 15.sp)
    }
}

/** DSG-08: a pager page with no cached data — explicit state + load action, never fake weather. */
@Composable
private fun PageNoData(city: City, state: IWeatherUiState, onLoad: () -> Unit) {
    val st = state.settings
    val x = xs(st)
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .horizontalSafeInsets().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("📡", fontSize = 40.sp)
        Spacer(Modifier.height(10.dp))
        Text(IranCities.displayName(city, st.isFa, keepCustomName = true), color = Luna.TextSoft, fontSize = 26.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text(x.pageNoCache, color = Luna.TextSoft, textAlign = TextAlign.Center, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        LunaPillButton(x.pageLoadCity, onClick = onLoad)
    }
}

@Composable
private fun SkeletonBlock(modifier: Modifier) {
    Box(modifier.background(Luna.Content.copy(alpha = 0.08f), RoundedCornerShape(24.dp)).border(1.dp, Luna.StrokeB, RoundedCornerShape(24.dp)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportContent(
    report: WeatherReport,
    state: IWeatherUiState,
    isCurrentPage: Boolean,
    onOpenSettings: () -> Unit,
    onMyLocation: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenCities: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRefresh: () -> Unit,
    onConsumeSection: () -> Unit,
    onDayRollover: () -> Unit,
    onScrollTop: (suspend () -> Unit) -> Unit,
) {
    val st = state.settings
    val s = strings(st)
    val x = xs(st)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val cur = report.current
    val info = wmoInfo(cur.weatherCode, cur.isDay)
    val label = if (st.isFa) info.labelFa else info.labelEn
    val scene = remember(report) { sceneFor(report) }
    // CUR-05/BHV-09: the hero shows the city's local clock, derived from the
    // provider-anchored session time (a wrong device clock cannot move it);
    // tick it so it never goes stale, and re-derive the day at city midnight.
    var minuteTick by remember { mutableStateOf(0L) }
    LaunchedEffect(report) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            minuteTick = SystemClock.elapsedRealtime()
        }
    }
    val anchoredNow = anchoredNowMillis(
        anchorEpochMillis = state.anchorEpochMillis,
        anchorElapsedMillis = state.anchorElapsedMillis,
        elapsedNowMillis = SystemClock.elapsedRealtime(),
        wallNowMillis = System.currentTimeMillis(),
    )
    val cityLocal = remember(report, minuteTick, state.anchorEpochMillis) {
        cityLocalNow(report, anchoredNow)
    }
    // BHV-09: crossing the city's midnight while running re-derives today and
    // refetches — only the visible (current) page drives it.
    LaunchedEffect(minuteTick, report) {
        if (isCurrentPage && minuteTick != 0L && report.needsDayRollover(anchoredNow)) {
            onDayRollover()
        }
    }
    val alerts = remember(report, st) { Insights.alerts(report, st) }
    val clothing = remember(report, st) { Insights.clothing(report, st) }
    val comfort = remember(report) { Insights.comfortScore(report) }
    val isFav = state.favorites.any { FavoritesStore.same(it, report.city) }
    val gap = if (st.compact) 10.dp else 12.dp
    // BHV-10: scroll position is saveable per pager page (keyed by the pager),
    // so rotation, process death and swiping away and back all restore it.
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val gridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }
    val scope = rememberCoroutineScope()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val side = Modifier.padding(horizontal = 18.dp)
    val anim = st.animations

    // DSG-08: user-hidden cards stay hidden; a card whose data is absent stays
    // visible with an explicit unavailable state instead of silently vanishing.
    val visible = st.cardOrder.filter { it !in st.hiddenCards }
    // CUR-08: active-alert banner sits above the hero; header items shift card indices.
    val banner = Insights.bannerAlert(alerts)
    val headerItems = if (banner != null) 2 else 1 // [banner?] + hero

    @Composable
    fun UnavailableCard(title: String, modifier: Modifier) {
        GlassCard(modifier) {
            SectionTitle(title)
            Text(x.dataUnavailable, color = Luna.Content.copy(alpha = 0.75f), fontSize = 13.5.sp)
        }
    }

    @Composable
    fun CardCell(card: HomeCard, modifier: Modifier, onScrollTo: (HomeCard) -> Unit) {
        when (card) {
            HomeCard.SCORE -> Box(modifier) { LunaScoreCard(report, st, s, comfort, label) }
            HomeCard.SUMMARY -> GlassCard(modifier) { SummaryBody(report, st, s) }
            HomeCard.STATS -> Box(modifier) { LunaStatRow(report, st, s) }
            HomeCard.NOWCAST ->
                if (report.nowcast.isEmpty() || Derived.nowcastText(report.nowcast, st) == null) {
                    UnavailableCard(x.nowcastTitle, modifier)
                } else {
                    GlassCard(modifier) { NowcastBody(report, st) }
                }
            HomeCard.WAVE ->
                if (report.hourly.size < 2) UnavailableCard(s.waveTitle, modifier)
                else Box(modifier) { LunaWaveCard(report, st, s) }
            HomeCard.FEATURES -> Box(modifier) {
                LunaFeatureRow(
                    s = s,
                    clothing = "${clothing.emoji} ${clothing.text}",
                    insight = alerts.firstOrNull()?.let { "${it.emoji} ${it.text}" } ?: s.featInsightEmpty,
                    onClothing = { onScrollTo(HomeCard.ACTIVITIES) },
                    onInsight = { onScrollTo(HomeCard.ALERTS) },
                )
            }
            HomeCard.ALERTS -> GlassCard(modifier) {
                SectionTitle(s.alertsTitle)
                if (alerts.isEmpty()) {
                    Text(s.noAlerts, color = Luna.Content, fontSize = 14.sp)
                } else {
                    for (a in alerts) {
                        Text("${a.emoji} ${a.text}", color = Luna.Content, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    Text(x.computedNote, color = Luna.Content.copy(alpha = 0.65f), fontSize = 11.sp)
                }
            }
            HomeCard.HOURLY ->
                if (report.hourly.size < 2) UnavailableCard(s.hourlyTitle, modifier)
                else GlassCard(modifier) { HourlyBody(report, st, s) }
            HomeCard.WIND -> GlassCard(modifier) { WindBody(report, st, s) }
            HomeCard.ACTIVITIES -> GlassCard(modifier) { ActivitiesBody(report, st, s) }
            HomeCard.DETAILS -> GlassCard(modifier) {
                SectionTitle(s.detailsTitle)
                DetailsGrid(report, st, s)
            }
            HomeCard.ADVANCED -> GlassCard(modifier) { AdvancedBody(report, st) }
            HomeCard.AIR ->
                if (report.air?.let { it.usAqi != null || it.euAqi != null } != true) {
                    UnavailableCard(s.airTitle, modifier)
                } else {
                    GlassCard(modifier) {
                        SectionTitle(s.airTitle)
                        AirCard(report, st)
                        AirExtras(report, st)
                    }
                }
            HomeCard.SUN ->
                if (report.daily.isEmpty()) {
                    UnavailableCard(s.sunTitle, modifier)
                } else {
                    GlassCard(modifier) {
                        SectionTitle(s.sunTitle)
                        SunMoonCard(report, st)
                        SunExtras(report, st)
                    }
                }
            HomeCard.DAILY ->
                if (report.daily.isEmpty()) {
                    UnavailableCard(s.dailyTitle, modifier)
                } else {
                    GlassCard(modifier) {
                        SectionTitle(s.dailyTitle)
                        DailyList(report, st)
                    }
                }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isCurrentPage && state.refreshing,
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onRefresh()
            },
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // DSG-06: width class decides single column vs two-column card grid
            // and the content measure; DSG-05 horizontal insets ride along.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val widthClass = widthClassFor(maxWidth.value.toInt())
                val columns = gridColumnsFor(widthClass)
                val heroMax = heroMaxWidthDp(maxWidth.value.toInt(), maxHeight.value.toInt()).dp
                SideEffect {
                    onScrollTop {
                        if (columns > 1) gridState.animateScrollToItem(0)
                        else listState.animateScrollToItem(0)
                    }
                }
                fun scrollTo(card: HomeCard) {
                    val index = visible.indexOf(card)
                    if (index >= 0) scope.launch {
                        if (columns > 1) gridState.animateScrollToItem(index + headerItems)
                        else listState.animateScrollToItem(index + headerItems)
                    }
                }
                // ALR-09: a notification tap lands on its section once this city's report is shown.
                val pendingSection = state.pendingSection
                LaunchedEffect(pendingSection, report.city) {
                    val targetCity = state.pendingSectionCity
                    val cityMatches = targetCity == null || FavoritesStore.same(targetCity, report.city)
                    if (pendingSection != null && cityMatches) {
                        val card = when (pendingSection) {
                            com.pishi.iweather.system.DeepSection.ALERTS -> HomeCard.ALERTS
                            com.pishi.iweather.system.DeepSection.HOURLY -> HomeCard.HOURLY
                            com.pishi.iweather.system.DeepSection.AIR -> HomeCard.AIR
                            com.pishi.iweather.system.DeepSection.DAILY -> HomeCard.DAILY
                            com.pishi.iweather.system.DeepSection.SUMMARY -> HomeCard.SUMMARY
                        }
                        scrollTo(card)
                        onConsumeSection()
                    }
                }

                @Composable
                fun BannerItem() {
                    if (banner != null) {
                        AlertBanner(
                            alert = banner,
                            total = alerts.size,
                            st = st,
                            onClick = { scrollTo(HomeCard.ALERTS) },
                        )
                    }
                }

                @Composable
                fun HeroItem() {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = heroMax).fillMaxWidth()) {
                            LunaHero(
                                report = report, scene = scene, st = st, s = s, cityLocal = cityLocal,
                                mood = Insights.moodLine(report, st.lang),
                                isFav = isFav, hasAlerts = alerts.isNotEmpty(),
                                stale = isCurrentPage && state.stale, loading = isCurrentPage && state.loading,
                                onMyLocation = onMyLocation, onToggleFavorite = onToggleFavorite,
                                onAlertsClick = { scrollTo(HomeCard.ALERTS) },
                                onSearchClick = onSearchClick, onOpenCities = onOpenCities,
                                applyStatusBarPadding = banner == null,
                            )
                        }
                    }
                }

                @Composable
                fun FooterItem() {
                    val fetchedLocal = report.cityLocalAt(report.fetchedAtMillis)
                    val timeStr = Fmt.clock(fetchedLocal.hour * 60 + fetchedLocal.minute, st)
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row {
                            TextButton(onClick = onRefresh) { Text(x.refresh) }
                            TextButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND)
                                    .setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, Derived.shareText(report, st, label))
                                runCatching { context.startActivity(Intent.createChooser(send, null)) }
                            }) { Text(x.share) }
                        }
                        Text(
                            s.sourceLine.format(timeStr),
                            color = Luna.TextMuted, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        )
                        if (state.stale) {
                            Text(
                                s.staleNote, color = Luna.Warning, fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (columns > 1) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = gridState,
                        modifier = Modifier
                            .widthIn(max = contentMaxWidthDp(widthClass).dp)
                            .fillMaxSize()
                            .horizontalSafeInsets()
                            .align(Alignment.TopCenter),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        contentPadding = PaddingValues(bottom = navBottom + 104.dp),
                    ) {
                        if (banner != null) {
                            item(key = "alert-banner", span = { GridItemSpan(columns) }) { BannerItem() }
                        }
                        item(key = "hero", span = { GridItemSpan(columns) }) { HeroItem() }
                        gridItems(visible, key = { it.name }) { card ->
                            val index = visible.indexOf(card)
                            val cellModifier = if (index % columns == 0) {
                                Modifier.padding(start = 18.dp, end = gap / 2)
                            } else {
                                Modifier.padding(start = gap / 2, end = 18.dp)
                            }
                            AnimatedCard(index.coerceIn(0, 4), anim) {
                                CardCell(card, cellModifier) { scrollTo(it) }
                            }
                        }
                        item(key = "footer", span = { GridItemSpan(columns) }) { FooterItem() }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = contentMaxWidthDp(widthClass).dp)
                            .fillMaxSize()
                            .horizontalSafeInsets()
                            .align(Alignment.TopCenter),
                        verticalArrangement = Arrangement.spacedBy(gap),
                        contentPadding = PaddingValues(bottom = navBottom + 104.dp),
                    ) {
                        if (banner != null) {
                            item(key = "alert-banner") { BannerItem() }
                        }
                        item(key = "hero") { HeroItem() }
                        items(visible, key = { it.name }) { card ->
                            AnimatedCard(visible.indexOf(card).coerceIn(0, 4), anim) {
                                CardCell(card, side) { scrollTo(it) }
                            }
                        }
                        item(key = "footer") { FooterItem() }
                    }
                }
            }
        }
    }
}

/**
 * CUR-08: active-alert banner at the very top of home, above the hero.
 * Rendered only when an alert is active for the shown city; tapping scrolls to
 * the alerts card (which stays in place below).
 */
@Composable
private fun AlertBanner(
    alert: com.pishi.iweather.util.AlertItem,
    total: Int,
    st: AppSettings,
    onClick: () -> Unit,
) {
    val x = xs(st)
    val more = if (total > 1) " · " + x.alertBannerMore(Fmt.num(total - 1, st)) else ""
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .background(Luna.Warning.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
            .border(1.dp, Luna.Warning.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${x.alertBannerTitle}: ${alert.text}" }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(alert.emoji, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                x.alertBannerTitle + more,
                color = Luna.Warning, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                alert.text,
                color = Luna.Content, fontSize = 13.sp, lineHeight = 18.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActivitiesBody(report: WeatherReport, st: AppSettings, s: AppStrings) {
    SectionTitle(s.activitiesTitle)
    val acts = remember(report, st.lang) { Insights.activities(report, st.lang) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (rowActs in acts.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (a in rowActs) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        ScoreRing(a.score, a.emoji, st.animations)
                        Text(a.title, color = Luna.Content, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text(a.note, color = Luna.Content.copy(alpha = 0.8f), fontSize = 10.5.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsGrid(report: WeatherReport, st: AppSettings, s: AppStrings) {
    val cur = report.current
    val firstHour = report.hourly.firstOrNull()
    val uvToday = report.daily.firstOrNull()?.uvMax
    val details = listOf(
        "💧 ${s.dHumidity}" to Fmt.percent(cur.humidity, st),
        "🌡️ ${s.dDewPoint}" to Fmt.temp(cur.dewPoint, st),
        "💨 ${s.dWind}" to "${Fmt.wind(cur.windSpeed, st)} · ${s.windFrom.format(Insights.windDirection(cur.windDirection, st.lang))}",
        "🌪️ ${s.dGusts}" to Fmt.wind(cur.windGusts, st),
        "☁️ ${s.dCloud}" to Fmt.percent(cur.cloudCover, st),
        "🎈 ${s.dPressure}" to "${Fmt.pressure(cur.pressure, st)} · ${Insights.pressureTrend(report, st.lang)}",
        "👀 ${s.dVisibility}" to Fmt.visibility(firstHour?.visibilityM, st),
        "🌧️ ${s.dPrecipNow}" to Fmt.precip(cur.precipitation, st),
        "☀️ ${s.dUvMax}" to if (uvToday != null) {
            "${Fmt.num(uvToday.roundToInt(), st)} · ${Insights.uvLabel(uvToday, st.lang)}"
        } else {
            "—"
        },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in details.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((iconLabel, value) in row) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Luna.Content.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            iconLabel, color = Luna.Content.copy(alpha = 0.85f), fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            value, color = Luna.Content, fontSize = 13.5.sp, fontWeight = FontWeight.Medium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().lunaGlass(24.dp).padding(18.dp)) { content() }
    }
}
