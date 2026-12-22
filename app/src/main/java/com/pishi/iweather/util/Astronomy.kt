package com.pishi.iweather.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class MoonInfo(val nameFa: String, val nameEn: String, val emoji: String, val illuminationPercent: Int, val ageDays: Double)
data class Twilight(val dawn: LocalDateTime?, val dusk: LocalDateTime?)

/**
 * On-device astronomy, computed from well-known solar/lunar math (SunCalc-style
 * solar position + synodic lunar cycle). No network, no fake data: twilight
 * times are accurate to a few minutes; moon phase/illumination are standard
 * approximations used by calendar apps.
 */
object Astronomy {

    // ---------- Moon ----------
    private const val SYNODIC = 29.530588853
    private val NEW_MOON_EPOCH_DAY: Long = LocalDate.of(2000, 1, 6).toEpochDay() // new moon 2000-01-06 18:14 UTC

    fun moonPhase(date: LocalDate): MoonInfo {
        val daysSince = (date.toEpochDay() - NEW_MOON_EPOCH_DAY).toDouble() - 0.26 // noon of `date` vs 18:14 UTC reference
        var age = daysSince % SYNODIC
        if (age < 0) age += SYNODIC
        val frac = age / SYNODIC
        val illumination = ((1 - cos(2 * PI * frac)) / 2 * 100).toInt()
        val sector = floor(frac * 8 + 0.5).toInt() % 8
        val (name, nameEn, emoji) = when (sector) {
            0 -> Triple("ماه نو", "New moon", "🌑")
            1 -> Triple("هلال افزاینده", "Waxing crescent", "🌒")
            2 -> Triple("تربیع اول", "First quarter", "🌓")
            3 -> Triple("کوژ افزاینده", "Waxing gibbous", "🌔")
            4 -> Triple("ماه کامل", "Full moon", "🌕")
            5 -> Triple("کوژ کاهنده", "Waning gibbous", "🌖")
            6 -> Triple("تربیع آخر", "Last quarter", "🌗")
            else -> Triple("هلال کاهنده", "Waning crescent", "🌘")
        }
        return MoonInfo(name, nameEn, emoji, illumination, (age * 10).toInt() / 10.0)
    }

    // ---------- Sun (SunCalc algorithm) ----------
    private val RAD = PI / 180.0
    private const val DAY_MS = 86_400_000.0
    private const val J1970 = 2440588.0
    private const val J2000 = 2451545.0
    private val OBLIQUITY = RAD * 23.4397
    private const val J0 = 0.0009

    private fun toJulian(ms: Double) = ms / DAY_MS - 0.5 + J1970
    private fun fromJulian(j: Double) = (j + 0.5 - J1970) * DAY_MS
    private fun toDays(ms: Double) = toJulian(ms) - J2000
    private fun solarMeanAnomaly(d: Double) = RAD * (357.5291 + 0.98560028 * d)
    private fun eclipticLongitude(m: Double): Double {
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m))
        val p = RAD * 102.9372
        return m + c + p + PI
    }
    private fun declination(l: Double) = asin(sin(OBLIQUITY) * sin(l))
    private fun julianCycle(d: Double, lw: Double) = round(d - J0 - lw / (2 * PI))
    private fun approxTransit(ht: Double, lw: Double, n: Double) = J0 + (ht + lw) / (2 * PI) + n
    private fun solarTransitJ(ds: Double, m: Double, l: Double) =
        J2000 + ds + 0.0053 * sin(m) - 0.0069 * sin(2 * l)
    private fun hourAngle(h: Double, phi: Double, dec: Double): Double? {
        val v = (sin(h) - sin(phi) * sin(dec)) / (cos(phi) * cos(dec))
        if (v < -1 || v > 1) return null // polar day/night: event does not occur
        return acos(v)
    }
    private fun getSetJ(h: Double, lw: Double, phi: Double, dec: Double, n: Double, m: Double, l: Double): Double? {
        val w = hourAngle(h, phi, dec) ?: return null
        val ds = approxTransit(w, lw, n)
        return solarTransitJ(ds, m, l)
    }

    /** Civil twilight (sun 6 degrees below the horizon) for [date], in location-local time. */
    fun civilTwilight(date: LocalDate, lat: Double, lon: Double, utcOffsetSec: Int): Twilight =
        sunCrossing(date, lat, lon, utcOffsetSec, -6.0)

    /** Morning (dawn) and evening (dusk) times at which the sun's centre crosses [altitudeDeg]. */
    fun sunCrossing(date: LocalDate, lat: Double, lon: Double, utcOffsetSec: Int, altitudeDeg: Double): Twilight {
        val noonUtcMs = date.atTime(12, 0).toEpochSecond(ZoneOffset.UTC) * 1000.0
        val lw = RAD * (-lon)
        val phi = RAD * lat
        val d = toDays(noonUtcMs)
        val n = julianCycle(d, lw)
        val ds = approxTransit(0.0, lw, n)
        val m = solarMeanAnomaly(ds)
        val l = eclipticLongitude(m)
        val dec = declination(l)
        val jNoon = solarTransitJ(ds, m, l)
        val jDusk = getSetJ(altitudeDeg * RAD, lw, phi, dec, n, m, l)
        val offset = ZoneOffset.ofTotalSeconds(utcOffsetSec)
        fun toLocal(j: Double?) = j?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(fromJulian(it).toLong()), offset) }
        val dusk = toLocal(jDusk)
        val dawn = if (jDusk != null) toLocal(jNoon - (jDusk - jNoon)) else null
        return Twilight(dawn, dusk)
    }

    // ---------- Moon rise / set (SunCalc algorithm) ----------

    private fun moonAltitude(ms: Double, lat: Double, lon: Double): Double {
        val d = toDays(ms)
        val meanLon = RAD * (218.316 + 13.176396 * d)
        val anomaly = RAD * (134.963 + 13.064993 * d)
        val meanDist = RAD * (93.272 + 13.229350 * d)
        val l = meanLon + RAD * 6.289 * sin(anomaly)
        val b = RAD * 5.128 * sin(meanDist)
        val ra = atan2(sin(l) * cos(OBLIQUITY) - tan(b) * sin(OBLIQUITY), cos(l))
        val dec = asin(sin(b) * cos(OBLIQUITY) + cos(b) * sin(OBLIQUITY) * sin(l))
        val hourAngle = RAD * (280.16 + 360.9856235 * d) - RAD * (-lon) - ra
        val phi = RAD * lat
        val h = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(hourAngle))
        val clamped = if (h < 0) 0.0 else h
        return h + 0.0002967 / tan(clamped + 0.00312536 / (clamped + 0.08901179))
    }

    /** Moonrise and moonset on the local [date]; either may be null when it does not happen that day. */
    fun moonTimes(date: LocalDate, lat: Double, lon: Double, utcOffsetSec: Int): Pair<LocalDateTime?, LocalDateTime?> {
        val offset = ZoneOffset.ofTotalSeconds(utcOffsetSec)
        val start = date.atStartOfDay().toEpochSecond(offset) * 1000.0
        val hc = 0.133 * RAD
        fun alt(hours: Double) = moonAltitude(start + hours * 3_600_000.0, lat, lon) - hc
        var h0 = alt(0.0)
        var rise: Double? = null
        var set: Double? = null
        var i = 1
        while (i <= 23) {
            val h1 = alt(i.toDouble())
            val h2 = alt(i + 1.0)
            val a = (h0 + h2) / 2 - h1
            val b = (h2 - h0) / 2
            val xe = -b / (2 * a)
            val ye = (a * xe + b) * xe + h1
            val disc = b * b - 4 * a * h1
            if (disc >= 0) {
                val dx = sqrt(disc) / (abs(a) * 2)
                var x1 = xe - dx
                val x2 = xe + dx
                var roots = 0
                if (abs(x1) <= 1) roots++
                if (abs(x2) <= 1) roots++
                if (x1 < -1) x1 = x2
                if (roots == 1) {
                    if (h0 < 0) rise = i + x1 else set = i + x1
                } else if (roots == 2) {
                    rise = i + if (ye < 0) x2 else x1
                    set = i + if (ye < 0) x1 else x2
                }
            }
            if (rise != null && set != null) break
            h0 = h2
            i += 2
        }
        fun toLocal(hours: Double?) =
            hours?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli((start + it * 3_600_000.0).toLong()), offset) }
        return toLocal(rise) to toLocal(set)
    }
}
