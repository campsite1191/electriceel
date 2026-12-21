package com.campsite1191.cove.media.googlecommon.common.helpers

import android.annotation.SuppressLint
import android.text.SpannableStringBuilder
import android.text.TextUtils
import androidx.core.text.BidiFormatter
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.common.helpers.AppConstants
import java.io.UnsupportedEncodingException
import java.net.URLDecoder
import java.text.DecimalFormat
import java.util.Locale
import java.util.Random
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object ServiceHelper {
    private const val BULLET_SYMBOL = "\u2022"
    private const val ITEMS_DIVIDER = " $BULLET_SYMBOL "
    private const val TIME_TEXT_DELIM = ":"

    // Regex to extract hours, minutes, and seconds
    private val sIsoDurationPattern = Pattern.compile("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?")

    @JvmStatic
    fun videoIdToFullUrl(videoId: String?): String? {
        if (videoId == null) {
            return null
        }

        return String.format("https://www.youtube.com/watch?v=%s", videoId)
    }

    @JvmStatic
    fun channelIdToFullUrl(channelId: String?): String? {
        if (channelId == null) {
            return null
        }

        return String.format("https://www.youtube.com/channel/%s", channelId)
    }

    /**
     * Convert YouTube video length text to milliseconds<br/>
     * Example of input text: <b>4:44:51</b>
     * @param lengthText video length
     * @return length in milliseconds
     */
    @JvmStatic
    fun timeTextToMillis(lengthText: String?): Long {
        if (lengthText == null || lengthText.contains(",")) {
            return -1
        }

        val timeParts = lengthText.split(TIME_TEXT_DELIM.toRegex()).toTypedArray()
        val length = timeParts.size

        // TODO: time conversion doesn't take into account locale specific delimiters (e.g ".", ",")
        val hours = Helpers.parseInt(timeParts, length - 3, 0)
        val minutes = Helpers.parseInt(timeParts, length - 2, 0)
        val seconds = Helpers.parseInt(timeParts, length - 1, 0)

        return TimeUnit.HOURS.toMillis(hours.toLong()) + TimeUnit.MINUTES.toMillis(minutes.toLong()) + TimeUnit.SECONDS.toMillis(seconds.toLong())
    }

    @JvmStatic
    fun millisToTimeText(millis: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) - TimeUnit.HOURS.toMinutes(hours)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) - TimeUnit.MINUTES.toSeconds(minutes) - TimeUnit.HOURS.toSeconds(hours)
        return if (hours != 0L) {
            String.format(Locale.US, "%d%s%02d%s%02d", hours, TIME_TEXT_DELIM, minutes, TIME_TEXT_DELIM, seconds)
        } else {
            String.format(Locale.US, "%d%s%02d", minutes, TIME_TEXT_DELIM, seconds)
        }
    }

    /**
     * Additional video info such as user, published etc.
     */
    @JvmStatic
    fun createInfo(vararg items: Any?): CharSequence? = combineItems(ITEMS_DIVIDER, *items)

    @JvmStatic
    fun combineText(vararg items: Any?): CharSequence? = combineItems(null, *items)

    /**
     * NOTE: ADDS SPECIAL BIDI CHARS. DON'T USE THIS INSIDE JSON
     */
    @JvmStatic
    fun combineItems(divider: CharSequence?, vararg items: Any?): CharSequence? {
        val result = SpannableStringBuilder()

        for (item in items) {
            if (item == null) {
                continue
            }

            var strItem: CharSequence = if (item is CharSequence) item else item.toString()

            if (TextUtils.isEmpty(strItem)) {
                continue
            }

            // Fix mixed RTL and LTR content
            strItem = BidiFormatter.getInstance().unicodeWrap(strItem)

            if (divider == null || result.length == 0) {
                result.append(strItem)
            } else {
                result.append(divider).append(strItem)
            }
        }

        return if (result.length != 0) result else null
    }

    /**
     * Create absolute url from relative if needed<br/>
     * There was a serious bug when absolute url prepended twice<br/>
     * Also unescapes url for some cases
     */
    @JvmStatic
    fun tidyUrl(url: String?): String? {
        if (url == null) {
            return null
        }

        val unescaped = unescapeUrl(url)

        return if (unescaped.startsWith("/")) AppConstants.SCRIPTS_URL_BASE + unescaped else unescaped
    }

    @JvmStatic
    fun unescapeUrl(url: String): String {
        var result = url.replace("\\/", "/")
        result = result.replace("\\x3d", "=") // Hexadecimal escape sequences
        return result
    }

    @JvmStatic
    fun insertSeparator(str: String, separator: String, groupLen: Int): String {
        val builder = StringBuilder()

        var index = 0

        for (i in str.indices) {
            index++

            builder.append(str[i])

            if (index % groupLen == 0 && index != str.length) {
                builder.append(separator)
            }
        }

        return builder.toString()
    }

    @JvmStatic
    fun atLeastOneEquals(origin: String?, vararg values: String?): Boolean {
        if (origin == null) {
            return false
        }

        for (value in values) {
            if (origin == value) {
                return true
            }
        }

        return false
    }

    @JvmStatic
    fun checkNonNull(vararg values: Any?): Boolean {
        for (value in values) {
            if (value == null) {
                return false
            }
        }

        return true
    }

    @JvmStatic
    fun toMillis(currentTimeSec: String?): Long {
        if (currentTimeSec.isNullOrEmpty()) {
            return 0
        }

        return (Helpers.parseFloat(currentTimeSec) * 1_000).toLong()
    }

    @JvmStatic
    fun toJsonArrayString(vararg list: String): String? = toJsonArrayString(list.toList())

    @JvmStatic
    fun toJsonArrayString(list: Collection<String>?): String? {
        if (list == null) {
            return null
        }

        val result = StringBuilder()

        result.append("[")

        var i = 0

        for (item in list) {
            result.append(String.format("\"%s\"", item))

            if (i != list.size - 1) {
                result.append(",")
            }

            i++
        }

        result.append("]")

        return result.toString()
    }

    @JvmStatic
    fun getToken(authorization: String?): String? {
        if (authorization == null) {
            return null
        }

        // Remove Bearer prefix
        val split = authorization.split("\\s+".toRegex())

        return if (split.size == 2) split[1] else split[0]
    }

    @JvmStatic
    fun extractEmpty(groups: MutableList<MediaGroup>): List<MediaGroup> {
        val result = ArrayList<MediaGroup>()

        for (group in groups) {
            if (group.isEmpty()) {
                result.add(group)
            }
        }

        for (group in result) {
            groups.remove(group)
        }

        return result
    }

    fun interface OnElementCallback<T> {
        fun onElement(element: T, i: Int)
    }

    @JvmStatic
    fun <T> process(elements: List<T>, callback: OnElementCallback<T>) {
        var i = 0
        while (i < elements.size) {
            callback.onElement(elements[i], i)
            i++
        }
    }

    @JvmStatic
    fun <T> getFirst(list: List<T>?): T? = if (list != null && list.isNotEmpty()) list[0] else null

    @JvmStatic
    fun prettyCount(number: Number): String {
        val suffix = charArrayOf(' ', 'K', 'M', 'B', 'T', 'P', 'E')
        val numValue = number.toLong()
        val value = Math.floor(Math.log10(numValue.toDouble())).toInt()
        val base = value / 3
        return if (value >= 3 && base < suffix.size) {
            DecimalFormat("#0.#").format(numValue / Math.pow(10.0, (base * 3).toDouble())) + suffix[base]
        } else {
            DecimalFormat("#,##0").format(numValue)
        }
    }

    @SuppressLint("DefaultLocale")
    @JvmStatic
    fun convertIsoDurationToHHMMSS(duration: String?): String? {
        if (duration == null) {
            return null
        }

        val matcher = sIsoDurationPattern.matcher(duration)

        if (matcher.matches()) {
            // Extract hours, minutes, and seconds (default to 0 if null)
            val hours = matcher.group(1) ?: "0"
            val minutes = matcher.group(2) ?: "0"
            val seconds = matcher.group(3) ?: "0"

            // Parse integers
            val hoursInt = hours.toInt()
            val minutesInt = minutes.toInt()
            val secondsInt = seconds.toInt()

            // Build the duration string dynamically
            return if (hoursInt > 0) {
                String.format("%d:%02d:%02d", hoursInt, minutesInt, secondsInt)
            } else {
                String.format("%d:%02d", minutesInt, secondsInt)
            }
        }

        return null
    }

    @JvmStatic
    fun generateRandomId(length: Int): String {
        val charPool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val randomId = StringBuilder(length)
        val random = Random()

        for (i in 0 until length) {
            val index = random.nextInt(charPool.length)
            randomId.append(charPool[index])
        }

        return randomId.toString()
    }

    /**
     * Extract the channel handle from a text like <b>"Channel Name • @handle"</b> or an url like <b>"/@handle"</b>.<br/>
     * The url might be percent-encoded.
     * @return the handle with the leading "@" or null
     */
    @JvmStatic
    fun extractChannelHandle(text: String?): String? {
        if (text == null) {
            return null
        }

        var str = text

        // Only urls are encoded. A plain text may contain a literal "%" (e.g. "100% Channel")
        if (str.startsWith("/") && str.contains("%")) {
            try {
                str = URLDecoder.decode(str, "UTF-8")
            } catch (e: UnsupportedEncodingException) {
                return null
            } catch (e: IllegalArgumentException) {
                return null
            }
        }

        val start = str.lastIndexOf('@')

        if (start < 0) {
            return null
        }

        // Should be a separate word or an url part, not an email-like text
        if (start > 0) {
            val prev = str[start - 1]
            if (prev != '/' && !Character.isWhitespace(prev)) {
                return null
            }
        }

        var end = start + 1

        while (end < str.length) {
            val codePoint = str.codePointAt(end)
            if (!isHandleCharacter(codePoint)) {
                break
            }
            end += Character.charCount(codePoint)
        }

        return if (end > start + 1) str.substring(start, end) else null
    }

    /**
     * Handles can contain letters (with their combining marks), digits, underscores, hyphens, dots and middle dots.
     */
    private fun isHandleCharacter(codePoint: Int): Boolean {
        val type = Character.getType(codePoint)
        return Character.isLetterOrDigit(codePoint) || type == Character.NON_SPACING_MARK.toInt() || type == Character.COMBINING_SPACING_MARK.toInt() ||
                codePoint == '_'.code || codePoint == '-'.code || codePoint == '.'.code || codePoint == '·'.code
    }

    @JvmStatic
    fun sleep(time: Long) {
        try {
            Thread.sleep(time)
        } catch (e: InterruptedException) {
            // NOP
        }
    }
}
