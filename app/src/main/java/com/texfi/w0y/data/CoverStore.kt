package com.texfi.w0y.data

import android.content.Context
import coil3.request.ImageResult
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import timber.log.Timber

/**
 * Обложки скачанных треков, сохранённые навсегда.
 *
 * Кэш картинок Coil живёт в cacheDir: система его чистит, у него свой предел,
 * и у каждого размера обложки там своя запись. Без интернета скачанный трек
 * оставался без обложки. Здесь одна крупная копия на трек в filesDir, и все
 * места приложения берут её вместо сети, с интернетом и без.
 */
object CoverStore {
    private lateinit var dir: File

    /** Ключи сохранённых обложек: проверка без похода к диску на каждую картинку. */
    private val known: MutableSet<String> by lazy {
        ConcurrentHashMap.newKeySet<String>().apply { dir.list()?.forEach { add(it) } }
    }

    fun init(context: Context) {
        dir = File(context.filesDir, "covers").apply { mkdirs() }
    }

    /** Сохранённая копия этой обложки или null. Размер в ссылке не важен. */
    fun fileFor(url: String?): File? {
        val name = nameOf(url) ?: return null
        return if (name in known) File(dir, name) else null
    }

    /** Скачать и сохранить обложку, если её ещё нет. Сеть: только из фона. */
    fun save(url: String?): Boolean {
        val name = nameOf(url) ?: return false
        if (name in known) return true
        val target = File(dir, name)
        val temp = File(dir, "$name.part")
        return runCatching {
            val connection = URL(Thumbnails.sized(url, Thumbnails.HERO)).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            try {
                check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
                connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            } finally {
                connection.disconnect()
            }
            check(temp.renameTo(target))
            known.add(name)
        }.onFailure {
            temp.delete()
            Timber.w(it, "Обложка %s не сохранилась", url)
        }.isSuccess
    }

    fun delete(url: String?) {
        val name = nameOf(url) ?: return
        known.remove(name)
        File(dir, name).delete()
    }

    /**
     * Имя файла по самой картинке, без размера: `=w128-h128` и `=w768-h768`
     * у googleusercontent — одна обложка, у i.ytimg размер в имени файла.
     */
    private fun nameOf(url: String?): String? {
        if (url.isNullOrBlank() || !url.startsWith("http")) return null
        val base =
            when {
                url.contains("googleusercontent.com") || url.contains("ggpht.com") -> url.substringBefore('=')
                else -> Thumbnails.sized(url, Thumbnails.HERO) ?: return null
            }
        val digest = MessageDigest.getInstance("SHA-1").digest(base.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Подменяет ссылку на сохранённый файл до сети и до кэша Coil. */
    object Interceptor : coil3.intercept.Interceptor {
        override suspend fun intercept(chain: coil3.intercept.Interceptor.Chain): ImageResult {
            val file = fileFor(chain.request.data as? String) ?: return chain.proceed()
            return chain.withRequest(chain.request.newBuilder().data(file).build()).proceed()
        }
    }

    private const val TIMEOUT_MS = 15_000
}
