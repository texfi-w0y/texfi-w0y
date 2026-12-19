package com.texfi.w0y

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.texfi.w0y.data.db.HistoryEntity
import com.texfi.w0y.data.db.SongEntity
import com.texfi.w0y.data.db.W0yDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Быстрый набор идёт за вкусом: старый «хит» уступает тому, что слушают сейчас. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DialDecayTest {
    @Test
    fun recentListeningOutranksAnOldHit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, W0yDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.dao()
            val now = System.currentTimeMillis()
            val day = 24L * 60 * 60 * 1000
            dao.saveSongMeta(SongEntity(id = "old", title = "old", artist = "A"))
            dao.saveSongMeta(SongEntity(id = "new", title = "new", artist = "B"))
            dao.saveSongMeta(SongEntity(id = "once", title = "once", artist = "C"))
            // Полгода назад «old» дослушали 200 раз; на этой неделе «new» — 12 раз.
            repeat(200) { dao.addHistory(HistoryEntity(songId = "old", playedAt = now - 180 * day - it * 60_000L, counted = true)) }
            repeat(12) { dao.addHistory(HistoryEntity(songId = "new", playedAt = now - (it % 6) * day, counted = true)) }
            dao.addHistory(HistoryEntity(songId = "once", playedAt = now, counted = true))

            val order = dao.dialSongs(now = now, minPlays = 2).first().map { it.song.id }
            assertEquals(listOf("new", "old"), order)
        } finally {
            db.close()
        }
    }
}
