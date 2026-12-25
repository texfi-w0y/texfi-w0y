package com.texfi.w0y.desktop

import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.texfi.w0y.data.SongItem
import io.ktor.client.HttpClient
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** То, что можно отдать mpv: адрес, заголовки и громкость записи. */
data class Playable(val url: String, val headers: Map<String, String>, val loudnessDb: Double?)

/**
 * Весь звук SABR-потока подряд, с нулевого байта. YouTube отдаёт часть треков только этим
 * протоколом, без обычной ссылки; куски складываются ровно в тот файл, что лежал бы по ссылке.
 */
@OptIn(ExperimentalSabrApi::class)
internal suspend fun sabrBytes(http: HttpClient, bootstrap: SabrBootstrap, sink: (ByteArray, Int) -> Unit) {
    var next = 0L
    SabrAudioStream(http, bootstrap, initialPlayerTimeMs = 0L).chunks().collect { piece ->
        val from = piece.startRange
        val to = from + piece.data.size
        if (to <= next) return@collect
        if (from > next) throw IOException("SABR: разрыв на байте $next")
        sink(piece.data, (next - from).toInt())
        next = to
    }
    if (next == 0L) throw IOException("SABR: пустой поток")
}

/**
 * Файл, который ещё пишется: читатель ждёт нужный байт, а не получает конец раньше времени.
 * Отдельно от сети, чтобы проверялось тестами.
 */
internal class GrowingFile(val total: Long?) {
    private val file: File = File.createTempFile("w0y-", ".part").also { it.deleteOnExit() }
    private val raf = RandomAccessFile(file, "rw")
    private val lock = Object()
    private var written = 0L
    private var done = false
    private var failed = false

    fun append(data: ByteArray, offset: Int) = synchronized(lock) {
        if (failed) return@synchronized
        raf.seek(written)
        raf.write(data, offset, data.size - offset)
        written += data.size - offset
        lock.notifyAll()
    }

    fun finish(ok: Boolean) = synchronized(lock) {
        if (ok) done = true else failed = true
        lock.notifyAll()
    }

    /** Сколько байт прочитано; -1: файл кончился. Поток, который молчит дольше [waitMs], считается оборванным. */
    fun read(at: Long, into: ByteArray, waitMs: Long = 20_000): Int = synchronized(lock) {
        val end = System.currentTimeMillis() + waitMs
        while (at >= written) {
            if (failed) throw IOException("SABR: поток оборвался")
            if (done) return@synchronized -1
            val left = end - System.currentTimeMillis()
            if (left <= 0) throw IOException("SABR: поток молчит")
            lock.wait(left)
        }
        if (failed) throw IOException("SABR: поток закрыт")
        raf.seek(at)
        raf.read(into, 0, minOf(into.size.toLong(), written - at).toInt())
    }

    fun close() {
        finish(ok = false)
        synchronized(lock) { runCatching { raf.close() } }
        file.delete()
    }
}

/**
 * mpv умеет читать только ссылки и файлы, а SABR это разговор с сервером. Поэтому поток собирается
 * во временный файл и сразу раздаётся с этого же компьютера: адрес 127.0.0.1, случайный порт,
 * случайное имя. Звук начинается с первых кусков, перемотка работает через Range.
 */
class SabrRelay(private val http: () -> HttpClient) {
    private class Entry(val file: GrowingFile, val scope: CoroutineScope)

    private val entries = LinkedHashMap<String, Entry>()
    private val server by lazy {
        ServerSocket(0, 16, InetAddress.getLoopbackAddress()).also { s ->
            thread(isDaemon = true, name = "w0y-sabr") {
                while (true) {
                    val socket = runCatching { s.accept() }.getOrNull() ?: break
                    thread(isDaemon = true, name = "w0y-sabr-io") { runCatching { socket.use(::serve) } }
                }
            }
        }
    }

    fun url(bootstrap: SabrBootstrap): String = open(bootstrap.contentLengthBytes) { sabrBytes(http(), bootstrap, it) }

    internal fun open(total: Long?, load: suspend ((ByteArray, Int) -> Unit) -> Unit): String {
        val name = UUID.randomUUID().toString()
        val entry = Entry(GrowingFile(total), CoroutineScope(SupervisorJob() + Dispatchers.IO))
        synchronized(entries) {
            entries[name] = entry
            // Нужны текущий трек и, на время перехода, прошлый.
            while (entries.size > KEEP) entries.remove(entries.keys.first())?.let { it.scope.cancel(); it.file.close() }
        }
        entry.scope.launch { entry.file.finish(runCatching { load(entry.file::append) }.isSuccess) }
        return "http://127.0.0.1:${server.localPort}/$name"
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = 10_000
        val input = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        val request = input.readLine()?.split(' ') ?: return
        var from = 0L
        var to: Long? = null
        while (true) {
            val line = input.readLine()?.takeIf { it.isNotEmpty() } ?: break
            if (line.startsWith("range:", ignoreCase = true)) {
                val (a, b) = line.substringAfter('=').split('-').let { it[0].trim().toLongOrNull() to it.getOrNull(1)?.trim()?.toLongOrNull() }
                from = a ?: 0L
                to = b
            }
        }
        val out = socket.getOutputStream()
        val file = synchronized(entries) { entries[request.getOrNull(1)?.removePrefix("/")] }?.file
        if (file == null) {
            out.head("404 Not Found", "Content-Length: 0")
            return
        }
        val total = file.total
        if (total != null && from >= total) {
            out.head("416 Range Not Satisfiable", "Content-Range: bytes */$total", "Content-Length: 0")
            return
        }
        val last = if (total != null) minOf(to ?: (total - 1), total - 1) else to
        if (total != null) out.head("206 Partial Content", "Accept-Ranges: bytes", "Content-Range: bytes $from-$last/$total", "Content-Length: ${last!! - from + 1}")
        else out.head("200 OK")
        if (request[0] == "HEAD") return
        if (total == null) from = 0L
        val buffer = ByteArray(32 * 1024)
        var at = from
        while (last == null || at <= last) {
            val n = file.read(at, buffer)
            if (n < 0) break
            val take = if (last == null) n else minOf(n.toLong(), last - at + 1).toInt()
            out.write(buffer, 0, take)
            at += take
        }
        out.flush()
    }

    private fun OutputStream.head(status: String, vararg headers: String) {
        write(("HTTP/1.1 $status\r\nContent-Type: application/octet-stream\r\nConnection: close\r\n" + headers.joinToString("") { "$it\r\n" } + "\r\n").toByteArray())
    }

    private companion object {
        const val KEEP = 2
    }
}

/**
 * Та же песня, залитая другим видео: для треков, которые YouTube удалил или закрыл. Совпасть должны
 * название, исполнитель и вид записи (обычная, ускоренная, ремикс), а длина отличаться не больше
 * чем на несколько секунд: лучше честная ошибка, чем чужая песня.
 */
internal object OtherUpload {
    private val variants =
        listOf(
            listOf("spedup", "speedup", "nightcore"),
            listOf("slowed"),
            listOf("reverb"),
            listOf("remix", "ремикс"),
            listOf("cover", "кавер"),
            listOf("karaoke", "караоке"),
            listOf("instrumental", "минус"),
            listOf("acoustic", "акустика"),
            listOf("live"),
            listOf("8d"),
        )

    fun pick(song: SongItem, found: List<SongItem>): List<SongItem> {
        val title = norm(bare(song.title))
        val artist = norm(mainArtist(song.artist))
        if (title.isEmpty()) return emptyList()
        val kind = kindOf(song.title)
        val length = seconds(song.durationText)
        return found.distinctBy { it.id }
            .filter { it.id != song.id }
            .mapNotNull { other ->
                val name = norm(other.title)
                val byArtist = norm(other.artist).contains(artist)
                if (!name.contains(title)) return@mapNotNull null
                if (artist.isNotEmpty() && !byArtist && !name.contains(artist)) return@mapNotNull null
                if (kindOf(other.title) != kind) return@mapNotNull null
                val otherLength = seconds(other.durationText)
                if (length != null && otherLength != null && abs(length - otherLength) > 7) return@mapNotNull null
                other to (if (norm(bare(other.title)) == title) 2 else 0) + (if (byArtist) 2 else 0) + (if (length != null && otherLength != null) 1 else 0)
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(3)
    }

    fun query(song: SongItem) = "${mainArtist(song.artist)} ${song.title}".trim()

    private fun mainArtist(text: String) = text.substringBefore(',').substringBefore('&').trim()

    private fun kindOf(title: String): Set<Int> = norm(title).let { t -> variants.indices.filter { i -> variants[i].any(t::contains) }.toSet() }

    private fun bare(text: String) = text.replace(Regex("\\s*[(\\[].*?[)\\]]"), "").trim()

    private fun norm(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

    private fun seconds(text: String?): Int? =
        text?.split(':')?.map { it.trim().toIntOrNull() ?: return null }?.fold(0) { acc, n -> acc * 60 + n }
}

/** Найденные замены: за сеанс ищем один раз. */
internal class Replacements {
    private val known = ConcurrentHashMap<String, String>()

    operator fun get(id: String): String? = known[id]

    operator fun set(id: String, other: String) {
        known[id] = other
    }
}
