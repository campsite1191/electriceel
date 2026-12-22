package com.campsite1191.cove.ui.widgets.search

import com.campsite1191.cove.di.GeneralDataEntryPoint

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.leanback.widget.SearchOrbView
import com.campsite1191.cove.config.prefs.GeneralData

/**
 *     1) Add long click listener <br></br>
 *     2) Disable short click if corresponding option enabled
 */
class LongClickSearchOrbView : SearchOrbView, View.OnLongClickListener {
    private var longClickListener: OnLongClickListener? = null

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        setOnLongClickListener(this)
    }

    override fun onClick(view: View) {
        // MOD: Disable short click if corresponding option enabled
        if (!GeneralDataEntryPoint.from(context).isOkButtonLongPressDisabled()) {
            super.onClick(view)
        } else {
            longClickListener?.onLongClick(view)
        }
    }

    override fun onLongClick(view: View): Boolean {
        val listener = longClickListener
        return if (listener != null) {
            listener.onLongClick(view)
        } else {
            super.onClick(view)
            true
        }
    }

    fun setOnOrbLongClickedListener(listener: OnLongClickListener?) {
        longClickListener = listener
    }
}
