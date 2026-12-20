package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import android.util.AttributeSet
import androidx.preference.MultiSelectListPreference

class StringListPreference : MultiSelectListPreference {
    /**
     * The addresses and time codes of the dialog message are links (see LeanbackListPreferenceDialogFragment)
     */
    var isLinkified: Boolean = true

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int) :
            super(context, attrs, defStyleAttr, defStyleRes)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
            super(context, attrs, defStyleAttr)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context) : super(context)
}
