package com.campsite1191.cove.ui.modern.compose

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.annotation.Nullable
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.CategoryFilterDataEntryPoint
import com.campsite1191.cove.di.CollaborationsDataEntryPoint
import com.campsite1191.cove.di.ExploreTopicsDataEntryPoint
import com.campsite1191.cove.di.MembersDataEntryPoint
import com.campsite1191.cove.di.ShowsDataEntryPoint
import com.campsite1191.cove.di.StreamedDataEntryPoint
import com.campsite1191.cove.di.TopChannelsDataEntryPoint
import com.campsite1191.cove.di.WatchLaterDataEntryPoint
import com.campsite1191.cove.model.Video
import com.campsite1191.cove.util.CompactInfo
import com.campsite1191.cove.R
import java.util.Locale

/**
 * The text of a card: its second title, the marks of the video and its badge, shared by the Compose cards
 * (and the modern view card).
 */
object CardText {

    /**
     * The second title without the markers: shortened for a short, without the "Streamed" word its marker says instead
     */
    @JvmStatic
    fun getSecondTitle(video: Video): CharSequence? {
        val secondTitle = if (video.isStreamedMarked) CompactInfo.removeStreamed(video.getSecondTitle()) else video.getSecondTitle()
        return if (video.isShorts) CompactInfo.compact(secondTitle) else secondTitle
    }

    /**
     * Only the markers of the video ("AI • Collab • Streamed"), null when it has none (e.g. for the cards of another skin)
     *
     * @param selected the card has a light background: the markers take their darker shade
     */
    @JvmStatic
    @Nullable
    fun getMarks(context: Context, video: Video, selected: Boolean): CharSequence? {
        val marks = addMarks(context, video, null, selected)
        return if (TextUtils.isEmpty(marks)) null else marks
    }

    /**
     * The text after the markers of the video, in the order of the settings
     */
    private fun addMarks(context: Context, video: Video, text: CharSequence?, selected: Boolean): CharSequence? {
        var text = text

        if (video.isStreamedMarked) {
            text = addMark(context, text, R.string.streamed_label, StreamedDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isLiveMarked) {
            text = addMark(context, text, R.string.live_label, StreamedDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.categoryMarks != 0) {
            text = addCategoryMarks(context, text, video.categoryMarks, selected)
        }

        if (video.isExploreTopicMarked) {
            text = addMark(context, text, R.string.explore_topic_label, ExploreTopicsDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isTopChannelMarked) {
            text = addMark(context, text, R.string.top_channel_label, TopChannelsDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isMembersMarked) {
            text = addMark(context, text, getMembersLabel(context, video), MembersDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isShowMarked) {
            text = addMark(context, text, R.string.show_label, ShowsDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isInWatchLater) {
            text = addMark(context, text, R.string.watch_later_label, WatchLaterDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.isCollaboration) {
            text = addMark(context, text, R.string.collaboration_mark, CollaborationsDataEntryPoint.from(context).getMarkColor(), selected)
        }

        if (video.aiMarkList != -1) {
            text = addMark(context, text, R.string.aislist_mark, AiSListFilterDataEntryPoint.from(context).getMarkColor(video.aiMarkList), selected)
        }

        return text
    }

    /**
     * As YouTube labels it, "Members only" or "Members first", in the language asked for. The app's "Members only" for a badge without a
     * label.
     */
    private fun getMembersLabel(context: Context, video: Video): CharSequence {
        return if (!TextUtils.isEmpty(video.membersLabel)) video.membersLabel!! else context.getString(R.string.members_only_label)
    }

    /**
     * The badge on the image: new content, live, a short (not in the Shorts section, where every card is one), else the
     * video's own (its duration)
     */
    @JvmStatic
    fun getBadgeText(context: Context, video: Video): String? {
        return if (video.hasNewContent) context.getString(R.string.badge_new_content)
        else if (video.isLive) context.getString(R.string.badge_live)
        else if (video.isShorts && !video.belongsToShorts()) context.getString(R.string.header_shorts).uppercase(Locale.getDefault())
        else video.badge
    }

    /**
     * The badge stands out (dark red in the classic look) for new content, a live or an upcoming video
     */
    @JvmStatic
    fun isBadgeHighlighted(video: Video): Boolean {
        return video.hasNewContent || video.isLive || video.isUpcoming
    }

    /**
     * In the order of the settings: each marker goes before the text, so the last category comes first
     *
     * @param categoryMarks bits by the index of the filter (see CategoryFilterData)
     */
    private fun addCategoryMarks(context: Context, text: CharSequence?, categoryMarks: Int, selected: Boolean): CharSequence? {
        val filters = CategoryFilterDataEntryPoint.from(context)
        var text = text

        for (i in filters.indices.reversed()) {
            if ((categoryMarks and (1 shl i)) != 0) {
                text = addMark(context, text, filters[i].getLabelResId(), filters[i].getMarkColor(), selected)
            }
        }

        return text
    }

    /**
     * @param markColor the saved ARGB color of the marker or [AiSListFilterData.MARK_COLOR_OFF] (the card text color)
     */
    @JvmStatic
    fun addMark(context: Context, secondTitle: CharSequence?, markResId: Int, markColor: Int, selected: Boolean): CharSequence? {
        return addMark(context, secondTitle, context.getString(markResId), markColor, selected)
    }

    /**
     * @param label e.g. YouTube's own, in the language asked for (see getMembersLabel)
     */
    @JvmStatic
    fun addMark(context: Context, secondTitle: CharSequence?, label: CharSequence?, markColor: Int, selected: Boolean): CharSequence? {
        val mark = SpannableString(label)
        mark.setSpan(StyleSpan(Typeface.BOLD), 0, mark.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        if (markColor != AiSListFilterData.MARK_COLOR_OFF) {
            mark.setSpan(MarkSpan(markColor, selected), 0, mark.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        return if (!TextUtils.isEmpty(secondTitle)) TextUtils.concat(mark, " " + Video.TERTIARY_TEXT_DELIM + " ", secondTitle) else mark
    }

    /**
     * Colors a marker ("AI", "Collab", "Watch later", "Show", "Top channel", "Streamed", "Live") with the shade of the saved color that suits the card background
     */
    private class MarkSpan(val color: Int, val selected: Boolean) :
        ForegroundColorSpan(AiSListFilterData.getMarkShade(color, selected))
}
