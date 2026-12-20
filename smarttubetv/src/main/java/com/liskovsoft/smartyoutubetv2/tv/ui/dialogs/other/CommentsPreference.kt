package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other

import android.content.Context
import android.util.AttributeSet
import androidx.preference.DialogPreference
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver

class CommentsPreference : DialogPreference {
    var commentsReceiver: CommentsReceiver? = null

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int) :
            super(context, attrs, defStyleAttr, defStyleRes)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
            super(context, attrs, defStyleAttr)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context) : super(context)
}
