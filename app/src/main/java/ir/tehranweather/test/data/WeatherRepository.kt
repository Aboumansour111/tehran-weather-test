package ir.tehranweather.test.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class WeatherRepository(private val cacheFile: File) {

    companion object {
        const val IRIMO_URL = "https://www.irimo.ir/far/index.php?module=web_directory&wd_id=701&id=1639"
        private const val ACCEPT_LANGUAGE = "fa-IR,fa;q=0.9,en;q=0.8"
        private val json = Json { ignoreUnknownKeys = true }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    data class RefreshOutcome(
        val snapshot: WeatherSnapshot?,
        val irimo: SourceStatus,
        val openMeteo: SourceStatus,
        val fromCache: Boolean,
    )

    suspend fun refresh(): RefreshOutcome = coroutineScope {
        val irimoJob = async(Dispatchers.IO) { fetchIrimo() }
        val omJob = async(Dispatchers.IO) { fetchOpenMeteo() }
        val irimo = irimoJob.await()
        val om = omJob.await()
        val omData = (om as? FetchResult.Ok)?.data
        val irimoData = (irimo as? FetchResult.Ok)?.data
        val now = System.currentTimeMillis()

        val snapshot = when {
            irimoData?.tempC != null -> WeatherSnapshot(
                source = Source.IRIMO,
                tempC = irimoData.tempC,
                feelsLikeC = omData?.apparentC, // irimo does not publish feels-like
                condition = irimoData.condition ?: omData?.weatherCode?.let(WeatherCodes::persian),
                humidity = irimoData.humidity ?: omData?.humidity,
                windKmh = irimoData.windKmh ?: omData?.windKmh,
                irimoForecast = irimoData.forecast,
                daily = omData?.daily.orEmpty(),
                fetchedAtMillis = now,
            )
            omData?.tempC != null -> WeatherSnapshot(
                source = Source.OPEN_METEO,
                tempC = omData.tempC,
                feelsLikeC = omData.apparentC,
                condition = WeatherCodes.persian(omData.weatherCode),
                humidity = omData.humidity,
                windKmh = omData.windKmh,
                irimoForecast = irimoData?.forecast.orEmpty(),
                daily = omData.daily,
                fetchedAtMillis = now,
            )
            else -> null
        }
        if (snapshot != null) {
            saveCache(snapshot)
            RefreshOutcome(snapshot, irimo.statusOf, om.statusOf, fromCache = false)
        } else {
            RefreshOutcome(loadCache(), irimo.statusOf, om.statusOf, fromCache = true)
        }
    }

    private fun fetchIrimo(): FetchResult<IrimoData> = timed(IRIMO_URL, irimo = true) { body ->
        val data = IrimoParser.parse(body)
        if (data.tempC == null) null to "صفحه پاسخ داد ولی دمای فعلی ندارد (-- یا خالی)" else data to null
    }

    private fun fetchOpenMeteo(): FetchResult<OpenMeteoData> = timed(OpenMeteoParser.URL, irimo = false) { body ->
        val data = OpenMeteoParser.parse(body)
        if (data.tempC == null && data.daily.isEmpty()) null to "پاسخ بدون داده" else data to null
    }

    private fun <T> timed(url: String, irimo: Boolean, parse: (String) -> Pair<T?, String?>): FetchResult<T> {
        val start = System.nanoTime()
        fun elapsed() = (System.nanoTime() - start) / 1_000_000
        return try {
            val builder = Request.Builder().url(url)
            if (irimo) builder.header("Accept-Language", ACCEPT_LANGUAGE)
            client.newCall(builder.build()).execute().use { resp ->
                val code = resp.code
                if (!resp.isSuccessful) {
                    return FetchResult.Fail(SourceStatus(false, elapsed(), code, "پاسخ ناموفق HTTP $code"))
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return FetchResult.Fail(SourceStatus(false, elapsed(), code, "پاسخ خالی"))
                val (data, error) = try {
                    parse(body)
                } catch (e: Exception) {
                    null to "خطای تجزیه: ${e.javaClass.simpleName}"
                }
                if (data != null) FetchResult.Ok(data, SourceStatus(true, elapsed(), code, null))
                else FetchResult.Fail(SourceStatus(false, elapsed(), code, error ?: "داده‌ای پیدا نشد"))
            }
        } catch (e: SocketTimeoutException) {
            FetchResult.Fail(SourceStatus(false, elapsed(), null, "مهلت ۲۰ ثانیه‌ای تمام شد (Timeout)"))
        } catch (e: UnknownHostException) {
            FetchResult.Fail(SourceStatus(false, elapsed(), null, "اینترنت یا DNS در دسترس نیست"))
        } catch (e: IOException) {
            val msg = e.message ?: e.javaClass.simpleName
            val timeout = msg.contains("timeout", ignoreCase = true)
            FetchResult.Fail(
                SourceStatus(false, elapsed(), null, if (timeout) "مهلت ۲۰ ثانیه‌ای تمام شد (Timeout)" else "خطای شبکه: $msg"),
            )
        }
    }

    suspend fun loadCache(): WeatherSnapshot? = withContext(Dispatchers.IO) {
        try {
            if (cacheFile.exists()) json.decodeFromString(WeatherSnapshot.serializer(), cacheFile.readText()) else null
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun saveCache(s: WeatherSnapshot) = withContext(Dispatchers.IO) {
        try {
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(json.encodeToString(WeatherSnapshot.serializer(), s))
            tmp.renameTo(cacheFile)
        } catch (_: Exception) {
        }
    }
}
