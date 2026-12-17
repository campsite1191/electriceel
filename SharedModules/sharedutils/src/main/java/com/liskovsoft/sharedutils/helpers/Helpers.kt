package com.liskovsoft.sharedutils.helpers

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Point
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.util.Patterns
import android.util.TypedValue
import android.view.Display
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import androidx.annotation.NonNull
import androidx.annotation.Nullable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PrintWriter
import java.io.StringWriter
import java.io.UnsupportedEncodingException
import java.lang.reflect.Field
import java.lang.reflect.Type
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Arrays
import java.util.Calendar
import java.util.Collection
import java.util.Date
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.List
import java.util.Locale
import java.util.Map
import java.util.Random
import java.util.Scanner
import java.util.Set
import java.util.StringTokenizer
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.Matcher
import java.util.regex.Pattern

class Helpers {
    interface Parser<T> {
        fun parse(spec: String?): T?
    }

    fun interface Filter<T> {
        fun test(item: T): Boolean
    }

    fun interface Transform<T> {
        fun run(input: T): T?
    }

    fun interface Mapper<F, T> {
        fun map(from: F): T?
    }

    companion object {
        private val TAG = Helpers::class.java.simpleName
        const val REMOVE_PACKAGE_CODE = 521
        private const val ARRAY_DELIM = "%AR%"
        private const val DATA_DELIM = "%OB%"
        private const val PAIR_DELIM = "%PR%"
        private const val LEGACY_ARRAY_DELIM = "|"
        private const val LEGACY_DATA_DELIM = ","
        private const val OBJ_DELIM = "&vi;"
        private val URL_PREFIX = Pattern.compile("^[a-z.]+://.+$")

        // Compiled once: String.matches compiles its regex on every call
        private val HAS_WORDS = Pattern.compile("^.*[^\\d\\W]+.*$")
        private val HAS_DIGITS = Pattern.compile("^.*[-+]?\\d*\\.?\\d+.*$")
        private var sRandom: Random? = null
        private var sIsAndroidTVLauncher: Boolean? = null
        private var sIsAmazonFireTVDevice: Boolean? = null
        private var sIsAndroidAuto: Boolean? = null

        // https://unicode-table.com/en/
        // https://www.compart.com/en/unicode/
        const val THUMB_UP = "\uD83D\uDC4D"
        const val THUMB_DOWN = "\uD83D\uDC4E"
        const val NON_BREAKING_SPACE = "\u00A0"
        const val SPEECH = "\uD83D\uDDE8"
        const val SPEAKER = "\uD83D\uDD08"
        const val HOURGLASS = "\u231B"

        /**
         * Simple wildcard matching routine. Implemented without regex. So you may expect huge performance boost.
         */
        @JvmStatic
        fun matchSubstr(host: String?, mask: String?): Boolean {
            val sections = mask!!.split("\\*".toRegex()).toTypedArray()
            var text = host!!
            for (section in sections) {
                val index = text.indexOf(section)
                if (index == -1) {
                    return false
                }
                text = text.substring(index + section.length)
            }
            return true
        }

        @JvmStatic
        fun matchSubstrNoCase(host: String?, mask: String?): Boolean {
            return matchSubstr(
                host!!.lowercase(Locale.getDefault()),
                mask!!.lowercase(Locale.getDefault())
            )
        }

        @JvmStatic
        fun appendStream(first: InputStream?, second: InputStream?): InputStream? {
            return FileHelpers.appendStream(first, second)
        }

        @JvmStatic
        fun <T> appendArray(first: Array<T>, second: Array<T>): Array<T> {
            val result = Arrays.copyOf(first, first.size + second.size)
            System.arraycopy(second, 0, result, first.size, second.size)
            return result
        }

        @JvmStatic
        fun encodeURI(data: ByteArray?): String? {
            try {
                // make behaviour of java uri-encode the same as javascript's one
                return URLEncoder.encode(String(data!!, Charsets.UTF_8), "UTF-8").replace("+", "%20")
            } catch (e: UnsupportedEncodingException) {
                throw IllegalStateException(e)
            }
        }

        @JvmStatic
        fun getDeviceName(): String {
            return String.format("%s (%s)", Build.MODEL, Build.PRODUCT)
        }

        /**
         * Crashlytics shows manufacturer first and then model.<br></br>
         * E.g. Cvte/Smart, Google/Aosp TV On X86<br></br>
         * NOTE: the result format is reversed. E.g. Smart (Cvte), Aosp TV On X86 (Google), 4S806_Z51S1 (Panasonic)
         */
        @JvmStatic
        fun getCrashlyticsDeviceName(): String {
            return String.format("%s (%s)", Build.MODEL, Build.MANUFACTURER)
        }

        /**
         * Source: https://stackoverflow.com/questions/16704597/how-do-you-get-the-user-defined-device-name-in-android
         */
        @JvmStatic
        fun getUserDeviceName(context: Context?): String? {
            // 1) No need special permissions
            var bluetoothName = getSystemString(context, "bluetooth_name")

            if (bluetoothName == null) {
                // 2) No need special permissions
                bluetoothName = getSecureString(context, "bluetooth_name")

                if (bluetoothName == null) {
                    // 3) Require permission
                    bluetoothName = getBluetoothAdapterName()

                    if (bluetoothName == null) {
                        // 4)
                        bluetoothName = getSystemString(context, "device_name")

                        if (bluetoothName == null) {
                            // 5)
                            bluetoothName = getSecureString(context, "lock_screen_owner_info")
                        }
                    }
                }
            }

            // Revert to device name if needed
            return bluetoothName ?: Build.MODEL
        }

        @JvmStatic
        private fun getSystemString(context: Context?, keyName: String): String? {
            var result: String? = null

            try {
                result = Settings.System.getString(context!!.contentResolver, keyName)
            } catch (ignored: SecurityException) {
            }

            return result
        }

        @JvmStatic
        private fun getSecureString(context: Context?, keyName: String): String? {
            var result: String? = null

            try {
                result = Settings.Secure.getString(context!!.contentResolver, keyName)
            } catch (ignored: SecurityException) {
            }

            return result
        }

        @SuppressLint("MissingPermission")
        @JvmStatic
        private fun getBluetoothAdapterName(): String? {
            val myDevice = BluetoothAdapter.getDefaultAdapter() ?: return null
            var result: String? = null

            try {
                result = myDevice.name
            } catch (ignored: SecurityException) {
            }

            return result
        }

        @JvmStatic
        fun getAndroidVersion(): String {
            val release = Build.VERSION.RELEASE
            val sdkVersion = Build.VERSION.SDK_INT
            return "$release ($sdkVersion)"
        }

        @JvmStatic
        fun getDeviceDpi(context: Context?): Int {
            var dpi = 0

            if (context != null && context.resources != null) {
                val displayMetrics = context.resources.displayMetrics
                dpi = displayMetrics?.densityDpi ?: 0
            }

            return dpi
        }

        @JvmStatic
        fun getCurrentTime(): String {
            return SimpleDateFormat("yyyy.MM.dd HH:mm:ss", Locale.US).format(Date())
        }

        @JvmStatic
        fun isGenymotion(): Boolean {
            val deviceName = getDeviceName()
            return deviceName.contains("(vbox86p)")
        }

        @JvmStatic
        fun deviceMatch(devicesToProcess: Array<String>?): Boolean {
            val thisDeviceName = getDeviceName()
            for (deviceName in devicesToProcess!!) {
                val match = matchSubstrNoCase(thisDeviceName, deviceName)
                if (match) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun toString(ex: Throwable?): String {
            var throwable = ex
            if (throwable is IllegalStateException && throwable.cause != null) {
                throwable = throwable.cause
            }

            var message = throwable!!.message

            if (message == null || message.isEmpty()) {
                val errors = StringWriter()
                throwable.printStackTrace(PrintWriter(errors))
                message = errors.toString()
            }

            return String.format("%s: %s", throwable.javaClass.canonicalName, message)
        }

        @JvmStatic
        fun toString(content: InputStream?): String? {
            return FileHelpers.toString(content!!)
        }

        @JvmStatic
        fun toString(intent: Intent?): String? {
            return dumpIntent(intent)
        }

        @JvmStatic
        fun toString(obj: Any?): String? {
            if (obj == null) {
                return null
            }
            return obj.toString()
        }

        @JvmStatic
        fun toString(num: Float): String {
            return if (num % 1.0 != 0.0) {
                num.toString()
            } else {
                num.toInt().toString()
            }
        }

        @JvmStatic
        fun toIntString(floatOrIntString: Any?): String? {
            if (floatOrIntString == null) {
                return null
            }

            val `val` = java.lang.Float.parseFloat(floatOrIntString.toString())
            return `val`.toInt().toString()
        }

        @JvmStatic
        fun toStream(content: String?): InputStream? {
            return FileHelpers.toStream(content)
        }

        @JvmStatic
        fun postOnUiThread(runnable: Runnable) {
            Handler(Looper.getMainLooper()).post(runnable)
        }

        @JvmStatic
        fun unixToLocalDate(ctx: Context?, timestamp: String?): String {
            val current = ctx!!.resources.configuration.locale
            val dateFormat = DateFormat.getDateInstance(DateFormat.LONG, current)
            val date: Date = if (timestamp == null) {
                Date()
            } else {
                Date(Integer.parseInt(timestamp).toLong() * 1000)
            }
            return dateFormat.format(date)
        }

        @JvmStatic
        fun runMultiMatcher(input: String?, vararg patterns: String?): String? {
            if (input == null) {
                return null
            }

            var result: String? = null
            for (pattern in patterns) {
                val regex = Pattern.compile(pattern)
                val matcher = regex.matcher(input)

                if (matcher.find()) {
                    result = matcher.group(matcher.groupCount()) // get last group
                    break
                }
            }

            return result
        }

        @JvmStatic
        fun runMultiMatcher(input: String?, vararg patterns: Pattern): String? {
            if (input == null) {
                return null
            }

            var result: String? = null
            for (pattern in patterns) {
                val matcher = pattern.matcher(input)

                if (matcher.find()) {
                    result = matcher.group(matcher.groupCount()) // get last group
                    break
                }
            }

            return result
        }

        @JvmStatic
        fun isCallable(ctx: Context?, intent: Intent?): Boolean {
            val list: List<ResolveInfo> = ctx!!.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            return list.size > 0
        }

        /**
         * Format float and remove unneeded zeroes after dot
         */
        @JvmStatic
        fun formatFloat(d: Double): String {
            // This is to show symbol . instead of ,
            val otherSymbols = DecimalFormatSymbols(Locale.US)
            // Define the maximum number of decimals (number of symbols #)
            val df = DecimalFormat("#.##", otherSymbols)
            return df.format(d)
        }

        /**
         * Limit digits after dot
         */
        @JvmStatic
        fun round(value: Double, places: Int): Double {
            if (places < 0) throw IllegalArgumentException()

            val factor = Math.pow(10.0, places.toDouble()).toLong()
            var newValue = value * factor
            val tmp = Math.round(newValue)
            return tmp.toDouble() / factor
        }

        /**
         * Get scale for use in [android.webkit.WebView] instantiation
         */
        @JvmStatic
        fun getScale(ctx: Context?, picWidth: Int): Int {
            val p = Point()
            val display = (ctx!!.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            display.getSize(p)
            val width = p.x
            var `val` = width.toDouble() / picWidth.toDouble()
            `val` *= 100.0
            return `val`.toInt()
        }

        private fun isNaN(num: String?): Boolean {
            return num == null ||
                num.isEmpty() ||
                num.contains(" ") ||
                num.contains(";") ||
                num.contains("&") ||
                num.contains(",") ||
                num.contains(".") ||
                num.contains(":") ||
                num.contains("/") ||
                num.contains("\\") ||
                !Character.isDigit(num[num.length - 1]) ||
                !Character.isDigit(num[0])
        }

        /**
         * Any number, e.g. -1.0, 15
         */
        @JvmStatic
        fun isNumeric(s: String?): Boolean {
            // ^[-+]?\d*\.?\d+$ without a regex, which is slow for the thousands of numbers in the saved data
            if (s == null) {
                return false
            }

            val length = s.length
            val start = getDigitsStart(s)

            if (start >= length || !isDigit(s[length - 1])) {
                return false
            }

            var hasDot = false

            for (i in start until length) {
                val c = s[i]

                if (c == '.' && !hasDot) {
                    hasDot = true
                } else if (!isDigit(c)) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun isInteger(s: String?): Boolean {
            // ^[-+]?\d+$ without a regex
            if (s == null) {
                return false
            }

            val length = s.length
            val start = getDigitsStart(s)

            if (start >= length) {
                return false
            }

            for (i in start until length) {
                if (!isDigit(s[i])) {
                    return false
                }
            }

            return true
        }

        /**
         * After the sign, if any
         */
        private fun getDigitsStart(s: String): Int {
            return if (s.isNotEmpty() && (s[0] == '-' || s[0] == '+')) 1 else 0
        }

        /**
         * Like the regex \d on Android, which takes any decimal digit, e.g. ١٢ (Integer.parseInt reads them too)
         */
        private fun isDigit(c: Char): Boolean {
            return Character.isDigit(c)
        }

        @JvmStatic
        fun hasWords(s: String?): Boolean {
            return s != null && HAS_WORDS.matcher(s).matches()
        }

        @JvmStatic
        fun hasDigits(s: String?): Boolean {
            return s != null && HAS_DIGITS.matcher(s).matches()
        }

        /**
         * Force normal font size regardless of the system settings
         */
        @JvmStatic
        fun adjustFontScale(configuration: Configuration?, ctx: Activity?) {
            val wm = ctx!!.getSystemService(Context.WINDOW_SERVICE) as WindowManager?
            if (wm == null) {
                return
            }

            configuration!!.fontScale = 1.0f // normal size
            val metrics = ctx.resources.displayMetrics
            wm.defaultDisplay.getMetrics(metrics)
            metrics.scaledDensity = configuration.fontScale * metrics.density
            ctx.baseContext.resources.updateConfiguration(configuration, metrics)
        }

        @JvmStatic
        fun <T> convertToObj(jsonContent: String?): Map<String, T>? {
            // Gson 2.11+ rejects a TypeToken that captures a type variable (T was read as Object anyway)
            val type: Type = TypeToken.getParameterized(Map::class.java, String::class.java, Any::class.java).type
            val gson = Gson()
            return gson.fromJson(jsonContent, type)
        }

        /**
         * Return true to first matched string from the array
         */
        @JvmStatic
        fun endsWithAny(fullStr: String?, vararg nameArr: String?): Boolean {
            if (fullStr == null) {
                return false
            }

            for (name in nameArr) {
                if (name == null) {
                    continue
                }

                if (fullStr.endsWith(name)) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        fun isMicAvailable(context: Context?): Boolean {
            val pm = context!!.packageManager
            val isMicAvail = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
            return isMicAvail || Build.VERSION.SDK_INT >= 21
        }

        @JvmStatic
        fun isAndroidTVLauncher(context: Context?): Boolean {
            sIsAndroidTVLauncher?.let { return it }

            val result =
                isPackageExists(context, "com.amazon.tv.leanbacklauncher") || // port of the official Android TV launcher (https://github.com/tsynik/LeanbackLauncher)
                    isPackageExists(context, "com.google.android.leanbacklauncher") ||
                    isPackageExists(context, "com.google.android.tvlauncher") || // Android TV 10
                    isPackageExists(context, "com.google.android.apps.tv.launcherx") || // Google TV Home
                    isPackageExists(context, "com.spocky.projengmenu") || // Projectivity launcher
                    isPackageExists(context, "com.tv.leanback.launcher") // custom vendor tv launcher
            sIsAndroidTVLauncher = result
            return result
        }

        @JvmStatic
        fun isGoogleTVLauncher(context: Context?): Boolean {
            val pkgName = "com.google.android.apps.tv.launcherx"
            return isPackageExists(context, pkgName)
        }

        @JvmStatic
        fun isATVChannelsSupported(context: Context?): Boolean {
            return Build.VERSION.SDK_INT >= 26 && isAndroidTVLauncher(context)
        }

        @JvmStatic
        fun isATVRecommendationsSupported(context: Context?): Boolean {
            val isApiSupported = Build.VERSION.SDK_INT >= 21 && Build.VERSION.SDK_INT < 26
            return isApiSupported && (isAndroidTVLauncher(context) || isAmazonFireTVDevice())
        }

        @JvmStatic
        fun isPictureInPictureSupported(context: Context?): Boolean {
            if (context == null) {
                return false
            }

            return Build.VERSION.SDK_INT >= 24 &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }

        @JvmStatic
        fun isTouchSupported(context: Context?): Boolean {
            if (context == null) {
                return false
            }

            return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        }

        @JvmStatic
        fun isAndroidTV(context: Context?): Boolean {
            val pm = context!!.packageManager

            if (Build.VERSION.SDK_INT <= 21) {
                return false
            }

            return pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION) ||
                pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        }

        @JvmStatic
        fun isAndroidAuto(): Boolean {
            sIsAndroidAuto?.let { return it }

            val result = equalsAny(getDeviceName(), "rkpx3 (rkpx3)")
            sIsAndroidAuto = result
            return result
        }

        @JvmStatic
        fun findFirst(input: String?, pattern: Pattern?): String? {
            var regExpVal: String? = null

            val matcher = pattern!!.matcher(input!!)
            if (matcher.find()) {
                regExpVal = if (matcher.groupCount() >= 1) {
                    matcher.group(1)
                } else {
                    matcher.group(0) // all match
                }
            }

            return regExpVal
        }

        @JvmStatic
        fun matchAll(input: String?, vararg patterns: Pattern): Boolean {
            for (pattern in patterns) {
                val matcher = pattern.matcher(input!!)
                if (!matcher.find()) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun matchAll(input: String?, vararg regex: String?): Boolean {
            for (reg in regex) {
                val pattern = Pattern.compile(reg)
                val matcher = pattern.matcher(input!!)
                if (!matcher.find()) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun makeActivityFullscreen(activity: Activity?) {
            val a = activity!!
            a.window.setFlags(LayoutParams.FLAG_FULLSCREEN, LayoutParams.FLAG_FULLSCREEN)

            val decorView = a.window.decorView

            if (Build.VERSION.SDK_INT >= 19) {
                // https://developer.android.com/codelabs/gesture-navigation
                // Keep navigation bar in gesture mode to support gestures
                val hideNavigation = if (isEdgeToEdgeEnabled(a) != 2) View.SYSTEM_UI_FLAG_HIDE_NAVIGATION else 0
                decorView.systemUiVisibility =
                    hideNavigation or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            } else {
                decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
            }
        }

        /**
         * More advance approach. Including automobile systems support.
         */
        @JvmStatic
        fun makeActivityFullscreen2(activity: Activity?) {
            val a = activity!!
            if (Build.VERSION.SDK_INT >= 30) {
                a.window.setDecorFitsSystemWindows(false)
                val controller = a.window.insetsController
                if (controller != null) {
                    controller.hide(WindowInsets.Type.systemBars())
                    controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                val hideNavigation = View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                val sticky = if (Build.VERSION.SDK_INT >= 19) View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0
                a.window.decorView.systemUiVisibility = hideNavigation or sticky or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_FULLSCREEN
            }

            if (Build.VERSION.SDK_INT >= 19) {
                // Make status and nav bars transparent
                a.window.setFlags(LayoutParams.FLAG_TRANSLUCENT_STATUS, LayoutParams.FLAG_TRANSLUCENT_STATUS)
                a.window.setFlags(LayoutParams.FLAG_TRANSLUCENT_NAVIGATION, LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
            }

            if (hasNotch(a)) {
                // Use space of phone's display cutout/notch area
                a.window.attributes.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        private fun hasNotch(context: Context?): Boolean {
            if (Build.VERSION.SDK_INT < 30) {
                return false
            }

            return try {
                // A context with no display of its own (a background one) has no notch to fit
                context!!.display != null && context.display!!.cutout != null
            } catch (e: UnsupportedOperationException) {
                false
            }
        }

        /**
         * Take into the account screen cutout/notch area<br></br>
         * NOTE: the notch available since api 28 but the detection of since 30 (see hasNotch)<br></br>
         * So, we change cutout detection from 28 to 30
         */
        @JvmStatic
        fun isCutoutMode(context: Context?): Boolean {
            return Build.VERSION.SDK_INT >= 30 && context is Activity &&
                context.window.attributes.layoutInDisplayCutoutMode == LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        @JvmStatic
        fun addFullscreenListener(activity: Activity?) {
            val a = activity!!
            a.window.decorView.setOnSystemUiVisibilityChangeListener { visibility ->
                if ((visibility and View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                    makeActivityFullscreen2(a)
                }
            }
        }

        /**
         * 0 : Navigation is displaying with 3 buttons<br></br>
         * 1 : Navigation is displaying with 2 button(Android P navigation mode)<br></br>
         * 2 : Full screen gesture(Gesture on android Q)<br></br>
         */
        private fun isEdgeToEdgeEnabled(context: Context): Int {
            val resources = context.resources
            val resourceId = resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
            return if (resourceId > 0) {
                resources.getInteger(resourceId)
            } else 0
        }

        @SuppressLint("SourceLockedOrientationActivity")
        @JvmStatic
        fun makeActivityHorizontal(activity: Activity?) {
            activity!!.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        @JvmStatic
        fun equalsAny(orig: Int?, vararg arr: Int?): Boolean {
            for (item in arr) {
                if (equals(orig, item)) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun equalsAny(orig: String? vararg arr: String?): Boolean {
            for (item in arr) {
                if (equals(orig, item)) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun equalsAny(orig: Any?, vararg arr: Any?): Boolean {
            for (item in arr) {
                if (equals(orig, item)) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun equalsAny(orig: Int, vararg arr: Int): Boolean {
            for (item in arr) {
                if (orig == item) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun equals(first: Any?, second: Any?): Boolean {
            if (first == null && second == null) {
                return true
            }

            if (first == null || second == null) {
                return false
            }

            return first == second
        }

        @JvmStatic
        fun containsAny(first: String?, vararg second: String?): Boolean {
            for (item in second) {
                if (contains(first, item)) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun contains(first: String?, second: String?): Boolean {
            if (first == null && second == null) {
                return true
            }

            if (first == null || second == null) {
                return false
            }

            val normalizedFirst = normalize(first)!!
            val normalizedSecond = normalize(second)!!
            return normalizedFirst.contains(normalizedSecond)
        }

        @JvmStatic
        fun startsWith(word: String?, prefix: String?): Boolean {
            if (word == null && prefix == null) {
                return true
            }

            if (word == null || prefix == null) {
                return false
            }

            val normalizedWord = normalize(word)!!
            val normalizedPrefix = normalize(prefix)!!
            return normalizedWord.startsWith(normalizedPrefix)
        }

        @JvmStatic
        fun startsWithAny(word: String?, vararg prefixes: String?): Boolean {
            if (word == null) {
                return false
            }

            for (prefix in prefixes) {
                if (startsWith(word, prefix)) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun isDash(id: String?): Boolean {
            if (!isNumeric(id)) {
                return false
            }

            val maxRegularITag = 50
            val itag = Integer.parseInt(id!!)
            return itag > maxRegularITag
        }

        @JvmStatic
        @Throws(IOException::class)
        fun exec(vararg params: String?): BufferedReader {
            val process = Runtime.getRuntime().exec(params)
            return BufferedReader(InputStreamReader(process.inputStream))
        }

        @JvmStatic
        fun enableButtonSounds(context: Context?, enable: Boolean) {
            val audioManager = context!!.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.setStreamMute(AudioManager.STREAM_SYSTEM, !enable)
        }

        /**
         * Find all packages starting for specified name
         */
        @JvmStatic
        fun findPackagesByPrefix(context: Context?, pkgPrefix: String?): MutableList<String> {
            val pkgNames = ArrayList<String>()

            for (info in getInstalledPackages(context)) {
                if (info.packageName != null && info.packageName.startsWith(pkgPrefix!!)) {
                    pkgNames.add(info.packageName)
                }
            }

            return pkgNames
        }

        private fun isPackageExists(context: Context?, pkgName: String): Boolean {
            val packageInfo = getPackageInfo(context!!, pkgName)
            return packageInfo != null
        }

        private fun getPackageVersionCode(context: Context?, pkgName: String): Int {
            val packageInfo = getPackageInfo(context!!, pkgName)
            return packageInfo?.versionCode ?: -1
        }

        @Nullable
        private fun getPackageInfo(context: Context, pkgName: String): PackageInfo? {
            val manager = context.packageManager
            var packageInfo: PackageInfo? = null

            try {
                packageInfo = manager.getPackageInfo(pkgName, PackageManager.GET_META_DATA)
            } catch (e: NameNotFoundException) {
                // NOP
            }

            return packageInfo
        }

        @JvmStatic
        fun removePackage(context: Context?, pkgName: String?) {
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE)
            intent.data = Uri.parse("package:$pkgName")
            context!!.startActivity(intent)
        }

        @JvmStatic
        fun removePackageAndGetResult(context: Activity?, pkgName: String?) {
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE)
            intent.data = Uri.parse("package:$pkgName")
            context!!.startActivityForResult(intent, REMOVE_PACKAGE_CODE)
        }

        // NOTE: as of Oreo you must also add the REQUEST_INSTALL_PACKAGES permission to your manifest. Otherwise it just silently fails
        @JvmStatic
        fun installPackage(context: Context?, packagePath: String?) {
            if (packagePath == null || context == null) {
                return
            }

            val file = FileHelpers.getFileUri(context, packagePath) ?: return

            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(file, "application/vnd.android.package-archive")
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION // without this flag android returned a intent error!
            // The same intent as the last install's only brings that installer task back (e.g. its DeleteStagedFileOnResult,
            // which finishes at once), and the install doesn't start. Start it in a fresh task.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)

            try {
                context.applicationContext.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                // NullPointerException: Attempt to get length of null array
                e.printStackTrace()
            } catch (e: NullPointerException) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        fun getInstalledPackages(context: Context?): List<ApplicationInfo> {
            val pm = context!!.packageManager
            //get a list of installed apps.
            return pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }

        @JvmStatic
        fun getInstalledPackagesWithMainActivity(context: Context?): MutableList<String> {
            val mainIntent = Intent(Intent.ACTION_MAIN, null)
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)
            val pkgAppsList = context!!.packageManager.queryIntentActivities(mainIntent, 0)
            val result = ArrayList<String>()
            for (info in pkgAppsList) {
                result.add(info.activityInfo.packageName)
            }

            return result
        }

        @JvmStatic
        fun isEmpty(intent: Intent?): Boolean {
            if (intent == null) {
                return true
            }

            if (intent.extras == null) {
                return true
            }

            return intent.extras!!.isEmpty
        }

        @JvmStatic
        fun mergeIntents(mainIntent: Intent?, newIntent: Intent?) {
            val extras: Bundle? = mainIntent!!.extras

            if (extras != null) {
                extras.putAll(newIntent!!.extras)
                mainIntent.putExtras(extras)
            }
        }

        @JvmStatic
        fun bringToBackOld(child: View?) {
            val parent = child!!.parent as? ViewGroup
            if (parent != null && parent.indexOfChild(child) != 0) {
                parent.removeView(child)
                parent.addView(child, 0)
            }
        }

        /**
         * Not working!!!
         */
        @JvmStatic
        fun bringToBack(myCurrentView: View?) {
            val myViewGroup = myCurrentView!!.parent as ViewGroup
            val index = myViewGroup.indexOfChild(myCurrentView)
            for (i in 0 until index) {
                myViewGroup.bringChildToFront(myViewGroup.getChildAt(i))
            }
        }

        @JvmStatic
        fun newEvent(origin: KeyEvent, newKeyCode: Int): KeyEvent {
            return KeyHelpers.newEvent(origin, newKeyCode)
        }

        @JvmStatic
        fun enableScreensaver(context: Activity?) {
            if (context == null) {
                return
            }

            context.runOnUiThread { context.window.clearFlags(LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }

        @JvmStatic
        fun disableScreensaver(context: Activity?) {
            if (context == null) {
                return
            }

            context.runOnUiThread {
                try {
                    context.window.addFlags(LayoutParams.FLAG_KEEP_SCREEN_ON)
                } catch (e: ArrayIndexOutOfBoundsException) { // A rare unknown crash (length=0; index=16)
                    e.printStackTrace()
                }
            }
        }

        /**
         * Don't work. Maybe need WRITE_SETTINGS permission?
         */
        @JvmStatic
        fun setBrightness(context: Activity?, level: Float) {
            if (context == null) {
                return
            }

            context.runOnUiThread {
                val layoutParams = context.window.attributes
                layoutParams.screenBrightness = level
                context.window.attributes = layoutParams
            }
        }

        /**
         * Utility method to check if device is Amazon Fire TV device
         */
        @JvmStatic
        fun isAmazonFireTVDevice(): Boolean {
            sIsAmazonFireTVDevice?.let { return it }

            val deviceName = Build.MODEL
            val manufacturerName = Build.MANUFACTURER
            val result = (deviceName.startsWith("AFT") && "Amazon".equals(manufacturerName, ignoreCase = true))
            sIsAmazonFireTVDevice = result
            return result
        }

        @JvmStatic
        fun isActivityExists(intent: Intent?, context: Context?): Boolean {
            if (intent == null || context == null) {
                return false
            }

            return intent.resolveActivityInfo(context.packageManager, PackageManager.MATCH_DEFAULT_ONLY) != null
        }

        /**
         * Get a MemoryInfo object for the device's current memory status.
         */
        @JvmStatic
        fun getAvailableMemory(ctx: Context?): ActivityManager.MemoryInfo {
            val activityManager = ctx!!.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            return memoryInfo
        }

        /**
         * Check that the app could be easily uninstalled without root.
         */
        @JvmStatic
        fun isUserApp(info: PackageInfo?): Boolean {
            if (info != null && info.applicationInfo != null) {
                val ai = info.applicationInfo
                val mask = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                return (ai.flags and mask) == 0
            }

            return false
        }

        @JvmStatic
        fun nearlyEqual(a: Float, b: Float, epsilon: Float): Boolean {
            val diff = Math.abs(a - b)
            return diff <= epsilon
        }

        @JvmStatic
        fun floatEquals(num1: Float, num2: Float): Boolean {
            val epsilon = 0.01f
            return Math.abs(num1 - num2) < epsilon
        }

        @JvmStatic
        fun getSimpleClassName(name: String?): String? {
            if (name == null) {
                return null
            }

            return name.substring(name.lastIndexOf('.') + 1)
        }

        @JvmStatic
        fun dumpIntent(intent: Intent?): String? {
            if (intent != null) {
                return intent.toUri(0)
            }

            return null
        }

        @JvmStatic
        fun checkStackTrace(name: String?): Boolean {
            if (name == null) {
                return false
            }

            val stackTrace = Thread.currentThread().stackTrace

            if (stackTrace == null) {
                return false
            }

            for (item in stackTrace) {
                if (item.className.lowercase(Locale.getDefault()).contains(name.lowercase(Locale.getDefault()))) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        fun isValidUrl(url: String?): Boolean {
            if (url == null || url.isEmpty()) {
                return false
            }

            val m = URL_PREFIX.matcher(url)
            return m.matches()
        }

        /**
         * Works in most of the cases.<br></br>
         * https://stackoverflow.com/questions/5105354/how-to-show-soft-keyboard-when-edittext-is-focused
         */
        @JvmStatic
        fun showKeyboard(@Nullable context: Context?) {
            if (context == null) {
                return
            }

            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            inputMethodManager.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
        }

        /**
         * Sometimes doesn't work. IDK why.
         */
        @JvmStatic
        fun showKeyboardAlt(@Nullable context: Context?, view: View?) {
            if (context == null) {
                return
            }

            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            inputMethodManager.showSoftInput(view, 0)
        }

        @JvmStatic
        fun hideKeyboard(@Nullable context: Context?, view: View?) {
            if (context == null) {
                return
            }

            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            inputMethodManager.hideSoftInputFromWindow(view!!.windowToken, 0)
        }

        /**
         * https://stackoverflow.com/questions/4745988/how-do-i-detect-if-software-keyboard-is-visible-on-android-device-or-not
         */
        @JvmStatic
        fun isKeyboardShown(@Nullable context: Context?): Boolean {
            if (context == null) {
                return false
            }

            val inputMethodManager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

            return try {
                val height = InputMethodManager::class.java.getMethod("getInputMethodWindowVisibleHeight")
                    .invoke(inputMethodManager)
                height is Int && height > 0
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }

        @JvmStatic
        fun replace(content: String?, oldVal: Pattern?, newVal: String?): String? {
            if (content == null) {
                return null
            }

            return oldVal!!.matcher(content).replaceFirst(newVal!!)
        }

        @JvmStatic
        fun setField(these: Any?, fieldName: String?, value: Int) {
            try {
                val f1 = getDeclaredField(these!!.javaClass, fieldName)
                if (f1 != null) {
                    // Change private modifier to public
                    f1.isAccessible = true
                    // Remove final modifier (don't working!!!)
                    // Set field (at last)
                    f1.setInt(these, value)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        fun setField(these: Any?, fieldName: String?, value: Long) {
            try {
                val f1 = getDeclaredField(these!!.javaClass, fieldName)
                if (f1 != null) {
                    // Change private modifier to public
                    f1.isAccessible = true
                    // Remove final modifier (don't working!!!)
                    // Set field (at last)
                    f1.setLong(these, value)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        fun setField(these: Any?, fieldName: String?, value: Any?) {
            try {
                val f1 = getDeclaredField(these!!.javaClass, fieldName)
                if (f1 != null) {
                    // Change private modifier to public
                    f1.isAccessible = true
                    // Remove final modifier (don't working!!!)
                    // Set field (at last)
                    f1.set(these, value)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        @Nullable
        fun getField(these: Any?, fieldName: String?): Any? {
            try {
                val f1 = getDeclaredField(these!!.javaClass, fieldName)
                if (f1 != null) {
                    f1.isAccessible = true
                    return f1.get(these)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            return null
        }

        private fun getDeclaredField(aClass: Class<*>?, fieldName: String?): Field? {
            if (aClass == null) { // null if superclass is object
                return null
            }

            var f1: Field? = null

            try {
                f1 = aClass.getDeclaredField(fieldName!!)
            } catch (e: NoSuchFieldException) {
                f1 = getDeclaredField(aClass.superclass, fieldName)
            }

            return f1
        }

        @JvmStatic
        fun parseInt(numString: String?): Int {
            return parseInt(numString, -1)
        }

        @JvmStatic
        fun parseInt(numString: String?, defaultValue: Int): Int {
            if (!isInteger(numString)) {
                return defaultValue
            }

            return try {
                Integer.parseInt(numString!!)
            } catch (e: NumberFormatException) {
                defaultValue
            }
        }

        @JvmStatic
        fun parseLong(numString: String?): Long {
            return parseLong(numString, -1L)
        }

        @JvmStatic
        fun parseLong(numString: String?, defaultValue: Long): Long {
            if (!isInteger(numString)) {
                return defaultValue
            }

            // As parseInt: digits alone may still be out of range (20 or more)
            return try {
                java.lang.Long.parseLong(numString!!)
            } catch (e: NumberFormatException) {
                defaultValue
            }
        }

        @JvmStatic
        fun parseFloat(numString: String?): Float {
            return parseFloat(numString, -1f)
        }

        @JvmStatic
        fun parseFloat(numString: String?, defaultValue: Float): Float {
            if (!isNumeric(numString)) {
                return defaultValue
            }

            return java.lang.Float.parseFloat(numString!!)
        }

        @JvmStatic
        fun parseBoolean(boolString: String?): Boolean {
            return boolString?.toBoolean() ?: false
        }

        @JvmStatic
        fun parseStr(str: String?): String? {
            if (str == null || str == "null") {
                return null
            }

            return str
        }

        @JvmStatic
        fun parseInt(arr: Array<String>?, index: Int): Int {
            return parseInt(arr, index, 0)
        }

        @JvmStatic
        fun parseInt(arr: Array<String>?, index: Int, defaultValue: Int): Int {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            return parseInt(arr[index], defaultValue)
        }

        @JvmStatic
        fun parseLong(arr: Array<String>?, index: Int): Long {
            return parseLong(arr, index, 0L)
        }

        @JvmStatic
        fun parseLong(arr: Array<String>?, index: Int, defaultValue: Long): Long {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            return parseLong(arr[index], defaultValue)
        }

        @JvmStatic
        @Nullable
        fun parseStr(arr: Array<String>?, index: Int): String? {
            return parseStr(arr, index, null)
        }

        @JvmStatic
        fun parseStr(arr: Array<String>?, index: Int, defaultValue: String?): String? {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            val result = parseStr(arr[index])
            return result ?: defaultValue
        }

        @JvmStatic
        fun parseBoolean(arr: Array<String>?, index: Int): Boolean {
            return parseBoolean(arr, index, false)
        }

        @JvmStatic
        fun parseBoolean(arr: Array<String>?, index: Int, defaultValue: Boolean): Boolean {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            return parseBoolean(arr[index])
        }

        @JvmStatic
        fun parseFloat(arr: Array<String>?, index: Int): Float {
            return parseFloat(arr, index, 0f)
        }

        @JvmStatic
        fun parseFloat(arr: Array<String>?, index: Int, defaultValue: Float): Float {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            return parseFloat(arr[index], defaultValue)
        }

        @JvmStatic
        @NonNull
        fun parseIntList(arr: Array<String>?, index: Int): MutableList<Int> {
            return parseList(arr, index, Parser { parseInt(it) })
        }

        @JvmStatic
        @NonNull
        fun parseLongList(arr: Array<String>?, index: Int): MutableList<Long> {
            return parseList(arr, index, Parser { parseLong(it) })
        }

        @JvmStatic
        @NonNull
        fun parseStrList(arr: Array<String>?, index: Int): MutableList<String> {
            return parseList(arr, index, Parser { parseStr(it) as String? }).let { list ->
                @Suppress("UNCHECKED_CAST")
                list as MutableList<String>
            }
        }

        @JvmStatic
        fun <T> parseList(arr: Array<String>?, index: Int, delim: String?, itemParser: Parser<T>): MutableList<T> {
            return parseList(delim, parseStr(arr, index), itemParser)
        }

        @JvmStatic
        fun <T> parseList(delim: String?, data: String?, itemParser: Parser<T>): MutableList<T> {
            val result = ArrayList<T>()

            if (data != null) {
                val listArr = split(data, delim)
                for (item in listArr!!) {
                    val parsed = itemParser.parse(item)
                    if (parsed != null) {
                        result.add(parsed)
                    }
                }
            }

            return result
        }

        @JvmStatic
        @NonNull
        fun <T> parseList(arr: Array<String>?, index: Int, itemParser: Parser<T>): MutableList<T> {
            return parseList(ARRAY_DELIM, parseStr(arr, index), itemParser)
        }

        @JvmStatic
        @NonNull
        fun <T, K> parseMap(arr: Array<String>?, index: Int, keyParser: Parser<T>, valueParser: Parser<K>): MutableMap<T, K> {
            return parseMap(parseStr(arr, index), keyParser, valueParser)
        }

        @JvmStatic
        @NonNull
        fun <T, K> parseMap(spec: String?, keyParser: Parser<T>, valueParser: Parser<K>): MutableMap<T, K> {
            val result = HashMap<Any?, Any?>()

            if (spec != null) {
                val listArr = splitArray(spec)
                for (item in listArr!!) {
                    val keyValPair = split(item, PAIR_DELIM)

                    if (keyValPair!!.size != 2) {
                        continue
                    }

                    result[keyParser.parse(keyValPair[0])] = valueParser.parse(keyValPair[1])
                }
            }

            @Suppress("UNCHECKED_CAST")
            return result as MutableMap<T, K>
        }

        @JvmStatic
        fun <T> parseItem(arr: Array<String>?, index: Int, parser: Parser<T>): T? {
            return parseItem(arr, index, parser, null)
        }

        @JvmStatic
        fun <T> parseItem(arr: Array<String>?, index: Int, parser: Parser<T>, defaultValue: T?): T? {
            if (arr == null || arr.size <= index || index < 0) {
                return defaultValue
            }

            val result = parser.parse(arr[index])
            return result ?: defaultValue
        }

        @JvmStatic
        fun parseArray(arr: Array<String>?, index: Int): Array<String>? {
            return splitArray(parseStr(arr, index))
        }

        @JvmStatic
        fun splitArray(arr: String?): Array<String>? {
            return split(arr, ARRAY_DELIM)
        }

        @JvmStatic
        fun mergeArray(vararg items: Any?): String {
            return merge(ARRAY_DELIM, *items)
        }

        @JvmStatic
        fun <T> mergeList(list: Collection<T>?): String {
            return merge(ARRAY_DELIM, *list!!.toTypedArray())
        }

        @JvmStatic
        fun <T> mergeList(delim: String?, list: Collection<T>?): String {
            return merge(delim, *list!!.toTypedArray())
        }

        @JvmStatic
        fun <T, K> mergeMap(map: Map<T, K>?): String {
            val pairs = ArrayList<String>()
            for (pair in map!!.entries) {
                //pairs.add(String.format("%s|%s", pair.getKey(), pair.getValue()));
                pairs.add(merge(PAIR_DELIM, pair.key, pair.value))
            }

            return mergeList(pairs)
        }

        @JvmStatic
        fun splitData(data: String?): Array<String>? {
            return split(data, DATA_DELIM)
        }

        @JvmStatic
        fun mergeData(vararg items: Any?): String {
            return merge(DATA_DELIM, *items)
        }

        @JvmStatic
        fun splitObj(obj: String?): Array<String>? {
            return split(obj, OBJ_DELIM)
        }

        @JvmStatic
        fun mergeObj(vararg items: Any?): String {
            return merge(OBJ_DELIM, *items)
        }

        @JvmStatic
        fun split(data: String?, delim: String?): Array<String>? {
            if (data == null) {
                return null
            }

            // NOTE: empty array/object represented by space
            if (data.trim().isEmpty()) {
                return emptyArray()
            }

            if (delim == null || delim.isEmpty()) {
                return Pattern.compile(Pattern.quote(delim!!)).split(data)
            }

            return splitLiteral(data, delim)
        }

        /**
         * The same as String.split with the delimiter quoted, without a regex.<br></br>
         * Like String.split, it keeps a leading empty part and drops the trailing ones.
         */
        private fun splitLiteral(data: String, delim: String): Array<String> {
            val parts = ArrayList<String>()
            var start = 0
            var index: Int

            while (data.indexOf(delim, start).also { index = it } != -1) {
                parts.add(data.substring(start, index))
                start = index + delim.length
            }

            parts.add(data.substring(start))

            var size = parts.size

            while (size > 0 && parts[size - 1].isEmpty()) {
                size--
            }

            return parts.subList(0, size).toTypedArray()
        }

        @JvmStatic
        fun merge(delim: String?, vararg params: Any?): String {
            if (params.isEmpty()) {
                return " " // NOTE: empty array/object represented by space
            }

            val sb = StringBuilder()

            for (rawParam in params) {
                var param: Any? = rawParam
                if (sb.isNotEmpty()) {
                    sb.append(delim)
                }

                if (param is Collection<*>) {
                    param = mergeList(param)
                } else if (param is Map<*, *>) {
                    param = mergeMap(param)
                }

                sb.append(param)
            }

            return sb.toString()
        }

        @JvmStatic
        fun combineItems(divider: String?, vararg items: Any?): String? {
            val result = StringBuilder()

            for (item in items) {
                if (item == null) {
                    continue
                }

                val strItem = item.toString()

                if (strItem.isEmpty()) {
                    continue
                }

                if (divider == null || result.isEmpty()) {
                    result.append(strItem)
                } else {
                    result.append(divider).append(strItem)
                }
            }

            return if (result.isNotEmpty()) result.toString() else null
        }

        @JvmStatic
        fun openLink(context: Context?, url: String?) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            // Fix: Calling startActivity() from outside of an Activity context requires the FLAG_ACTIVITY_NEW_TASK flag
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            try {
                context!!.startActivity(intent)
            } catch (e: Exception) {
                // NOP
            }
        }

        @JvmStatic
        fun getResourceId(resourceName: String?, resourceType: String?, context: Context?): Int {
            if (resourceName == null) {
                return -1
            }

            return context!!.resources.getIdentifier(resourceName, resourceType, context.packageName)
        }

        /**
         * Info: https://stackoverflow.com/questions/7896615/android-how-to-get-value-of-an-attribute-in-code
         */
        @JvmStatic
        fun getThemeAttr(context: Context?, attrName: Int): Int {
            val outValue = TypedValue()
            context!!.theme.resolveAttribute(attrName, outValue, true)
            return outValue.resourceId
        }

        @JvmStatic
        fun <T> firstNonNull(vararg objects: T?): T? {
            for (obj in objects) {
                if (obj != null) {
                    return obj
                }
            }

            return null
        }

        @JvmStatic
        fun range(start: Int, end: Int, step: Int): IntArray {
            val size = (end - start) / step + 1
            val result = IntArray(size)
            var value = start

            for (i in 0 until size) {
                result[i] = value
                value += step
            }

            return result
        }

        @JvmStatic
        fun range(origStart: Float, origEnd: Float, origStep: Float): FloatArray {
            val multiplexer = 1000f
            val start = (origStart * multiplexer).toInt()
            val end = (origEnd * multiplexer).toInt()
            val step = (origStep * multiplexer).toInt()

            val size = (end - start) / step + 1
            val result = FloatArray(size)
            var value = start

            for (i in 0 until size) {
                result[i] = value / multiplexer
                value += step
            }

            return result
        }

        /**
         * Creates map from string array resource. Uses '|' as delimiter.
         */
        @JvmStatic
        fun getMap(context: Context?, arrayResId: Int): MutableMap<String, String> {
            return getMap(context!!.resources.getStringArray(arrayResId), "|", LinkedHashMap())
        }

        /**
         * Creates map from string array. Uses any string as delimiter.
         */
        @JvmStatic
        fun getMap(array: Array<String>?, delim: String?, defaultMap: MutableMap<String, String>): MutableMap<String, String> {
            for (item in array!!) {
                val tokenizer = StringTokenizer(item, delim!!)
                val key = tokenizer.nextToken()
                val value = tokenizer.nextToken()
                defaultMap[key] = value
            }
            return defaultMap
        }

        /**
         * Positive hash code generator.
         */
        @JvmStatic
        fun hashCode(vararg items: Any?): Int {
            if (items.isEmpty()) {
                return -1
            }

            var hash = 0

            for (item in items) {
                if (item != null) {
                    hash = 31 * hash + item.hashCode()
                }
            }

            return Math.abs(hash)
        }

        /**
         * Positive hash code generator.
         */
        @JvmStatic
        fun hashCodeAny(vararg items: Any?): Int {
            if (items.isEmpty()) {
                return -1
            }

            var hash = -1

            for (item in items) {
                // Don't skip zero hash because or you'll broke Home section (id == 0)
                if (item != null && item.hashCode() != -1) {
                    hash = 31 * hash + item.hashCode()
                    break
                }
            }

            return if (hash != -1) Math.abs(hash) else -1
        }

        @JvmStatic
        fun <T> allNulls(items: List<T>?): Boolean {
            if (items == null || items.isEmpty()) {
                return true
            }

            for (item in items) {
                if (item != null) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun <T> allNulls(vararg items: T?): Boolean {
            for (item in items) {
                if (item != null) {
                    return false
                }
            }

            return true
        }

        @JvmStatic
        fun <T> anyNull(items: List<T>?): Boolean {
            if (items == null || items.isEmpty()) {
                return false
            }

            for (item in items) {
                if (item == null) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        fun <T> anyNull(vararg items: T?): Boolean {
            for (item in items) {
                if (item == null) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        fun decode(urlDecoded: String?): String? {
            var result = urlDecoded
            try {
                result = URLDecoder.decode(result, "UTF-8")
            } catch (e: UnsupportedEncodingException) {
                e.printStackTrace()
            }
            return result
        }

        @JvmStatic
        fun encode(anyString: String?): String? {
            var result = anyString
            try {
                result = URLEncoder.encode(result, "UTF-8")
            } catch (e: UnsupportedEncodingException) {
                e.printStackTrace()
            }
            return result
        }

        @JvmStatic
        fun getHost(url: String?): String? {
            var result: String? = null

            try {
                val uri = URI(url!!)
                result = uri.host
            } catch (e: URISyntaxException) {
                e.printStackTrace()
            }

            return result
        }

        @JvmStatic
        fun isUrl(link: String?): Boolean {
            return link != null && Patterns.WEB_URL.matcher(link).matches()
        }

        /**
         * Predicate replacement function for devices with Android 6.0 and below.
         * @return removed items (if any) or null (if nothing removed)
         */
        @JvmStatic
        @Nullable
        fun <T> removeIf(collection: Collection<T>?, filter: Filter<T>?): MutableList<T>? {
            if (collection == null || filter == null) {
                return null
            }

            var removed: MutableList<T>? = null
            try {
                for (next in collection) {
                    if (filter.test(next)) {
                        if (removed == null) {
                            removed = ArrayList()
                        }
                        removed.add(next)
                    }
                }
                if (removed != null) {
                    @Suppress("UNCHECKED_CAST")
                    (collection as MutableCollection<T>).removeAll(removed)
                }
            } catch (e: UnsupportedOperationException) { // read only collection
                removed = null
                e.printStackTrace()
            }

            return removed
        }

        @JvmStatic
        fun <T> containsIf(collection: Collection<T>?, filter: Filter<T>?): Boolean {
            if (collection == null || filter == null) {
                return false
            }

            for (next in collection) {
                if (filter.test(next)) {
                    return true
                }
            }

            return false
        }

        @JvmStatic
        fun <T> filter(collection: Collection<T>?, filter: Filter<T>?): MutableList<T>? {
            return filter(collection, filter, -1)
        }

        @JvmStatic
        fun <T> filter(collection: Collection<T>?, filter: Filter<T>?, limit: Int): MutableList<T>? {
            if (collection == null || filter == null) {
                return null
            }

            var result: MutableList<T>? = null
            var remaining = limit
            for (next in collection) {
                if (filter.test(next)) {
                    if (result == null) {
                        result = ArrayList()
                    }
                    result.add(next)
                }
                remaining--
                if (remaining == 0) {
                    break
                }
            }

            return result
        }

        @JvmStatic
        @Nullable
        fun <T> findFirst(collection: Collection<T>?, filter: Filter<T>?): T? {
            if (collection == null || filter == null) {
                return null
            }

            for (next in collection) {
                if (filter.test(next)) {
                    return next
                }
            }

            return null
        }

        @JvmStatic
        @Nullable
        fun <T> findLast(collection: Collection<T>?, filter: Filter<T>?): T? {
            if (collection == null || filter == null) {
                return null
            }

            var result: T? = null

            for (next in collection) {
                if (filter.test(next)) {
                    result = next
                }
            }

            return result
        }

        @JvmStatic
        fun <T> indexOfFirst(collection: Collection<T>?, filter: Filter<T>?): Int {
            if (collection == null || filter == null) {
                return -1
            }

            var idx = -1

            for (next in collection) {
                idx++
                if (filter.test(next)) {
                    return idx
                }
            }

            return -1
        }

        @JvmStatic
        fun <T> indexOfLast(collection: Collection<T>?, filter: Filter<T>?): Int {
            if (collection == null || filter == null) {
                return -1
            }

            var idx = -1
            var lastIdx = -1

            for (next in collection) {
                idx++
                if (filter.test(next)) {
                    lastIdx = idx
                }
            }

            return lastIdx
        }

        /**
         * Fix duplicated items inside ATV channels etc.
         */
        @JvmStatic
        fun <T> removeDuplicates(list: Collection<T>?) {
            try {
                val set: Set<T> = LinkedHashSet(list)
                @Suppress("UNCHECKED_CAST")
                val mutableList = list as MutableCollection<T>
                mutableList.clear()
                mutableList.addAll(set)
            } catch (e: UnsupportedOperationException) { // read only collection
                e.printStackTrace()
            }
        }

        @JvmStatic
        fun <T> get(collection: Collection<T>?, index: Int): T? {
            if (collection == null) {
                return null
            }

            var result: T? = null
            var idx = 0

            for (item in collection) {
                if (idx == index) {
                    result = item
                    break
                }

                idx++
            }

            return result
        }

        @JvmStatic
        fun <T> get(callable: Callable<T>?): T? {
            var result: T? = null

            try {
                result = callable!!.call()
            } catch (e: Exception) {
                Log.e(TAG, e.message ?: e.toString())
            }

            return result
        }

        /**
         * Binary values check utility
         */
        @JvmStatic
        fun check(origin: Int, vararg values: Int): Boolean {
            var combined = 0

            for (value in values) {
                combined = combined or value
            }

            return (origin and combined) == combined
        }

        @JvmStatic
        fun abbreviate(title: String?, maxLength: Int): String? {
            if (title == null || maxLength <= 0 || title.length <= maxLength) {
                return title
            }

            return title.substring(0, maxLength) + "\u2026" // ...
        }

        /**
         * Trim with respect of &nbsp; charater
         */
        @JvmStatic
        fun trim(text: String?): String? {
            if (text == null) {
                return null
            }

            return text.replace("\u00a0", " ").trim() // &nbsp;
        }

        @JvmStatic
        fun getRandomIndex(size: Int): Int {
            if (size <= 0) {
                return size
            }

            return getRandom().nextInt(size)
        }

        @JvmStatic
        fun getRandomNumber(min: Int, max: Int): Int {
            return getRandom().nextInt((max - min) + 1) + min
        }

        @JvmStatic
        fun getRandomNumber(max: Int): Int {
            return getRandom().nextInt(max)
        }

        @JvmStatic
        fun <T> getRandomItem(items: Array<T>): T {
            return items[getRandomNumber(0, items.size - 1)]
        }

        @JvmStatic
        fun <T : Comparable<T>> sortNatural(stringArray: Array<T>): Array<T> {
            Arrays.sort(stringArray) { a, b -> a.compareTo(b) }
            return stringArray
        }

        /**
         * Implementing Fisher–Yates shuffle
         */
        @JvmStatic
        fun <T> shuffleArray(arr: Array<T>?): Array<T>? {
            if (arr == null || arr.isEmpty()) {
                return arr
            }

            for (i in arr.size - 1 downTo 1) {
                val index = getRandom().nextInt(i + 1)
                // Simple swap
                val item = arr[index]
                arr[index] = arr[i]
                arr[i] = item
            }

            return arr
        }

        @JvmStatic
        fun getRandom(): Random {
            if (sRandom == null) {
                sRandom = Random()
            }

            return sRandom!!
        }

        @JvmStatic
        fun enableActivity(context: Context?, activityClassName: String?, enable: Boolean) {
            context!!.packageManager.setComponentEnabledSetting(
                ComponentName(context, activityClassName),
                if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        @JvmStatic
        fun join(delim: CharSequence?, vararg elements: CharSequence?): String? {
            if (delim == null) {
                return null
            }

            val builder = StringBuilder()

            for (element in elements) {
                if (element == null || element.isEmpty()) {
                    continue
                }

                if (builder.isNotEmpty()) {
                    builder.append(delim)
                }

                builder.append(element)
            }

            return builder.toString()
        }

        @JvmStatic
        fun <T> join(delim: CharSequence?, elements: List<T>?, transform: Transform<T>?): String? {
            if (delim == null || elements == null) {
                return null
            }

            val builder = StringBuilder()

            for (element in elements) {
                if (element == null) {
                    continue
                }

                if (builder.isNotEmpty()) {
                    builder.append(delim)
                }

                builder.append(transform!!.run(element))
            }

            return builder.toString()
        }

        /**
         * https://developer.amazon.com/docs/fire-tv/implement-voiceview-accessibility-features-fire-os.html
         */
        @JvmStatic
        fun describedBy(view: View?, vararg ids: Int?) {
            if (Build.VERSION.SDK_INT >= 19) {
                // You can set extras on a button which is described by some
                // static text elsewhere on the screen as follows.
                view!!.setAccessibilityDelegate(object : View.AccessibilityDelegate() {
                    override fun onInitializeAccessibilityNodeInfo(host: View?, info: AccessibilityNodeInfo?) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        val args = arrayOfNulls<Any?>(ids.size)
                        for (i in ids.indices) {
                            args[i] = ids[i]
                        }
                        info!!.extras.putString("com.amazon.accessibility.describedBy", merge(" ", *args))
                        info.isEnabled = host!!.isEnabled
                    }
                })
            }
        }

        /**
         * Trying to split while keeping the words not divided.
         */
        @JvmStatic
        fun splitStringBySize(str: String?, size: Int): MutableList<String> {
            val split = ArrayList<String>()

            val scanner = Scanner(str!!).useDelimiter(" ")

            var builder = StringBuilder()

            while (scanner.hasNext()) {
                val aWord = scanner.next()

                if (builder.isNotEmpty()) {
                    builder.append(" ")
                }

                builder.append(aWord)

                if (builder.length > size) {
                    split.add(builder.toString())
                    builder = StringBuilder()
                }
            }

            if (builder.isNotEmpty()) {
                split.add(builder.toString())
            }

            scanner.close()

            return split
        }

        @JvmStatic
        fun isJUnitTest(): Boolean {
            for (element in Thread.currentThread().stackTrace) {
                if (element.className.startsWith("org.junit.")) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun <T> getNextValue(valueList: Array<T>?, currentValue: T?): T? {
            var nextState: T? = valueList!![0]
            var found = false

            for (state in valueList) {
                if (found) {
                    nextState = state
                    break
                }

                if (state!!.equals(currentValue)) {
                    found = true
                }
            }
            return nextState
        }

        /**
         * NOTE: proper item order not guaranteed!!!<br></br>
         * Limit the maximum size of a Map by removing oldest entries when limit reached
         */
        @JvmStatic
        fun <K, V> createLRUMap(maxEntries: Int): MutableMap<K, V> {
            return object : LinkedHashMap<K, V>(maxEntries + 1, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
                    return size > maxEntries
                }
            }
        }

        /**
         * Trim playlist if one exceeds max size
         */
        @JvmStatic
        fun <T> createLRUList(maxEntries: Int): MutableList<T> {
            return object : ArrayList<T>() {
                override fun add(element: T): Boolean {
                    if (contains(element)) {
                        remove(element)
                    }

                    if (size > maxEntries) {
                        removeAt(0)
                    }

                    return super.add(element)
                }
            }
        }

        /**
         * Trim playlist if one exceeds max size
         */
        @JvmStatic
        fun <T> createSafeLRUList(maxEntries: Int): MutableList<T> {
            return object : CopyOnWriteArrayList<T>() {
                override fun add(element: T): Boolean {
                    if (contains(element)) {
                        remove(element)
                    }

                    if (size > maxEntries) {
                        removeAt(0)
                    }

                    return super.add(element)
                }
            }
        }

        private fun normalize(word: String?): String? {
            if (word == null || word.isEmpty()) {
                return word
            }

            return word.lowercase(Locale.getDefault()).replace("ё", "е")
        }

        @JvmStatic
        fun ellipsize(str: String?, maxLen: Int): String? {
            val text = str!!
            return if (text.length <= maxLen) text else text.substring(0, maxLen - 3) + "..."
        }

        @JvmStatic
        fun isTextRTL(text: CharSequence?): Boolean {
            if (text == null) {
                return false
            }

            // One char not enough. Rtl strings may contain couple ltr chars.
            val len = Math.min(text.length, 3)
            for (i in 0 until len) {
                val c = text[i]
                val directionality = Character.getDirectionality(c)
                if (directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                    directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
                ) {
                    return true
                }
            }
            return false
        }

        @JvmStatic
        fun invertColor(color: Int): Int {
            // Extract RGB components from the color
            val red = Color.red(color)
            val green = Color.green(color)
            val blue = Color.blue(color)

            // Invert the colors by subtracting from 255
            val invertedRed = 255 - red
            val invertedGreen = 255 - green
            val invertedBlue = 255 - blue

            // Combine the inverted colors back into a single color
            return Color.rgb(invertedRed, invertedGreen, invertedBlue)
        }

        @JvmStatic
        fun isAppInForeground(): Boolean {
            val appProcessInfo = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(appProcessInfo)
            return appProcessInfo.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }

        @JvmStatic
        fun findAll(data: String?, pattern: Pattern?): MutableList<String>? {
            if (data == null) {
                return null
            }

            var result: MutableList<String>? = null
            val matcher = pattern!!.matcher(data)

            while (matcher.find()) {
                if (result == null) {
                    result = ArrayList()
                }

                result.add(matcher.group())
            }

            return result
        }

        @JvmStatic
        fun <T> concat(first: T, vararg rest: T): Array<T> {
            @Suppress("UNCHECKED_CAST")
            var result = Arrays.copyOf(rest, rest.size + 1) as Array<T>
            System.arraycopy(result, 0, result, 1, rest.size)
            result[0] = first
            return result
        }

        @JvmStatic
        fun <K, V> getKey(map: Map<K, V>?, value: V?): K? {
            for (entry in map!!.entries) {
                if (equals(entry.value, value)) {
                    return entry.key
                }
            }

            return null
        }

        @JvmStatic
        fun <F, T> map(input: List<F>?, mapper: Mapper<F, T>?): MutableList<T>? {
            if (input == null) {
                return null
            }

            val result = ArrayList<T?>()
            for (item in input) {
                result.add(mapper!!.map(item))
            }

            @Suppress("UNCHECKED_CAST")
            return result as MutableList<T>
        }

        @JvmStatic
        fun <T> move(array: Array<T>?, from: Int, to: Int) {
            if (from < 0 || to < 0) {
                return
            }

            if (from == to) {
                return
            }

            val item = array!![from]

            if (from < to) {
                System.arraycopy(array, from + 1, array, from, to - from)
            } else {
                System.arraycopy(array, to, array, to + 1, from - to)
            }

            array[to] = item
        }

        @JvmStatic
        fun compareToIgnoreCase(name1: String?, name2: String?): Int {
            if (name1 == null && name2 == null) {
                return 0
            }
            if (name1 == null) {
                return -1 // nulls first
            }
            if (name2 == null) {
                return 1
            }
            return name1.compareTo(name2, ignoreCase = true)
        }

        @JvmStatic
        fun isNullOrEmpty(collection: Collection<*>?): Boolean {
            return collection == null || collection.isEmpty()
        }

        @JvmStatic
        fun containsIgnoreCase(@NonNull collection: Collection<String>?, value: String?): Boolean {
            if (value == null) {
                return false
            }

            for (item in collection!!) {
                if (value.equals(item, ignoreCase = true)) {
                    return true
                }
            }

            return false
        }
    }
}
