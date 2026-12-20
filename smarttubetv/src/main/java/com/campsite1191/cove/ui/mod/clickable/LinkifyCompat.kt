/*
 * Copyright (C) 2016 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.campsite1191.cove.ui.mod.clickable

import android.annotation.SuppressLint
import android.os.Build
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.method.MovementMethod
import android.text.style.URLSpan
import android.text.util.Linkify
import android.text.util.Linkify.MatchFilter
import android.text.util.Linkify.TransformFilter
import android.view.View
import android.webkit.WebView
import android.widget.TextView
import androidx.annotation.IntDef
import androidx.annotation.RestrictTo
import java.io.UnsupportedEncodingException
import java.net.URLEncoder
import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern
import kotlin.annotation.Retention

/**
 * LinkifyCompat brings in {@code Linkify} improvements for URLs and email addresses to older API
 * levels.
 */
object LinkifyCompat {
    private val EMPTY_STRING = arrayOf<String>()
    const val WEB_URLS = 0x01
    const val EMAIL_ADDRESSES = 0x02
    const val PHONE_NUMBERS = 0x04
    const val MAP_ADDRESSES = 0x08
    const val TIME_CODES = 0x10
    const val ALL = WEB_URLS or EMAIL_ADDRESSES or PHONE_NUMBERS or MAP_ADDRESSES or TIME_CODES

    interface LinkifyClickHandler {
        fun onUrlClick(link: String)
        fun onTimeClick(timeCode: String)
    }

    private val COMPARATOR = Comparator<LinkSpec> { a, b ->
        when {
            a.start < b.start -> -1
            a.start > b.start -> 1
            a.end < b.end -> 1
            a.end > b.end -> -1
            else -> 0
        }
    }

    /** @hide */
    @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP_PREFIX)
    @IntDef(
        flag = true,
        value = [Linkify.WEB_URLS, Linkify.EMAIL_ADDRESSES, Linkify.PHONE_NUMBERS,
            Linkify.MAP_ADDRESSES, Linkify.ALL]
    )
    @Retention(AnnotationRetention.SOURCE)
    annotation class LinkifyMask

    /**
     *  Scans the text of the provided Spannable and turns all occurrences
     *  of the link types indicated in the mask into clickable links.
     *  If the mask is nonzero, it also removes any existing URLSpans
     *  attached to the Spannable, to avoid problems if you call it
     *  repeatedly on the same text.
     *
     *  @param text Spannable whose text is to be marked-up with links
     *  @param mask Mask to define which kinds of links will be searched.
     *
     *  @return True if at least one link is found and applied.
     */
    fun addLinks(text: Spannable, @LinkifyMask mask: Int): Boolean {
        if (shouldAddLinksFallbackToFramework()) {
            return Linkify.addLinks(text, mask)
        }
        if (mask == 0) {
            return false
        }

        val old = text.getSpans(0, text.length, URLSpan::class.java)

        for (i in old.indices.reversed()) {
            text.removeSpan(old[i])
        }

        if (mask and Linkify.PHONE_NUMBERS != 0) {
            Linkify.addLinks(text, Linkify.PHONE_NUMBERS)
        }

        val links = ArrayList<LinkSpec>()
        val timeLinks = ArrayList<LinkSpec>()

        if (mask and Linkify.WEB_URLS != 0) {
            gatherLinks(
                links, text, PatternsCompat.AUTOLINK_WEB_URL,
                arrayOf("http://", "https://", "rtsp://"),
                Linkify.sUrlMatchFilter, null
            )
        }

        if (mask and Linkify.EMAIL_ADDRESSES != 0) {
            gatherLinks(
                links, text, PatternsCompat.AUTOLINK_EMAIL_ADDRESS,
                arrayOf("mailto:"), null, null
            )
        }

        if (mask and TIME_CODES != 0) {
            gatherLinks(timeLinks, text, PatternsCompat.AUTOLINK_TIME_CODE, null, null, null)
        }

        if (mask and Linkify.MAP_ADDRESSES != 0) {
            gatherMapLinks(links, text)
        }

        pruneOverlaps(links, text)

        // MOD: force enable scrolling even there's no links in text
        //if (links.size() == 0 && timeLinks.size() == 0) {
        //    return false;
        //}

        for (link in links) {
            if (link.frameworkAddedSpan == null) {
                applyLink(link.url!!, link.start, link.end, text)
            }
        }

        for (timeLink in timeLinks) {
            if (timeLink.frameworkAddedSpan == null) {
                applyTimeLink(timeLink.url!!, timeLink.start, timeLink.end, text)
            }
        }

        return true // force enable scrolling even there's no links in text
    }

    fun addLinks(text: TextView, @LinkifyMask mask: Int, onClick: LinkifyClickHandler?): Boolean {
        if (onClick != null) {
            text.setTag(com.campsite1191.cove.smartyoutubetv2.common.R.id.linkify_click_handler, onClick)
        }

        return addLinks(text, mask)
    }

    /**
     *  Scans the text of the provided TextView and turns all occurrences of
     *  the link types indicated in the mask into clickable links.  If matches
     *  are found the movement method for the TextView is set to
     *  LinkMovementMethod.
     *
     *  @param text TextView whose text is to be marked-up with links
     *  @param mask Mask to define which kinds of links will be searched.
     *
     *  @return True if at least one link is found and applied.
     */
    fun addLinks(text: TextView, @LinkifyMask mask: Int): Boolean {
        if (shouldAddLinksFallbackToFramework()) {
            return Linkify.addLinks(text, mask)
        }
        if (mask == 0) {
            return false
        }

        val t = text.text

        if (t is Spannable) {
            if (addLinks(t, mask)) {
                addLinkMovementMethod(text)
                return true
            }

            return false
        } else {
            val s = SpannableString.valueOf(t)

            if (addLinks(s, mask)) {
                addLinkMovementMethod(text)
                text.text = s

                return true
            }

            return false
        }
    }

    /**
     *  Applies a regex to the text of a TextView turning the matches into
     *  links.  If links are found then UrlSpans are applied to the link
     *  text match areas, and the movement method for the text is changed
     *  to LinkMovementMethod.
     *
     *  @param text         TextView whose text is to be marked-up with links
     *  @param pattern      Regex pattern to be used for finding links
     *  @param scheme       URL scheme string (eg <code>http://</code>) to be
     *                      prepended to the links that do not start with this scheme.
     */
    fun addLinks(text: TextView, pattern: Pattern, scheme: String?) {
        if (shouldAddLinksFallbackToFramework()) {
            Linkify.addLinks(text, pattern, scheme)
            return
        }
        addLinks(text, pattern, scheme, null, null, null)
    }

    /**
     *  Applies a regex to the text of a TextView turning the matches into
     *  links.  If links are found then UrlSpans are applied to the link
     *  text match areas, and the movement method for the text is changed
     *  to LinkMovementMethod.
     *
     *  @param text         TextView whose text is to be marked-up with links
     *  @param pattern      Regex pattern to be used for finding links
     *  @param scheme       URL scheme string (eg <code>http://</code>) to be
     *                      prepended to the links that do not start with this scheme.
     *  @param matchFilter  The filter that is used to allow the client code
     *                      additional control over which pattern matches are
     *                      to be converted into links.
     */
    fun addLinks(
        text: TextView,
        pattern: Pattern,
        scheme: String?,
        matchFilter: MatchFilter?,
        transformFilter: TransformFilter?
    ) {
        if (shouldAddLinksFallbackToFramework()) {
            Linkify.addLinks(text, pattern, scheme, matchFilter, transformFilter)
            return
        }
        addLinks(text, pattern, scheme, null, matchFilter, transformFilter)
    }

    /**
     *  Applies a regex to the text of a TextView turning the matches into
     *  links.  If links are found then UrlSpans are applied to the link
     *  text match areas, and the movement method for the text is changed
     *  to LinkMovementMethod.
     *
     *  @param text TextView whose text is to be marked-up with links.
     *  @param pattern Regex pattern to be used for finding links.
     *  @param defaultScheme The default scheme to be prepended to links if the link does not
     *                       start with one of the <code>schemes</code> given.
     *  @param schemes Array of schemes (eg <code>http://</code>) to check if the link found
     *                 contains a scheme. Passing a null or empty value means prepend defaultScheme
     *                 to all links.
     *  @param matchFilter  The filter that is used to allow the client code additional control
     *                      over which pattern matches are to be converted into links.
     *  @param transformFilter Filter to allow the client code to update the link found.
     */
    @SuppressLint("NewApi")
    fun addLinks(
        text: TextView,
        pattern: Pattern,
        defaultScheme: String?,
        schemes: Array<String>?,
        matchFilter: MatchFilter?,
        transformFilter: TransformFilter?
    ) {
        if (shouldAddLinksFallbackToFramework()) {
            Linkify.addLinks(text, pattern, defaultScheme, schemes, matchFilter, transformFilter)
            return
        }
        val spannable = SpannableString.valueOf(text.text)

        val linksAdded = addLinks(
            spannable, pattern, defaultScheme, schemes, matchFilter,
            transformFilter
        )
        if (linksAdded) {
            text.text = spannable
            addLinkMovementMethod(text)
        }
    }

    /**
     *  Applies a regex to a Spannable turning the matches into
     *  links.
     *
     *  @param text         Spannable whose text is to be marked-up with links
     *  @param pattern      Regex pattern to be used for finding links
     *  @param scheme       URL scheme string (eg <code>http://</code>) to be
     *                      prepended to the links that do not start with this scheme.
     */
    fun addLinks(text: Spannable, pattern: Pattern, scheme: String?): Boolean {
        if (shouldAddLinksFallbackToFramework()) {
            return Linkify.addLinks(text, pattern, scheme)
        }
        return addLinks(text, pattern, scheme, null, null, null)
    }

    /**
     * Applies a regex to a Spannable turning the matches into
     * links.
     *
     * @param spannable    Spannable whose text is to be marked-up with links
     * @param pattern      Regex pattern to be used for finding links
     * @param scheme       URL scheme string (eg <code>http://</code>) to be
     *                     prepended to the links that do not start with this scheme.
     * @param matchFilter  The filter that is used to allow the client code
     *                     additional control over which pattern matches are
     *                     to be converted into links.
     * @param transformFilter Filter to allow the client code to update the link found.
     *
     * @return True if at least one link is found and applied.
     */
    fun addLinks(
        spannable: Spannable,
        pattern: Pattern,
        scheme: String?,
        matchFilter: MatchFilter?,
        transformFilter: TransformFilter?
    ): Boolean {
        if (shouldAddLinksFallbackToFramework()) {
            return Linkify.addLinks(spannable, pattern, scheme, matchFilter, transformFilter)
        }
        return addLinks(
            spannable, pattern, scheme, null, matchFilter,
            transformFilter
        )
    }

    /**
     * Applies a regex to a Spannable turning the matches into links.
     *
     * @param spannable Spannable whose text is to be marked-up with links.
     * @param pattern Regex pattern to be used for finding links.
     * @param defaultScheme The default scheme to be prepended to links if the link does not
     *                      start with one of the <code>schemes</code> given.
     * @param schemes Array of schemes (eg <code>http://</code>) to check if the link found
     *                contains a scheme. Passing a null or empty value means prepend defaultScheme
     *                to all links.
     * @param matchFilter  The filter that is used to allow the client code additional control
     *                     over which pattern matches are to be converted into links.
     * @param transformFilter Filter to allow the client code to update the link found.
     *
     * @return True if at least one link is found and applied.
     */
    @SuppressLint("NewApi")
    fun addLinks(
        spannable: Spannable,
        pattern: Pattern,
        defaultScheme: String?,
        schemes: Array<String>?,
        matchFilter: MatchFilter?,
        transformFilter: TransformFilter?
    ): Boolean {
        if (shouldAddLinksFallbackToFramework()) {
            return Linkify.addLinks(
                spannable, pattern, defaultScheme, schemes, matchFilter,
                transformFilter
            )
        }
        val defaultSchemeValue = defaultScheme ?: ""
        val schemesArray = if (schemes == null || schemes.size < 1) EMPTY_STRING else schemes

        val schemesCopy = Array(schemesArray.size + 1) { index ->
            if (index == 0) {
                defaultSchemeValue.lowercase(Locale.ROOT)
            } else {
                schemesArray[index - 1]?.lowercase(Locale.ROOT) ?: ""
            }
        }

        var hasMatches = false
        val m = pattern.matcher(spannable)

        while (m.find()) {
            val start = m.start()
            val end = m.end()
            var allowed = true

            if (matchFilter != null) {
                allowed = matchFilter.acceptMatch(spannable, start, end)
            }

            if (allowed) {
                val url = makeUrl(m.group(0), schemesCopy, m, transformFilter)

                applyLink(url, start, end, spannable)
                hasMatches = true
            }
        }

        return hasMatches
    }

    private fun shouldAddLinksFallbackToFramework(): Boolean {
        // MOD: use custom realization always
        //return Build.VERSION.SDK_INT >= 28;
        return false
    }

    private fun addLinkMovementMethod(t: TextView) {
        val m = t.movementMethod

        if (m !is LinkMovementMethod) {
            if (t.linksClickable) {
                t.movementMethod = LinkMovementMethod.getInstance()
            }
        }
    }

    private fun makeUrl(
        url: String,
        prefixes: Array<String>,
        matcher: Matcher,
        filter: TransformFilter?
    ): String {
        var result = url
        if (filter != null) {
            result = filter.transformUrl(matcher, result)
        }

        var hasPrefix = false

        for (prefix in prefixes) {
            if (result.regionMatches(0, prefix, 0, prefix.length, ignoreCase = true)) {
                hasPrefix = true

                // Fix capitalization if necessary
                if (!result.regionMatches(0, prefix, 0, prefix.length)) {
                    result = prefix + result.substring(prefix.length)
                }

                break
            }
        }

        if (!hasPrefix && prefixes.isNotEmpty()) {
            result = prefixes[0] + result
        }

        return result
    }

    private fun gatherLinks(
        links: ArrayList<LinkSpec>,
        s: Spannable,
        pattern: Pattern,
        schemes: Array<String>?,
        matchFilter: MatchFilter?,
        transformFilter: TransformFilter?
    ) {
        val m = pattern.matcher(s)

        while (m.find()) {
            val start = m.start()
            val end = m.end()

            if (matchFilter == null || matchFilter.acceptMatch(s, start, end)) {
                // MOD: Support link without a prefix
                val url =
                    if (schemes != null) makeUrl(m.group(0), schemes, m, transformFilter) else m.group(0)

                if (url != null && url.isNotEmpty()) {
                    val spec = LinkSpec()
                    spec.url = url
                    spec.start = start
                    spec.end = end

                    links.add(spec)
                }
            }
        }
    }

    private fun applyLink(url: String, start: Int, end: Int, text: Spannable) {
        val span: URLSpan = object : URLSpan(url) {
            override fun onClick(widget: View) {
                val tag = widget.getTag(com.campsite1191.cove.smartyoutubetv2.common.R.id.linkify_click_handler)
                if (tag != null) {
                    (tag as LinkifyClickHandler).onUrlClick(url)
                } else {
                    super.onClick(widget)
                }
            }
        }

        text.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun applyTimeLink(url: String, start: Int, end: Int, text: Spannable) {
        val span: URLSpan = object : URLSpan(url) {
            override fun onClick(widget: View) {
                val tag = widget.getTag(com.campsite1191.cove.smartyoutubetv2.common.R.id.linkify_click_handler)
                if (tag != null) {
                    (tag as LinkifyClickHandler).onTimeClick(url)
                }
            }
        }

        text.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun gatherMapLinks(links: ArrayList<LinkSpec>, s: Spannable) {
        var string = s.toString()
        var base = 0

        try {
            while (true) {
                val address = findAddress(string) ?: break
                val start = string.indexOf(address)

                if (start < 0) {
                    break
                }

                val spec = LinkSpec()
                val length = address.length
                val end = start + length

                spec.start = base + start
                spec.end = base + end
                string = string.substring(end)
                base += end

                var encodedAddress: String?

                try {
                    encodedAddress = URLEncoder.encode(address, "UTF-8")
                } catch (e: UnsupportedEncodingException) {
                    continue
                }

                spec.url = "geo:0,0?q=" + encodedAddress
                links.add(spec)
            }
        } catch (e: UnsupportedOperationException) {
            // findAddress may fail with an unsupported exception on platforms without a WebView.
            // In this case, we will not append anything to the links variable: it would have died
            // in WebView.findAddress.
            return
        }
    }

    private fun findAddress(addr: String): String? {
        if (Build.VERSION.SDK_INT >= 28) {
            return WebView.findAddress(addr)
        }
        return FindAddress.findAddress(addr)
    }

    private fun pruneOverlaps(links: ArrayList<LinkSpec>, text: Spannable) {
        // Append spans added by framework
        val urlSpans = text.getSpans(0, text.length, URLSpan::class.java)
        for (urlSpan in urlSpans) {
            val spec = LinkSpec()
            spec.frameworkAddedSpan = urlSpan
            spec.start = text.getSpanStart(urlSpan)
            spec.end = text.getSpanEnd(urlSpan)
            links.add(spec)
        }

        Collections.sort(links, COMPARATOR)

        var len = links.size
        var i = 0

        while (i < len - 1) {
            val a = links[i]
            val b = links[i + 1]
            var remove = -1

            if (a.start <= b.start && a.end > b.start) {
                if (b.end <= a.end) {
                    remove = i + 1
                } else if (a.end - a.start > b.end - b.start) {
                    remove = i + 1
                } else if (a.end - a.start < b.end - b.start) {
                    remove = i
                }

                if (remove != -1) {
                    val span = links[remove].frameworkAddedSpan
                    if (span != null) {
                        text.removeSpan(span)
                    }
                    links.removeAt(remove)
                    len--
                    continue
                }
            }

            i++
        }
    }

    private class LinkSpec {
        var frameworkAddedSpan: URLSpan? = null
        var url: String? = null
        var start = 0
        var end = 0
    }
}
