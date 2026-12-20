package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions

import android.content.Context
import androidx.leanback.widget.Action

class SearchAction(context: Context) : Action(com.liskovsoft.smartyoutubetv2.common.R.id.action_search.toLong()) {
    init {
        val uncoloredDrawable = androidx.core.content.ContextCompat.getDrawable(
            context, com.liskovsoft.smartyoutubetv2.common.R.drawable.action_search
        )

        setIcon(uncoloredDrawable)
        setLabel1(
            context.getString(
                com.liskovsoft.smartyoutubetv2.common.R.string.action_search
            )
        )
    }
}
