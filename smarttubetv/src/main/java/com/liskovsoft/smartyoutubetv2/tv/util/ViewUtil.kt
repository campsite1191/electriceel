package com.liskovsoft.smartyoutubetv2.tv.util

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.TransitionDrawable
import android.os.Build.VERSION
import android.text.TextUtils.TruncateAt
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.FocusHighlight
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.VerticalGridView
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextview.MarqueeTextView
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat.MarqueeTextViewCompat
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.speedmarquee.SpeedMarquee

object ViewUtil {
    /**
     * Focused card zoom factor
     */
    const val FOCUS_ZOOM_FACTOR = FocusHighlight.ZOOM_FACTOR_SMALL
    //const val FOCUS_ZOOM_FACTOR = FocusHighlight.ZOOM_FACTOR_NONE

    /**
     * Dim focused card?
     */
    const val FOCUS_DIMMER_ENABLED = false

    /**
     * Dim other rows in [androidx.leanback.widget.RowPresenter]
     */
    const val ROW_SELECT_EFFECT_ENABLED = false

    /**
     * Scroll continue threshold
     */
    const val GRID_SCROLL_CONTINUE_NUM = 10
    const val ROW_SCROLL_CONTINUE_NUM = 4

    /**
     * Moving right, the row's next page is loaded this many cards before its end (see [RowContinuation])
     */
    const val ROW_PRELOAD_NUM = 20

    /**
     * Checks whether text is truncated (e.g. has ... at the end)
     */
    @JvmStatic
    fun isTruncated(textView: TextView): Boolean {
        val layout = textView.layout
        if (layout != null) {
            val lines = layout.lineCount
            if (lines > 0) {
                val ellipsisCount = layout.getEllipsisCount(lines - 1)
                if (ellipsisCount > 0) {
                    return true
                }
            }
        }

        return false
    }

    @JvmStatic
    fun disableMarquee(vararg textViews: TextView) {
        if (VERSION.SDK_INT <= 19) { // Android 4: Broken grid layout fix
            return
        }

        for (textView in textViews) {
            textView.ellipsize = TruncateAt.END
            // Line below cause broken grid layout on Android 4 and older
            textView.setHorizontallyScrolling(false)

            applyMarqueeRtlParams(textView, false)
        }
    }

    /**
     * [More info](https://stackoverflow.com/questions/3332924/textview-marquee-not-working)
     */
    @JvmStatic
    fun enableMarquee(vararg textViews: TextView) {
        if (VERSION.SDK_INT <= 19) { // Android 4: Broken grid layout fix
            return
        }

        for (textView in textViews) {
            if (isTruncated(textView)) { // multiline scroll fix
                textView.ellipsize = TruncateAt.MARQUEE
                textView.marqueeRepeatLimit = -1
                textView.setHorizontallyScrolling(true)

                // App dialog title fix.
                //textView.setSelected(true);

                applyMarqueeRtlParams(textView, true)
            }
        }
    }

    @JvmStatic
    fun applyMarqueeRtlParams(textView: TextView, scroll: Boolean) {
        if (!Helpers.isTextRTL(textView.text)) {
            // TextView may be reused from rtl context. Do reset.
            // NOTE: don't enable commented options because Setting item's text won't be centered.
            //textView.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            textView.textDirection = View.TEXT_DIRECTION_LTR
            textView.layoutDirection = View.LAYOUT_DIRECTION_LTR
            //textView.setGravity(Gravity.TOP | Gravity.START);
            return
        }

        if (scroll) {
            // Fix: right scrolling on rtl languages
            // Fix: text disappear on rtl languages
            textView.textAlignment = View.TEXT_ALIGNMENT_VIEW_END
            textView.textDirection = View.TEXT_DIRECTION_RTL
            textView.layoutDirection = View.LAYOUT_DIRECTION_RTL
            textView.gravity = Gravity.START
        } else {
            // Fix: text disappear on rtl languages
            textView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
    }

    @JvmStatic
    fun setTextScrollSpeed(textView: TextView, speed: Float) {
        if (VERSION.SDK_INT <= 19) { // Android 4: Broken grid layout fix
            return
        }

        if (textView is MarqueeTextViewCompat) {
            textView.setMarqueeSpeedFactor(speed)
        } else if (textView is MarqueeTextView) {
            textView.setMarqueeSpeedFactor(speed)
        } else if (textView is SpeedMarquee) {
            textView.setSpeed(speed)
        }
    }

    @JvmStatic
    fun enableView(view: View?, enabled: Boolean) {
        if (view != null) {
            view.visibility = if (enabled) View.VISIBLE else View.GONE
        }
    }

    @JvmStatic
    fun setDimensions(view: View?, width: Int, height: Int) {
        if (view != null) {
            val lp = view.layoutParams

            if (lp != null) {
                if (width > 0) {
                    lp.width = width
                }
                if (height > 0) {
                    lp.height = height
                }
                view.layoutParams = lp
            }
        }
    }

    @JvmStatic
    fun isListRowEmpty(obj: Any?): Boolean {
        if (obj is ListRow) {
            val adapter = obj.adapter as VideoGroupObjectAdapter?
            return adapter == null || adapter.isEmpty()
        }

        return true
    }

    /**
     * Lays out an item past each end of the grid (a row of a vertical one, a card of a horizontal one), so its cards are bound
     * and their images loaded before it scrolls in. Leanback lays out only the visible items, with the item prefetch off (see GridLayoutManager).
     */
    @SuppressLint("RestrictedApi")
    @JvmStatic
    fun preloadNextItem(gridView: BaseGridView) {
        val isHorizontal = gridView is HorizontalGridView

        gridView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            var itemSize = 0

            for (i in 0 until gridView.childCount) {
                val child = gridView.getChildAt(i)
                itemSize = Math.max(itemSize, if (isHorizontal) child.width else child.height)
            }

            val extraSpace = itemSize + (if (isHorizontal) gridView.horizontalSpacing else gridView.verticalSpacing)

            if (itemSize > 0 && extraSpace > gridView.extraLayoutSpace) {
                // Another layout, so not in this one
                gridView.post { gridView.extraLayoutSpace = extraSpace }
            }
        }
    }

    /**
     * A copy of the image the view shows, or null when it shows none: to show till a new one is in (a load's placeholder). Not the
     * image itself: its bitmap goes back to Glide's pool when the new load starts.
     */
    @JvmStatic
    @Nullable
    fun copyOfImage(view: ImageView): Drawable? {
        var shown: Drawable? = view.drawable

        // A cross-faded one (e.g. a modern card's thumbnail): the image is its top layer. Its own copy would share the bitmap.
        while (shown is TransitionDrawable && shown.numberOfLayers > 0) {
            shown = shown.getDrawable(shown.numberOfLayers - 1)
        }

        if (shown is BitmapDrawable) {
            val bitmap = shown.bitmap

            if (bitmap == null || bitmap.isRecycled) {
                return null
            }

            val config = bitmap.config ?: Bitmap.Config.ARGB_8888
            val copy = bitmap.copy(config, false)

            return if (copy != null) BitmapDrawable(view.resources, copy) else null
        }

        val state = shown?.constantState

        return state?.newDrawable(view.resources)
    }

    @JvmStatic
    fun glideOptions(): RequestOptions {
        return RequestOptions()
            .diskCacheStrategy(DiskCacheStrategy.NONE) // ensure start animation from beginning
            .skipMemoryCache(true) // ensure start animation from beginning
    }

    @JvmStatic
    fun enableTransparentDialog(context: Context?, rootView: View?) {
        if (context == null || rootView == null || VERSION.SDK_INT <= 19) {
            return
        }

        // Usually null. Present only on parent fragment.
        val mainContainer = rootView.findViewById<View>(androidx.leanback.preference.R.id.settings_preference_fragment_container)
        val mainFrame = rootView.findViewById<View>(R.id.main_frame)
        val itemsContainer = rootView.findViewById<View>(androidx.leanback.preference.R.id.list)
        val title = rootView.findViewById<View>(R.id.decor_title_container)
        val transparent = ContextCompat.getColor(context, com.liskovsoft.smartyoutubetv2.common.R.color.transparent)
        val semiTransparent = ContextCompat.getColor(context, com.liskovsoft.smartyoutubetv2.common.R.color.semi_grey)

        // Disable shadow outline on parent fragment
        if (mainContainer is FrameLayout && VERSION.SDK_INT >= 21) {
            // ViewOutlineProvider: NoClassDefFoundError on API 19
            mainContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
        }
        if (mainFrame is LinearLayout) {
            mainFrame.setBackgroundColor(transparent)
        }
        if (itemsContainer is VerticalGridView) {
            // Set background for individual buttons in the list.
            // This is the only way to do this because items haven't been added yet to the container.
            itemsContainer.setOnChildLaidOutListener { _, view, _, _ ->
                view.setBackgroundResource(R.drawable.transparent_dialog_item_bg)
            }
        }
        if (title is FrameLayout) {
            title.setBackgroundColor(transparent)
            title.visibility = View.GONE
        }
    }

    @JvmStatic
    fun enableLeftDialog(context: Context?, rootView: View?) {
        if (context == null || rootView == null || VERSION.SDK_INT <= 19) {
            return
        }

        // Usually null. Present only on parent fragment.
        val mainContainer = rootView.findViewById<View>(androidx.leanback.preference.R.id.settings_preference_fragment_container)

        if (mainContainer is FrameLayout) {
            (mainContainer.layoutParams as FrameLayout.LayoutParams).gravity = Gravity.START
        }
    }

    @JvmStatic
    fun makeMonochrome(iconView: ImageView) {
        val colorMatrix = ColorMatrix()
        colorMatrix.setSaturation(0f)
        val filter = ColorMatrixColorFilter(colorMatrix)
        iconView.colorFilter = filter
    }

    @JvmStatic
    fun setGravity(view: View?, gravity: Int) {
        if (view == null) {
            return
        }

        val lp = view.layoutParams
        if (lp is FrameLayout.LayoutParams) {
            lp.gravity = gravity
            view.layoutParams = lp
        }
    }

    @JvmStatic
    fun setWidth(view: View?, width: Int) {
        if (view == null) {
            return
        }

        val lp = view.layoutParams
        if (lp != null) {
            lp.width = width
            view.layoutParams = lp
        }
    }

    @JvmStatic
    fun setPadding(view: View?, padding: Int) {
        if (view == null) {
            return
        }

        view.setPadding(padding, view.paddingTop, padding, view.paddingBottom)
    }

    /**
     * Fix SDK 28+ GridLayoutManager broken navigation when using Japanese fonts
     */
    @JvmStatic
    fun fixApi28BrokenGridNavigation(textView: TextView) {
        if (VERSION.SDK_INT >= 28) {
            // 1. Disable dynamic line spacing for special characters (prevents expansion for CJK glyphs)
            textView.setFallbackLineSpacing(false)
        }

        // 2. Remove system font padding to ensure consistent baseline and height
        textView.includeFontPadding = false

        // 3. Add fixed internal padding to create a "safe zone" for both Latin and Japanese text
        val paddingExtra = (4 * textView.resources.displayMetrics.density).toInt()
        textView.setPadding(textView.paddingLeft, paddingExtra, textView.paddingRight, paddingExtra)
    }
}
