package com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.AppDialogEntryPoint
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.util.AppDialogUtil

class RemoveGroupMenuProvider(
    context: Context,
    idx: Int,
    private val service: ChannelGroupServiceWrapper
) : ContextMenuProvider(context, idx) {

    override val titleResId: Int get() = R.string.unpin_group_from_sidebar

    override fun onClicked(item: Video, callback: VideoMenuCallback?) {
        val currentContext = context ?: return

        AppDialogUtil.showConfirmationDialog(currentContext, currentContext.getString(R.string.unpin_group_from_sidebar)) {
            service.removeChannelGroup(service.findChannelGroupById(item.channelGroupId))
            BrowseEntryPoint.from(currentContext).unpinItem(item)
            AppDialogEntryPoint.from(currentContext).closeDialog()
        }
    }

    override fun isEnabled(item: Video?): Boolean = item != null && item.channelGroupId != null

    override val menuType: Int get() = ContextMenuProvider.MENU_TYPE_SECTION
}
