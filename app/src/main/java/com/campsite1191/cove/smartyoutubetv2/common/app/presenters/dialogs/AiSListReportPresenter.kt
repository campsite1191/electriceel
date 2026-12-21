package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs

import android.content.Context
import android.util.Log
import com.campsite1191.cove.media.mediaserviceinterfaces.MediaItemService
import com.campsite1191.cove.media.mediaserviceinterfaces.data.AiSListReport
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.R
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.campsite1191.cove.smartyoutubetv2.common.misc.AiSListManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.BlockedChannelManager
import com.campsite1191.cove.smartyoutubetv2.common.misc.MediaServiceManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.AiSListFilterData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.BlockedChannelData
import com.campsite1191.cove.smartyoutubetv2.common.utils.AppDialogUtil
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages
import com.campsite1191.cove.media.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

/**
 * Reports the channel of a video to AiSList as one that publishes AI-generated content, as the AiBlock extension does:
 * the video is the evidence, and a channel on the blocklist or reported from this device before isn't sent again.<br></br>
 * Each report is confirmed first, the dialog showing the handle and who the report is credited to.
 */
class AiSListReportPresenter private constructor(context: Context) : BasePresenter<Void>(context) {
    private val manager: AiSListManager = AiSListManager.instance(context)
    private val filterData: AiSListFilterData = AiSListFilterData.instance(context)
    private val itemService: MediaItemService = YouTubeServiceManager.instance().getMediaItemService()
    private var action: Disposable? = null

    /**
     * Over the menu the report is chosen in. A collaboration asks which of its channels first.
     * @param onBlocked the channel was blocked too (see [AiSListFilterData.isBlockOnReportEnabled])
     */
    fun report(video: Video?, onBlocked: Runnable?) {
        if (video == null || video.videoId == null) {
            return
        }

        RxHelper.disposeActions(action)
        action = manager.getChannelHandles(video)
            .subscribe(
                { handles ->
                    when {
                        handles.isEmpty() -> MessageHelpers.showMessage(context, R.string.aislist_report_no_handle)
                        handles.size == 1 -> confirm(video, handles.keys.iterator().next(), video, onBlocked)
                        else -> pickChannel(video, handles, onBlocked)
                    }
                },
                { error ->
                    Log.e(TAG, String.format("Can't find the handle: %s", error?.message))
                    MessageHelpers.showMessage(context, R.string.aislist_report_no_handle)
                }
            )
    }

    private fun pickChannel(video: Video, handles: Map<String, String>, onBlocked: Runnable?) {
        val dialogPresenter = AppDialogPresenter.instance(requireContext())
        val options = ArrayList<OptionItem>()

        for (handle in handles.keys) {
            options.add(
                UiOptionItem.from(handle) { confirm(video, handle, getBlockedChannel(video, handles, handle), onBlocked) }
            )
        }

        val title = requireContext().getString(R.string.aislist_report_pick_channel)
        dialogPresenter.appendStringsCategory(title, options)
        dialogPresenter.showDialog(title)
    }

    /**
     * What block on report blocks: the video's channel, as Block the channel does, or another channel of a collaboration than
     * its uploader by that channel's id (the collaborations it's in go too, see BlockedChannelManager.isBlocked).
     * @param handles the uploader's first
     * @return null when the channel's id isn't known
     */
    private fun getBlockedChannel(video: Video, handles: Map<String, String>, handle: String): Video? {
        if (handle == handles.keys.iterator().next()) {
            return video
        }

        val channelId = handles[handle]

        if (!BlockedChannelData.isChannelId(channelId)) {
            return null
        }

        // The name of the Blocked channels section, the handle when the channel was never seen alone
        val name = manager.getCachedChannelName(handle)
        val channel = Video()
        channel.channelId = channelId
        channel.title = name ?: handle
        channel.author = channel.title

        return channel
    }

    /**
     * @param blockedChannel the channel block on report blocks, null for none (see getBlockedChannel)
     */
    private fun confirm(video: Video, handle: String, blockedChannel: Video?, onBlocked: Runnable?) {
        if (manager.isBlocklisted(handle)) {
            MessageHelpers.showMessage(context, R.string.aislist_report_blocklisted, handle)
            return
        }

        if (manager.isReported(handle)) {
            MessageHelpers.showMessage(context, R.string.aislist_report_already_reported, handle)
            return
        }

        val username = username

        AppDialogUtil.showConfirmationDialog(
            requireContext(),
            requireContext().getString(R.string.aislist_report_confirm, handle, username)
        ) { send(video, handle, blockedChannel, username, onBlocked) }
    }

    private fun send(
        video: Video,
        handle: String,
        blockedChannel: Video?,
        username: String,
        onBlocked: Runnable?
    ) {
        // Like Block the channel: the menu is closed at once, the answer comes as a message
        AppDialogPresenter.instance(requireContext()).closeDialog()

        RxHelper.disposeActions(action)
        action = itemService.reportAiSListChannelObserve(
            handle, String.format(VIDEO_URL, video.videoId), username
        )
            .subscribe(
                { report -> onReport(handle, blockedChannel, report, onBlocked) },
                { error ->
                    Log.e(TAG, String.format("Can't report %s: %s", handle, error?.message))
                    val context = context

                    // With why, and the server's host (see ErrorMessages#describe)
                    if (context != null) {
                        MessageHelpers.showMessage(
                            context,
                            context.getString(R.string.aislist_report_offline) + "\n" + ErrorMessages.describe(error)
                        )
                    }
                }
            )
    }

    private fun onReport(handle: String, blockedChannel: Video?, report: AiSListReport, onBlocked: Runnable?) {
        if (!report.isAccepted) {
            // The answer came after the screen was gone (see getErrorMessage)
            val context = context ?: return

            // With why, and the server's host, e.g. "HTTP 503 (api.aisloplist.com)": a proxy's refusal read as AiSList's
            val failure = report.failure
            MessageHelpers.showMessage(
                context,
                if (failure != null) getErrorMessage(report) + "\n" + failure else getErrorMessage(report)
            )
            return
        }

        manager.onReported(handle)

        val context = requireContext()
        var message: String = report.message ?: context.getString(R.string.aislist_report_sent, handle)

        if (filterData.isBlockOnReportEnabled() && blockedChannel != null && block(blockedChannel)) {
            message += "\n" + context.getString(R.string.channel_blocked)

            onBlocked?.run()
        }

        MessageHelpers.showMessage(context, message)
    }

    /**
     * As Block the channel does it
     * @return the channel wasn't blocked before
     */
    private fun block(video: Video): Boolean {
        val blockedChannelManager = BlockedChannelManager.instance(requireContext())

        if (video.getAuthor() == null || blockedChannelManager.isBlocked(video)) {
            return false
        }

        blockedChannelManager.block(video)

        if (BlockedChannelData.instance(requireContext()).getChannelCount() == 1) { // show on add first channel
            BrowsePresenter.instance(requireContext()).enableSection(MediaGroup.TYPE_BLOCKED_CHANNELS, true)
        }

        return true
    }

    private fun getErrorMessage(report: AiSListReport): String {
        val context = requireContext()

        return when (report.status) {
            0, 502, 503, 504 -> context.getString(R.string.aislist_report_offline)
            403 -> context.getString(R.string.aislist_report_banned)
            429 -> context.getString(R.string.aislist_report_rate_limited)
            else -> report.message ?: context.getString(R.string.aislist_report_failed, report.status)
        }
    }

    /**
     * The name of the selected YouTube account when the reports are credited to it, else [ANONYMOUS]
     */
    private val username: String
        get() {
            if (filterData.getReportAs() != AiSListFilterData.REPORT_AS_ACCOUNT_NAME) {
                return ANONYMOUS
            }

            val account = MediaServiceManager.instance().getSelectedAccount()
            val name = account?.name?.trim()

            return if (!name.isNullOrEmpty()) name else ANONYMOUS
        }

    private fun requireContext(): Context = checkNotNull(context) { "No context" }

    companion object {
        private const val TAG = "AiSListReportPresenter"

        @JvmField
        val ANONYMOUS = "Anonymous" // what the AiBlock extension sends without a name
        private const val VIDEO_URL = "https://www.youtube.com/watch?v=%s"

        @JvmStatic
        fun instance(context: Context): AiSListReportPresenter = AiSListReportPresenter(context)
    }
}
