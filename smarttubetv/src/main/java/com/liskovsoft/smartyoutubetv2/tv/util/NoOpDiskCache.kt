package com.liskovsoft.smartyoutubetv2.tv.util

import com.bumptech.glide.load.Key
import com.bumptech.glide.load.engine.cache.DiskCache
import java.io.File

/**
 * No disk cache: thumbnails are temporary, re-downloaded instead of written to flash.
 * The memory cache still serves repeats within the session.
 */
internal class NoOpDiskCache : DiskCache {
    override fun get(key: Key): File? = null

    override fun put(key: Key, writer: DiskCache.Writer) {
        // Nothing stored: the image is downloaded again next time (its url is stable)
    }

    override fun delete(key: Key) {
        // Nothing stored
    }

    override fun clear() {
        // Nothing stored
    }
}
