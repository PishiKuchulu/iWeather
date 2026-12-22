package com.pishi.iweather.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.pishi.iweather.data.HourPoint
import com.pishi.iweather.data.IranCities
import com.pishi.iweather.data.POPULAR_IRAN_CITIES
import com.pishi.iweather.data.WeatherReport
import com.pishi.iweather.data.wmoInfo
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.ui.theme.lunaGlass
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.AppStrings
import com.pishi.iweather.util.Dates
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.Insights
import com.pishi.iweather.util.Lang
import com.pishi.iweather.util.strings
import com.pishi.iweather.util.xs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// ============================ overlays ============================

@Composable
internal fun CitiesOverlay(
    state: IWeatherUiState,
    currentCityName: String,
    onSelectCity: (City) -> Unit,
    onToggleFavoriteCity: (City) -> Unit,
    onMoveFavorite: (City, Boolean) -> Unit,
    onRemoveFavorite: (City) -> Unit,
    onRefreshFavorites: () -> Unit,
    onRename: (City, String) -> Unit,
    onSetDefaultCity: (City) -> Unit,
    onOpenSearch: () -> Unit,
    onClose: () -> Unit,
) {
    val st = state.settings
    val s = strings(st)
    val x = xs(st)
    var renaming by remember { mutableStateOf<City?>(null) }
    var newName by remember { mutableStateOf("") }
    // Refresh saved cities' temperatures each time the sheet opens.
    LaunchedEffect(Unit) { onRefreshFavorites() }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Luna.BgDeep.copy(alpha = 0.88f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.TopCenter,
    ) {
        val listMax = (maxHeight * 0.62f).coerceIn(200.dp, 480.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .horizontalSafeInsets()
                .padding(18.dp)
                .lunaGlass(28.dp)
                .clickable(enabled = false) {}
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.navCities, color = Luna.Content, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).semantics { contentDescription = s.sClose }.clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = Luna.Content, fontSize = 16.sp)
                }
            }
            Text(
                "${s.currentCity}: $currentCityName", color = Luna.Accent, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            // Prominent search entry: this sheet is where users look for it, so it
            // must not show only the default cities with no way to search.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Luna.AccentSoft, RoundedCornerShape(18.dp))
                    .border(1.dp, Luna.StrokeCyanC, RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .semantics { contentDescription = s.searchTitle },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LIcon(LunaPaths.SEARCH, Luna.Accent, iconSize = 19.dp, strokeWidth = 1.8f)
                Spacer(Modifier.width(10.dp))
                Text(s.searchHint, color = Luna.TextMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = listMax)) {
                item { OverlayHeader(s.favoritesTitle) }
                if (state.favorites.isEmpty()) {
                    item {
                        Text(s.favoritesEmpty, color = Luna.TextMuted, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 6.dp))
                    }
                } else {
                    itemsIndexed(state.favorites) { idx, city ->
                        FavoriteRow(
                            city = city,
                            info = state.favInfo[favKey(city)],
                            st = st,
                            isCurrent = state.report?.city?.let { FavoritesStore.same(it, city) } == true,
                            canUp = idx > 0,
                            canDown = idx < state.favorites.lastIndex,
                            isDefault = state.defaultKey == favKey(city),
                            onSetDefault = { onSetDefaultCity(city) },
                            onClick = { onSelectCity(city) },
                            onRemove = { onRemoveFavorite(city) },
                            onRename = {
                                renaming = city
                                newName = city.name
                            },
                            onMoveUp = { onMoveFavorite(city, true) },
                            onMoveDown = { onMoveFavorite(city, false) },
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(10.dp))
                    OverlayHeader(s.popularHeader)
                }
                items(POPULAR_IRAN_CITIES) { city ->
                    CityRow(
                        city = city, st = st,
                        isFav = state.favorites.any { FavoritesStore.same(it, city) },
                        onToggleFav = { onToggleFavoriteCity(city) },
                    ) { onSelectCity(city) }
                }
            }
        }
    }
    renaming?.let { city ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(x.renameCity) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it.take(60) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    onRename(city, newName)
                    renaming = null
                }) { Text(x.ok) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(x.cancel) } },
        )
    }
}

@Composable
internal fun OverlayHeader(text: String) {
    Text(text, color = Luna.TextMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}

@Composable
internal fun FavoriteRow(
    city: City,
    info: FavInfo?,
    st: AppSettings,
    isCurrent: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    isDefault: Boolean,
    onSetDefault: () -> Unit,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(
                if (isCurrent) Luna.GlassPressed else Luna.Content.copy(alpha = 0.06f),
                RoundedCornerShape(18.dp),
            )
            .border(1.dp, if (isCurrent) Luna.StrokeCyanC else Luna.StrokeB, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(info?.let { wmoInfo(it.weatherCode, it.isDay).emoji } ?: "⭐", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    IranCities.displayName(city, st.isFa, keepCustomName = true), color = Luna.Content, fontSize = 14.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDefault) {
                    // LOC-06 marker: this is the city the app opens on.
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .background(Luna.Gold.copy(alpha = 0.20f), RoundedCornerShape(50))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(xs(st).defaultCity, color = Luna.Gold, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                if (isCurrent) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(6.dp).background(Luna.Teal, androidx.compose.foundation.shape.CircleShape))
                }
            }
            val subtitle = IranCities.displaySubtitle(city, st.isFa)
            if (subtitle.isNotBlank()) Text(subtitle, color = Luna.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // DSG-08: no live value yet is shown as unavailable, never blank or invented.
        Text(
            info?.let { Fmt.temp(it.temperature, st) } ?: "—",
            color = Luna.Content, fontSize = 18.sp, fontWeight = FontWeight.Medium,
        )
        val defaultLabel = if (isDefault) xs(st).unsetDefault else xs(st).setDefault
        Box(
            Modifier.size(40.dp).semantics { contentDescription = defaultLabel }.clickable(onClick = onSetDefault),
            contentAlignment = Alignment.Center,
        ) {
            Text("⌂", color = if (isDefault) Luna.Gold else Luna.Lavender, fontSize = 19.sp)
        }
        val renameLabel = xs(st).rename
        Box(
            Modifier.size(40.dp).semantics { contentDescription = renameLabel }.clickable(onClick = onRename),
            contentAlignment = Alignment.Center,
        ) {
            Text("✎", color = Luna.Lavender, fontSize = 17.sp)
        }
        // Reorder within the saved list (order persists and drives this sheet).
        Column {
            Box(
                Modifier.size(26.dp).clickable(enabled = canUp, onClick = onMoveUp),
                contentAlignment = Alignment.Center,
            ) {
                LIcon(
                    LunaPaths.CHEVRON, if (canUp) Luna.Lavender else Luna.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.graphicsLayer { rotationZ = -90f }, iconSize = 15.dp, strokeWidth = 2f,
                )
            }
            Box(
                Modifier.size(26.dp).clickable(enabled = canDown, onClick = onMoveDown),
                contentAlignment = Alignment.Center,
            ) {
                LIcon(
                    LunaPaths.CHEVRON, if (canDown) Luna.Lavender else Luna.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.graphicsLayer { rotationZ = 90f }, iconSize = 15.dp, strokeWidth = 2f,
                )
            }
        }
        Box(Modifier.size(40.dp).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
            LIcon(LunaPaths.STAR, Luna.Gold, iconSize = 20.dp, strokeWidth = 1.6f, fill = Luna.Gold)
        }
    }
}

@Composable
internal fun SearchOverlay(
    state: IWeatherUiState,
    onQueryChange: (String) -> Unit,
    onSelectCity: (City) -> Unit,
    onToggleFavoriteCity: (City) -> Unit,
    onClose: () -> Unit,
) {
    val st = state.settings
    val s = strings(st)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Luna.BgDeep.copy(alpha = 0.88f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.TopCenter,
    ) {
        val listMax = (maxHeight * 0.55f).coerceIn(160.dp, 340.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .horizontalSafeInsets()
                .padding(18.dp)
                .lunaGlass(28.dp)
                .clickable(enabled = false) {}
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.searchTitle, color = Luna.Content, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).semantics { contentDescription = s.sClose }.clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = Luna.Content, fontSize = 16.sp)
                }
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text(s.searchHint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            if (state.searching) {
                Text(s.searching, color = Luna.TextSoft, fontSize = 13.sp)
            }
            if (searchNotice(state.searching, state.searchOnlineFailed, state.searchResults.size, state.query.trim().length) == SearchNotice.ONLINE_UNAVAILABLE) {
                Text(xs(st).searchOnlineUnavailable, color = Luna.Warning, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
            }
            LazyColumn(modifier = Modifier.heightIn(max = listMax)) {
                if (state.query.isBlank()) {
                    if (state.recent.isNotEmpty()) {
                        item { OverlayHeader(xs(st).recent) }
                        items(state.recent) { city ->
                            CityRow(
                                city = city, st = st,
                                isFav = state.favorites.any { FavoritesStore.same(it, city) },
                                onToggleFav = { onToggleFavoriteCity(city) },
                            ) { onSelectCity(city) }
                        }
                    }
                    item { OverlayHeader(s.popularCities) }
                    items(POPULAR_IRAN_CITIES) { city ->
                        CityRow(
                            city = city, st = st,
                            isFav = state.favorites.any { FavoritesStore.same(it, city) },
                            onToggleFav = { onToggleFavoriteCity(city) },
                        ) { onSelectCity(city) }
                    }
                } else {
                    items(state.searchResults) { city ->
                        CityRow(
                            city = city, st = st,
                            isFav = state.favorites.any { FavoritesStore.same(it, city) },
                            onToggleFav = { onToggleFavoriteCity(city) },
                        ) { onSelectCity(city) }
                    }
                    if (searchNotice(state.searching, state.searchOnlineFailed, state.searchResults.size, state.query.trim().length) == SearchNotice.NOT_FOUND) {
                        item {
                            Text(s.cityNotFound, color = Luna.Warning, fontSize = 13.sp)
                        }
                    }
                    if (!state.searching && state.searchResults.isEmpty() && state.query.trim().length == 1) {
                        item {
                            Text(xs(st).searchTypeMore, color = Luna.TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CityRow(
    city: City,
    st: AppSettings,
    isFav: Boolean = false,
    onToggleFav: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(Luna.Content.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .border(1.dp, Luna.StrokeB, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LIcon(LunaPaths.PIN, Luna.Accent, iconSize = 18.dp, strokeWidth = 1.7f)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(IranCities.displayName(city, st.isFa), color = Luna.Content, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = IranCities.displaySubtitle(city, st.isFa)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = Luna.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Save/remove this city in the locations list without switching to it.
        if (onToggleFav != null) {
            Box(Modifier.size(40.dp).clickable(onClick = onToggleFav), contentAlignment = Alignment.Center) {
                LIcon(
                    LunaPaths.STAR,
                    tint = if (isFav) Luna.Gold else Luna.TextMuted,
                    iconSize = 19.dp, strokeWidth = 1.6f,
                    fill = if (isFav) Luna.Gold else null,
                )
            }
        }
    }
}
