package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog

class RenameGroupMenuProvider(context: Context, idx: Int) : ContextMenuProvider(context, idx) {
    private val service = checkNotNull(ChannelGroupServiceWrapper.instance(context))

    override fun getTitleResId(): Int = R.string.rename_group

    override fun onClicked(item: Video, callback: VideoMenuCallback?) {
        val currentContext = context ?: return

        AppDialogPresenter.instance(currentContext).closeDialog()
        SimpleEditDialog.showName(currentContext, currentContext.getString(R.string.rename_group), item.title) { newValue ->
            item.title = newValue
            BrowsePresenter.instance(currentContext).renameSection(item)

            service.findChannelGroupById(item.channelGroupId)?.let { service.renameChannelGroup(it, newValue) }

            true
        }
    }

    override fun isEnabled(item: Video?): Boolean = item != null && item.channelGroupId != null

    override fun getMenuType(): Int = ContextMenuProvider.MENU_TYPE_SECTION
}
