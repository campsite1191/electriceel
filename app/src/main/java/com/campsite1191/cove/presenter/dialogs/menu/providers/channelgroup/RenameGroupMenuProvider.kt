package com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.util.SimpleEditDialog

class RenameGroupMenuProvider(
    context: Context,
    idx: Int,
    private val service: ChannelGroupServiceWrapper
) : ContextMenuProvider(context, idx) {

    override val titleResId: Int get() = R.string.rename_group

    override fun onClicked(item: Video, callback: VideoMenuCallback?) {
        val currentContext = context ?: return

        AppDialogEntryPoint.from(currentContext).closeDialog()
        SimpleEditDialog.showName(currentContext, currentContext.getString(R.string.rename_group), item.title) { newValue ->
            item.title = newValue
            BrowseEntryPoint.from(currentContext).renameSection(item)

            service.findChannelGroupById(item.channelGroupId)?.let { service.renameChannelGroup(it, newValue) }

            true
        }
    }

    override fun isEnabled(item: Video?): Boolean = item != null && item.channelGroupId != null

    override val menuType: Int get() = ContextMenuProvider.MENU_TYPE_SECTION
}
