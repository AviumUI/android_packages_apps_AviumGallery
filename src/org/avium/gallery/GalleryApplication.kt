package org.avium.gallery

import android.app.Application
import android.content.ComponentCallbacks2
import org.avium.gallery.data.MediaRepository
import org.avium.gallery.data.ThumbnailCache

class GalleryApplication : Application() {

    lateinit var mediaRepository: MediaRepository
        private set

    lateinit var thumbnailCache: ThumbnailCache
        private set

    override fun onCreate() {
        super.onCreate()
        mediaRepository = MediaRepository(this)
        thumbnailCache = ThumbnailCache(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            thumbnailCache.evictAll()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        thumbnailCache.evictAll()
    }
}
