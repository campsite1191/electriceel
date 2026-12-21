package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.DeArrowData
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * App-wide bindings. Bridged from the legacy `instance(context)` accessors first, so they can be removed one by one as
 * the code takes them from the graph.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideAppPrefs(@ApplicationContext context: Context): AppPrefs = AppPrefs.instance(context)

    @Provides
    @Singleton
    fun provideDeArrowData(@ApplicationContext context: Context): DeArrowData = DeArrowData.instance(context)

    @Provides
    @Singleton
    fun provideMediaItemService(): MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
}
