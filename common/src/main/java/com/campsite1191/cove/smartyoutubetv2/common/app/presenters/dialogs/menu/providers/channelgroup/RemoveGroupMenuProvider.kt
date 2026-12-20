package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup

import android.content.Context
import com.campsite1191.cove.smartyoutubetv2.common.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.ContextMenuProvider
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil

class RemoveGroupMenuProvider(context: Context, idx: Int) : ContextMenuProvider(context, idx) {
    private val service = checkNotNull(ChannelGroupServiceWrapper.instance(context))

    override fun getTitleResId(): Int = R.string.unpin_group_from_sidebar

    override fun onClicked(item: Video, callback: VideoMenuCallback?) {
        val currentContext = context ?: return

        AppDialogUtil.showConfirmationDialog(currentContext, currentContext.getString(R.string.unpin_group_from_sidebar)) {
            service.removeChannelGroup(service.findChannelGroupById(item.channelGroupId))
            BrowsePresenter.instance(currentContext).unpinItem(item)
            AppDialogPresenter.instance(currentContext).closeDialog()
        }
    }

    override fun isEnabled(item: Video?): Boolean = item != null && item.channelGroupId != null

    override fun getMenuType(): Int = ContextMenuProvider.MENU_TYPE_SECTION
}
