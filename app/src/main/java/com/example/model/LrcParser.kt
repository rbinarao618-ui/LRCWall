package com.example.model

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import kotlin.math.max

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val INLINE_WORD_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>([^<\[]+)""")

    fun parse(
        syncedLyricsRaw: String?,
        plainLyricsRaw: String?,
        durationSec: Double = 0.0,
        ttmlRaw: String? = null
    ): List<LyricLine> {
        if (!ttmlRaw.isNullOrBlank()) {
            val ttmlLines = parseTtml(ttmlRaw)
            if (ttmlLines.isNotEmpty()) return ttmlLines
        }
        if (!syncedLyricsRaw.isNullOrBlank()) {
            val parsed = parseSyncedLrc(syncedLyricsRaw)
            if (parsed.isNotEmpty()) return parsed
        }
        if (!plainLyricsRaw.isNullOrBlank()) {
            return spreadPlainLyrics(plainLyricsRaw, durationSec)
        }
        return emptyList()
    }

    fun parseSyncedLrc(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            val body = line.replace(TIMESTAMP_REGEX, "").trim()
            if (body.isEmpty()) return@forEach

            val wordMatches = INLINE_WORD_REGEX.findAll(body).toList()
            val cleanText = if (wordMatches.isNotEmpty()) {
                body.replace(Regex("""<\d{1,2}:\d{2}(?:[.:]\d{1,3})?>"""), "").trim()
            } else {
                body
            }
            if (cleanText.isEmpty()) return@forEach

            val parsedWords = if (wordMatches.isNotEmpty()) {
                wordMatches.mapIndexed { idx, wm ->
                    val startMs = toMillis(wm.groupValues[1], wm.groupValues[2], wm.groupValues.getOrNull(3).orEmpty())
                    val nextStart = if (idx < wordMatches.lastIndex) {
                        val nw = wordMatches[idx + 1]
                        toMillis(nw.groupValues[1], nw.groupValues[2], nw.groupValues.getOrNull(3).orEmpty())
                    } else {
                        startMs + 650L
                    }
                    LyricWord(
                        startMs = startMs,
                        endMs = max(startMs + 120L, nextStart),
                        text = wm.groupValues[4].trim()
                    )
                }.filter { it.text.isNotEmpty() }
            } else {
                emptyList()
            }

            matches.forEach { match ->
                val totalMs = toMillis(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues.getOrNull(3).orEmpty()
                )
                result.add(
                    LyricLine(
                        timestampMs = totalMs,
                        text = cleanText,
                        words = parsedWords
                    )
                )
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    /**
     * Parses Timed Text Markup Language (TTML) served by LRC.RED, preserving
     * line timestamps (<p begin="..." end="...">) and word/syllable timings (<span begin="..." end="...">).
     */
    fun parseTtml(xml: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml.trim()))

            var eventType = parser.eventType
            var inP = false
            var pBegin = -1L
            var pEnd = -1L
            val pText = StringBuilder()
            val pWords = mutableListOf<LyricWord>()

            var inSpan = false
            var spanBegin = -1L
            var spanEnd = -1L
            val spanText = StringBuilder()

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':').lowercase()
                        when (tag) {
                            "p" -> {
                                inP = true
                                pBegin = parseTtmlTime(parser.getAttributeValue(null, "begin"))
                                pEnd = parseTtmlTime(parser.getAttributeValue(null, "end"))
                                pText.setLength(0)
                                pWords.clear()
                            }
                            "span" if inP -> {
                                val beginAttr = parser.getAttributeValue(null, "begin")
                                val endAttr = parser.getAttributeValue(null, "end")
                                if (beginAttr != null) {
                                    inSpan = true
                                    spanBegin = parseTtmlTime(beginAttr)
                                    spanEnd = parseTtmlTime(endAttr)
                                    spanText.setLength(0)
                                }
                            }
                            "br" if inP -> {
                                pText.append(' ')
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        val chunk = parser.text.orEmpty()
                        if (inSpan) {
                            spanText.append(chunk)
                        } else if (inP) {
                            pText.append(chunk)
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.substringAfter(':').lowercase()
                        when (tag) {
                            "span" if inSpan -> {
                                val wText = spanText.toString().trim()
                                if (wText.isNotEmpty() && spanBegin >= 0L) {
                                    val resolvedEnd = if (spanEnd > spanBegin) spanEnd else spanBegin + 450L
                                    pWords.add(LyricWord(spanBegin, resolvedEnd, wText))
                                    if (pText.isNotEmpty() && !pText.endsWith(' ')) {
                                        pText.append(' ')
                                    }
                                    pText.append(wText)
                                }
                                inSpan = false
                            }
                            "p" if inP -> {
                                val finalText = pText.toString()
                                    .replace(Regex("""\s+"""), " ")
                                    .trim()
                                val lineStart = when {
                                    pBegin >= 0L -> pBegin
                                    pWords.isNotEmpty() -> pWords.first().startMs
                                    else -> -1L
                                }
                                if (finalText.isNotEmpty() && lineStart >= 0L) {
                                    val lineEnd = when {
                                        pEnd > lineStart -> pEnd
                                        pWords.isNotEmpty() -> pWords.last().endMs
                                        else -> -1L
                                    }
                                    lines.add(
                                        LyricLine(
                                            timestampMs = lineStart,
                                            text = finalText,
                                            endMs = lineEnd,
                                            words = pWords.toList()
                                        )
                                    )
                                }
                                inP = false
                                inSpan = false
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    private fun parseTtmlTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return -1L
        val s = raw.trim()
        // Handle "12.345s" / "1200ms"
        if (s.endsWith("ms")) {
            return s.removeSuffix("ms").toDoubleOrNull()?.toLong() ?: -1L
        }
        if (s.endsWith("s") && !s.contains(":")) {
            return ((s.removeSuffix("s").toDoubleOrNull() ?: return -1L) * 1000.0).toLong()
        }
        // Handle HH:MM:SS.mmm or MM:SS.mmm or SS.mmm
        val parts = s.split(":")
        return try {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val sec = parts[2].toDouble()
                    (h * 3600_000L) + (m * 60_000L) + (sec * 1000.0).toLong()
                }
                2 -> {
                    val m = parts[0].toLong()
                    val sec = parts[1].toDouble()
                    (m * 60_000L) + (sec * 1000.0).toLong()
                }
                1 -> (parts[0].toDouble() * 1000.0).toLong()
                else -> -1L
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun toMillis(minStr: String, secStr: String, fracRaw: String): Long {
        val minutes = minStr.toLongOrNull() ?: 0L
        val seconds = secStr.toLongOrNull() ?: 0L
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }

    fun spreadPlainLyrics(raw: String, durationSec: Double): List<LyricLine> {
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val totalMs = if (durationSec > 10.0) {
            (durationSec * 1000.0).toLong()
        } else {
            max(lines.size * 3800L, 60_000L)
        }
        val stepMs = max(2500L, totalMs / lines.size)
        return lines.mapIndexed { idx, text ->
            LyricLine(timestampMs = idx * stepMs, text = text)
        }
    }

    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var candidate = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return candidate
    }

    fun findActiveWordIndex(line: LyricLine, positionMs: Long): Int {
        if (line.words.isEmpty()) return -1
        var active = 0
        for (i in line.words.indices) {
            if (positionMs >= line.words[i].startMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun formatTimestamp(ms: Long): String {
        val safe = max(0L, ms)
        val totalSec = safe / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }
}
