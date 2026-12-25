package com.texfi.w0y.desktop

import com.texfi.w0y.data.ArtistLink
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.YtJson
import kotlin.test.Test
import kotlin.test.assertEquals

class DeskTest {
    private fun song(title: String, artist: String, album: String? = null, time: String? = null) = SongItem(id = title, title = title, artist = artist, album = album, durationText = time)

    @Test
    fun typeWordIsNotAnArtist() {
        val people = listOf(ArtistLink("UC1", "Radiohead"))
        assertEquals("Radiohead", YtJson.named(song("Creep", "Композиция", "Radiohead"), people).artist)
        assertEquals(null, YtJson.named(song("Creep", "Композиция", "Radiohead"), people).album)
        assertEquals("Radiohead", YtJson.named(song("Creep", "Song"), people).artist)
        // Обычная строка остаётся как была, вместе с альбомом.
        val good = song("Creep", "Radiohead", "Pablo Honey")
        assertEquals(good, YtJson.named(good, people))
        assertEquals(good, YtJson.named(good, emptyList()))
    }

    @Test
    fun topCardIsTheArtist() {
        val json = """{"musicCardShelfRenderer":{"title":{"runs":[{"text":"Radiohead","navigationEndpoint":{"browseEndpoint":{"browseId":"UCx"}}}]},"thumbnail":{},"contents":[
            {"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"v1"},"flexColumns":[
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Creep"}]}}},
              {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Композиция"},{"text":" • "},{"text":"3:59"}]}}}]}}]}}"""
        val r = YtJson.mixed(kotlinx.serialization.json.Json.parseToJsonElement(json))
        assertEquals(listOf("Radiohead"), r.artists.map { it.name })
        assertEquals("Radiohead", r.songs.single().artist)
        assertEquals("3:59", r.songs.single().durationText)
    }

    @Test
    fun tableSorts() {
        val a = song("b", "Z", "x", "3:10"); val b = song("A", "y", "w", "0:59"); val c = song("c", "x", null, "1:02:00")
        val all = listOf(a, b, c)
        assertEquals(all, sorted(all, SortBy.NONE, false))
        assertEquals(listOf(b, a, c), sorted(all, SortBy.TITLE, false))
        assertEquals(listOf(c, a, b), sorted(all, SortBy.TIME, true))
    }

    @Test
    fun capsBecomePlain() {
        assertEquals("Лайки", plain("ЛАЙКИ"))
        assertEquals("Рекомендации β", plain("РЕКОМЕНДАЦИИ β"))
        assertEquals("Войти через Google", plain("ВОЙТИ ЧЕРЕЗ GOOGLE"))
        assertEquals("Мои файлы", plain("Мои файлы"))
    }

    private fun row(id: String, place: String?) = """{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"$id"${place?.let { ",\"playlistSetVideoId\":\"$it\"" } ?: ""}},"flexColumns":[
        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$id"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist"}]}}}]}}"""

    private fun more(token: String) = """{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"$token"}}}}"""

    private fun obj(text: String) = kotlinx.serialization.json.Json.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject

    /** Под своим плейлистом лежат рекомендации со своим продолжением: ни они, ни их страницы в состав не идут. */
    @Test
    fun playlistKeepsOnlyItsOwnTracks() = kotlinx.coroutines.runBlocking {
        val first = obj("""{"a":{"musicShelfRenderer":{"contents":[${row("чужой1", null)},${more("REC")}]}},"b":{"musicPlaylistShelfRenderer":{"contents":[${row("мой1", "p1")},${more("OWN")}]}}}""")
        val asked = mutableListOf<String>()
        val got = collectPlaylist(first, 10) { t ->
            asked += t
            obj("""{"contents":[${row("мой2", "p2")},${row("чужой2", null)}]}""")
        }
        assertEquals(listOf("OWN"), asked)
        assertEquals(listOf("мой1", "мой2"), got.songs.map { it.id })
        assertEquals(true, got.complete)
        // Не дочитали: список неполный, и сверка по нему ничего не удалит.
        assertEquals(false, collectPlaylist(first, 10) { null }.complete)
    }

    /** Чужой трек, занесённый прошлой ошибкой, уходит сам, а добавленный руками остаётся. */
    @Test
    fun syncCleansStrangersAndKeepsMine() {
        val plan = com.texfi.w0y.data.SyncMerge.plan(base = setOf("a", "чужой"), local = setOf("a", "чужой", "новый"), remote = setOf("a"), true)
        assertEquals(setOf("чужой"), plan.pullRemove)
        assertEquals(setOf("новый"), plan.pushAdd)
        assertEquals(emptySet(), plan.pullAdd)
    }

    /** Запись в аккаунт выключена: чужое всё равно уходит, а добавленное здесь ждёт и сверкой не стирается. */
    @Test
    fun readOnlySyncCleansToo() {
        val base = setOf("a", "чужой", "убрал"); val local = setOf("a", "чужой", "новый"); val remote = setOf("a", "убрал")
        val plan = com.texfi.w0y.data.SyncMerge.plan(base, local, remote, true)
        val after = local - plan.pullRemove + plan.pullAdd
        assertEquals(setOf("a", "новый"), after)
        val next = com.texfi.w0y.data.SyncMerge.nextBase(base, local, remote, after, failedAdds = plan.pushAdd, failedRemoves = plan.pushRemove)
        assertEquals(setOf("a", "убрал"), next)
        // Следующая сверка ничего не трогает и не возвращает.
        val again = com.texfi.w0y.data.SyncMerge.plan(next, after, remote, true)
        assertEquals(emptySet(), again.pullRemove + again.pullAdd)
        assertEquals(setOf("новый"), again.pushAdd)
    }

    private fun desk() = AppState(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Unconfined), Yt(), Store())

    /** «Перемешать» не трогает хвост похожих, а выключенное возвращает прежний порядок и тот же играющий трек. */
    @Test
    fun shuffleComesBack() {
        val app = desk(); val p = app.player
        app.setSt { it.copy(shuffle = false, queueMode = QueueMode.ORDER) }
        val list = ('a'..'l').map { song(it.toString(), "x") }; val rec = listOf(song("р1", "y"), song("р2", "y"))
        p.demoShow(list + rec, 4, false, setOf("р1", "р2"))
        p.setShuffle(true)
        assertEquals("e", p.current?.id); assertEquals(0, p.index)
        assertEquals(listOf("р1", "р2"), p.queue.takeLast(2).map { it.id })
        assertEquals(list.map { it.id }.toSet(), p.queue.dropLast(2).map { it.id }.toSet())
        p.setShuffle(false)
        assertEquals((list + rec).map { it.id }, p.queue.map { it.id })
        assertEquals("e", p.current?.id)
    }

    /** Выключили «без конца»: похожие ушли, свой список цел. Своё добавленное встаёт перед похожими. */
    @Test
    fun endlessKeepsTheListClean() {
        val app = desk(); val p = app.player
        app.setSt { it.copy(recEndMode = RecEndMode.CONTINUE, repeat = RepeatMode.OFF, queueMode = QueueMode.ORDER) }
        p.demoShow(listOf(song("a", "x"), song("b", "x"), song("р1", "y")), 0, false, setOf("р1"))
        p.enqueue(song("c", "x"), next = false)
        assertEquals(listOf("a", "b", "c", "р1"), p.queue.map { it.id })
        p.changeEndless(false)
        assertEquals(listOf("a", "b", "c"), p.queue.map { it.id })
        assertEquals(false, p.endless)
        p.cycleRepeat()
        assertEquals(RepeatMode.ALL, app.st.repeat); assertEquals(false, p.endless)
    }
}
