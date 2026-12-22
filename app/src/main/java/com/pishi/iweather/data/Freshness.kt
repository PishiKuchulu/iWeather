package com.pishi.iweather.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Cached data older than this is flagged as old in the UI. */
const val OLD_DATA_MILLIS = 6 * 60 * 60_000L

/**
 * DAT-08: separate TTL per section. A section inside its TTL is shown as fresh
 * and does not trigger a refetch; the first expired section triggers one.
 */
const val CURRENT_TTL_MILLIS = 15 * 60_000L
const val HOURLY_TTL_MILLIS = 60 * 60_000L
const val DAILY_TTL_MILLIS = 3 * 60 * 60_000L
const val AIR_TTL_MILLIS = 60 * 60_000L

enum class WeatherSection(val ttlMillis: Long) {
    CURRENT(CURRENT_TTL_MILLIS),
    HOURLY(HOURLY_TTL_MILLIS),
    DAILY(DAILY_TTL_MILLIS),
    AIR(AIR_TTL_MILLIS),
}

/** Fetch moment stored with this section (DAT-07); null when the section has no payload. */
fun WeatherReport.sectionFetchedAtMillis(section: WeatherSection): Long? = when (section) {
    WeatherSection.CURRENT -> sectionFetchedAt.current
    WeatherSection.HOURLY -> sectionFetchedAt.hourly
    WeatherSection.DAILY -> sectionFetchedAt.daily
    WeatherSection.AIR -> sectionFetchedAt.air
}

fun WeatherReport.sectionAgeMillis(section: WeatherSection, nowMillis: Long): Long? =
    sectionFetchedAtMillis(section)?.let { nowMillis - it }

/**
 * True when this section is past its own TTL. A section with no stored payload
 * (air quality is best-effort) is not "stale": its absence alone never forces a
 * refetch loop; the other sections' TTLs still govern the refresh decision.
 */
fun WeatherReport.isSectionStale(section: WeatherSection, nowMillis: Long): Boolean {
    val age = sectionAgeMillis(section, nowMillis) ?: return false
    return age >= section.ttlMillis
}

fun WeatherReport.staleSections(nowMillis: Long): Set<WeatherSection> =
    WeatherSection.entries.filter { isSectionStale(it, nowMillis) }.toSet()

/** Refresh decision for resume/reconnect: refetch only when some section expired. */
fun WeatherReport.needsRefresh(nowMillis: Long): Boolean = staleSections(nowMillis).isNotEmpty()

/**
 * BHV-09: the city's real zone when the provider named one, so DST transitions
 * after the fetch are honoured; the fixed fetch-time offset only for old caches
 * that never stored a zone id (or a zone id this device does not know).
 */
fun WeatherReport.zone(): ZoneId =
    timeZoneId?.let { id -> runCatching { ZoneId.of(id) }.getOrNull() }
        ?: ZoneOffset.ofTotalSeconds(utcOffsetSec)

/** City-local date-time for an epoch moment, in the city's own zone (BHV-08/09). */
fun WeatherReport.cityLocalAt(epochMillis: Long): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone())

/**
 * BHV-09: the provider's own "current" timestamp as an epoch moment. This is the
 * anchor that keeps the displayed city clock correct even when the device clock
 * is wrong: provider time + monotonic elapsed, never the wall clock. Null when
 * the payload carried no parseable current time.
 */
fun providerNowEpochMillis(report: WeatherReport): Long? {
    val local = local(report.current.timeIso) ?: return null
    return runCatching { local.atZone(report.zone()).toInstant().toEpochMilli() }.getOrNull()
}

/**
 * BHV-09: "now" derived from a provider-time anchor and monotonic elapsed time
 * (SystemClock.elapsedRealtime on device). Changing the device clock mid-session
 * cannot move the displayed city time. Without an anchor (nothing fetched yet
 * this session) the wall clock is the only source and is used as-is.
 */
fun anchoredNowMillis(
    anchorEpochMillis: Long?,
    anchorElapsedMillis: Long,
    elapsedNowMillis: Long,
    wallNowMillis: Long,
): Long {
    if (anchorEpochMillis == null) return wallNowMillis
    val elapsed = elapsedNowMillis - anchorElapsedMillis
    if (elapsed < 0) return wallNowMillis // monotonic clock reset (reboot): anchor is meaningless
    return anchorEpochMillis + elapsed
}

/**
 * BHV-09: true when the city has crossed midnight since this report's "current"
 * snapshot, so today/yesterday labels and the daily list must be re-derived
 * (aged + refetched) without an app restart. Pure.
 */
fun WeatherReport.needsDayRollover(nowMillis: Long): Boolean {
    val cityToday: LocalDate = cityLocalAt(nowMillis).toLocalDate()
    val currentDate = local(current.timeIso)?.toLocalDate()
    if (currentDate != null && cityToday.isAfter(currentDate)) return true
    val firstDay = daily.firstOrNull()?.dateIso?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }
    return firstDay != null && cityToday.isAfter(firstDay)
}

private fun local(iso: String): LocalDateTime? =
    runCatching { LocalDateTime.parse(iso, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }.getOrNull()

/**
 * Moves a cached report forward to [nowMillis]: past hours and past days are dropped, "current"
 * is taken from the matching hourly slot once the current snapshot is over an hour old, and
 * values that cannot be carried forward (air snapshot, yesterday comparison) are removed once
 * THEIR section is old (DAT-08). Pure and idempotent.
 */
fun WeatherReport.agedTo(nowMillis: Long): WeatherReport {
    // BHV-09: age in the city's real zone so a DST shift does not misplace "today".
    val now = cityLocalAt(nowMillis)
    val hourStart = now.truncatedTo(ChronoUnit.HOURS)
    val today = now.toLocalDate().toString()
    val currentAge = sectionAgeMillis(WeatherSection.CURRENT, nowMillis) ?: (nowMillis - fetchedAtMillis)
    val hourlyAge = sectionAgeMillis(WeatherSection.HOURLY, nowMillis) ?: (nowMillis - fetchedAtMillis)
    val airAge = sectionAgeMillis(WeatherSection.AIR, nowMillis)
    val hours = hourly.dropWhile { local(it.timeIso)?.isBefore(hourStart) == true }
    val days = daily.filter { it.dateIso >= today }.ifEmpty { daily }
    val slot = hours.firstOrNull()
    val currentOld = currentAge > 60 * 60_000L
    val hourlyOld = hourlyAge > 60 * 60_000L
    val nextCurrent = if (currentOld && slot != null) {
        current.copy(
            temperature = slot.temperature, feelsLike = slot.feelsLike, humidity = slot.humidity,
            isDay = slot.isDay, weatherCode = slot.weatherCode, windSpeed = slot.windSpeed,
            windDirection = slot.windDirection, windGusts = slot.windGusts, cloudCover = slot.cloudCover,
            dewPoint = slot.dewPoint, pressure = slot.pressure, precipitation = slot.precipitationMm,
            timeIso = slot.timeIso,
        )
    } else {
        current
    }
    return copy(
        current = nextCurrent,
        hourly = hours,
        daily = days,
        air = if (airAge != null && airAge > OLD_DATA_MILLIS) null else air,
        nowcast = nowcast.filter { step -> local(step.timeIso)?.isBefore(now.minusMinutes(14)) != true },
        yesterdayTemp = if (hourlyOld) null else yesterdayTemp,
        past24hPrecipMm = if (hourlyOld) null else past24hPrecipMm,
    )
}
