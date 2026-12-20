package com.liskovsoft.smartyoutubetv2.tv.presenter

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Pair
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil
import kotlin.math.max

class ChannelCardPresenter : LongClickPresenter() {
    private var defaultBackgroundColor = 0
    private var defaultTextColor = 0
    private var selectedBackgroundColor = 0
    private var newContentBackgroundColor = 0
    private var selectedTextColor = 0
    private var width = 0
    private var height = 0

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context

        defaultBackgroundColor = ModernColorScheme.cardBackground(context, false)
        defaultTextColor = ContextCompat.getColor(context, R.color.card_default_text)
        newContentBackgroundColor = ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardNewContentBackground))
        selectedBackgroundColor = ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardSelectedBackground))
        selectedTextColor = ContextCompat.getColor(context, R.color.card_selected_text_grey)

        updateDimensions(context)

        @SuppressLint("InflateParams")
        val container: View = LayoutInflater.from(context).inflate(R.layout.channel_card, null)
        container.setBackgroundColor(defaultBackgroundColor)

        val textView = container.findViewById<TextView>(R.id.channel_title)
        textView.setBackgroundColor(defaultBackgroundColor)
        textView.setTextColor(defaultTextColor)

        val autoScrollEnabled = isCardTextAutoScrollEnabled(context)
        if (autoScrollEnabled) {
            ViewUtil.setTextScrollSpeed(textView, getCardTextScrollSpeed(context))
        }

        container.setOnFocusChangeListener { _, hasFocus ->
            val backgroundColor = if (hasFocus) selectedBackgroundColor
            else if (textView.getTag(com.liskovsoft.smartyoutubetv2.common.R.id.channel_new_content) != null) newContentBackgroundColor
            else defaultBackgroundColor
            val textColor = if (hasFocus) selectedTextColor else defaultTextColor

            textView.setBackgroundColor(backgroundColor)
            textView.setTextColor(textColor)

            val shaded = VideoCardPresenter.getMarkShaded(textView.text, hasFocus)

            if (shaded != null) {
                textView.text = shaded
            }

            if (!autoScrollEnabled) {
                return@setOnFocusChangeListener
            }

            if (hasFocus) {
                ViewUtil.enableMarquee(textView)
            } else {
                ViewUtil.disableMarquee(textView)
            }
        }

        return ViewHolder(container)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        super.onBindViewHolder(viewHolder, item)

        val context = viewHolder.view.context
        val video = item as Video

        ViewUtil.setDimensions(viewHolder.view.findViewById(R.id.channel_card_wrapper), width, -1) // don't do auto height

        val textView = viewHolder.view.findViewById<TextView>(R.id.channel_title)
        textView.text = getTitle(context, video, viewHolder.view.hasFocus())

        // We should setup props each time because object may be reused by the underlying RecyclerView
        textView.setBackgroundColor(if (video.hasNewContent) newContentBackgroundColor else defaultBackgroundColor)
        textView.setTag(com.liskovsoft.smartyoutubetv2.common.R.id.channel_new_content, if (video.hasNewContent) true else null)

        val imageView = viewHolder.view.findViewById<ImageView>(R.id.channel_image)
        imageView.visibility = View.VISIBLE

        Glide.with(context)
            .load(video.cardImageUrl)
            // Decoded at the size it shows (the card's height, the avatar is square) rather than at the source's,
            // which on a 4K screen is many times bigger than the row
            .override(max(height, 1), max(height, 1))
            // Kept in memory for a card bound again; no disk cache, as everywhere (see GlideCachingModule)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(false)
            .listener(errorListener)
            //.error(R.drawable.card_placeholder) // R.color.lb_grey
            .into(imageView)
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        // Remove references to images so that the garbage collector can free up memory.
        val imageView = viewHolder.view.findViewById<ImageView>(R.id.channel_image)
        imageView.setImageDrawable(null)
    }

    private fun updateDimensions(context: Context) {
        val dimens = getCardDimensPx(context)

        width = dimens.first
        height = dimens.second
    }

    protected fun getCardDimensPx(context: Context): Pair<Int, Int> {
        return GridFragmentHelper.getCardDimensPx(
            context, R.dimen.channel_card_width,
            R.dimen.channel_card_height,
            MainUIData.instance(context).videoGridScale,
            true
        )
    }

    protected fun isCardTextAutoScrollEnabled(context: Context): Boolean {
        return MainUIData.instance(context).isCardTextAutoScrollEnabled
    }

    protected fun getCardTextScrollSpeed(context: Context): Float {
        return MainUIData.instance(context).cardTextScrollSpeed
    }

    private val errorListener = object : RequestListener<Drawable> {
        override fun onLoadFailed(
            @Nullable e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean
        ): Boolean {
            Log.e(TAG, "Glide load failed: $e")
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any?,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean
        ): Boolean {
            return false
        }
    }

    private companion object {
        private val TAG = VideoCardPresenter::class.java.simpleName

        /**
         * The channel's name, after the "AI" marker the channel has
         */
        private fun getTitle(context: Context, video: Video, selected: Boolean): CharSequence? {
            if (video.aiMarkList == -1) {
                return video.getTitle()
            }

            return VideoCardPresenter.addMark(
                context, video.getTitle(), com.liskovsoft.smartyoutubetv2.common.R.string.aislist_mark,
                AiSListFilterData.instance(context).getMarkColor(video.aiMarkList), selected
            )
        }
    }
}
