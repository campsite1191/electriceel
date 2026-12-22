package com.campsite1191.cove.presenter

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.leanback.widget.Presenter
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.util.TypingCorrection
import com.campsite1191.cove.R
import com.campsite1191.cove.browse.ui.video.GridFragmentHelper
import com.campsite1191.cove.util.ViewUtil
import com.campsite1191.cove.di.MainUIDataEntryPoint

class SearchFieldPresenter : Presenter() {
    private var width = 0
    private var height = 0

    open class SearchFieldCallback {
        private var text: String? = null

        open fun onTextChanged(text: String?) {
            this.text = text
        }

        fun getText(): String? {
            return text
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        updateDimensions(parent.context)

        val inflater = LayoutInflater.from(parent.context)
        val contentView = inflater.inflate(R.layout.search_field, parent, false)

        val editField = contentView.findViewById<EditText>(R.id.simple_edit_value)
        ViewUtil.setDimensions(editField, width, -1) // don't do auto height
        // Search setting, as the search screen: no suggestions or corrections from the keyboard
        TypingCorrection.applySearchSetting(editField)
        contentView.setOnFocusChangeListener { _, hasFocus ->
            Log.d(TAG, "On edit field focused")
            if (hasFocus) {
                editField.requestFocus()
            }
        }

        editField.setOnClickListener { v ->
            Log.d(TAG, "On click")
            Helpers.showKeyboardAlt(v.context, v)
        }

        return ViewHolder(contentView)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        val callback = item as SearchFieldCallback
        val editField = viewHolder.view.findViewById<EditText>(R.id.simple_edit_value)
        (editField.tag as? TextWatcher)?.let { editField.removeTextChangedListener(it) }
        editField.setText(callback.getText())
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
            }

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
            }

            override fun afterTextChanged(s: Editable) {
                callback.onTextChanged(s.toString())
            }
        }
        editField.addTextChangedListener(watcher)
        editField.tag = watcher
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
    }

    private fun updateDimensions(context: Context) {
        val dimens = getCardDimensPx(context)

        width = dimens.first
        height = dimens.second
    }

    private fun getCardDimensPx(context: Context) = GridFragmentHelper.getCardDimensPx(
            context, R.dimen.channel_card_width,
            R.dimen.channel_card_height,
            MainUIDataEntryPoint.from(context).videoGridScale,
            true
        )

    private companion object {
        private val TAG = SearchFieldPresenter::class.java.simpleName
    }
}
