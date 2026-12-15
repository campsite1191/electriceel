package com.liskovsoft.smartyoutubetv2.tv.util;

import android.content.Context;

import androidx.annotation.NonNull;
import com.bumptech.glide.Glide;
import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.Registry;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.module.AppGlideModule;
import com.liskovsoft.smartyoutubetv2.common.utils.Ipv6AwareUrlLoader;

import java.io.InputStream;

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

    /**
     * No IPv6 for the images either when it doesn't connect (see Ipv6AwareUrlLoader)
     */
    @Override
    public void registerComponents(@NonNull Context context, @NonNull Glide glide, @NonNull Registry registry) {
        registry.replace(GlideUrl.class, InputStream.class, new Ipv6AwareUrlLoader.Factory());
    }
}
