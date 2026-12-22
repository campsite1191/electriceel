package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.CategoryFilterData
import com.campsite1191.cove.config.prefs.DeArrowData
import com.campsite1191.cove.config.prefs.KeywordFilterData
import com.campsite1191.cove.media.googleapi.oauth2.impl.GoogleSignInService
import com.campsite1191.cove.media.mediaserviceinterfaces.ChannelGroupService
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.SignInService
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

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

    /**
     * Music, gaming, sports, news and tech, in the order of the settings (see CategoryFilterData).
     */
    @Provides
    @Singleton
    fun provideCategoryFilterData(@ApplicationContext context: Context): Array<CategoryFilterData> =
        Array(CategoryFilterData.KEYS.size) { CategoryFilterData(context, it) }

    @Provides
    @Singleton
    fun provideDeArrowData(@ApplicationContext context: Context): DeArrowData = DeArrowData.instance(context)

    @Provides
    @Singleton
    fun provideKeywordFilterData(@ApplicationContext context: Context): KeywordFilterData =
        KeywordFilterData.instance(context)

    @Provides
    @Singleton
    fun provideMediaItemService(): MediaItemService = YouTubeServiceManager.instance().getMediaItemService()

    @Provides
    @Singleton
    fun provideSignInService(): SignInService = YouTubeServiceManager.instance().getSignInService()

    @Provides
    @Singleton
    fun provideChannelGroupService(): ChannelGroupService = YouTubeServiceManager.instance().getChannelGroupService()

    @Provides
    @Singleton
    fun provideGoogleSignInService(): GoogleSignInService = GoogleSignInService.instance()

    /**
     * The main thread, where the group filler does its short holds (see GroupFiller). Tests pass their own dispatcher.
     */
    @Provides
    @Singleton
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main
}
