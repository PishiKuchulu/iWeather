package com.pishi.iweather.data

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * BHV-11: moving more than about 5 km from the place the shown report belongs to
 * makes that report describe somewhere else, so it is refetched. Below the
 * threshold nothing is refetched (city-level weather does not change, and the
 * coarse fix jitters by hundreds of metres on its own).
 */
const val REFETCH_DISTANCE_KM = 5.0

/** Great-circle distance in kilometres (haversine, mean Earth radius). Pure. */
fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthKm = 6371.0088
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * earthKm * asin(sqrt(a).coerceAtMost(1.0))
}

fun distanceKm(a: City, lat: Double, lon: Double): Double =
    distanceKm(a.latitude, a.longitude, lat, lon)

/**
 * Pure BHV-11 decision for an automatic location check (resume): refetch only
 * when the shown city IS the current-location city and the device has moved
 * beyond the threshold. A city the user picked manually is never yanked away.
 */
fun shouldRefetchForMove(shownCity: City?, shownIsMyLocation: Boolean, lat: Double, lon: Double): Boolean {
    if (!shownIsMyLocation || shownCity == null) return false
    return distanceKm(shownCity, lat, lon) > REFETCH_DISTANCE_KM
}
