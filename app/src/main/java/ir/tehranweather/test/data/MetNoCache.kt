package ir.tehranweather.test.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** One saved Locationforecast answer with the validators the terms ask us to honour. */
@Serializable
data class MetNoEntry(
    val url: String,
    val body: String,
    /** Expires header as epoch millis: no request for this URL before then. */
    val expiresAtMillis: Long,
    /** Last-Modified header verbatim, sent back as If-Modified-Since. */
    val lastModified: String? = null,
    val fetchedAtMillis: Long = 0L,
)

/** What came back from one GET. [code] 0 means the request itself failed (no network, timeout, TLS). */
data class MetNoResponse(
    val code: Int,
    val body: String? = null,
    val expires: String? = null,
    val lastModified: String? = null,
    val retryAfter: String? = null,
)

/**
 * The only way the app talks to api.met.no: one conditional GET per URL at most once per Expires period,
 * answers kept on device. Pure logic (no Android, no OkHttp) so it is unit-tested; the repository plugs in
 * the HTTP call and the file store.
 */
class MetNoSource(
    private val transport: (url: String, ifModifiedSince: String?) -> MetNoResponse,
    private val load: (url: String) -> MetNoEntry?,
    private val save: (MetNoEntry) -> Unit,
    private val log: (String) -> Unit = {},
) {
    companion object {
        /** Used when an answer carries no usable Expires header. */
        const val DEFAULT_TTL_MS = 30L * 60 * 1000
        /** Pause after 429 Too Many Requests when no Retry-After is given. */
        const val THROTTLE_MS = 15L * 60 * 1000
        /** Pause after a failed request (5xx, network) so a retry loop never hammers the service. */
        const val ERROR_BACKOFF_MS = 5L * 60 * 1000
        /** A saved answer older than this is not shown anymore. */
        const val STALE_MAX_MS = 24L * 3600 * 1000

        private val json = Json { ignoreUnknownKeys = true }
        fun encode(e: MetNoEntry): String = json.encodeToString(MetNoEntry.serializer(), e)
        fun decode(s: String): MetNoEntry? = runCatching { json.decodeFromString(MetNoEntry.serializer(), s) }.getOrNull()

        fun parseHttpDate(s: String?): Long? {
            if (s.isNullOrBlank()) return null
            return runCatching {
                SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }.parse(s.trim())!!.time
            }.getOrNull()
        }

        fun formatHttpDate(t: Long): String =
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }.format(Date(t))
    }

    private val holdUntil = HashMap<String, Long>()

    /** Whether the last fetch reported 203 (this product version is deprecated). */
    @Volatile var deprecatedWarning: Boolean = false
        private set

    /** The forecast body for [url]: the saved one while it has not expired, otherwise a conditional GET. */
    @Synchronized
    fun body(url: String, nowMillis: Long): String? {
        val saved = load(url)?.takeIf { it.url == url }
        if (saved != null && nowMillis < saved.expiresAtMillis) return saved.body
        // Paused after 429/errors with nothing saved: do not ask again yet.
        if (nowMillis < (holdUntil[url] ?: Long.MIN_VALUE)) return saved?.body?.takeIf { nowMillis - saved.fetchedAtMillis < STALE_MAX_MS }
        val r = transport(url, saved?.lastModified)
        val expires = parseHttpDate(r.expires)?.takeIf { it > nowMillis }
        return when {
            (r.code == 200 || r.code == 203) && !r.body.isNullOrBlank() -> {
                if (r.code == 203) {
                    deprecatedWarning = true
                    log("met.no answered 203: this Locationforecast version is deprecated")
                }
                save(MetNoEntry(url, r.body, expires ?: (nowMillis + DEFAULT_TTL_MS), r.lastModified ?: saved?.lastModified, nowMillis))
                r.body
            }
            r.code == 304 && saved != null -> {
                save(saved.copy(expiresAtMillis = expires ?: (nowMillis + DEFAULT_TTL_MS), lastModified = r.lastModified ?: saved.lastModified))
                saved.body
            }
            r.code == 429 -> {
                val wait = r.retryAfter?.trim()?.toLongOrNull()?.let { it * 1000 } ?: parseHttpDate(r.retryAfter)?.minus(nowMillis) ?: THROTTLE_MS
                log("met.no answered 429; pausing")
                hold(saved, url, nowMillis + wait.coerceAtLeast(THROTTLE_MS))
                saved?.body?.takeIf { nowMillis - saved.fetchedAtMillis < STALE_MAX_MS }
            }
            else -> {
                log("met.no request failed: " + (if (r.code == 0) "network" else "HTTP " + r.code))
                hold(saved, url, nowMillis + ERROR_BACKOFF_MS)
                saved?.body?.takeIf { nowMillis - saved.fetchedAtMillis < STALE_MAX_MS }
            }
        }
    }

    /** Remembers not to ask again before [until]; keeps the saved body (if any) for offline use. */
    private fun hold(saved: MetNoEntry?, url: String, until: Long) {
        holdUntil[url] = until
        if (saved != null) save(saved.copy(expiresAtMillis = until))
    }
}
