package com.lokamusic.player.ui.screens

import java.io.File
import java.io.FileInputStream

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object SyncedLyricsParser {

    fun parse(file: File): List<LyricLine> {
        if (!file.exists()) return emptyList()
        FileInputStream(file).use { input ->
            val bytes = input.readBytes()
            if (bytes.size < 10) return emptyList()
            if (!(bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte())) {
                return emptyList()
            }
            val version = bytes[3].toInt()
            val tagSize = syncSafeToInt(bytes, 6)
            var pos = 10
            val end = minOf(10 + tagSize, bytes.size)

            while (pos + 10 <= end) {
                val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
                val frameSize = if (version == 4) {
                    syncSafeToInt(bytes, pos + 4)
                } else {
                    ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 7].toInt() and 0xFF)
                }
                val dataStart = pos + 10
                if (frameSize <= 0 || dataStart + frameSize > bytes.size) break

                if (frameId == "SYLT") {
                    val result = parseSyltFrame(bytes, dataStart, frameSize)
                    if (result.isNotEmpty()) return result
                }
                pos = dataStart + frameSize
            }
            return emptyList()
        }
    }

    private fun parseSyltFrame(bytes: ByteArray, start: Int, size: Int): List<LyricLine> {
        if (size < 6) return emptyList()
        val encoding = bytes[start].toInt()
        var pos = start + 1 + 3 + 1 + 1

        if (encoding == 1 || encoding == 2) {
            while (pos + 1 < start + size) {
                if (bytes[pos] == 0.toByte() && bytes[pos + 1] == 0.toByte()) { pos += 2; break }
                pos += 2
            }
        } else {
            while (pos < start + size && bytes[pos] != 0.toByte()) pos++
            pos++
        }

        val result = mutableListOf<LyricLine>()
        while (pos < start + size) {
            val textStart = pos
            var textEnd = pos
            var text: String
            if (encoding == 1 || encoding == 2) {
                while (textEnd + 1 < start + size) {
                    if (bytes[textEnd] == 0.toByte() && bytes[textEnd + 1] == 0.toByte()) break
                    textEnd += 2
                }
                val charset = if (encoding == 1) Charsets.UTF_16 else Charsets.UTF_16BE
                text = String(bytes, textStart, textEnd - textStart, charset).trim()
                pos = textEnd + 2
            } else {
                while (textEnd < start + size && bytes[textEnd] != 0.toByte()) textEnd++
                val charset = if (encoding == 3) Charsets.UTF_8 else Charsets.ISO_8859_1
                text = String(bytes, textStart, textEnd - textStart, charset).trim()
                pos = textEnd + 1
            }
            if (pos + 4 > start + size) break
            val timeMs = ((bytes[pos].toInt() and 0xFF) shl 24) or
                         ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                         ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                         (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (text.isNotEmpty()) {
                result.add(LyricLine(timeMs.toLong(), text))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun syncSafeToInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
               ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
