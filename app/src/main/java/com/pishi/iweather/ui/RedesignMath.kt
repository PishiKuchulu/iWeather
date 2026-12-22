package com.pishi.iweather.ui

import kotlin.math.max
import kotlin.math.min

/** Pure geometry for the reference-image charts; kept testable and data-honest. */
internal data class TempRangeSegment(val start: Float, val end: Float)

/**
 * Position of one day's [minTemp]..[maxTemp] segment inside the visible
 * forecast range. Reversed inputs are normalized; a flat forecast gets a
 * full-width segment instead of dividing by zero.
 */
internal fun tempRangeSegment(
    minTemp: Double,
    maxTemp: Double,
    globalMin: Double,
    globalMax: Double,
): TempRangeSegment {
    val lo = min(minTemp, maxTemp)
    val hi = max(minTemp, maxTemp)
    val gLo = min(globalMin, globalMax)
    val gHi = max(globalMin, globalMax)
    if (!lo.isFinite() || !hi.isFinite() || !gLo.isFinite() || !gHi.isFinite()) {
        return TempRangeSegment(0f, 0f)
    }
    val span = gHi - gLo
    if (span <= 0.0) return TempRangeSegment(0f, 1f)
    val start = ((lo - gLo) / span).toFloat().coerceIn(0f, 1f)
    val end = ((hi - gLo) / span).toFloat().coerceIn(0f, 1f)
    return TempRangeSegment(min(start, end), max(start, end))
}

/**
 * Semicircular AQI gauge fraction. The exact value and band remain labelled;
 * the arc saturates at the top of the useful scale (US 300, EU 120) so common
 * values stay legible instead of collapsing near zero on a 0..500 scale.
 */
internal fun aqiGaugeFraction(value: Int, us: Boolean): Float {
    val scaleMax = if (us) 300f else 120f
    return (value / scaleMax).coerceIn(0f, 1f)
}

/** Probability bars: unknown stays null (a visible gap), never an invented zero. */
internal fun precipBarFractions(probabilities: List<Int?>): List<Float?> =
    probabilities.map { it?.let { p -> (p / 100f).coerceIn(0f, 1f) } }

/** Exact 24 h expected precipitation only when every hour is known. */
internal fun precipExpectedMm(amountsMm: List<Double?>): Double? =
    if (amountsMm.isEmpty() || amountsMm.any { it == null || !it.isFinite() }) null
    else amountsMm.sumOf { it ?: 0.0 }

/** Exact maximum probability only when every hour is known. */
internal fun precipMaxProbability(probabilities: List<Int?>): Int? =
    if (probabilities.isEmpty() || probabilities.any { it == null }) null
    else probabilities.filterNotNull().maxOrNull()?.coerceIn(0, 100)
