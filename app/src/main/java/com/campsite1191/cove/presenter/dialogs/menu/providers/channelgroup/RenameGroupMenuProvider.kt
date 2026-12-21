package com.campsite1191.cove.presenter.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.presenter.AppDialogPresenter
import com.campsite1191.cove.presenter.BrowsePresenter
import com.campsite1191.cove.presenter.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.presenter.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.util.SimpleEditDialog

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
