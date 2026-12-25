package com.texfi.w0y.data

import androidx.annotation.StringRes
import com.texfi.w0y.R

/** Пункт «Что нового» на языке человека. */
class NewsLine(@param:StringRes val title: Int, @param:StringRes val text: Int)

/**
 * Что нового в версии, прямо в приложении: описание релиза на GitHub только английское, а здесь
 * свой язык и нет нужды в сети. Нет записи: показывается описание с GitHub, как раньше.
 */
object ReleaseNews {
    /** v0.0.4 beta-7: компьютер, телевизор, новые страницы «Моё». */
    private const val BETA_7 = 20

    private val byVersion: Map<Int, List<NewsLine>> =
        mapOf(
            BETA_7 to
                listOf(
                    NewsLine(R.string.news7_desktop, R.string.news7_desktop_text),
                    NewsLine(R.string.news7_tv, R.string.news7_tv_text),
                    NewsLine(R.string.news7_library, R.string.news7_library_text),
                    NewsLine(R.string.news7_downloads, R.string.news7_downloads_text),
                    NewsLine(R.string.news7_fixes, R.string.news7_fixes_text),
                ),
        )

    fun of(versionCode: Int): List<NewsLine> = byVersion[versionCode].orEmpty()
}
