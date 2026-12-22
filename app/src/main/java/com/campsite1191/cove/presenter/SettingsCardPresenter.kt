package com.campsite1191.cove.presenter

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.model.SettingsItem
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.R
import com.campsite1191.cove.ui.modern.common.ModernColorScheme
import com.campsite1191.cove.util.ViewUtil
import com.campsite1191.cove.di.MainUIDataEntryPoint

class SettingsCardPresenter : Presenter() {
    private var defaultBackgroundColor = 0
    private var defaultTextColor = 0
    private var selectedBackgroundColor = 0
    private var selectedTextColor = 0

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val context = parent.context

        defaultBackgroundColor = ModernColorScheme.cardBackground(context, false)
        defaultTextColor = ContextCompat.getColor(context, R.color.card_default_text)
        selectedBackgroundColor = ContextCompat.getColor(context, R.color.card_selected_background_white)
        selectedTextColor = ContextCompat.getColor(context, R.color.card_selected_text_grey)

        @SuppressLint("InflateParams")
        val container: View = LayoutInflater.from(context).inflate(R.layout.settings_card, null)
        container.setBackgroundColor(defaultBackgroundColor)

        val textView = container.findViewById<TextView>(R.id.settings_title)
        textView.setBackgroundColor(defaultBackgroundColor)
        textView.setTextColor(defaultTextColor)

        ViewUtil.setTextScrollSpeed(textView, getCardTextScrollSpeed(context))

        container.setOnFocusChangeListener { _, hasFocus ->
            val backgroundColor = if (hasFocus) selectedBackgroundColor else defaultBackgroundColor
            val textColor = if (hasFocus) selectedTextColor else defaultTextColor

            textView.setBackgroundColor(backgroundColor)
            textView.setTextColor(textColor)

            if (hasFocus) {
                ViewUtil.enableMarquee(textView)
            } else {
                ViewUtil.disableMarquee(textView)
            }
        }

        return ViewHolder(container)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        val settingsItem = item as SettingsItem

        val textView = viewHolder.view.findViewById<TextView>(R.id.settings_title)

        textView.text = settingsItem.title

        if (settingsItem.imageResId > 0) {
            val context = viewHolder.view.context
            val imageView = viewHolder.view.findViewById<ImageView>(R.id.settings_image)
            imageView.setImageDrawable(ContextCompat.getDrawable(context, settingsItem.imageResId))
            imageView.visibility = View.VISIBLE
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        // NOP
    }

    protected fun isCardTextAutoScrollEnabled(context: Context): Boolean {
        return MainUIDataEntryPoint.from(context).isCardTextAutoScrollEnabled
    }

    protected fun getCardTextScrollSpeed(context: Context): Float {
        return MainUIDataEntryPoint.from(context).cardTextScrollSpeed
    }
}
