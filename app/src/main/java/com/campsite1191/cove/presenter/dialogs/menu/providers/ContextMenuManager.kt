package com.campsite1191.cove.presenter.dialogs.menu.providers

import android.content.Context
import com.campsite1191.cove.di.ChannelGroupServiceWrapperEntryPoint
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.RemoveGroupMenuProvider
import com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup.RenameGroupMenuProvider
import java.util.Collections

class ContextMenuManager(context: Context) {
    private val providers = ArrayList<ContextMenuProvider>()

    init {
        // The providers are made by hand: the service comes from the graph once, here, rather than in each of them
        val channelGroupService = ChannelGroupServiceWrapperEntryPoint.from(context)

        // NOTE: don't change idx after release
        providers.add(ChannelGroupMenuProvider(context, 0, channelGroupService))
        providers.add(RemoveGroupMenuProvider(context, 1, channelGroupService))
        providers.add(RenameGroupMenuProvider(context, 2, channelGroupService))
    }

    fun getProviders(): List<ContextMenuProvider> = Collections.unmodifiableList(providers)
}
