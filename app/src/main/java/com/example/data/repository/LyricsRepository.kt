package com.example.data.repository

import com.example.data.local.CachedTrackDao
import com.example.data.local.CachedTrackEntity
import com.example.data.remote.LrcLibApi
import com.example.data.remote.LrcLibTrackDto
import com.example.data.remote.LrcRedClient
import com.example.model.LyricsProvider
import com.example.model.TrackLyrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.util.UUID

sealed class LyricsResult<out T> {
    data class Success<T>(val data: T) : LyricsResult<T>()
    data class Error(val message: String, val isNetworkError: Boolean = false) : LyricsResult<Nothing>()
}

class LyricsRepository(
    private val dao: CachedTrackDao,
    private val api: LrcLibApi,
    private val lrcRed: LrcRedClient
) {
    val cachedTracks: Flow<List<TrackLyrics>> = dao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun searchOnline(
        query: String,
        syncedOnly: Boolean,
        provider: LyricsProvider = LyricsProvider.AUTO
    ): LyricsResult<List<TrackLyrics>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return LyricsResult.Success(emptyList())

        val collected = mutableListOf<TrackLyrics>()
        var lastError: String? = null

        // Direct ISRC always prioritizes LRC.RED
        val directIsrc = lrcRed.normalizeIsrc(trimmed)
        if (directIsrc != null) {
            val hit = lrcRed.fetchByIsrc(directIsrc)
            return if (hit != null) {
                LyricsResult.Success(listOf(hit))
            } else {
                LyricsResult.Error("No TTML lyrics found on LRC.RED for ISRC $directIsrc.")
            }
        }

        if (provider == LyricsProvider.AUTO || provider == LyricsProvider.LRC_RED) {
            runCatching {
                val redHits = lrcRed.search(query = trimmed)
                collected.addAll(redHits)
            }.onFailure {
                lastError = it.localizedMessage ?: "LRC.RED unavailable"
            }
        }

        if (provider == LyricsProvider.AUTO || provider == LyricsProvider.LRCLIB) {
            try {
                val raw = api.search(query = trimmed)
                collected.addAll(raw.mapNotNull { it.toDomainOrNull() })
            } catch (e: HttpException) {
                lastError = "LRCLIB returned HTTP ${e.code()}"
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Unable to reach lyrics services."
            }
        }

        val filtered = collected
            .distinctBy { "${it.source}:${it.title.lowercase()}:${it.artist.lowercase()}:${it.hasWordSync}" }
            .filter { !syncedOnly || it.hasSynced }
            .sortedWith(
                compareByDescending<TrackLyrics> { it.hasWordSync }
                    .thenByDescending { it.source == "lrc.red" }
                    .thenByDescending { it.hasSynced }
                    .thenBy { it.title.lowercase() }
            )

        return if (filtered.isNotEmpty() || lastError == null) {
            LyricsResult.Success(filtered)
        } else {
            LyricsResult.Error(lastError, isNetworkError = true)
        }
    }

    suspend fun fetchForNowPlaying(
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        provider: LyricsProvider = LyricsProvider.AUTO
    ): LyricsResult<TrackLyrics> {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isEmpty()) return LyricsResult.Error("Empty track title")

        // Instant offline cache hit
        dao.findByTitleAndArtist(cleanTitle, cleanArtist)?.let { cached ->
            // Prefer returning cached immediately when it already satisfies word sync or specific provider
            if (cached.ttmlRaw != null || provider == LyricsProvider.LRCLIB) {
                return LyricsResult.Success(cached.toDomain())
            }
        }

        // 1. Try LRC.RED first for rich TTML word-synced lyrics when Auto or LRC.RED is selected
        if (provider == LyricsProvider.AUTO || provider == LyricsProvider.LRC_RED) {
            val redMatches = lrcRed.search(
                query = if (cleanArtist.isNotEmpty()) "$cleanTitle $cleanArtist" else cleanTitle,
                title = cleanTitle,
                artist = cleanArtist.takeIf { it.isNotEmpty() },
                durationMs = durationMs
            )
            val bestRed = redMatches.firstOrNull { it.hasWordSync }
                ?: redMatches.firstOrNull { it.hasSynced }
                ?: redMatches.firstOrNull()
            if (bestRed != null) {
                val normalized = bestRed.copy(
                    title = cleanTitle,
                    artist = cleanArtist.ifBlank { bestRed.artist },
                    album = album.ifBlank { bestRed.album },
                    savedAtMs = System.currentTimeMillis()
                )
                dao.upsert(CachedTrackEntity.fromDomain(normalized))
                return LyricsResult.Success(normalized)
            }
        }

        // 2. Fallback to existing cached copy before hitting LRCLIB if offline or LRC.RED only
        dao.findByTitleAndArtist(cleanTitle, cleanArtist)?.let { cached ->
            if (provider == LyricsProvider.LRC_RED) {
                return LyricsResult.Success(cached.toDomain())
            }
        }

        if (provider == LyricsProvider.LRC_RED) {
            return LyricsResult.Error("No LRC.RED lyrics found for \"$cleanTitle\".")
        }

        // 3. LRCLIB exact match
        if (cleanArtist.isNotEmpty()) {
            try {
                val durationSec = if (durationMs > 5_000L) (durationMs / 1000L).toInt() else null
                val exact = api.getExact(
                    trackName = cleanTitle,
                    artistName = cleanArtist,
                    albumName = album.takeIf { it.isNotBlank() },
                    durationSeconds = durationSec
                )
                exact.toDomainOrNull()?.let { track ->
                    dao.upsert(CachedTrackEntity.fromDomain(track))
                    return LyricsResult.Success(track)
                }
            } catch (_: Exception) {
                // Fall back to search endpoint
            }
        }

        // 4. LRCLIB search fallback
        return try {
            val q = if (cleanArtist.isNotEmpty()) "$cleanTitle $cleanArtist" else cleanTitle
            val candidates = api.search(query = q).mapNotNull { it.toDomainOrNull() }
            val best = candidates.firstOrNull { it.hasSynced } ?: candidates.firstOrNull()
            if (best != null) {
                dao.upsert(CachedTrackEntity.fromDomain(best))
                LyricsResult.Success(best)
            } else {
                LyricsResult.Error("No lyrics found for \"$cleanTitle\".")
            }
        } catch (e: Exception) {
            LyricsResult.Error(
                e.localizedMessage ?: "Could not fetch lyrics.",
                isNetworkError = true
            )
        }
    }

    suspend fun saveTrack(track: TrackLyrics) {
        dao.upsert(CachedTrackEntity.fromDomain(track.copy(savedAtMs = System.currentTimeMillis())))
    }

    suspend fun saveCustomLrc(
        title: String,
        artist: String,
        lrcOrPlainText: String,
        durationSec: Double = 210.0
    ): TrackLyrics {
        val trimmed = lrcOrPlainText.trim()
        val looksTtml = trimmed.take(400).lowercase().contains("<tt") &&
            trimmed.lowercase().contains("<p")
        val looksSynced = Regex("""\[\d{1,2}:\d{2}""").containsMatchIn(trimmed)
        val track = TrackLyrics(
            id = "custom_${UUID.randomUUID()}",
            title = title.trim().ifEmpty { "Untitled Lyrics" },
            artist = artist.trim().ifEmpty { "Custom" },
            durationSec = durationSec,
            ttmlRaw = if (looksTtml) trimmed else null,
            syncedLyricsRaw = if (!looksTtml && looksSynced) trimmed else null,
            plainLyricsRaw = if (!looksTtml && !looksSynced) trimmed else null,
            source = if (looksTtml) "ttml" else "custom",
            isCustom = true,
            savedAtMs = System.currentTimeMillis()
        )
        dao.upsert(CachedTrackEntity.fromDomain(track))
        return track
    }

    suspend fun findById(id: String): TrackLyrics? = dao.findById(id)?.toDomain()

    suspend fun deleteTrack(id: String) {
        dao.deleteById(id)
    }

    private fun LrcLibTrackDto.toDomainOrNull(): TrackLyrics? {
        val resolvedTitle = (trackName ?: name)?.trim().orEmpty()
        if (resolvedTitle.isEmpty()) return null
        if (syncedLyrics.isNullOrBlank() && plainLyrics.isNullOrBlank() && instrumental != true) {
            return null
        }
        return TrackLyrics(
            id = "lrclib_$id",
            title = resolvedTitle,
            artist = artistName?.trim().orEmpty().ifEmpty { "Unknown Artist" },
            album = albumName?.trim().orEmpty(),
            durationSec = duration ?: 0.0,
            syncedLyricsRaw = syncedLyrics?.takeIf { it.isNotBlank() },
            plainLyricsRaw = plainLyrics?.takeIf { it.isNotBlank() },
            source = "lrclib",
            isInstrumental = instrumental == true,
            isCustom = false,
            savedAtMs = System.currentTimeMillis()
        )
    }
}
