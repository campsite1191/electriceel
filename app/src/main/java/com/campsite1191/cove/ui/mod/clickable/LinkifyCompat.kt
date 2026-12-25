package com.campsite1191.cove.ui.mod.clickable

import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.text.util.Linkify
import android.view.View
import android.widget.TextView
import androidx.core.text.util.LinkifyCompat as CoreLinkifyCompat

/**
 * Links in a message on TV: standard links are found by AndroidX, time codes by [TIME_CODE]. Clicks go to the handler on the
 * TextView instead of opening the URL.
 */
internal object LinkifyCompat {
    const val WEB_URLS = Linkify.WEB_URLS
    const val EMAIL_ADDRESSES = Linkify.EMAIL_ADDRESSES
    const val PHONE_NUMBERS = Linkify.PHONE_NUMBERS
    const val MAP_ADDRESSES = Linkify.MAP_ADDRESSES
    const val TIME_CODES = 0x10
    const val ALL = Linkify.ALL or TIME_CODES

    private val TIME_CODE = Regex("((?:\\b|$|^)(?:\\d+:\\d+)(?::\\d+)?(?:\\b|$|^))")

    interface LinkifyClickHandler {
        fun onUrlClick(link: String)
        fun onTimeClick(timeCode: String)
    }

    fun addLinks(text: TextView, mask: Int, onClick: LinkifyClickHandler?): Boolean {
        if (onClick != null) {
            text.setTag(com.campsite1191.cove.R.id.linkify_click_handler, onClick)
        }

        if (mask == 0) {
            return false
        }

        val spannable = text.text as? Spannable ?: SpannableString.valueOf(text.text)
        addLinks(spannable, mask)

        if (text.text !== spannable) {
            text.text = spannable
        }

        if (text.movementMethod !is LinkMovementMethod) {
            text.movementMethod = LineMovementMethod.instanceValue
        }

        return true
    }

    private fun addLinks(text: Spannable, mask: Int) {
        val old = text.getSpans(0, text.length, URLSpan::class.java)
        for (i in old.indices.reversed()) {
            text.removeSpan(old[i])
        }

        val standardMask = mask and Linkify.ALL
        if (standardMask != 0) {
            CoreLinkifyCompat.addLinks(text, standardMask)
        }

        val standardRanges = ArrayList<Pair<Int, Int>>()
        for (span in text.getSpans(0, text.length, URLSpan::class.java)) {
            val start = text.getSpanStart(span)
            val end = text.getSpanEnd(span)
            val url = span.url
            standardRanges.add(start to end)
            text.removeSpan(span)
            text.setSpan(ClickableUrlSpan(url, false), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        if (mask and TIME_CODES != 0) {
            for (match in TIME_CODE.findAll(text)) {
                val start = match.range.first
                val end = match.range.last + 1

                if (standardRanges.none { start < it.second && end > it.first }) {
                    text.setSpan(ClickableUrlSpan(match.value, true), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
    }

    private class ClickableUrlSpan(url: String, private val isTime: Boolean) : URLSpan(url) {
        override fun onClick(widget: View) {
            val handler = widget.getTag(com.campsite1191.cove.R.id.linkify_click_handler) as? LinkifyClickHandler

            if (isTime) {
                handler?.onTimeClick(url)
            } else if (handler != null) {
                handler.onUrlClick(url)
            } else {
                super.onClick(widget)
            }
        }
    }
}
