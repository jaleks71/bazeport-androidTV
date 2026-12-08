package io.github.jaleks71.bazeporttv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import io.github.jaleks71.bazeporttv.data.BazeportApi
import io.github.jaleks71.bazeporttv.data.LocalStorage

class BazeportApplication : Application(), ImageLoaderFactory {

    lateinit var storage: LocalStorage
        private set

    lateinit var api: BazeportApi
        private set

    override fun onCreate() {
        super.onCreate()
        storage = LocalStorage(this)
        api = BazeportApi(storage)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(api.okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
