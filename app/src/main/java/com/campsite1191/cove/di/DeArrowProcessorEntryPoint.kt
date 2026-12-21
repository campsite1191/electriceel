package com.campsite1191.cove.di

import android.content.Context
import com.campsite1191.cove.manager.DeArrowProcessor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Reaches the DeArrow processor from BrowseProcessorManager, which every screen makes with its own item-ready
 * callback, so it can't be injected as one instance. The manager takes its own session from the processor (see
 * DeArrowProcessor.create), and the processor is a singleton of the app graph.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DeArrowProcessorEntryPoint {
    fun deArrowProcessor(): DeArrowProcessor

    companion object {
        @JvmStatic
        fun from(context: Context?): DeArrowProcessor =
            EntryPointAccessors.fromApplication(
                checkNotNull(context) { "No context" }.applicationContext, DeArrowProcessorEntryPoint::class.java
            )
                .deArrowProcessor()
    }
}
