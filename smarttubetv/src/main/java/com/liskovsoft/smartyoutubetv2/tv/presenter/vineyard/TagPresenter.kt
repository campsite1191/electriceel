package com.liskovsoft.smartyoutubetv2.tv.presenter.vineyard

import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag
import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.User
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.vineyard.TagCardView

class TagPresenter : LongClickPresenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        defaultBackgroundColor = ModernColorScheme.cardBackground(parent.context, false)
        defaultTextColor = ContextCompat.getColor(parent.context, R.color.card_default_text)
        selectedBackgroundColor = ContextCompat.getColor(parent.context, R.color.card_selected_background_white)
        selectedTextColor = ContextCompat.getColor(parent.context, R.color.card_selected_text_grey)

        val cardView = object : TagCardView(parent.context) {
            override fun setSelected(selected: Boolean) {
                updateCardBackgroundColor(this, selected)
                updateCardTextColor(this, selected)
                super.setSelected(selected)
            }
        }

        cardView.isFocusable = true
        cardView.isFocusableInTouchMode = true
        updateCardBackgroundColor(cardView, false)
        updateCardTextColor(cardView, false)
        return ViewHolder(cardView)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
        super.onBindViewHolder(viewHolder, item)

        if (item is Tag) {
            val cardView = viewHolder.view as TagCardView

            item.tag?.let { cardView.setCardText(it) }
        } else if (item is User) {
            val cardView = viewHolder.view as TagCardView

            item.username?.let {
                cardView.setCardText(it)
                cardView.setCardIcon(R.drawable.ic_user)
            }
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
    }

    private companion object {
        private var defaultBackgroundColor = 0
        private var defaultTextColor = 0
        private var selectedBackgroundColor = 0
        private var selectedTextColor = 0

        private fun updateCardBackgroundColor(view: TagCardView, selected: Boolean) {
            view.setBackgroundColor(if (selected) selectedBackgroundColor else defaultBackgroundColor)
        }

        private fun updateCardTextColor(view: TagCardView, selected: Boolean) {
            view.setTextColor(if (selected) selectedTextColor else defaultTextColor)
        }
    }
}
