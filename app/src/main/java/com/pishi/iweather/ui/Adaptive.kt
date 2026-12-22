package com.pishi.iweather.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * DSG-06: width classes driving the adaptive layout. Breakpoints follow the
 * Material window-size classes (compact < 600dp, medium 600–839dp,
 * expanded >= 840dp) so tablets, foldables and free-form windows get a
 * two-column card grid instead of a stretched single column, and landscape
 * phones keep a readable measure. Pure decisions, unit-tested.
 */
enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

fun widthClassFor(widthDp: Int): WidthClass = when {
    widthDp >= 840 -> WidthClass.EXPANDED
    widthDp >= 600 -> WidthClass.MEDIUM
    else -> WidthClass.COMPACT
}

/** Card-grid columns for the home sections. */
fun gridColumnsFor(widthClass: WidthClass): Int = when (widthClass) {
    WidthClass.EXPANDED -> 2
    WidthClass.MEDIUM, WidthClass.COMPACT -> 1
}

/** Max content measure: never a stretched single column on wide screens. */
fun contentMaxWidthDp(widthClass: WidthClass): Int = when (widthClass) {
    WidthClass.EXPANDED -> 1100
    WidthClass.MEDIUM -> 720
    WidthClass.COMPACT -> 640
}

/**
 * Hero scene measure. The scene is 1104x660, so on short landscape screens an
 * uncapped width would push the whole first screen into the illustration;
 * the height term keeps the hero a header, not the page. Pure.
 */
fun heroMaxWidthDp(widthDp: Int, heightDp: Int): Int {
    val byClass = contentMaxWidthDp(widthClassFor(widthDp)).coerceAtMost(720)
    val byHeight = if (heightDp in 1 until 520) (heightDp * 1.35f).toInt() else Int.MAX_VALUE
    return minOf(byClass, byHeight).coerceAtLeast(280)
}

/**
 * DSG-05: horizontal safe-drawing insets (display cutout / rounded corners in
 * landscape) without touching the vertical insets each screen already owns.
 */
@Composable
fun Modifier.horizontalSafeInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
