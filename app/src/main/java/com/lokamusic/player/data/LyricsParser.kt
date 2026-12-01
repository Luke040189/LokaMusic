package com.lokamusic.player.data

import com.lokamusic.player.model.LyricLine
import com.lokamusic.player.model.LyricWord
import com.lokamusic.player.model.LyricsData
import com.lokamusic.player.model.LyricsSource
import kotlin.math.roundToLong

object LyricsParser {

    private val LINE_TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TIMESTAMP_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[[a-zA-Z]{1,10}:.*]$""")

    fun parse(rawText: String, source: LyricsSource, trackDurationMs: Long = 0L): LyricsData {
        val cleaned = rawText.replace("\uFEFF", "").trim()
        if (cleaned.isEmpty()) return LyricsData()

        var offsetMs = 0L
        OFFSET_REGEX.find(cleaned)?.let { match ->
            offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
        }

        val rawLines = cleaned.lines()
        val parsedLines = mutableListOf<TempLine>()

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val matches = LINE_TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                // Skip metadata tags like [ar:Artist]
                if (META_TAG_REGEX.matches(trimmed)) continue
                continue
            }

            val lastMatchEnd = matches.last().range.last + 1
            val content = trimmed.substring(lastMatchEnd).trim()

            for (m in matches) {
                val baseTimeMs = (parseTimestampMs(
                    minutes = m.groupValues[1],
                    seconds = m.groupValues[2],
                    fraction = m.groupValues[3]
                ) + offsetMs).coerceAtLeast(0L)

                val (plainText, wordTokens, explicitEndMs) = parseEnhancedWords(content, baseTimeMs, offsetMs)
                parsedLines.add(
                    TempLine(
                        startTimeMs = baseTimeMs,
                        explicitEndMs = explicitEndMs,
                        text = plainText,
                        wordTokens = wordTokens
                    )
                )
            }
        }

        if (parsedLines.isEmpty()) {
            // Treat as unsynced plain lyrics
            val plainLines = rawLines
                .map { it.trim() }
                .filter { it.isNotEmpty() && !META_TAG_REGEX.matches(it) }
                .map { line ->
                    LyricLine(
                        startTimeMs = 0L,
                        endTimeMs = 0L,
                        text = line,
                        words = emptyList(),
                        isWordSynced = false
                    )
                }
            return if (plainLines.isEmpty()) {
                LyricsData()
            } else {
                LyricsData(
                    lines = plainLines,
                    isSynced = false,
                    isWordSynced = false,
                    source = if (source == LyricsSource.EMBEDDED_SYNCED) LyricsSource.EMBEDDED_UNSYNCED else source
                )
            }
        }

        val sorted = parsedLines
            .filter { it.text.isNotBlank() }
            .sortedBy { it.startTimeMs }

        var anyWordSynced = false
        val finalLines = sorted.mapIndexed { index, temp ->
            val nextStart = sorted.getOrNull(index + 1)?.startTimeMs
            val fallbackEnd = when {
                temp.explicitEndMs != null && temp.explicitEndMs > temp.startTimeMs -> temp.explicitEndMs
                nextStart != null && nextStart > temp.startTimeMs -> nextStart
                trackDurationMs > temp.startTimeMs -> trackDurationMs
                else -> temp.startTimeMs + 4500L
            }

            val words = if (temp.wordTokens.isNotEmpty()) {
                anyWordSynced = true
                finalizeWordTokens(temp.wordTokens, fallbackEnd)
            } else {
                synthesizeSmoothWords(temp.text, temp.startTimeMs, fallbackEnd)
            }

            LyricLine(
                startTimeMs = temp.startTimeMs,
                endTimeMs = fallbackEnd,
                text = temp.text,
                words = words,
                isWordSynced = temp.wordTokens.isNotEmpty()
            )
        }

        return LyricsData(
            lines = finalLines,
            isSynced = true,
            isWordSynced = anyWordSynced,
            source = source
        )
    }

    private data class TempWord(
        val text: String,
        val startTimeMs: Long
    )

    private data class TempLine(
        val startTimeMs: Long,
        val explicitEndMs: Long?,
        val text: String,
        val wordTokens: List<TempWord>
    )

    private fun parseEnhancedWords(
        content: String,
        lineStartMs: Long,
        offsetMs: Long
    ): Triple<String, List<TempWord>, Long?> {
        val wordMatches = WORD_TIMESTAMP_REGEX.findAll(content).toList()
        if (wordMatches.isEmpty()) {
            return Triple(content, emptyList(), null)
        }

        val tokens = mutableListOf<TempWord>()
        val textBuilder = StringBuilder()
        var explicitEndMs: Long? = null

        // Any leading text before the first <mm:ss.xx> tag gets lineStartMs
        val firstMatchStart = wordMatches.first().range.first
        if (firstMatchStart > 0) {
            val prefix = content.substring(0, firstMatchStart)
            splitChunkIntoWords(prefix, lineStartMs, tokens, textBuilder)
        }

        for (i in wordMatches.indices) {
            val match = wordMatches[i]
            val timeMs = (parseTimestampMs(
                minutes = match.groupValues[1],
                seconds = match.groupValues[2],
                fraction = match.groupValues[3]
            ) + offsetMs).coerceAtLeast(lineStartMs)

            val segStart = match.range.last + 1
            val segEnd = wordMatches.getOrNull(i + 1)?.range?.first ?: content.length
            val chunk = content.substring(segStart, segEnd)

            if (chunk.isBlank() && i == wordMatches.lastIndex) {
                explicitEndMs = timeMs
            } else {
                splitChunkIntoWords(chunk, timeMs, tokens, textBuilder)
            }
        }

        val cleanText = textBuilder.toString().replace(Regex("\\s+"), " ").trim()
        return Triple(cleanText, tokens, explicitEndMs)
    }

    private fun splitChunkIntoWords(
        chunk: String,
        chunkStartMs: Long,
        outTokens: MutableList<TempWord>,
        textBuilder: StringBuilder
    ) {
        val parts = chunk.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        for (p in parts) {
            outTokens.add(TempWord(text = p, startTimeMs = chunkStartMs))
            if (textBuilder.isNotEmpty()) textBuilder.append(' ')
            textBuilder.append(p)
        }
    }

    private fun finalizeWordTokens(tokens: List<TempWord>, lineEndMs: Long): List<LyricWord> {
        if (tokens.isEmpty()) return emptyList()
        val result = mutableListOf<LyricWord>()
        var i = 0
        while (i < tokens.size) {
            val currentStart = tokens[i].startTimeMs
            // Group words sharing the exact same start timestamp so they subdivide evenly until next distinct timestamp
            var j = i + 1
            while (j < tokens.size && tokens[j].startTimeMs == currentStart) {
                j++
            }
            val groupEnd = if (j < tokens.size) {
                tokens[j].startTimeMs.coerceAtLeast(currentStart + 80L)
            } else {
                lineEndMs.coerceAtLeast(currentStart + 250L)
            }

            val groupSlice = tokens.subList(i, j)
            val totalChars = groupSlice.sumOf { it.text.length.coerceAtLeast(1) }.coerceAtLeast(1)
            val span = (groupEnd - currentStart).coerceAtLeast(80L)
            var cursor = currentStart

            for (k in groupSlice.indices) {
                val word = groupSlice[k]
                val weight = word.text.length.coerceAtLeast(1).toDouble() / totalChars.toDouble()
                val wordEnd = if (k == groupSlice.lastIndex) {
                    groupEnd
                } else {
                    (cursor + (span * weight).roundToLong()).coerceAtMost(groupEnd)
                }
                result.add(
                    LyricWord(
                        text = word.text,
                        startTimeMs = cursor,
                        endTimeMs = wordEnd.coerceAtLeast(cursor + 40L)
                    )
                )
                cursor = wordEnd
            }
            i = j
        }
        return result
    }

    private fun synthesizeSmoothWords(text: String, lineStartMs: Long, lineEndMs: Long): List<LyricWord> {
        val parts = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val rawSpan = (lineEndMs - lineStartMs).coerceAtLeast(400L)
        // Cap vocal sweep window so instrumental breaks at the end of a line don't stretch words unnaturally
        val vocalSpan = minOf((rawSpan * 0.88).roundToLong(), 6500L).coerceAtLeast(350L)
        val totalChars = parts.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)

        val words = mutableListOf<LyricWord>()
        var cursor = lineStartMs
        for (i in parts.indices) {
            val part = parts[i]
            val weight = part.length.coerceAtLeast(1).toDouble() / totalChars.toDouble()
            val end = if (i == parts.lastIndex) {
                lineStartMs + vocalSpan
            } else {
                cursor + (vocalSpan * weight).roundToLong()
            }
            words.add(
                LyricWord(
                    text = part,
                    startTimeMs = cursor,
                    endTimeMs = end.coerceAtLeast(cursor + 50L)
                )
            )
            cursor = end
        }
        return words
    }

    private fun parseTimestampMs(minutes: String, seconds: String, fraction: String): Long {
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = when (fraction.length) {
            0 -> 0L
            1 -> (fraction.toLongOrNull() ?: 0L) * 100L
            2 -> (fraction.toLongOrNull() ?: 0L) * 10L
            else -> fraction.take(3).toLongOrNull() ?: 0L
        }
        return (m * 60_000L) + (s * 1_000L) + ms
    }
}
