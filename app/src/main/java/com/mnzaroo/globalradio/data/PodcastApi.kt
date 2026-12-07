package com.mnzaroo.globalradio.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.io.InputStream

/** Podcast directory (iTunes Search API, no key needed) and RSS episode parsing. */
class PodcastApi(private val client: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", RadioBrowserApi.USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body!!.string()
        }
    }

    private fun parse(body: String): List<Podcast> =
        json.decodeFromString(ItunesResponse.serializer(), body).results
            .filter { it.feedUrl.isNotBlank() && it.collectionName.isNotBlank() }
            .map {
                Podcast(
                    id = it.collectionId.toString(),
                    name = it.collectionName,
                    artist = it.artistName,
                    artworkUrl = it.artworkUrl600.ifBlank { it.artworkUrl100 },
                    feedUrl = it.feedUrl,
                )
            }

    suspend fun search(term: String): List<Podcast> {
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("media", "podcast")
            .addQueryParameter("entity", "podcast")
            .addQueryParameter("limit", "50")
            .addQueryParameter("term", term)
            .build().toString()
        return parse(fetch(url))
    }

    /** Apple's top podcasts for a country, resolved to RSS feeds via the lookup endpoint. */
    suspend fun top(countryCode: String): List<Podcast> {
        val cc = countryCode.lowercase().ifBlank { "us" }
        val chartBody = try {
            fetch("https://rss.applemarketingtools.com/api/v2/$cc/podcasts/top/50/podcasts.json")
        } catch (e: IOException) {
            fetch("https://rss.applemarketingtools.com/api/v2/us/podcasts/top/50/podcasts.json")
        }
        val ids = json.decodeFromString(ChartResponse.serializer(), chartBody)
            .feed.results.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return emptyList()
        return parse(fetch("https://itunes.apple.com/lookup?entity=podcast&id=${ids.joinToString(",")}"))
    }

    suspend fun episodes(podcast: Podcast): List<Episode> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(podcast.feedUrl).header("User-Agent", RadioBrowserApi.USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            parseEpisodes(response.body!!.byteStream(), podcast.artworkUrl)
        }
    }

    private fun parseEpisodes(stream: InputStream, fallbackArt: String): List<Episode> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, null)
        val out = mutableListOf<Episode>()
        var inItem = false
        var title = ""
        var audio = ""
        var date = ""
        var duration = ""
        var art = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && out.size < 100) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "item" -> {
                        inItem = true
                        title = ""; audio = ""; date = ""; duration = ""; art = ""
                    }
                    "title" -> if (inItem) title = parser.nextText().trim()
                    "pubDate" -> if (inItem) date = parser.nextText().trim()
                    "itunes:duration" -> if (inItem) duration = parser.nextText().trim()
                    "enclosure" -> if (inItem) audio = parser.getAttributeValue(null, "url").orEmpty()
                    "itunes:image" -> if (inItem) art = parser.getAttributeValue(null, "href").orEmpty()
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") {
                    inItem = false
                    if (audio.isNotBlank()) {
                        out += Episode(
                            title = title.ifBlank { "Episode" },
                            audioUrl = audio,
                            published = date.take(16),
                            duration = prettyDuration(duration),
                            artworkUrl = art.ifBlank { fallbackArt },
                        )
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun prettyDuration(raw: String): String {
        val seconds = raw.toLongOrNull() ?: return raw
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        return if (h > 0) "%d:%02d h".format(h, m) else "$m min"
    }
}
