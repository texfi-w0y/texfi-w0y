package com.texfi.w0y.desktop

import com.texfi.w0y.data.SongItem
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlinx.coroutines.delay

/** Звук не по обычной ссылке: раздача SABR-потока и выбор другой загрузки той же песни. */
class SoundTest {
    private fun song(id: String, title: String, artist: String, time: String? = "2:10") = SongItem(id = id, title = title, artist = artist, durationText = time)

    private fun get(url: String, range: String?) =
        HttpClient.newHttpClient().send(
            HttpRequest.newBuilder(URI.create(url)).apply { range?.let { header("Range", it) } }.build(),
            HttpResponse.BodyHandlers.ofByteArray(),
        )

    @Test
    fun relayServesWhatIsStillArriving() {
        val whole = ByteArray(200_000) { (it * 31).toByte() }
        val relay = SabrRelay { error("сеть не нужна") }
        val url =
            relay.open(whole.size.toLong()) { sink ->
                for (at in whole.indices step 20_000) {
                    delay(20)
                    sink(whole.copyOfRange(at, minOf(at + 20_000, whole.size)), 0)
                }
            }
        val all = get(url, null)
        assertEquals(206, all.statusCode())
        assertContentEquals(whole, all.body())
        // Перемотка вперёд и кусок с середины.
        assertContentEquals(whole.copyOfRange(150_000, whole.size), get(url, "bytes=150000-").body())
        assertContentEquals(whole.copyOfRange(100, 201), get(url, "bytes=100-200").body())
        assertEquals(416, get(url, "bytes=200000-").statusCode())
        assertEquals(404, get(url + "x", null).statusCode())
    }

    @Test
    fun relayWithoutKnownLength() {
        val whole = ByteArray(50_000) { it.toByte() }
        val url = SabrRelay { error("сеть не нужна") }.open(null) { it(whole, 0) }
        assertContentEquals(whole, get(url, null).body())
    }

    @Test
    fun picksTheSameSongOnly() {
        val lost = song("lost", "она говорит отстань (Speed Up)", "Кто-то, Другой")
        val found =
            listOf(
                song("lost", "она говорит отстань (Speed Up)", "Кто-то"),
                song("plain", "она говорит отстань", "Кто-то"),
                song("slow", "она говорит отстань (slowed)", "Кто-то"),
                song("cover", "она говорит отстань (speed up cover)", "Кто-то"),
                song("alien", "она говорит отстань (speed up)", "Чужой"),
                song("long", "она говорит отстань (speed up)", "Кто-то", "3:40"),
                song("good", "Она говорит отстань (sped up)", "Кто-то", "2:12"),
            )
        assertEquals(listOf("good"), OtherUpload.pick(lost, found).map { it.id })
        assertEquals(listOf("plain"), OtherUpload.pick(lost.copy(id = "z", title = "Она говорит отстань"), found).map { it.id })
    }
}
