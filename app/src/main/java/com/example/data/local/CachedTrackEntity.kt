package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.TrackLyrics

@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val syncedLyricsRaw: String?,
    val plainLyricsRaw: String?,
    val ttmlRaw: String?,
    val isrc: String?,
    val source: String,
    val isInstrumental: Boolean,
    val isCustom: Boolean,
    val savedAtMs: Long
) {
    fun toDomain(): TrackLyrics = TrackLyrics(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationSec = durationSec,
        syncedLyricsRaw = syncedLyricsRaw,
        plainLyricsRaw = plainLyricsRaw,
        ttmlRaw = ttmlRaw,
        isrc = isrc,
        source = source,
        isInstrumental = isInstrumental,
        isCustom = isCustom,
        savedAtMs = savedAtMs
    )

    companion object {
        fun fromDomain(track: TrackLyrics): CachedTrackEntity = CachedTrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationSec = track.durationSec,
            syncedLyricsRaw = track.syncedLyricsRaw,
            plainLyricsRaw = track.plainLyricsRaw,
            ttmlRaw = track.ttmlRaw,
            isrc = track.isrc,
            source = track.source,
            isInstrumental = track.isInstrumental,
            isCustom = track.isCustom,
            savedAtMs = track.savedAtMs
        )
    }
}
