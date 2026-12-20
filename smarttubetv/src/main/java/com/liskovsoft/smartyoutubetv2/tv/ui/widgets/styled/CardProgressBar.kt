package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.styled

import android.content.Context
import android.util.AttributeSet
import android.widget.ProgressBar
import androidx.annotation.RequiresApi
import com.liskovsoft.smartyoutubetv2.tv.R

class CardProgressBar : ProgressBar {
    constructor(context: Context) : super(context, null, R.attr.cardProgressStyle)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs, R.attr.cardProgressStyle)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, R.attr.cardProgressStyle)

    @RequiresApi(api = 21)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int) :
            super(context, attrs, R.attr.cardProgressStyle, defStyleRes)
}
