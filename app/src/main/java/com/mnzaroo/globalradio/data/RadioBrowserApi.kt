package com.mnzaroo.globalradio.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Client for the free community Radio Browser directory (https://www.radio-browser.info).
 * Several mirrors exist; we try each in turn until one answers.
 */
class RadioBrowserApi(private val client: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val servers = listOf(
        "https://de1.api.radio-browser.info",
        "https://de2.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://fi1.api.radio-browser.info",
    ).shuffled()

    @Volatile
    private var preferred = 0

    private suspend fun get(path: String, params: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            var last: Exception? = null
            for (offset in servers.indices) {
                val index = (preferred + offset) % servers.size
                try {
                    val url = "${servers[index]}/json/$path".toHttpUrl().newBuilder()
                        .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
                        .build()
                    val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            preferred = index
                            return@withContext response.body!!.string()
                        }
                        last = IOException("Server returned ${response.code}")
                    }
                } catch (e: IOException) {
                    last = e
                }
            }
            throw last ?: IOException("No radio directory server reachable")
        }

    suspend fun search(
        query: String,
        countryCode: String?,
        tag: String?,
        limit: Int = 100,
    ): List<ApiStation> {
        val params = mutableMapOf(
            "hidebroken" to "true",
            "order" to "clickcount",
            "reverse" to "true",
            "limit" to limit.toString(),
        )
        if (query.isNotBlank()) params["name"] = query.trim()
        if (!countryCode.isNullOrBlank()) params["countrycode"] = countryCode
        if (!tag.isNullOrBlank()) {
            params["tag"] = tag
            params["tagExact"] = "true"
        }
        val body = get("stations/search", params)
        return json.decodeFromString(ListSerializer(ApiStation.serializer()), body)
    }

    suspend fun countries(): List<ApiCountry> {
        val body = get(
            "countries",
            mapOf("order" to "stationcount", "reverse" to "true", "hidebroken" to "true"),
        )
        return json.decodeFromString(ListSerializer(ApiCountry.serializer()), body)
            .filter { it.code.isNotBlank() && it.name.isNotBlank() }
    }

    suspend fun tags(limit: Int = 60): List<ApiTag> {
        val body = get(
            "tags",
            mapOf(
                "order" to "stationcount",
                "reverse" to "true",
                "hidebroken" to "true",
                "limit" to limit.toString(),
            ),
        )
        return json.decodeFromString(ListSerializer(ApiTag.serializer()), body)
            .filter { it.name.isNotBlank() }
    }

    /** Tells the directory a station was played (helps popularity ranking). Best effort. */
    suspend fun registerClick(stationUuid: String) {
        try {
            get("url/$stationUuid")
        } catch (_: Exception) {
        }
    }

    companion object {
        const val USER_AGENT = "GlobalRadio/0.1"
    }
}
