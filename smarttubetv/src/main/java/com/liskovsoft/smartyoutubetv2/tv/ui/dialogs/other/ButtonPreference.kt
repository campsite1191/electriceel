package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState
import com.liskovsoft.smartyoutubetv2.tv.R

/**
 * A button's row: a description of several lines (e.g. a line per server checked) shows each of them, the row as tall as they need.
 * Any other shows in two lines at most, as the layout's.<br></br>
 * It may start with an avatar (e.g. a channel's, see setAvatarUrl), and end with a spinner while its work runs (see setBusyState).
 */
class ButtonPreference(context: Context) : Preference(context) {
    private var hasAvatar = false
    private var busyState: BusyState? = null
    /**
     * Held here: the state holds it weakly (see BusyState#addListener)
     */
    private val onBusyChange = Runnable { showBusy() }
    /**
     * The spinner of the row last bound to this button: shown or hidden in place as the work starts and ends, the row not bound
     * again (which would fade it out and in)
     */
    private var busySpinner: View? = null

    /**
     * A spinner at the end of the row while the work runs (e.g. Check for updates), its place kept while it doesn't (see
     * preference_widget_busy). Before the button is added to its screen: the row's layout is picked then.
     */
    fun setBusyState(state: BusyState) {
        busyState = state
        setWidgetLayoutResource(R.layout.preference_widget_busy)
        state.addListener(onBusyChange)
    }

    private fun showBusy() {
        // Not once the view is another row's (the rows' views are reused): that one's bound with its own state
        val spinner = busySpinner
        if (spinner != null && spinner.getTag(R.id.preference_busy) === this) {
            spinner.visibility = if (busyState?.isBusy() == true) View.VISIBLE else View.INVISIBLE
        }
    }

    /**
     * The row starts with the image, round and bigger than the layout's icons. A circle shows until it's loaded, so the row
     * never moves when it comes.
     */
    fun setAvatarUrl(url: String?) {
        val context = context
        val size = context.resources.getDimensionPixelSize(R.dimen.preference_avatar_size)

        hasAvatar = true
        setIcon(createPlaceholder(context, size))

        Glide.with(context)
            .load(url)
            .circleCrop()
            .into(object : CustomTarget<Drawable>(size, size) {
                override fun onResourceReady(@NonNull resource: Drawable, @Nullable transition: Transition<in Drawable>?) {
                    setIcon(resource)
                }

                override fun onLoadCleared(@Nullable placeholder: Drawable?) {
                    // NOP: the row keeps the avatar while it's shown
                }
            })
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val summaryView = holder.findViewById(android.R.id.summary) as? TextView

        if (summaryView != null) {
            val text = summary
            // Each bind: the row's view may have been another button's
            summaryView.maxLines = if (text != null && TextUtils.indexOf(text, '\n') >= 0) Int.MAX_VALUE else SUMMARY_MAX_LINES
        }

        val icon = holder.findViewById(android.R.id.icon) as? ImageView

        if (icon != null) {
            applyIconSize(icon)
        }

        // Only in the rows of the buttons with a state (their layout, see setBusyState)
        val spinner = holder.findViewById(R.id.preference_busy)

        if (spinner != null) {
            spinner.setTag(R.id.preference_busy, this)
            busySpinner = spinner
            showBusy()
        }
    }

    /**
     * An avatar's size, or the layout's. Each bind: the row's view may have been another button's.
     */
    private fun applyIconSize(icon: ImageView) {
        val params = icon.layoutParams
        var layoutSize: Any? = icon.getTag(R.id.preference_icon_layout_size)

        if (layoutSize == null) {
            layoutSize = params.width
            icon.setTag(R.id.preference_icon_layout_size, layoutSize)
        }

        val size = if (hasAvatar) context.resources.getDimensionPixelSize(R.dimen.preference_avatar_size) else layoutSize as Int

        if (params.width != size || params.height != size) {
            params.width = size
            params.height = size
            icon.layoutParams = params
        }
    }

    private companion object {
        /**
         * modern_preference.xml's
         */
        private const val SUMMARY_MAX_LINES = 2

        private fun createPlaceholder(context: Context, size: Int): Drawable {
            val circle = GradientDrawable()
            circle.shape = GradientDrawable.OVAL
            circle.setColor(ContextCompat.getColor(context, R.color.preference_avatar_placeholder))
            circle.setSize(size, size)
            return circle
        }
    }
}
