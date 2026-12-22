package com.pishi.iweather.widget

import com.pishi.iweather.data.CURRENT_TTL_MILLIS
import com.pishi.iweather.data.OLD_DATA_MILLIS
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.Fmt

/** The layout a widget instance actually renders, after responsive sizing. */
enum class WidgetLayoutKind { SMALL, MEDIUM, LARGE, LARGE_TALL }

/**
 * WDG-05: responsive layout choice from the instance's real size (dp, from
 * AppWidgetManager options), not just the provider it was placed as — a small
 * widget stretched wide renders the medium layout, a medium stretched tall
 * renders the large one, and so on. Unknown size (0) falls back to the
 * provider's own layout. Pure.
 */
fun widgetLayoutFor(providerSize: WidgetSize, widthDp: Int, heightDp: Int): WidgetLayoutKind {
    if (widthDp <= 0 || heightDp <= 0) {
        return when (providerSize) {
            WidgetSize.SMALL -> WidgetLayoutKind.SMALL
            WidgetSize.MEDIUM -> WidgetLayoutKind.MEDIUM
            WidgetSize.LARGE -> WidgetLayoutKind.LARGE
        }
    }
    return when {
        widthDp >= 250 && heightDp >= 200 -> WidgetLayoutKind.LARGE_TALL
        widthDp >= 250 && heightDp >= 160 -> WidgetLayoutKind.LARGE
        widthDp >= 180 && heightDp >= 90 -> WidgetLayoutKind.MEDIUM
        else -> WidgetLayoutKind.SMALL
    }
}

/** WDG-07: how the shown widget data must be labelled. */
enum class WidgetDataState { FRESH, STALE, OLD, NO_DATA }

/**
 * Fresh inside the current-section TTL (DAT-08), stale past it, old past the
 * 6-hour flag (BHV-05). No report is its own explicit state — the widget
 * never invents values to fill the space. Pure.
 */
fun widgetDataState(hasReport: Boolean, fetchedAtMillis: Long, nowMillis: Long): WidgetDataState {
    if (!hasReport) return WidgetDataState.NO_DATA
    val age = nowMillis - fetchedAtMillis
    return when {
        age <= CURRENT_TTL_MILLIS -> WidgetDataState.FRESH
        age <= OLD_DATA_MILLIS -> WidgetDataState.STALE
        else -> WidgetDataState.OLD
    }
}

/** Compact age for the stale label: "45m" / "3h" / "2d", digits per setting. Pure. */
fun widgetAgeText(ageMillis: Long, st: AppSettings): String {
    val minutes = (ageMillis / 60_000L).coerceAtLeast(0)
    return when {
        minutes < 60 -> "${Fmt.num(minutes, st)}m"
        minutes < 24 * 60 -> "${Fmt.num(minutes / 60, st)}h"
        else -> "${Fmt.num(minutes / (24 * 60), st)}d"
    }
}
