package com.campsite1191.cove.util.helpers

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
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.annotation.Nullable
import androidx.core.net.toUri
import com.campsite1191.cove.util.Utils
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.UnsupportedEncodingException
import java.lang.reflect.Field
import java.lang.reflect.Type
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.StringTokenizer
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random

class Helpers {
    companion object {
        private val TAG = Helpers::class.java.simpleName
        const val REMOVE_PACKAGE_CODE = 521
        private const val MAX_REGULAR_ITAG = 50
        private const val ARRAY_DELIM = "%AR%"
        private const val DATA_DELIM = "%OB%"
        private const val PAIR_DELIM = "%PR%"
        private const val LEGACY_ARRAY_DELIM = "|"
        private const val LEGACY_DATA_DELIM = ","
        private const val OBJ_DELIM = "&vi;"
        private val URL_PREFIX = Regex("^[a-z.]+://.+$")

        // Compiled once: String.matches compiles its regex on every call
        private val HAS_WORDS = Regex("^.*[^\\d\\W]+.*$")
        private val HAS_DIGITS = Regex("^.*[-+]?\\d*\\.?\\d+.*$")
        private var androidTVLauncher: Boolean? = null
        private var amazonFireTVDevice: Boolean? = null
        private var androidAuto: Boolean? = null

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
        fun matchSubstr(host: String?, mask: String?): Boolean {
            if (host == null || mask == null) {
                return false
            }

            var text: String = host
            return mask.split('*').all { section ->
                text.indexOf(section).let { index ->
                    if (index == -1) {
                        false
                    } else {
                        text = text.substring(index + section.length)
                        true
                    }
                }
            }
        }

        fun matchSubstrNoCase(host: String?, mask: String?): Boolean = host != null && mask != null && matchSubstr(host.lowercase(Locale.getDefault()), mask.lowercase(Locale.getDefault()))

        fun encodeURI(data: ByteArray?): String? = data?.let {
            // make behaviour of java uri-encode the same as javascript's one
            try {
                URLEncoder.encode(String(it, Charsets.UTF_8), Charsets.UTF_8.name()).replace("+", "%20")
            } catch (e: UnsupportedEncodingException) {
                throw IllegalStateException(e)
            }
        }

        val deviceName: String get() = "${Build.MODEL} (${Build.PRODUCT})"

        /**
         * Source: https://stackoverflow.com/questions/16704597/how-do-you-get-the-user-defined-device-name-in-android
         */
        fun getUserDeviceName(context: Context?): String? = getSystemString(context, "bluetooth_name")
            ?: getSecureString(context, "bluetooth_name")
            ?: bluetoothAdapterName
            ?: getSystemString(context, "device_name")
            ?: getSecureString(context, "lock_screen_owner_info")
            ?: Build.MODEL

        private fun getSystemString(context: Context?, keyName: String): String? = context?.let {
            try {
                Settings.System.getString(it.contentResolver, keyName)
            } catch (ignored: SecurityException) {
                null
            }
        }

        private fun getSecureString(context: Context?, keyName: String): String? = context?.let {
            try {
                Settings.Secure.getString(it.contentResolver, keyName)
            } catch (ignored: SecurityException) {
                null
            }
        }

        @get:SuppressLint("MissingPermission")
        private val bluetoothAdapterName: String?
            get() = BluetoothAdapter.getDefaultAdapter()?.let {
                try {
                    it.name
                } catch (ignored: SecurityException) {
                    null
                }
            }

        fun getDeviceDpi(context: Context?): Int = context?.resources?.displayMetrics?.densityDpi ?: 0

        fun isGenymotion(): Boolean = deviceName.contains("(vbox86p)")

        fun deviceMatch(devicesToProcess: Array<String>?): Boolean = devicesToProcess?.any { matchSubstrNoCase(deviceName, it) } == true

        fun toString(ex: Throwable?): String {
            val throwable = (ex as? IllegalStateException)?.cause ?: ex ?: return "null"
            val message = throwable.message?.takeIf { it.isNotEmpty() } ?: throwable.stackTraceToString()
            return "${throwable.javaClass.canonicalName}: $message"
        }

        fun toString(content: InputStream?): String? = content?.let {
            try {
                it.readBytes().decodeToString()
            } catch (e: IOException) {
                e.printStackTrace()
                null
            }
        }

        fun toString(intent: Intent?): String? = dumpIntent(intent)

        fun toString(obj: Any?): String? = obj?.toString()

        fun toString(num: Float): String = if (num % 1.0 != 0.0) num.toString() else num.toInt().toString()

        fun toIntString(floatOrIntString: Any?): String? = floatOrIntString?.let { java.lang.Float.parseFloat(it.toString()).toInt().toString() }

        fun toStream(content: String?): InputStream? = content?.byteInputStream()

        fun postOnUiThread(runnable: Runnable) = Utils.mainHandler.post(runnable)

        fun unixToLocalDate(ctx: Context?, timestamp: String?): String {
            val current = ctx?.resources?.configuration?.locale ?: Locale.getDefault()
            val date = timestamp?.let { Instant.ofEpochSecond(it.toLong()) } ?: Instant.now()
            return DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                .withLocale(current)
                .withZone(ZoneId.systemDefault())
                .format(date)
        }

        fun runMultiMatcher(input: String?, vararg patterns: String?): String? = input?.let { text ->
            patterns.asSequence()
                .mapNotNull { it?.let(::Regex) }
                .mapNotNull { it.find(text) }
                .firstOrNull()
                ?.groupValues?.last()
        }

        fun runMultiMatcher(input: String?, vararg patterns: Regex): String? = input?.let { text ->
            patterns.asSequence().mapNotNull { it.find(text) }.firstOrNull()?.groupValues?.last()
        }

        fun isCallable(ctx: Context?, intent: Intent?): Boolean = ctx != null && intent != null && ctx.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()

        /**
         * Format float and remove unneeded zeroes after dot
         */
        fun formatFloat(d: Double): String = DecimalFormat("#.##", DecimalFormatSymbols(Locale.US)).format(d)

        /**
         * Limit digits after dot
         */
        fun round(value: Double, places: Int): Double {
            require(places >= 0)
            val factor = Math.pow(10.0, places.toDouble()).toLong()
            return Math.round(value * factor).toDouble() / factor
        }

        /**
         * Get scale for use in [android.webkit.WebView] instantiation
         */
        fun getScale(ctx: Context?, picWidth: Int): Int {
            val windowManager = ctx?.getSystemService(WindowManager::class.java) ?: return 100
            val width = windowManager.currentWindowMetrics.bounds.width()
            return (width.toDouble() / picWidth * 100.0).toInt()
        }

        /**
         * Any number, e.g. -1.0, 15
         */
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
        private fun getDigitsStart(s: String): Int = if (s.isNotEmpty() && (s[0] == '-' || s[0] == '+')) 1 else 0

        /**
         * Like the regex \d on Android, which takes any decimal digit, e.g. ١٢ (Integer.parseInt reads them too)
         */
        private fun isDigit(c: Char): Boolean = Character.isDigit(c)

        fun hasWords(s: String?): Boolean = s != null && HAS_WORDS.matches(s)

        fun hasDigits(s: String?): Boolean = s != null && HAS_DIGITS.matches(s)

        /**
         * Force normal font size regardless of the system settings
         */
        fun adjustFontScale(configuration: Configuration?, ctx: Activity?) {
            val activity = ctx ?: return
            val wm = activity.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
            val config = configuration ?: return

            config.fontScale = 1.0f // normal size
            val metrics = activity.resources.displayMetrics
            wm.defaultDisplay.getMetrics(metrics)
            metrics.scaledDensity = config.fontScale * metrics.density
            activity.baseContext.resources.updateConfiguration(config, metrics)
        }

        /**
         * Return true to first matched string from the array
         */
        fun endsWithAny(fullStr: String?, vararg nameArr: String?): Boolean = fullStr != null && nameArr.any { name -> name != null && fullStr.endsWith(name) }

        fun isAndroidTVLauncher(context: Context?): Boolean = androidTVLauncher ?: listOf(
            "com.amazon.tv.leanbacklauncher", // port of the official Android TV launcher (https://github.com/tsynik/LeanbackLauncher)
            "com.google.android.leanbacklauncher",
            "com.google.android.tvlauncher", // Android TV 10
            "com.google.android.apps.tv.launcherx", // Google TV Home
            "com.spocky.projengmenu", // Projectivity launcher
            "com.tv.leanback.launcher" // custom vendor tv launcher
        ).any { isPackageExists(context, it) }.also { androidTVLauncher = it }

        fun isGoogleTVLauncher(context: Context?): Boolean = isPackageExists(context, "com.google.android.apps.tv.launcherx")

        fun isAndroidTV(context: Context?): Boolean = context?.packageManager?.let {
            it.hasSystemFeature(PackageManager.FEATURE_TELEVISION) || it.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        } ?: false

        fun isAndroidAuto(): Boolean = androidAuto ?: equalsAny(deviceName, "rkpx3 (rkpx3)").also { androidAuto = it }

        fun findFirst(input: String?, pattern: Regex?): String? = input?.let { text ->
            pattern?.find(text)?.let { match ->
                if (match.groupValues.size > 1) match.groups[1]?.value else match.value // all match
            }
        }

        fun matchAll(input: String?, vararg patterns: Regex): Boolean = patterns.all { input != null && it.containsMatchIn(input) }

        fun matchAll(input: String?, vararg regex: String?): Boolean = regex.all { input != null && it != null && Regex(it).containsMatchIn(input) }

        fun makeActivityFullscreen(activity: Activity?) {
            val a = activity ?: return
            a.window.setFlags(LayoutParams.FLAG_FULLSCREEN, LayoutParams.FLAG_FULLSCREEN)

            val decorView = a.window.decorView
            // https://developer.android.com/codelabs/gesture-navigation
            // Keep navigation bar in gesture mode to support gestures
            val hideNavigation = if (isEdgeToEdgeEnabled(a) != 2) View.SYSTEM_UI_FLAG_HIDE_NAVIGATION else 0
            decorView.systemUiVisibility =
                hideNavigation or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }

        /**
         * More advance approach. Including automobile systems support.
         */
        fun makeActivityFullscreen2(activity: Activity?) {
            val a = activity ?: return
            a.window.setDecorFitsSystemWindows(false)
            val controller = a.window.insetsController
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }

            // Make status and nav bars transparent
            a.window.setFlags(LayoutParams.FLAG_TRANSLUCENT_STATUS, LayoutParams.FLAG_TRANSLUCENT_STATUS)
            a.window.setFlags(LayoutParams.FLAG_TRANSLUCENT_NAVIGATION, LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)

            if (hasNotch(a)) {
                // Use space of phone's display cutout/notch area
                a.window.attributes.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        private fun hasNotch(context: Context?): Boolean = try {
            // A context with no display of its own (a background one) has no notch to fit
            context?.display?.cutout != null
        } catch (e: UnsupportedOperationException) {
            false
        }

        /**
         * Take into the account screen cutout/notch area<br></br>
         * NOTE: the notch available since api 28 but the detection of since 30 (see hasNotch)<br></br>
         * So, we change cutout detection from 28 to 30
         */
        fun isCutoutMode(context: Context?): Boolean = context is Activity &&
            context.window.attributes.layoutInDisplayCutoutMode == LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES

        fun addFullscreenListener(activity: Activity?) {
            val a = activity ?: return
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
            } else {
                0
            }
        }

        @SuppressLint("SourceLockedOrientationActivity")
        fun makeActivityHorizontal(activity: Activity?) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        fun equalsAny(orig: Int?, vararg arr: Int?): Boolean = arr.any { it == orig }

        fun equalsAny(orig: String?, vararg arr: String?): Boolean = arr.any { it == orig }

        fun equalsAny(orig: Any?, vararg arr: Any?): Boolean = arr.any { it == orig }

        fun equalsAny(orig: Int, vararg arr: Int): Boolean = arr.any { it == orig }

        fun equals(first: Any?, second: Any?): Boolean = first == second

        fun containsAny(first: String?, vararg second: String?): Boolean = second.any { contains(first, it) }

        fun contains(first: String?, second: String?): Boolean = if (first == null || second == null) first == second else normalize(first).contains(normalize(second))

        fun startsWith(word: String?, prefix: String?): Boolean = if (word == null || prefix == null) word == prefix else normalize(word).startsWith(normalize(prefix))

        fun startsWithAny(word: String?, vararg prefixes: String?): Boolean = word != null && prefixes.any { startsWith(word, it) }

        fun isDash(id: String?): Boolean = id != null && isNumeric(id) && Integer.parseInt(id) > MAX_REGULAR_ITAG

        @Throws(IOException::class)
        fun exec(vararg params: String?): BufferedReader = BufferedReader(InputStreamReader(Runtime.getRuntime().exec(params).inputStream))

        fun enableButtonSounds(context: Context?, enable: Boolean) {
            context?.getSystemService(AudioManager::class.java)?.setStreamMute(AudioManager.STREAM_SYSTEM, !enable)
        }

        /**
         * Find all packages starting for specified name
         */
        fun findPackagesByPrefix(context: Context?, pkgPrefix: String?): MutableList<String> = if (pkgPrefix == null) {
            mutableListOf()
        } else {
            getInstalledPackages(context).mapNotNull { it.packageName?.takeIf { name -> name.startsWith(pkgPrefix) } }.toMutableList()
        }

        private fun isPackageExists(context: Context?, pkgName: String): Boolean = context != null && getPackageInfo(context, pkgName) != null

        private fun getPackageVersionCode(context: Context?, pkgName: String): Int = if (context == null) -1 else getPackageInfo(context, pkgName)?.versionCode ?: -1

        @Nullable
        private fun getPackageInfo(context: Context, pkgName: String): PackageInfo? = try {
            context.packageManager.getPackageInfo(pkgName, PackageManager.GET_META_DATA)
        } catch (e: NameNotFoundException) {
            null
        }

        fun removePackage(context: Context?, pkgName: String?) {
            val ctx = context ?: return
            ctx.startActivity(Intent(Intent.ACTION_UNINSTALL_PACKAGE, "package:$pkgName".toUri()))
        }

        fun removePackageAndGetResult(context: Activity?, pkgName: String?) {
            val ctx = context ?: return
            ctx.startActivityForResult(Intent(Intent.ACTION_UNINSTALL_PACKAGE, "package:$pkgName".toUri()), REMOVE_PACKAGE_CODE)
        }

        // NOTE: as of Oreo you must also add the REQUEST_INSTALL_PACKAGES permission to your manifest. Otherwise it just silently fails
        fun installPackage(context: Context?, packagePath: String?) {
            if (packagePath == null || context == null) {
                return
            }

            val file = FileHelpers.getFileUri(context, packagePath) ?: return
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(file, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION // without this flag android returned a intent error!
                // The same intent as the last install's only brings that installer task back (e.g. its DeleteStagedFileOnResult,
                // which finishes at once), and the install doesn't start. Start it in a fresh task.
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }

            try {
                context.applicationContext.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                // NullPointerException: Attempt to get length of null array
                e.printStackTrace()
            } catch (e: NullPointerException) {
                e.printStackTrace()
            }
        }

        fun getInstalledPackages(context: Context?): List<ApplicationInfo> = context?.packageManager?.getInstalledApplications(PackageManager.GET_META_DATA).orEmpty()

        fun getInstalledPackagesWithMainActivity(context: Context?): MutableList<String> {
            val pm = context?.packageManager ?: return mutableListOf()
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            return pm.queryIntentActivities(mainIntent, 0).map { it.activityInfo.packageName }.toMutableList()
        }

        fun isEmpty(intent: Intent?): Boolean = intent?.extras?.isEmpty() ?: true

        fun mergeIntents(mainIntent: Intent?, newIntent: Intent?) {
            val extras = mainIntent?.extras ?: return
            val newExtras = newIntent?.extras ?: return
            extras.putAll(newExtras)
            mainIntent.putExtras(extras)
        }

        fun bringToBackOld(child: View?) {
            val view = child ?: return
            val parent = view.parent as? ViewGroup ?: return
            if (parent.indexOfChild(view) != 0) {
                parent.removeView(view)
                parent.addView(view, 0)
            }
        }

        /**
         * Not working!!!
         */
        fun bringToBack(myCurrentView: View?) {
            val view = myCurrentView ?: return
            val myViewGroup = view.parent as? ViewGroup ?: return
            val index = myViewGroup.indexOfChild(view)
            for (i in 0 until index) {
                myViewGroup.bringChildToFront(myViewGroup.getChildAt(i))
            }
        }

        fun newEvent(origin: KeyEvent, newKeyCode: Int): KeyEvent = KeyHelpers.newEvent(origin, newKeyCode)

        fun enableScreensaver(context: Activity?) {
            context?.let { activity -> activity.runOnUiThread { activity.window.clearFlags(LayoutParams.FLAG_KEEP_SCREEN_ON) } }
        }

        fun disableScreensaver(context: Activity?) {
            context?.let { activity ->
                activity.runOnUiThread {
                    try {
                        activity.window.addFlags(LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } catch (e: ArrayIndexOutOfBoundsException) { // A rare unknown crash (length=0; index=16)
                        e.printStackTrace()
                    }
                }
            }
        }

        /**
         * Don't work. Maybe need WRITE_SETTINGS permission?
         */
        fun setBrightness(context: Activity?, level: Float) {
            context?.let { activity ->
                activity.runOnUiThread {
                    val layoutParams = activity.window.attributes
                    layoutParams.screenBrightness = level
                    activity.window.attributes = layoutParams
                }
            }
        }

        /**
         * Utility method to check if device is Amazon Fire TV device
         */
        fun isAmazonFireTVDevice(): Boolean = amazonFireTVDevice ?: (
            Build.MODEL.startsWith("AFT") &&
                "Amazon".equals(Build.MANUFACTURER, ignoreCase = true)
            ).also { amazonFireTVDevice = it }

        fun isActivityExists(intent: Intent?, context: Context?): Boolean = intent != null && context != null && intent.resolveActivityInfo(context.packageManager, PackageManager.MATCH_DEFAULT_ONLY) != null

        /**
         * Get a MemoryInfo object for the device's current memory status.
         */
        fun getAvailableMemory(ctx: Context?): ActivityManager.MemoryInfo = ctx?.getSystemService(ActivityManager::class.java)?.let { manager ->
            ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        } ?: ActivityManager.MemoryInfo()

        /**
         * Check that the app could be easily uninstalled without root.
         */
        fun isUserApp(info: PackageInfo?): Boolean = info?.applicationInfo?.let {
            val mask = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
            (it.flags and mask) == 0
        } ?: false

        fun nearlyEqual(a: Float, b: Float, epsilon: Float): Boolean = Math.abs(a - b) <= epsilon

        fun floatEquals(num1: Float, num2: Float): Boolean = Math.abs(num1 - num2) < 0.01f

        fun getSimpleClassName(name: String?): String? = name?.substringAfterLast('.')

        fun dumpIntent(intent: Intent?): String? = intent?.toUri(0)

        fun checkStackTrace(name: String?): Boolean = name != null && Thread.currentThread().stackTrace.any { it.className.contains(name, ignoreCase = true) }

        fun isValidUrl(url: String?): Boolean = url != null && url.isNotEmpty() && URL_PREFIX.matches(url)

        /**
         * Works in most of the cases.<br></br>
         * https://stackoverflow.com/questions/5105354/how-to-show-soft-keyboard-when-edittext-is-focused
         */
        fun showKeyboard(context: Context?) {
            context?.getSystemService(InputMethodManager::class.java)?.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
        }

        /**
         * Sometimes doesn't work. IDK why.
         */
        fun showKeyboardAlt(context: Context?, view: View?) {
            context?.getSystemService(InputMethodManager::class.java)?.showSoftInput(view, 0)
        }

        fun hideKeyboard(context: Context?, view: View?) {
            if (context != null && view != null) {
                context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(view.windowToken, 0)
            }
        }

        /**
         * https://stackoverflow.com/questions/4745988/how-do-i-detect-if-software-keyboard-is-visible-on-android-device-or-not
         */
        fun isKeyboardShown(context: Context?): Boolean = context?.getSystemService(InputMethodManager::class.java)?.let { inputMethodManager ->
            try {
                val height = InputMethodManager::class.java.getMethod("getInputMethodWindowVisibleHeight").invoke(inputMethodManager)
                height is Int && height > 0
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        } ?: false

        fun replace(content: String?, oldVal: Regex?, newVal: String?): String? = if (content == null || oldVal == null || newVal == null) content else oldVal.replaceFirst(content, newVal)

        private fun withDeclaredField(these: Any?, fieldName: String?, block: (Any, Field) -> Unit) {
            val target = these ?: return
            try {
                getDeclaredField(target.javaClass, fieldName)?.let { field ->
                    // Change private modifier to public
                    field.isAccessible = true
                    block(target, field)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun setField(these: Any?, fieldName: String?, value: Int) {
            withDeclaredField(these, fieldName) { target, field -> field.setInt(target, value) }
        }

        fun setField(these: Any?, fieldName: String?, value: Long) {
            withDeclaredField(these, fieldName) { target, field -> field.setLong(target, value) }
        }

        fun setField(these: Any?, fieldName: String?, value: Any?) {
            withDeclaredField(these, fieldName) { target, field -> field.set(target, value) }
        }

        fun getField(these: Any?, fieldName: String?): Any? {
            var result: Any? = null
            withDeclaredField(these, fieldName) { target, field -> result = field.get(target) }
            return result
        }

        private fun getDeclaredField(aClass: Class<*>?, fieldName: String?): Field? {
            if (aClass == null || fieldName == null) { // null if superclass is object
                return null
            }

            return try {
                aClass.getDeclaredField(fieldName)
            } catch (e: NoSuchFieldException) {
                getDeclaredField(aClass.superclass, fieldName)
            }
        }

        fun parseInt(numString: String?): Int = parseInt(numString, -1)

        fun parseInt(numString: String?, defaultValue: Int): Int = if (numString == null || !isInteger(numString)) defaultValue else numString.toIntOrNull() ?: defaultValue

        fun parseLong(numString: String?): Long = parseLong(numString, -1L)

        fun parseLong(numString: String?, defaultValue: Long): Long = // As parseInt: digits alone may still be out of range (20 or more)
            if (numString == null || !isInteger(numString)) defaultValue else numString.toLongOrNull() ?: defaultValue

        fun parseFloat(numString: String?): Float = parseFloat(numString, -1f)

        fun parseFloat(numString: String?, defaultValue: Float): Float = if (numString == null || !isNumeric(numString)) defaultValue else java.lang.Float.parseFloat(numString)

        fun parseBoolean(boolString: String?): Boolean = boolString?.toBoolean() ?: false

        fun parseStr(str: String?): String? = str?.takeIf { it != "null" }

        fun parseInt(arr: Array<String>?, index: Int): Int = parseInt(arr, index, 0)

        fun parseInt(arr: Array<String>?, index: Int, defaultValue: Int): Int = arr?.getOrNull(index)?.let { parseInt(it, defaultValue) } ?: defaultValue

        fun parseLong(arr: Array<String>?, index: Int): Long = parseLong(arr, index, 0L)

        fun parseLong(arr: Array<String>?, index: Int, defaultValue: Long): Long = arr?.getOrNull(index)?.let { parseLong(it, defaultValue) } ?: defaultValue

        fun parseStr(arr: Array<String>?, index: Int): String? = parseStr(arr, index, null)

        fun parseStr(arr: Array<String>?, index: Int, defaultValue: String?): String? = parseStr(arr?.getOrNull(index)) ?: defaultValue

        fun parseBoolean(arr: Array<String>?, index: Int): Boolean = parseBoolean(arr, index, false)

        fun parseBoolean(arr: Array<String>?, index: Int, defaultValue: Boolean): Boolean = arr?.getOrNull(index)?.let(::parseBoolean) ?: defaultValue

        fun parseFloat(arr: Array<String>?, index: Int): Float = parseFloat(arr, index, 0f)

        fun parseFloat(arr: Array<String>?, index: Int, defaultValue: Float): Float = arr?.getOrNull(index)?.let { parseFloat(it, defaultValue) } ?: defaultValue

        fun parseIntList(arr: Array<String>?, index: Int): MutableList<Int> = parseList(arr, index) { parseInt(it) }

        fun parseLongList(arr: Array<String>?, index: Int): MutableList<Long> = parseList(arr, index) { parseLong(it) }

        fun parseStrList(arr: Array<String>?, index: Int): MutableList<String> = parseList(arr, index) { parseStr(it) }

        fun <T> parseList(arr: Array<String>?, index: Int, delim: String?, itemParser: (String?) -> T?): MutableList<T> = parseList(delim, parseStr(arr, index), itemParser)

        fun <T> parseList(delim: String?, data: String?, itemParser: (String?) -> T?): MutableList<T> = split(data, delim).orEmpty().mapNotNull(itemParser).toMutableList()

        fun <T> parseList(arr: Array<String>?, index: Int, itemParser: (String?) -> T?): MutableList<T> = parseList(ARRAY_DELIM, parseStr(arr, index), itemParser)

        fun <T, K> parseMap(arr: Array<String>?, index: Int, keyParser: (String?) -> T?, valueParser: (String?) -> K?): MutableMap<T, K> = parseMap(parseStr(arr, index), keyParser, valueParser)

        @Suppress("UNCHECKED_CAST")
        fun <T, K> parseMap(spec: String?, keyParser: (String?) -> T?, valueParser: (String?) -> K?): MutableMap<T, K> {
            val result = HashMap<Any?, Any?>()

            spec?.let(::splitArray)?.forEach { item ->
                split(item, PAIR_DELIM)?.takeIf { it.size == 2 }?.let { (key, value) ->
                    result[keyParser(key)] = valueParser(value)
                }
            }

            return result as MutableMap<T, K>
        }

        fun <T> parseItem(arr: Array<String>?, index: Int, parser: (String?) -> T?): T? = parseItem(arr, index, parser, null)

        fun <T> parseItem(arr: Array<String>?, index: Int, parser: (String?) -> T?, defaultValue: T?): T? {
            if (arr == null || index !in arr.indices) {
                return defaultValue
            }

            return parser(arr[index]) ?: defaultValue
        }

        fun parseArray(arr: Array<String>?, index: Int): Array<String>? = splitArray(parseStr(arr, index))

        fun splitArray(arr: String?): Array<String>? = split(arr, ARRAY_DELIM)

        fun mergeArray(vararg items: Any?): String = merge(ARRAY_DELIM, *items)

        fun <T> mergeList(list: Collection<T>?): String = merge(ARRAY_DELIM, *list.orEmpty().toTypedArray<Any?>())

        fun <T> mergeList(delim: String?, list: Collection<T>?): String = merge(delim, *list.orEmpty().toTypedArray<Any?>())

        fun <T, K> mergeMap(map: Map<T, K>?): String = mergeList(map?.entries?.map { (key, value) -> merge(PAIR_DELIM, key, value) })

        fun splitData(data: String?): Array<String>? = split(data, DATA_DELIM)

        fun mergeData(vararg items: Any?): String = merge(DATA_DELIM, *items)

        fun splitObj(obj: String?): Array<String>? = split(obj, OBJ_DELIM)

        fun mergeObj(vararg items: Any?): String = merge(OBJ_DELIM, *items)

        fun split(data: String?, delim: String?): Array<String>? = when {
            data == null -> null

            // NOTE: empty array/object represented by space
            data.isBlank() -> emptyArray()

            delim.isNullOrEmpty() -> data.map { it.toString() }.toTypedArray()

            else -> data.split(delim).dropLastWhile { it.isEmpty() }.toTypedArray()
        }

        fun merge(delim: String?, vararg params: Any?): String {
            if (params.isEmpty()) {
                return " " // NOTE: empty array/object represented by space
            }

            return params.joinToString(delim.orEmpty()) { param ->
                when (param) {
                    is Collection<*> -> mergeList(param)
                    is Map<*, *> -> mergeMap(param)
                    else -> param.toString()
                }
            }
        }

        fun openLink(context: Context?, url: String?) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                // Fix: Calling startActivity() from outside of an Activity context requires the FLAG_ACTIVITY_NEW_TASK flag
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            try {
                context?.startActivity(intent)
            } catch (e: Exception) {
                // NOP
            }
        }

        fun getResourceId(resourceName: String?, resourceType: String?, context: Context?): Int = if (resourceName == null || context == null) -1 else context.resources.getIdentifier(resourceName, resourceType, context.packageName)

        /**
         * Info: https://stackoverflow.com/questions/7896615/android-how-to-get-value-of-an-attribute-in-code
         */
        fun getThemeAttr(context: Context?, attrName: Int): Int = context?.let {
            val outValue = TypedValue()
            it.theme.resolveAttribute(attrName, outValue, true)
            outValue.resourceId
        } ?: 0

        fun range(start: Int, end: Int, step: Int): IntArray = IntArray((end - start) / step + 1) { start + it * step }

        fun range(origStart: Float, origEnd: Float, origStep: Float): FloatArray {
            val multiplexer = 1000f
            val start = (origStart * multiplexer).toInt()
            val end = (origEnd * multiplexer).toInt()
            val step = (origStep * multiplexer).toInt()
            val size = (end - start) / step + 1
            return FloatArray(size) { (start + it * step) / multiplexer }
        }

        /**
         * Creates map from string array resource. Uses '|' as delimiter.
         */
        fun getMap(context: Context?, arrayResId: Int): MutableMap<String, String> = getMap(context?.resources?.getStringArray(arrayResId), "|", LinkedHashMap())

        /**
         * Creates map from string array. Uses any string as delimiter.
         */
        fun getMap(array: Array<String>?, delim: String?, defaultMap: MutableMap<String, String>): MutableMap<String, String> {
            if (array == null || delim == null) {
                return defaultMap
            }

            for (item in array) {
                val tokenizer = StringTokenizer(item, delim)
                val key = tokenizer.nextToken()
                val value = tokenizer.nextToken()
                defaultMap[key] = value
            }
            return defaultMap
        }

        /**
         * Positive hash code generator.
         */
        fun hashCode(vararg items: Any?): Int = if (items.isEmpty()) -1 else Math.abs(items.filterNotNull().fold(0) { hash, item -> 31 * hash + item.hashCode() })

        /**
         * Positive hash code generator.
         */
        fun hashCodeAny(vararg items: Any?): Int {
            if (items.isEmpty()) {
                return -1
            }

            // Don't skip zero hash because or you'll broke Home section (id == 0)
            val item = items.firstOrNull { it != null && it.hashCode() != -1 } ?: return -1
            val hash = 31 * -1 + item.hashCode()
            return if (hash != -1) Math.abs(hash) else -1
        }

        fun decode(urlDecoded: String?): String? = urlDecoded?.let {
            try {
                URLDecoder.decode(it, Charsets.UTF_8.name())
            } catch (e: UnsupportedEncodingException) {
                it
            }
        }

        fun encode(anyString: String?): String? = anyString?.let {
            try {
                URLEncoder.encode(it, Charsets.UTF_8.name())
            } catch (e: UnsupportedEncodingException) {
                it
            }
        }

        fun isUrl(link: String?): Boolean = link != null && Patterns.WEB_URL.matcher(link).matches()

        /**
         * Predicate replacement function for devices with Android 6.0 and below.
         * @return removed items (if any) or null (if nothing removed)
         */
        @Nullable
        fun check(origin: Int, vararg values: Int): Boolean {
            val combined = values.fold(0, Int::or)
            return (origin and combined) == combined
        }

        fun abbreviate(title: String?, maxLength: Int): String? = if (title == null || maxLength <= 0 || title.length <= maxLength) title else title.take(maxLength) + "\u2026" // ...

        /**
         * Trim with respect of &nbsp; charater
         */
        fun trim(text: String?): String? = text?.replace("\u00a0", " ")?.trim() // &nbsp;

        fun getRandomIndex(size: Int): Int = if (size <= 0) size else random.nextInt(size)

        fun getRandomNumber(min: Int, max: Int): Int = random.nextInt((max - min) + 1) + min

        fun getRandomNumber(max: Int): Int = random.nextInt(max)

        fun <T> getRandomItem(items: Array<T>): T = items.random(random)

        val random: Random get() = Random.Default

        fun enableActivity(context: Context?, activityClassName: String?, enable: Boolean) {
            if (context == null || activityClassName == null) {
                return
            }

            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, activityClassName),
                if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        /**
         * https://developer.amazon.com/docs/fire-tv/implement-voiceview-accessibility-features-fire-os.html
         */
        fun describedBy(view: View?, vararg ids: Int?) {
            val target = view ?: return
            // You can set extras on a button which is described by some
            // static text elsewhere on the screen as follows.
            target.setAccessibilityDelegate(object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    val description = if (ids.isEmpty()) " " else ids.joinToString(" ") { it.toString() }
                    info.extras.putString("com.amazon.accessibility.describedBy", description)
                    info.isEnabled = host.isEnabled
                }
            })
        }

        /**
         * Trying to split while keeping the words not divided.
         */
        fun splitStringBySize(str: String?, size: Int): MutableList<String> = mutableListOf<String>().apply {
            var builder = StringBuilder()
            str?.split(' ')?.filter { it.isNotEmpty() }?.forEach { word ->
                if (builder.isNotEmpty()) {
                    builder.append(' ')
                }
                builder.append(word)
                if (builder.length > size) {
                    add(builder.toString())
                    builder = StringBuilder()
                }
            }
            if (builder.isNotEmpty()) {
                add(builder.toString())
            }
        }

        fun isJUnitTest(): Boolean = Thread.currentThread().stackTrace.any { it.className.startsWith("org.junit.") }

        fun <T> getNextValue(valueList: Array<T>?, currentValue: T?): T? {
            if (valueList.isNullOrEmpty()) {
                return null
            }

            val index = valueList.indexOf(currentValue)
            return if (index in 0 until valueList.lastIndex) valueList[index + 1] else valueList[0]
        }

        /**
         * NOTE: proper item order not guaranteed!!!<br></br>
         * Limit the maximum size of a Map by removing oldest entries when limit reached
         */
        fun <K, V> createLRUMap(maxEntries: Int): MutableMap<K, V> = object : LinkedHashMap<K, V>(maxEntries + 1, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
        }

        /**
         * Trim playlist if one exceeds max size
         */
        fun <T> createLRUList(maxEntries: Int): MutableList<T> = object : ArrayList<T>() {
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

        /**
         * Trim playlist if one exceeds max size
         */
        fun <T> createSafeLRUList(maxEntries: Int): MutableList<T> = object : CopyOnWriteArrayList<T>() {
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

        private fun normalize(word: String): String = word.lowercase(Locale.getDefault()).replace("ё", "е")

        fun ellipsize(str: String?, maxLen: Int): String? = str?.let { if (it.length <= maxLen) it else it.substring(0, maxLen - 3) + "..." }

        fun isTextRTL(text: CharSequence?): Boolean = text != null && text.take(3).any { c ->
            when (Character.getDirectionality(c)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> true
                else -> false
            }
        }

        fun invertColor(color: Int): Int = Color.rgb(255 - Color.red(color), 255 - Color.green(color), 255 - Color.blue(color))

        fun isAppInForeground(): Boolean {
            val appProcessInfo = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(appProcessInfo)
            return appProcessInfo.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }

        fun findAll(data: String?, pattern: Regex?): MutableList<String>? = if (data == null || pattern == null) null else pattern.findAll(data).map { it.value }.toMutableList().ifEmpty { null }

        @Suppress("UNCHECKED_CAST")
        fun <T> concat(first: T, vararg rest: T): Array<T> {
            val result = rest.copyOf(rest.size + 1) as Array<T>
            System.arraycopy(result, 0, result, 1, rest.size)
            result[0] = first
            return result
        }

        fun <K, V> getKey(map: Map<K, V>?, value: V?): K? = map?.entries?.firstOrNull { equals(it.value, value) }?.key

        fun <T> move(array: Array<T>?, from: Int, to: Int) {
            val items = array ?: return
            if (from < 0 || to < 0 || from == to) {
                return
            }

            val item = items[from]
            if (from < to) {
                System.arraycopy(items, from + 1, items, from, to - from)
            } else {
                System.arraycopy(items, to, items, to + 1, from - to)
            }
            items[to] = item
        }

        fun compareToIgnoreCase(name1: String?, name2: String?): Int = when {
            name1 == null -> if (name2 == null) 0 else -1

            // nulls first
            name2 == null -> 1

            else -> name1.compareTo(name2, ignoreCase = true)
        }

        fun containsIgnoreCase(collection: Collection<String>?, value: String?): Boolean = collection != null && value != null && collection.any { value.equals(it, ignoreCase = true) }
    }
}
