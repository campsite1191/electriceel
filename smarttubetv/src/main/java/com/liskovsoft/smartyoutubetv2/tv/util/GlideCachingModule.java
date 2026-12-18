package com.liskovsoft.smartyoutubetv2.tv.util;

import android.content.Context;

import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.module.AppGlideModule;

/**
 * Images are temporary: they are not written to the disk cache (see NoOpDiskCache), re-downloaded instead.
 * The memory cache still serves repeats within the session. (ImageRefresh's disk notes consequently stay
 * unused: it short-circuits when no disk cache is set.)
 */
@GlideModule
public class GlideCachingModule extends AppGlideModule {

    @Override
    public void applyOptions(Context context, GlideBuilder builder) {
        builder.setDiskCache(NoOpDiskCache::new);
    }
}
