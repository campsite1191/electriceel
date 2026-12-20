package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.RemoveGroupMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.RenameGroupMenuProvider
import java.util.Collections

class ContextMenuManager(context: Context) {
    private val providers = ArrayList<ContextMenuProvider>()

    init {
        // NOTE: don't change idx after release
        providers.add(ChannelGroupMenuProvider(context, 0))
        providers.add(RemoveGroupMenuProvider(context, 1))
        providers.add(RenameGroupMenuProvider(context, 2))
    }

    fun getProviders(): List<ContextMenuProvider> = Collections.unmodifiableList(providers)
}
