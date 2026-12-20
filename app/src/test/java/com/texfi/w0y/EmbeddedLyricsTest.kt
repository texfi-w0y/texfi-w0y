package com.texfi.w0y

import com.texfi.w0y.data.EmbeddedLyrics
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddedLyricsTest {
    private fun be32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
    private fun le32(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte())
    private fun syncsafe(v: Int) = byteArrayOf((v shr 21 and 0x7F).toByte(), (v shr 14 and 0x7F).toByte(), (v shr 7 and 0x7F).toByte(), (v and 0x7F).toByte())

    private fun id3(major: Int, vararg frames: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        frames.forEach { (id, data) ->
            body.write(id.toByteArray())
            body.write(if (major == 4) syncsafe(data.size) else be32(data.size))
            body.write(byteArrayOf(0, 0))
            body.write(data)
        }
        val tag = body.toByteArray()
        return "ID3".toByteArray() + byteArrayOf(major.toByte(), 0, 0) + syncsafe(tag.size) + tag + ByteArray(64)
    }

    private fun uslt(text: String) = byteArrayOf(3) + "rus".toByteArray() + byteArrayOf(0) + text.toByteArray()

    @Test
    fun mp3PlainTextStaysPlain() {
        val lyrics = EmbeddedLyrics.fromBytes(id3(3, "USLT" to uslt("Первая строка\nВторая строка")))
        assertNotNull(lyrics)
        assertEquals("Первая строка\nВторая строка", lyrics!!.plain)
        assertTrue(lyrics.synced.isEmpty())
        assertEquals(EmbeddedLyrics.SOURCE, lyrics.source)
    }

    @Test
    fun mp3LrcInsideUsltBecomesSynced() {
        val lyrics = EmbeddedLyrics.fromBytes(id3(4, "USLT" to uslt("[00:01.50]Раз\n[00:04.00]Два\n[01:02.25]Три")))!!
        assertEquals(listOf(1_500L, 4_000L, 62_250L), lyrics.synced.map { it.timeMs })
        assertEquals("Три", lyrics.synced.last().text)
    }

    @Test
    fun mp3SyltIsReadAsSynced() {
        val sylt = ByteArrayOutputStream().apply {
            write(byteArrayOf(3) + "rus".toByteArray() + byteArrayOf(2, 1, 0))
            write("Строка один".toByteArray()); write(0); write(be32(1_200))
            write("Строка два".toByteArray()); write(0); write(be32(5_600))
        }.toByteArray()
        val lyrics = EmbeddedLyrics.fromBytes(id3(3, "TIT2" to (byteArrayOf(3) + "Имя".toByteArray()), "SYLT" to sylt))!!
        assertEquals(listOf(1_200L, 5_600L), lyrics.synced.map { it.timeMs })
        assertEquals("Строка два", lyrics.synced[1].text)
    }

    @Test
    fun secondsWithoutBracketsAreSynced() {
        val lyrics = EmbeddedLyrics.fromText("0:05 Начало\n0:12 Дальше\n1:03.5 Конец")!!
        assertEquals(listOf(5_000L, 12_000L, 63_500L), lyrics.synced.map { it.timeMs })
        assertEquals("Конец", lyrics.synced.last().text)
    }

    @Test
    fun textWithStrayNumbersIsNotSynced() {
        val lyrics = EmbeddedLyrics.fromText("Я проснулся в 7:30 утра\nИ пошёл гулять\nДо самой ночи")!!
        assertTrue(lyrics.synced.isEmpty())
    }

    @Test
    fun flacVorbisCommentLyrics() {
        val comments = ByteArrayOutputStream().apply {
            val vendor = "reference".toByteArray()
            write(le32(vendor.size)); write(vendor)
            write(le32(2))
            listOf("TITLE=Песня", "LYRICS=[00:02.00]Привет\n[00:06.00]Пока").forEach { e ->
                val b = e.toByteArray(); write(le32(b.size)); write(b)
            }
        }.toByteArray()
        val flac = "fLaC".toByteArray() +
            byteArrayOf(0, 0, 0, 34) + ByteArray(34) +
            byteArrayOf(0x84.toByte(), (comments.size shr 16).toByte(), (comments.size shr 8).toByte(), comments.size.toByte()) + comments
        val lyrics = EmbeddedLyrics.fromBytes(flac)!!
        assertEquals(listOf(2_000L, 6_000L), lyrics.synced.map { it.timeMs })
    }

    @Test
    fun m4aLyricsAtom() {
        fun atom(name: String, body: ByteArray) = be32(body.size + 8) + name.toByteArray(Charsets.ISO_8859_1) + body
        val data = atom("data", be32(1) + be32(0) + "Просто текст\nбез меток".toByteArray())
        val ilst = atom("ilst", atom("©lyr", data))
        val meta = atom("meta", be32(0) + ilst)
        val moov = atom("moov", atom("udta", meta))
        val file = atom("ftyp", "M4A ".toByteArray() + be32(0)) + moov
        val lyrics = EmbeddedLyrics.fromBytes(file)!!
        assertEquals("Просто текст\nбез меток", lyrics.plain)
    }

    @Test
    fun fileWithoutLyricsGivesNull() {
        assertNull(EmbeddedLyrics.fromBytes(id3(3, "TIT2" to (byteArrayOf(3) + "Имя".toByteArray()))))
        assertNull(EmbeddedLyrics.fromBytes(ByteArray(100)))
    }
}
