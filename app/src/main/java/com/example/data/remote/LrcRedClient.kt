package com.example.data.remote

import com.example.model.TrackLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Client for LRC.RED (and its companion TTML endpoint ecosystem).
 * Supports:
 *  - Direct ISRC word-synced TTML: GET https://lrc.red/s/{ISRC}.ttml
 *  - Metadata & query lookup via https://lyrics-api.binimum.org/ and https://lrc.red/api/search
 * Always sends a descriptive User-Agent header per LRC.RED etiquette.
 */
class LrcRedClient {
    private val userAgent = "LyricWall/1.1 (https://github.com/lyricwall-android)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val isrcRegex = Regex("""^[A-Z]{2}[A-Z0-9]{3}\d{2}\d{5}$""")

    fun normalizeIsrc(input: String): String? {
        val cleaned = input.trim().uppercase().replace("-", "").replace(" ", "")
        return cleaned.takeIf { isrcRegex.matches(it) }
    }

    suspend fun fetchByIsrc(
        isrc: String,
        titleHint: String = "",
        artistHint: String = ""
    ): TrackLyrics? = withContext(Dispatchers.IO) {
        val code = normalizeIsrc(isrc) ?: return@withContext null
        val url = "https://lrc.red/s/$code.ttml"
        val body = executeGet(url) ?: return@withContext null
        if (!looksLikeTtml(body)) return@withContext null

        TrackLyrics(
            id = "lrcred_$code",
            title = titleHint.ifBlank { code },
            artist = artistHint.ifBlank { "LRC.RED ISRC" },
            ttmlRaw = body,
            isrc = code,
            source = "lrc.red",
            savedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun search(
        query: String,
        title: String? = null,
        artist: String? = null,
        durationMs: Long = 0L
    ): List<TrackLyrics> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        // If user entered a direct ISRC code, hit /s/{ISRC}.ttml straight away
        normalizeIsrc(trimmed)?.let { isrc ->
            fetchByIsrc(isrc)?.let { return@withContext listOf(it) }
        }

        val results = mutableListOf<TrackLyrics>()

        // 1. Try companion binimum lyrics API (serves lrc.red TTML/LRC data)
        val binimumUrl = "https://lyrics-api.binimum.org/".toHttpUrlOrNull()?.newBuilder()?.apply {
            if (!title.isNullOrBlank()) addQueryParameter("title", title)
            if (!artist.isNullOrBlank()) addQueryParameter("artist", artist)
            if (durationMs > 5_000L) addQueryParameter("duration", (durationMs / 1000L).toString())
            if (title.isNullOrBlank() && trimmed.isNotEmpty()) addQueryParameter("s", trimmed)
        }?.build()?.toString()

        if (binimumUrl != null) {
            executeGet(binimumUrl)?.let { body ->
                results.addAll(parseFlexibleResponse(body, title ?: trimmed, artist.orEmpty()))
            }
        }

        // 2. Try direct lrc.red JSON/TTML endpoint fallback
        if (results.isEmpty()) {
            val lrcRedUrl = "https://lrc.red/api/search".toHttpUrlOrNull()?.newBuilder()?.apply {
                if (trimmed.isNotEmpty()) addQueryParameter("q", trimmed)
                if (!title.isNullOrBlank()) addQueryParameter("track_name", title)
                if (!artist.isNullOrBlank()) addQueryParameter("artist_name", artist)
            }?.build()?.toString()

            if (lrcRedUrl != null) {
                executeGet(lrcRedUrl)?.let { body ->
                    results.addAll(parseFlexibleResponse(body, title ?: trimmed, artist.orEmpty()))
                }
            }
        }

        results.distinctBy { it.id }
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json, application/ttml+xml, text/xml, text/plain, */*")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun looksLikeTtml(body: String): Boolean {
        val sample = body.take(400).lowercase()
        return sample.contains("<tt") && (sample.contains("<p ") || sample.contains("<body") || sample.contains(":p "))
    }

    private fun parseFlexibleResponse(
        raw: String,
        fallbackTitle: String,
        fallbackArtist: String
    ): List<TrackLyrics> {
        val trimmed = raw.trim()
        if (looksLikeTtml(trimmed)) {
            return listOf(
                TrackLyrics(
                    id = "lrcred_ttml_${trimmed.hashCode()}",
                    title = fallbackTitle.ifBlank { "Synced Track" },
                    artist = fallbackArtist.ifBlank { "LRC.RED" },
                    ttmlRaw = trimmed,
                    source = "lrc.red",
                    savedAtMs = System.currentTimeMillis()
                )
            )
        }

        return runCatching {
            when {
                trimmed.startsWith("[") -> {
                    val arr = JSONArray(trimmed)
                    buildList {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { obj ->
                                parseJsonTrack(obj, fallbackTitle, fallbackArtist)?.let(::add)
                            }
                        }
                    }
                }
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    val list = obj.optJSONArray("results") ?: obj.optJSONArray("data")
                    if (list != null) {
                        buildList {
                            for (i in 0 until list.length()) {
                                list.optJSONObject(i)?.let { item ->
                                    parseJsonTrack(item, fallbackTitle, fallbackArtist)?.let(::add)
                                }
                            }
                        }
                    } else {
                        listOfNotNull(parseJsonTrack(obj, fallbackTitle, fallbackArtist))
                    }
                }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    private fun parseJsonTrack(
        obj: JSONObject,
        fallbackTitle: String,
        fallbackArtist: String
    ): TrackLyrics? {
        val ttml = obj.optString("ttml").takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("ttmlLyrics").takeIf { it.isNotBlank() && it != "null" }
        val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("synced").takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("lrc").takeIf { it.isNotBlank() && it != "null" }
        val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            ?: obj.optString("plain").takeIf { it.isNotBlank() && it != "null" }
        val generic = obj.optString("lyrics").takeIf { it.isNotBlank() && it != "null" }

        val resolvedTtml = ttml ?: generic?.takeIf { looksLikeTtml(it) }
        val resolvedSynced = synced ?: generic?.takeIf { it.contains(Regex("""\[\d{1,2}:\d{2}""")) }
        val resolvedPlain = plain ?: generic?.takeIf { resolvedTtml == null && resolvedSynced == null }

        if (resolvedTtml == null && resolvedSynced == null && resolvedPlain == null) {
            return null
        }

        val isrc = obj.optString("isrc").takeIf { it.isNotBlank() && it != "null" }
        val title = obj.optString("trackName")
            .ifBlank { obj.optString("title") }
            .ifBlank { obj.optString("name") }
            .ifBlank { fallbackTitle }
        val artist = obj.optString("artistName")
            .ifBlank { obj.optString("artist") }
            .ifBlank { fallbackArtist }
            .ifBlank { "LRC.RED" }
        val album = obj.optString("albumName").ifBlank { obj.optString("album") }
        val duration = obj.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val idSeed = isrc ?: obj.optString("id").ifBlank { "${title}_${artist}_${duration}" }

        return TrackLyrics(
            id = "lrcred_$idSeed",
            title = title,
            artist = artist,
            album = album,
            durationSec = duration,
            syncedLyricsRaw = resolvedSynced,
            plainLyricsRaw = resolvedPlain,
            ttmlRaw = resolvedTtml,
            isrc = isrc,
            source = "lrc.red",
            savedAtMs = System.currentTimeMillis()
        )
    }
}
