package com.texfi.w0y

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.texfi.w0y.data.LocalePrefs
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.allowRgb565
import com.texfi.w0y.data.CoverStore
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class W0yApplication : Application(), SingletonImageLoader.Factory {
    /**
     * Язык применяется и к контексту приложения.
     *
     * Через него строки берут сервис воспроизведения и репозитории — если
     * обернуть только активити, экран будет на выбранном языке, а
     * сообщения об ошибках и уведомление плеера останутся на системном.
     */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocalePrefs.wrap(base))
    }

    /**
     * Смена языка или размера шрифта в системе приходит сюда — выбранный
     * язык нужно наложить заново, иначе он потеряется до перезапуска.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        LocalePrefs.apply(this)
    }

    override fun onCreate() {
        super.onCreate()
        com.texfi.w0y.data.CrashReporter.install(this)
        CoverStore.init(this)
        com.texfi.w0y.playback.localMusicDir = com.texfi.w0y.data.LocalMusic.dir(this)
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }

    /** Обложки скачанных треков берутся с диска: без интернета они не пропадают. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(CoverStore.Interceptor) }
            .apply {
                // Телевизор с гигабайтом памяти: обложка вдвое легче и маленький кеш, чтобы систему не душить.
                if (BuildConfig.TV) {
                    allowRgb565(true)
                    memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.12).build() }
                }
            }
            .build()
}
