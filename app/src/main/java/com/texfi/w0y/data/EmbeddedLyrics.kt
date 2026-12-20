package com.texfi.w0y.data

import java.io.File
import java.nio.charset.Charset

/**
 * Текст песни, вшитый в сам файл. Без Android и без библиотек — проверяется тестом.
 *
 * - MP3 (ID3v2.2–2.4): USLT — текст целиком, SYLT — посекундный;
 * - FLAC, OGG, Opus: поля LYRICS, UNSYNCEDLYRICS, SYNCEDLYRICS;
 * - M4A: поле ©lyr.
 *
 * Если в тексте есть метки времени — `[00:12.34]` (LRC) или `0:12` в начале строки, — он
 * становится синхронным: строки идут по ходу песни, как у текстов из сети.
 */
object EmbeddedLyrics {
    const val SOURCE = "file"

    fun read(file: File): Lyrics? {
        if (!file.isFile) return null
        return runCatching {
            val head = ByteArray(10)
            val got = file.inputStream().use { readFully(it, head) }
            // MP3: тег целиком в начале, его размер известен — читаем только его.
            val want =
                if (got == 10 && String(head, 0, 3, Charsets.ISO_8859_1) == "ID3") 10 + syncsafe(head, 6)
                else file.length().coerceAtMost(MAX_READ.toLong()).toInt()
            val bytes = ByteArray(want.coerceAtMost(MAX_READ))
            val n = file.inputStream().use { readFully(it, bytes) }
            fromBytes(if (n == bytes.size) bytes else bytes.copyOf(n))
        }.getOrNull()
    }

    private fun readFully(input: java.io.InputStream, into: ByteArray): Int {
        var total = 0
        while (total < into.size) {
            val n = input.read(into, total, into.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    fun fromBytes(bytes: ByteArray): Lyrics? {
        val found =
            when {
                bytes.startsWith("ID3") -> id3(bytes)
                bytes.startsWith("fLaC") -> flac(bytes)
                bytes.startsWith("OggS") -> ogg(bytes)
                bytes.size > 8 && String(bytes, 4, 4, Charsets.ISO_8859_1) == "ftyp" -> mp4(bytes)
                else -> null
            } ?: return null
        return found.takeIf { !it.isEmpty }
    }

    /** Текст из поля: с метками — синхронный, без — простой. */
    fun fromText(text: String): Lyrics? {
        val clean = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (clean.isEmpty()) return null
        val synced = LrcParser.parse(clean).ifEmpty { loose(clean) }
        return if (synced.isNotEmpty()) {
            Lyrics(plain = null, synced = synced, source = SOURCE)
        } else {
            Lyrics(plain = clean, synced = emptyList(), source = SOURCE)
        }
    }

    // ---------- метки без скобок: «0:12 текст», «01:02.5 текст» ----------

    private val looseStamp = Regex("^\\s*(\\d{1,2}):(\\d{2})(?:[.,](\\d{1,3}))?\\s*[-–—|]?\\s*(.*)$")

    private fun loose(text: String): List<LyricLine> {
        val lines = text.lines().filter { it.isNotBlank() }
        val parsed = lines.mapNotNull { line ->
            val m = looseStamp.find(line) ?: return@mapNotNull null
            val g = m.groupValues
            val ms = g[1].toLong() * 60_000 + g[2].toLong() * 1_000 + (g[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0)
            g[4].trim().takeIf { it.isNotEmpty() }?.let { LyricLine(ms, it) }
        }
        // Метки должны быть у большинства строк, иначе это просто текст с цифрами.
        return if (parsed.size >= 2 && parsed.size * 2 >= lines.size) parsed.sortedBy { it.timeMs } else emptyList()
    }

    // ---------- ID3v2 ----------

    private fun id3(b: ByteArray): Lyrics? {
        val major = b[3].toInt()
        val flags = b[5].toInt()
        val size = syncsafe(b, 6)
        val end = (10 + size).coerceAtMost(b.size)
        var tag = b.copyOfRange(10, end)
        // v2.3 и ниже: «несинхронизация» для всего тега — убираем вставленные нули.
        if (major < 4 && flags and 0x80 != 0) tag = unsync(tag)
        var pos = 0
        if (major >= 3 && flags and 0x40 != 0) {
            // Расширенный заголовок пропускаем.
            val ext = if (major == 4) syncsafe(tag, 0) else int32(tag, 0) + 4
            pos = ext
        }
        val idLen = if (major == 2) 3 else 4
        val headLen = if (major == 2) 6 else 10
        var plain: String? = null
        var synced: List<LyricLine>? = null
        while (pos + headLen <= tag.size) {
            val id = String(tag, pos, idLen, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val frameSize =
                when (major) {
                    2 -> (tag[pos + 3].u() shl 16) or (tag[pos + 4].u() shl 8) or tag[pos + 5].u()
                    3 -> int32(tag, pos + 4)
                    else -> syncsafe(tag, pos + 4)
                }
            if (frameSize <= 0 || pos + headLen + frameSize > tag.size) break
            var body = tag.copyOfRange(pos + headLen, pos + headLen + frameSize)
            if (major == 4 && tag[pos + 9].toInt() and 0x02 != 0) body = unsync(body)
            when (id) {
                "USLT", "ULT" -> if (plain == null) plain = uslt(body)
                "SYLT", "SLT" -> if (synced == null) synced = sylt(body)
                "TXXX" -> txxx(body)?.let { (key, value) ->
                    if (plain == null && key.uppercase() in LYRIC_KEYS) plain = value
                }
            }
            pos += headLen + frameSize
        }
        synced?.takeIf { it.isNotEmpty() }?.let { return Lyrics(null, it, SOURCE) }
        return plain?.let(::fromText)
    }

    /** USLT: кодировка, язык (3 байта), описание до нуля, текст. */
    private fun uslt(b: ByteArray): String? {
        if (b.size < 5) return null
        val enc = b[0].toInt()
        val descEnd = terminator(b, 4, enc)
        return decode(b, descEnd + termLen(enc), b.size, enc).trim().takeIf { it.isNotEmpty() }
    }

    /** SYLT: кодировка, язык, формат времени (2 — мс), тип, описание, затем «текст\0 + 4 байта времени». */
    private fun sylt(b: ByteArray): List<LyricLine>? {
        if (b.size < 7) return null
        val enc = b[0].toInt()
        val format = b[4].toInt()
        if (format != 2) return null
        var pos = terminator(b, 6, enc) + termLen(enc)
        val out = ArrayList<LyricLine>()
        while (pos < b.size) {
            val end = terminator(b, pos, enc)
            val text = decode(b, pos, end, enc).replace("\n", " ").trim()
            pos = end + termLen(enc)
            if (pos + 4 > b.size) break
            val time = int32(b, pos).toLong()
            pos += 4
            if (text.isNotEmpty()) out += LyricLine(time, text)
        }
        return out.sortedBy { it.timeMs }
    }

    /** TXXX: описание и значение — так иные программы кладут «LYRICS». */
    private fun txxx(b: ByteArray): Pair<String, String>? {
        if (b.size < 2) return null
        val enc = b[0].toInt()
        val descEnd = terminator(b, 1, enc)
        val key = decode(b, 1, descEnd, enc)
        val value = decode(b, descEnd + termLen(enc), b.size, enc).trim()
        return if (value.isEmpty()) null else key to value
    }

    private fun charset(enc: Int): Charset =
        when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }

    private fun termLen(enc: Int) = if (enc == 1 || enc == 2) 2 else 1

    /** Индекс конца строки (нуля) начиная с [from]; если нуля нет — конец массива. */
    private fun terminator(b: ByteArray, from: Int, enc: Int): Int {
        var i = from
        if (termLen(enc) == 2) {
            while (i + 1 < b.size) {
                if (b[i].toInt() == 0 && b[i + 1].toInt() == 0) return i
                i += 2
            }
            return b.size
        }
        while (i < b.size) {
            if (b[i].toInt() == 0) return i
            i++
        }
        return b.size
    }

    private fun decode(b: ByteArray, from: Int, to: Int, enc: Int): String {
        if (from >= to || from >= b.size) return ""
        val text = String(b, from, to.coerceAtMost(b.size) - from, charset(enc))
        return text.trimStart('\uFEFF').trimEnd('\u0000')
    }

    private fun unsync(b: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(b.size)
        var i = 0
        while (i < b.size) {
            out.write(b[i].toInt())
            if (b[i].u() == 0xFF && i + 1 < b.size && b[i + 1].toInt() == 0) i++
            i++
        }
        return out.toByteArray()
    }

    // ---------- FLAC и OGG: комментарии Vorbis ----------

    private fun flac(b: ByteArray): Lyrics? {
        var pos = 4
        while (pos + 4 <= b.size) {
            val header = b[pos].u()
            val type = header and 0x7F
            val len = (b[pos + 1].u() shl 16) or (b[pos + 2].u() shl 8) or b[pos + 3].u()
            val start = pos + 4
            if (type == 4 && start + len <= b.size) return vorbisComments(b, start)
            if (header and 0x80 != 0) break
            pos = start + len
        }
        return null
    }

    /** OGG: склеиваем полезную нагрузку первых страниц и ищем пакет с комментариями. */
    private fun ogg(b: ByteArray): Lyrics? {
        val payload = java.io.ByteArrayOutputStream()
        var pos = 0
        var pages = 0
        while (pos + 27 <= b.size && pages < 64 && String(b, pos, 4, Charsets.ISO_8859_1) == "OggS") {
            val segments = b[pos + 26].u()
            if (pos + 27 + segments > b.size) break
            var len = 0
            for (i in 0 until segments) len += b[pos + 27 + i].u()
            val start = pos + 27 + segments
            if (start + len > b.size) break
            payload.write(b, start, len)
            pos = start + len
            pages++
        }
        val data = payload.toByteArray()
        val vorbis = indexOf(data, byteArrayOf(3) + "vorbis".toByteArray())
        if (vorbis >= 0) return vorbisComments(data, vorbis + 7)
        val opus = indexOf(data, "OpusTags".toByteArray())
        if (opus >= 0) return vorbisComments(data, opus + 8)
        return null
    }

    /** Блок комментариев: длина и строка поставщика, число полей, поля «КЛЮЧ=значение». */
    private fun vorbisComments(b: ByteArray, at: Int): Lyrics? {
        var pos = at
        val vendor = le32(b, pos)
        pos += 4 + vendor
        val count = le32(b, pos)
        pos += 4
        val fields = HashMap<String, String>()
        repeat(count.coerceAtMost(4096)) {
            if (pos + 4 > b.size) return@repeat
            val len = le32(b, pos)
            pos += 4
            if (len < 0 || pos + len > b.size) return@repeat
            val entry = String(b, pos, len, Charsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) fields.putIfAbsent(entry.substring(0, eq).uppercase(), entry.substring(eq + 1))
        }
        val text = fields["SYNCEDLYRICS"] ?: fields["LYRICS"] ?: fields["UNSYNCEDLYRICS"] ?: fields["UNSYNCED LYRICS"]
        return text?.let(::fromText)
    }

    // ---------- MP4: moov/udta/meta/ilst/©lyr/data ----------

    private fun mp4(b: ByteArray): Lyrics? {
        val moov = atom(b, 0, b.size, "moov") ?: return null
        val udta = atom(b, moov.first, moov.second, "udta") ?: return null
        val meta = atom(b, udta.first, udta.second, "meta") ?: return null
        // У «meta» после заголовка ещё 4 байта версии и флагов.
        val ilst = atom(b, meta.first + 4, meta.second, "ilst") ?: return null
        val lyr = atom(b, ilst.first, ilst.second, "©lyr") ?: return null
        val data = atom(b, lyr.first, lyr.second, "data") ?: return null
        // data: 4 байта типа, 4 байта локали, дальше текст.
        val from = data.first + 8
        if (from >= data.second) return null
        return fromText(String(b, from, data.second - from, Charsets.UTF_8))
    }

    /** Ищет потомка [name] в пределах [from, to); возвращает границы его содержимого. */
    private fun atom(b: ByteArray, from: Int, to: Int, name: String): Pair<Int, Int>? {
        var pos = from
        val want = name.toByteArray(Charsets.ISO_8859_1)
        while (pos + 8 <= to) {
            var size = int32(b, pos).toLong()
            var header = 8
            if (size == 1L && pos + 16 <= to) {
                size = (int32(b, pos + 8).toLong() shl 32) or (int32(b, pos + 12).toLong() and 0xFFFFFFFFL)
                header = 16
            } else if (size == 0L) {
                size = (to - pos).toLong()
            }
            if (size < header) return null
            val end = (pos + size).coerceAtMost(to.toLong()).toInt()
            var same = true
            for (i in 0 until 4) if (b[pos + 4 + i] != want[i]) same = false
            if (same) return (pos + header) to end
            pos = end
        }
        return null
    }

    // ---------- байты ----------

    private fun Byte.u() = toInt() and 0xFF

    private fun ByteArray.startsWith(s: String): Boolean =
        size >= s.length && s.indices.all { this[it] == s[it].code.toByte() }

    private fun syncsafe(b: ByteArray, at: Int): Int =
        (b[at].u() shl 21) or (b[at + 1].u() shl 14) or (b[at + 2].u() shl 7) or b[at + 3].u()

    private fun int32(b: ByteArray, at: Int): Int =
        (b[at].u() shl 24) or (b[at + 1].u() shl 16) or (b[at + 2].u() shl 8) or b[at + 3].u()

    private fun le32(b: ByteArray, at: Int): Int =
        if (at + 4 > b.size) -1 else b[at].u() or (b[at + 1].u() shl 8) or (b[at + 2].u() shl 16) or (b[at + 3].u() shl 24)

    private fun indexOf(b: ByteArray, what: ByteArray): Int {
        outer@ for (i in 0..b.size - what.size) {
            for (j in what.indices) if (b[i + j] != what[j]) continue@outer
            return i
        }
        return -1
    }

    private val LYRIC_KEYS = setOf("LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS")

    /** Теги лежат в начале файла; у M4A «moov» бывает и в конце — тогда читаем весь файл, но не больше этого. */
    private const val MAX_READ = 24 * 1024 * 1024
}
