package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AppPrefs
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
}
