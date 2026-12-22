package com.pishi.iweather.data

/**
 * DAT-01: the provider-agnostic boundary of the data layer.
 *
 * Everything above this interface (ViewModel, workers, widgets, cache store)
 * speaks only in domain models ([City], [WeatherReport]) and the opaque
 * [ProviderPayload]. Which service actually supplies the data — today
 * Open-Meteo — is decided in exactly one place, [WeatherProviders.default],
 * so a second provider can be added or swapped without touching the UI.
 */

/**
 * Opaque provider payload, persisted verbatim as the offline cache.
 * Only the provider that produced it interprets these documents; consumers
 * store and hand them back untouched. [airJson] is null when the provider
 * returned no air-quality document (best-effort section).
 */
data class ProviderPayload(val forecastJson: String, val airJson: String?)

interface WeatherProvider {
    /** Human-readable provider name, stored with every dataset as provenance (DAT-07). */
    val sourceName: String

    /** Fetches current + hourly + daily (+ air, best-effort) for [city] as one payload. */
    suspend fun fetchPayload(city: City): ProviderPayload

    /**
     * Pure parse of a previously fetched [payload] into domain models (also used
     * for the offline cache). [meta] carries the provenance stored with the cache;
     * when absent it is derived from the payload itself.
     */
    fun parseReport(
        city: City,
        payload: ProviderPayload,
        fetchedAtMillis: Long,
        meta: CacheMeta? = null,
    ): WeatherReport

    /** City search for the location picker; results are domain [City] values. */
    suspend fun searchCities(query: String, language: String = "fa"): List<City>

    /** Convenience: fetch + parse in one step. */
    suspend fun fetchReport(city: City): WeatherReport =
        parseReport(city, fetchPayload(city), System.currentTimeMillis())
}

/** The single place that chooses the concrete provider. */
object WeatherProviders {
    /** Source name of the default provider; also the fallback for pre-provenance caches. */
    const val DEFAULT_SOURCE = "Open-Meteo"

    fun default(): WeatherProvider = WeatherApi()
}
