package com.campsite1191.cove.util

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityManager.RunningServiceInfo
import android.app.AlarmManager
import android.app.Instrumentation
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Resources
import android.database.ContentObserver
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings.Secure
import android.telephony.TelephonyManager
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.BaseInputConnection
import androidx.annotation.Nullable
import androidx.annotation.VisibleForTesting
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AiSListFilterData
import com.campsite1191.cove.config.prefs.GeneralData
import com.campsite1191.cove.config.prefs.MainUIData
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.AiSListFilterDataEntryPoint
import com.campsite1191.cove.di.BlockedChannelDataEntryPoint
import com.campsite1191.cove.di.GeneralDataEntryPoint
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.di.HiddenPrefsEntryPoint
import com.campsite1191.cove.di.MainUIDataEntryPoint
import com.campsite1191.cove.di.PlaybackEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.SplashEntryPoint
import com.campsite1191.cove.di.VideoStateServiceEntryPoint
import com.campsite1191.cove.di.ViewManagerEntryPoint
import com.campsite1191.cove.di.WebBrowserEntryPoint
import com.campsite1191.cove.manager.AppDataSourceManager
import com.campsite1191.cove.manager.MotherActivity
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem
import com.campsite1191.cove.playback.exoplayer.selector.FormatItem.VideoPreset
import com.campsite1191.cove.playback.exoplayer.selector.TrackSelectorUtil
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.playback.models.manager.PlayerManager
import com.campsite1191.cove.playback.models.service.VideoStateService
import com.campsite1191.cove.util.cronet.CronetManager
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.DeviceHelpers
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.misc.WeakHashSet
import com.campsite1191.cove.util.okhttp.OkHttpManager
import com.campsite1191.cove.util.prefs.GlobalPreferences
import com.campsite1191.cove.view.PlaybackView
import java.io.IOException
import java.util.UUID
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class Utils {
    fun interface ChainProcessor<T> {
        fun process(listener: T): Boolean
    }

    fun interface Processor<T> {
        fun process(listener: T)
    }

    companion object {
        @JvmField
        val KNOWN_PACKAGES = arrayOf(
            "com.campsite1191.cove.smarttubetv.beta",
            "com.teamsmart.videomanager.tv",
            "org.smarttube.beta",
            "org.smarttube.stable",
            "app.smarttube.fdroid"
        )

        @JvmField
        val BACKUP_PREFS = arrayOf(
            "yt_service_prefs.xml",
            "com.campsite1191.cove.util.prefs.GlobalPreferences.xml",
            "_preferences.xml" // before _ should be the app package name
        )

        @JvmField
        val BACKUP_DIRS = arrayOf(
            "app_prefs",
            "yt_service_prefs",
            "global_prefs"
        )
        private const val SUPER_PASSWD = "smarttube"
        private const val RANDOM_FAIL_REPEAT_TIMES = 10
        private const val TAG = "Utils"
        private const val GLOBAL_VOLUME_TYPE = AudioManager.STREAM_MUSIC
        private const val GLOBAL_VOLUME_SERVICE = Context.AUDIO_SERVICE

        @JvmField
        val sHandler = Handler(Looper.getMainLooper())

        @JvmField
        val SPEED_LIST_LONG = floatArrayOf(
            0.25f, 0.5f, 0.75f, 0.80f, 0.85f, 0.90f, 0.95f, 1.0f, 1.05f, 1.1f, 1.15f, 1.2f, 1.25f, 1.3f, 1.35f, 1.4f, 1.45f, 1.5f,
            1.6f, 1.75f, 1.8f, 2.0f, 2.25f, 2.5f, 2.75f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f
        )

        @JvmField
        val SPEED_LIST_EXTRA_LONG = Helpers.range(0.05f, 4f, 0.05f)

        @JvmField
        val SPEED_LIST_SHORT = floatArrayOf(
            0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f, 2.5f, 2.75f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f
        )
        private var sGlobalVolumeFixed: Boolean? = null
        private var sCurrentVolume = -1
        private val sForceFinishTheApp = Runnable { Runtime.getRuntime().exit(0) }

        const val NETWORK_ENGINE_DEFAULT = "default"
        const val NETWORK_ENGINE_OKHTTP = "okhttp"
        const val NETWORK_ENGINE_CRONET = "cronet"

        @JvmStatic
        fun openUrlInternally(context: Context, url: Uri) {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setData(url)
            intent.setPackage(context.packageName)
            // intent.setClass(context, ViewManagerEntryPoint.from(context).getActivity(SplashView.class));
            val packageManager = context.packageManager
            if (intent.resolveActivity(packageManager) != null) {
                val splashPresenter = SplashEntryPoint.from(context)
                // The removed instance(context) accessor also kept the caller's context for the presenter's dialogs
                splashPresenter.context = context
                splashPresenter.applyNewIntent(intent)
                // context.startActivity(intent);
            } else {
                // Fallback to the chooser dialog
                showMultiChooser(context, url)
            }
        }

        @JvmStatic
        fun showMultiChooser(context: Context, url: Uri) {
            val primaryIntent = Intent(Intent.ACTION_VIEW)
            val secondaryIntent = Intent(Intent.ACTION_SEND)
            primaryIntent.setData(url)
            secondaryIntent.putExtra(Intent.EXTRA_TEXT, url.toString())
            secondaryIntent.setType("text/plain")
            val chooserIntent = Intent.createChooser(primaryIntent, context.resources.getText(R.string.share_link))
            chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(secondaryIntent))
            chooserIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            try {
                context.startActivity(chooserIntent)
            } catch (e: ActivityNotFoundException) {
                Log.e(TAG, "Chooser intent not found", e)
            }
        }

        /**
         * https://youtu.be/nragduYePsQ?t=193<br></br>
         * https://www.youtube.com/watch?v=nragduYePsQ&t=193
         */
        @JvmStatic
        fun convertToFullVideoUrl(videoId: String?, posSec: Int): Uri {
            val url = String.format("https://youtu.be/%s?t=%s", videoId, posSec)
            return Uri.parse(url)
        }

        /**
         * https://www.youtube.com/embed/nragduYePsQ?start=193
         */
        @JvmStatic
        fun convertToEmbedVideoUrl(videoId: String?, posSec: Int): Uri {
            val url = String.format("https://www.youtube.com/embed/%s?start=%s", videoId, posSec)
            return Uri.parse(url)
        }

        @JvmStatic
        fun convertToFullChannelUrl(channelId: String?): Uri {
            val url = String.format("https://www.youtube.com/channel/%s", channelId)
            return Uri.parse(url)
        }

        @JvmStatic
        fun convertToPlaylistUrl(playlistId: String?): Uri {
            val url = String.format("https://www.youtube.com/playlist?list=%s", playlistId)
            return Uri.parse(url)
        }

        @JvmStatic
        fun isAppInForegroundFixed(context: Context): Boolean {
            // Skip the situation when the splash presenter still running
            return Helpers.isAppInForeground() && SplashEntryPoint.from(context).view == null
        }

        /**
         * NOTE: Below won't help with "Can not perform this action after onSaveInstanceState"
         */
        @JvmStatic
        fun checkActivity(activity: Activity?): Boolean {
            return activity != null && !activity.isDestroyed && !activity.isFinishing
        }

        /**
         * The activity of a context, also through its wrappers (e.g. a view's themed one), null if none
         */
        @Nullable
        @JvmStatic
        fun findActivity(@Nullable context: Context?): Activity? {
            var current = context

            while (current is ContextWrapper) {
                if (current is Activity) {
                    return current
                }

                current = current.baseContext
            }

            return null
        }

        private fun bindService(context: Context, serviceIntent: Intent) {
            // https://medium.com/@debuggingisfun/android-auto-stop-background-service-336e8b3ff03c
            // https://medium.com/@debuggingisfun/android-o-work-around-background-service-limitation-e697b2192bc3
            context.applicationContext.bindService(serviceIntent, object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    // NOP
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    // NOP
                }
            }, Context.BIND_AUTO_CREATE)
        }

        /**
         * Volume: 0 - 100
         */
        private fun setGlobalVolume(context: Context?, volume: Int) {
            setGlobalVolume(context, volume, 0)
        }

        /**
         * Volume: 0 - 100
         *
         * @param direction of a volume key's press: 1 up, -1 down (see #toStreamVolume). 0 for a volume given (e.g. by the phone).
         */
        private fun setGlobalVolume(context: Context?, volume: Int, direction: Int) {
            if (context != null) {
                val audioManager = context.getSystemService(GLOBAL_VOLUME_SERVICE) as? AudioManager
                if (audioManager != null) {
                    val streamMaxVolume = audioManager.getStreamMaxVolume(GLOBAL_VOLUME_TYPE)
                    val newVolume: Double
                    if (direction != 0) {
                        newVolume = toStreamVolume(streamMaxVolume, audioManager.getStreamVolume(GLOBAL_VOLUME_TYPE), direction > 0).toDouble()
                    } else {
                        val percentVolume = streamMaxVolume / 100.0 * volume
                        newVolume = if (sCurrentVolume < volume) {
                            Math.ceil(percentVolume)
                        } else {
                            Math.floor(percentVolume)
                        }
                    }
                    try {
                        audioManager.setStreamVolume(GLOBAL_VOLUME_TYPE, newVolume.toInt(), 0)
                        sCurrentVolume = volume
                    } catch (e: SecurityException) {
                        // Not allowed to change Do Not Disturb state
                        e.printStackTrace()
                    } catch (e: IllegalArgumentException) {
                        // Not allowed to change Do Not Disturb state
                        e.printStackTrace()
                    }
                }
            }
        }

        /**
         * The stream's volume after a volume key's press: 1% of its range from the volume it's at, and one of its steps at least, in the
         * key's direction. The percent one up or down, rounded to the steps by the last volume set, left the first press, and each one
         * after the direction changed, on the same step. Rounded by the stream's volume, it could go the other way on a stream of 40 to 80
         * steps: the percent getGlobalVolume starts from may be the last one set.
         */
        @VisibleForTesting
        @JvmStatic
        fun toStreamVolume(streamMaxVolume: Int, streamVolume: Int, up: Boolean): Int {
            val onePercent = streamMaxVolume / 100.0
            val newVolume = if (up) {
                Math.max(Math.ceil(streamVolume + onePercent).toInt(), streamVolume + 1)
            } else {
                Math.min(Math.floor(streamVolume - onePercent).toInt(), streamVolume - 1)
            }

            return Math.max(0, Math.min(streamMaxVolume, newVolume))
        }

        /**
         * Volume: 0 - 100
         */
        private fun getGlobalVolume(context: Context?): Int {
            if (context != null) {
                val audioManager = context.getSystemService(GLOBAL_VOLUME_SERVICE) as? AudioManager
                if (audioManager != null) {
                    val streamMaxVolume = audioManager.getStreamMaxVolume(GLOBAL_VOLUME_TYPE)
                    val streamVolume = audioManager.getStreamVolume(GLOBAL_VOLUME_TYPE)

                    val volume = Math.ceil((streamVolume / (streamMaxVolume / 100f)).toDouble()).toInt()
                    return if (Math.abs(sCurrentVolume - volume) == 1) sCurrentVolume else volume // fix small steps (1). volume should be precise.
                }
            }

            return 100
        }

        @JvmStatic
        fun initVolume(context: Context?) {
            if (sGlobalVolumeFixed != null) {
                return
            }

            if ("D2150 (Nebula-Cosmos-Max)" == Helpers.getDeviceName()) { // A projector
                sGlobalVolumeFixed = true
                return
            }

            val volume = getGlobalVolume(context)
            setGlobalVolume(context, if (volume > 50) volume - 10 else volume + 10)
            sGlobalVolumeFixed = volume == getGlobalVolume(context)
            setGlobalVolume(context, volume)
        }

        /**
         * Global volume may not be supported (see FireTV Stick)
         */
        private fun isGlobalVolumeFixed(context: Context?): Boolean {
            sGlobalVolumeFixed?.let { return it }

            initVolume(context)
            return sGlobalVolumeFixed == true
        }

        /**
         * Volume: 0 - 100
         */
        @JvmStatic
        fun getVolume(context: Context?, player: PlayerManager?): Int {
            if (context != null) {
                if (isGlobalVolumeFixed(context)) {
                    return getPlayerVolume(player)
                } else {
                    try {
                        return getGlobalVolume(context)
                    } catch (e: SecurityException) {
                        // Permission denial: writing to settings requires:android.permission.WRITE_SECURE_SETTINGS
                        return getPlayerVolume(player)
                    }
                }
            }

            return 100
        }

        private fun getPlayerVolume(player: PlayerManager?): Int {
            if (player == null) {
                return -1
            }
            return (player.getVolume() * 100).toInt()
        }

        /**
         * Volume: 0 - 100
         */
        @JvmStatic
        fun setVolume(context: Context?, player: PlayerManager?, volume: Int) {
            setVolume(context, player, volume, 0)
        }

        /**
         * Volume: 0 - 100
         *
         * @param direction of a volume key's press: 1 up, -1 down. 0 for a volume given (e.g. by the phone).
         */
        private fun setVolume(context: Context?, player: PlayerManager?, volume: Int, direction: Int) {
            Log.d(TAG, String.format("setVolume: %s", volume))

            val newVolume = if (volume < 0) 0 else volume

            if (context != null) {
                if (isGlobalVolumeFixed(context)) {
                    setPlayerVolume(context, player, newVolume)
                } else {
                    try {
                        setGlobalVolume(context, newVolume, direction)
                        showSystemVolumeUI(context)
                    } catch (e: SecurityException) {
                        // Permission denial: writing to settings requires:android.permission.WRITE_SECURE_SETTINGS
                        setPlayerVolume(context, player, newVolume)
                    }
                }
            }
        }

        @SuppressLint("StringFormatMatches")
        private fun setPlayerVolume(context: Context, player: PlayerManager?, volume: Int) {
            if (player == null) {
                return
            }
            player.setVolume(volume / 100f)
            MessageHelpers.showMessage(context, context.getString(R.string.volume, getPlayerVolume(player)))
        }

        @JvmStatic
        fun volumeUp(context: Context?, player: PlayerManager?, up: Boolean) {
            if (player != null) {
                val volume = getVolume(context, player)
                val delta = 1 // volume step

                if (up) {
                    setVolume(context, player, Math.min(volume + delta, 100), 1)
                } else {
                    setVolume(context, player, Math.max(volume - delta, 0), -1)
                }
            }
        }

        @SuppressLint("StringFormatMatches")
        @JvmStatic
        fun volumeUpPlayer(context: Context, player: PlayerManager?, up: Boolean) {
            if (player != null) {
                var volume = (player.getVolume() * 100).toInt()
                val round = 10 - volume % 10
                if (round != 10) {
                    volume += round
                }
                val delta = 10 // volume step

                val newVolume: Int

                if (up) {
                    newVolume = Math.min(volume + delta, 300)
                } else {
                    newVolume = Math.max(volume - delta, 0)
                }

                player.setVolume(newVolume / 100f)

                PlayerDataEntryPoint.from(context).setPlayerVolume(newVolume / 100f)

                // Check that volume is set.
                // Because global value may not be supported (see FireTV Stick).
                MessageHelpers.showMessage(context, context.getString(R.string.volume, (player.getVolume() * 100).toInt()))
            }
        }

        @JvmStatic
        fun showSystemVolumeUI(context: Context) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                // Show the system volume bar without changing the volume
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC, // Target the music stream
                    AudioManager.ADJUST_SAME, // No actual adjustment
                    AudioManager.FLAG_SHOW_UI // This flag displays the volume UI
                )
            }
        }

        @JvmStatic
        fun registerAudioObserver(context: Context, observer: ContentObserver) {
            context.applicationContext.contentResolver
                .registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, observer)
        }

        @JvmStatic
        fun unregisterAudioObserver(context: Context, observer: ContentObserver) {
            context.applicationContext.contentResolver.unregisterContentObserver(observer)
        }

        /**
         * [More info](https://stackoverflow.com/questions/2891337/turning-on-screen-programmatically)
         */
        @Suppress("DEPRECATION")
        @JvmStatic
        fun turnScreenOn(context: Context) {
            if (context is Activity) {
                val activity = context
                if (Build.VERSION.SDK_INT >= 27) {
                    activity.setShowWhenLocked(true)
                    activity.setTurnScreenOn(true)
                    val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    if (keyguardManager != null) {
                        keyguardManager.requestDismissKeyguard(activity, null)
                    }
                } else {
                    val window = activity.window
                    window.addFlags(
                        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                    )
                }
            }
        }

        @JvmStatic
        fun openLink(context: Context?, url: String?) {
            try {
                WebBrowserEntryPoint.from(checkNotNull(context) { "No context" }).loadUrl(url)
            } catch (e: Exception) {
                // WebView not found. Use alt method.
                openLinkExt(context, url)
            }
        }

        @JvmStatic
        fun openLinkExt(context: Context?, url: String?) {
            try {
                openLinkInTabs(context, url)
            } catch (e: Exception) {
                // Permission Denial on Android 9 (SecurityException)
                // Chrome Tabs not found (ActivityNotFoundException)
                Helpers.openLink(context, url) // revert to simple in-browser page
            }
        }

        /**
         * [Chrome custom tabs](https://developer.chrome.com/docs/android/custom-tabs/integration-guide/)
         */
        private fun openLinkInTabs(context: Context?, url: String?) {
            val builder = CustomTabsIntent.Builder()
            val customTabsIntent = builder.build()
            customTabsIntent.launchUrl(context!!, Uri.parse(url))
        }

        @JvmStatic
        fun postDelayed(callback: Runnable?, delayMs: Long) {
            if (callback == null || delayMs < 0) {
                return
            }

            sHandler.removeCallbacks(callback)
            sHandler.postDelayed(callback, delayMs)
        }

        @JvmStatic
        fun post(callback: Runnable?) {
            if (callback == null) {
                return
            }

            sHandler.removeCallbacks(callback)
            sHandler.post(callback)
        }

        @JvmStatic
        fun removeCallbacks(vararg callbacks: Runnable?) {
            for (callback in callbacks) {
                if (callback != null) {
                    sHandler.removeCallbacks(callback)
                }
            }
        }

        @JvmStatic
        fun color(string: CharSequence, color: Int, start: Int, end: Int): CharSequence {
            val spannable = SpannableString(string)
            val foregroundColorSpan = ForegroundColorSpan(color)
            spannable.setSpan(foregroundColorSpan, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            return spannable
        }

        @JvmStatic
        fun color(string: CharSequence, color: Int): CharSequence {
            val spannable = SpannableString(string)
            val foregroundColorSpan = ForegroundColorSpan(color)
            spannable.setSpan(foregroundColorSpan, 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            return spannable
        }

        /**
         * NOTE: Android 5.1: Italic cause crashes with Arabic fonts
         */
        @JvmStatic
        fun italic(string: CharSequence): CharSequence {
            if (Build.VERSION.SDK_INT <= 22) {
                return string
            }

            val spannable = SpannableString(string)
            spannable.setSpan(StyleSpan(Typeface.ITALIC), 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            return spannable
        }

        @JvmStatic
        fun bold(string: CharSequence): CharSequence {
            val spannable = SpannableString(string)
            spannable.setSpan(StyleSpan(Typeface.BOLD), 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            return spannable
        }

        @JvmStatic
        fun createSmallNewLine(): CharSequence {
            val spannable = SpannableString("\n")
            // Make this line smaller by setting a smaller font size
            spannable.setSpan(AbsoluteSizeSpan(6, true), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            return spannable
        }

        @JvmStatic
        fun icon(context: Context, resId: Int, lineHeight: Int): CharSequence {
            val spannable = SpannableString(" ")
            val drawable = ContextCompat.getDrawable(context, resId)!!
            drawable.setBounds(0, 0, lineHeight, lineHeight)
            val imageSpan = ImageSpan(drawable)
            spannable.setSpan(imageSpan, 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            return spannable
        }

        @JvmStatic
        fun icon(drawable: Drawable?): CharSequence {
            if (drawable == null) {
                return "" // not null: TextUtils.concat() writes a null as "null" (e.g. an account without an avatar)
            }

            val spannable = SpannableString(" ")
            val imageSpan = CenteredImageSpan(drawable)
            spannable.setSpan(imageSpan, 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            return spannable
        }

        @Suppress("DEPRECATION")
        @JvmStatic
        fun isServiceRunning(context: Context, serviceClass: Class<out Service>): Boolean {
            val services = getRunningServices(context) ?: return false

            for (service in services) {
                if (serviceClass.name == service.service.className) {
                    return true
                }
            }
            return false
        }

        @Suppress("DEPRECATION")
        private fun getRunningServices(context: Context): MutableList<RunningServiceInfo>? {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

            try {
                return manager?.getRunningServices(Integer.MAX_VALUE)
            } catch (e: NullPointerException) {
                // NullPointerException: Attempt to invoke interface method 'java.lang.Object android.os.Parcelable$Creator.createFromParcel(android.os.Parcel)' on a null object reference
                e.printStackTrace()
            }

            return null
        }

        @JvmStatic
        fun cancelNotification(context: Context, notificationId: Int) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(notificationId)
        }

        @JvmStatic
        fun createNotification(context: Context, iconResId: Int, title: String, activityCls: Class<out Activity>): Notification {
            return createNotification(context, iconResId, title, null, activityCls)
        }

        @Suppress("DEPRECATION")
        @JvmStatic
        fun createNotification(context: Context, iconResId: Int, title: String, content: String?, activityCls: Class<out Activity>): Notification {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val builder = NotificationCompat.Builder(context)
                .setSmallIcon(iconResId)
                .setContentTitle(title)

            if (content != null) {
                builder.setContentText(content)
            }

            var flags = PendingIntent.FLAG_UPDATE_CURRENT

            if (Build.VERSION.SDK_INT >= 23) {
                // IllegalArgumentException fix: Targeting S+ (version 31 and above) requires that one of FLAG_IMMUTABLE...
                flags = flags or PendingIntent.FLAG_IMMUTABLE
            }

            val targetIntent = Intent(context, activityCls)
            val contentIntent = PendingIntent.getActivity(context, 0, targetIntent, flags)
            builder.setContentIntent(contentIntent)

            if (Build.VERSION.SDK_INT >= 26) {
                val channelId = context.packageName
                val channel = NotificationChannel(
                    channelId,
                    title,
                    NotificationManager.IMPORTANCE_HIGH
                )
                notificationManager.createNotificationChannel(channel)
                builder.setChannelId(channelId)
            }

            return builder.build()
        }

        @JvmStatic
        fun showNotification(context: Context, notificationId: Int, notification: Notification) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(notificationId, notification)
        }

        @JvmStatic
        fun startService(context: Context, serviceCls: Class<out Service>) {
            if (isServiceRunning(context, serviceCls)) {
                return
            }

            val serviceIntent = Intent(context, serviceCls)

            // https://stackoverflow.com/questions/46445265/android-8-0-java-lang-illegalstateexception-not-allowed-to-start-service-inten
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }

        @JvmStatic
        fun stopService(context: Context, serviceCls: Class<out Service>) {
            if (!isServiceRunning(context, serviceCls)) {
                return
            }

            val serviceIntent = Intent(context, serviceCls)

            context.stopService(serviceIntent)
        }

        @JvmStatic
        fun showRepeatInfo(context: Context, modeIndex: Int) {
            when (modeIndex) {
                PlayerConstants.PLAYBACK_MODE_ALL -> MessageHelpers.showMessage(context, R.string.repeat_mode_all)
                PlayerConstants.PLAYBACK_MODE_ONE -> MessageHelpers.showMessage(context, R.string.repeat_mode_one)
                PlayerConstants.PLAYBACK_MODE_PAUSE -> MessageHelpers.showMessage(context, R.string.repeat_mode_pause)
                PlayerConstants.PLAYBACK_MODE_LIST -> MessageHelpers.showMessage(context, R.string.repeat_mode_pause_alt)
                PlayerConstants.PLAYBACK_MODE_CLOSE -> MessageHelpers.showMessage(context, R.string.repeat_mode_none)
            }
        }

        /**
         * NOTE: Doesn't work in Android 13<br></br>
         * java.lang.SecurityException: Injecting input events requires the caller (or the source of the instrumentation, if any) to have the INJECT_EVENTS permission.
         */
        @JvmStatic
        fun sendKey(key: Int) {
            if (Build.VERSION.SDK_INT < 33) {
                try {
                    val instrumentation = Instrumentation()
                    instrumentation.sendKeyDownUpSync(key)
                } catch (e: SecurityException) {
                    // Injecting to another application requires INJECT_EVENTS permission
                    e.printStackTrace()
                }
            }
        }

        /**
         * NOTE: Doesn't work in Android 13<br></br>
         * java.lang.SecurityException: Injecting input events requires the caller (or the source of the instrumentation, if any) to have the INJECT_EVENTS permission.
         */
        @JvmStatic
        fun sendKey(keyEvent: KeyEvent) {
            if (Build.VERSION.SDK_INT < 33) {
                try {
                    val instrumentation = Instrumentation()
                    instrumentation.sendKeySync(keyEvent)
                } catch (e: SecurityException) {
                    // Injecting to another application requires INJECT_EVENTS permission
                    e.printStackTrace()
                }
            }
        }

        @JvmStatic
        fun sendKey(activity: Activity, keyCode: Int) {
            val inputConnection = BaseInputConnection(activity.window.decorView.rootView, true)
            val kd = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val ku = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            inputConnection.sendKeyEvent(kd)
            inputConnection.sendKeyEvent(ku)
        }

        @JvmStatic
        fun showNotCompatibleMessage(context: Context, msgResId: Int) {
            MessageHelpers.showMessage(
                context,
                String.format(
                    "%s '%s'",
                    context.getString(R.string.not_compatible_with),
                    context.getString(msgResId)
                )
            )
        }

        @JvmStatic
        fun showPlayerControls(context: Context, show: Boolean) {
            val view: PlaybackView? = PlaybackEntryPoint.from(context).view
            if (view != null) {
                view.showOverlay(show)
            }
        }

        @JvmStatic
        fun toSec(ms: Long): Int {
            return (ms / 1_000).toInt()
        }

        @JvmStatic
        fun isFirstRun(context: Context): Boolean {
            return VideoStateServiceEntryPoint.from(context).isEmpty()
        }

        @JvmStatic
        fun isPresetSupported(preset: VideoPreset): Boolean {
            if (preset.isVP9Preset() && !DeviceHelpers.isVP9ResolutionSupported(preset.height)) {
                return false
            }

            if (preset.isAV1Preset() && !DeviceHelpers.isAV1ResolutionSupported(preset.height)) {
                return false
            }

            if (isHdrUndecodable(preset)) {
                return false
            }

            return true
        }

        /**
         * An HDR preset no hardware decoder of its codec plays in HDR (see TrackSelectorUtil#isVP9HdrDecodable)
         */
        @JvmStatic
        fun isHdrUndecodable(preset: VideoPreset): Boolean {
            if (!preset.isHdrPreset()) {
                return false
            }

            return if (preset.isAV1Preset()) !TrackSelectorUtil.isAV1HdrDecodable() else !TrackSelectorUtil.isVP9HdrDecodable()
        }

        /**
         * The SDR preset of the same codec, size and frame rate as an HDR preset no hardware decoder plays in HDR (see
         * isHdrUndecodable): the one the player plays for it, e.g. (4K) 2160p 60fps vp9 for its vp9+hdr on a Shield. Null for any other
         * format, and when the SDR one isn't supported either.
         */
        @Nullable
        @JvmStatic
        fun getSdrPreset(@Nullable format: FormatItem?): FormatItem? {
            if (format == null || !format.isPreset) {
                return null
            }

            val presets = AppDataSourceManager.instance().videoPresets
            var hdrPreset: VideoPreset? = null

            for (preset in presets) {
                if (preset.isHdrPreset() && format == preset.format) {
                    hdrPreset = preset
                    break
                }
            }

            if (hdrPreset == null || !isHdrUndecodable(hdrPreset)) {
                return null
            }

            for (preset in presets) {
                if (preset.format != null && !preset.isHdrPreset() && preset.isVP9Preset() == hdrPreset.isVP9Preset()
                    && preset.isAV1Preset() == hdrPreset.isAV1Preset() && preset.width == hdrPreset.width
                    && preset.height == hdrPreset.height && preset.format.frameRate == hdrPreset.format?.frameRate
                    && isPresetSupported(preset)
                ) {
                    return preset.format
                }
            }

            return null
        }

        /**
         * A format in HDR no hardware decoder of its codec plays in HDR (see TrackSelectorUtil#isHdrFormatDecodable), or in Dolby
         * Vision that the display doesn't support (see TrackSelectorUtil#isDolbyVisionDisplaySupported).
         */
        @JvmStatic
        fun isHdrUndecodable(mediaTrack: MediaTrack): Boolean {
            return isHdrUndecodable(GlobalPreferencesEntryPoint.context(), mediaTrack)
        }

        /**
         * As [isHdrUndecodable], with the context Media3's display check needs.
         */
        @JvmStatic
        fun isHdrUndecodable(@Nullable context: Context?, mediaTrack: MediaTrack): Boolean {
            if (mediaTrack.format != null && mediaTrack.format!!.sampleMimeType != null) {
                // Dolby Vision plays through an HEVC decoder (its base layer): without one it has no path at all, and a display that
                // doesn't support it shows the base layer's colors instead of Dolby Vision's (see MediaCodecVideoRenderer#supportsFormat)
                if (TrackSelectorUtil.isDolbyVision(mediaTrack.format)) {
                    return !TrackSelectorUtil.isHevcDecodable() || !TrackSelectorUtil.isDolbyVisionDisplaySupported(context)
                }

                if (!TrackSelectorUtil.isHdrFormat(mediaTrack.format)
                    && TrackSelectorUtil.getHdrTier(mediaTrack.format) == 0
                ) {
                    return false
                }

                return !TrackSelectorUtil.isHdrFormatDecodable(context, mediaTrack.format)
            }

            if (!TrackSelectorUtil.isHdrFormat(mediaTrack.format)
                && TrackSelectorUtil.getHdrTier(mediaTrack.format) == 0
            ) {
                return false
            }

            if (mediaTrack.isVP9Codec()) {
                return !TrackSelectorUtil.isVP9HdrDecodable()
            }

            if (mediaTrack.isAV1Codec()) {
                return !TrackSelectorUtil.isAV1HdrDecodable()
            }

            if (TrackSelectorUtil.getVideoCodecKind(mediaTrack.format) == TrackSelectorUtil.VIDEO_CODEC_HEVC) {
                return !TrackSelectorUtil.isHevcHdrDecodable()
            }

            return false
        }

        @JvmStatic
        fun isFormatSupported(mediaTrack: MediaTrack): Boolean {
            return isFormatSupported(GlobalPreferencesEntryPoint.context(), mediaTrack)
        }

        /**
         * A video format the device plays: VP9 and AV1 need a hardware decoder that supports it (Media3's decoder capabilities check,
         * with the firmware/model height quirks of DeviceHelpers as a fallback: some TV boxes misreport their capabilities), HDR needs
         * an HDR-capable decoder and display, and the decoder must handle the format's frame rate.
         */
        @JvmStatic
        fun isFormatSupported(@Nullable context: Context?, mediaTrack: MediaTrack): Boolean {
            if (mediaTrack.isVP9Codec()
                && !TrackSelectorUtil.isFormatSupportedByHardwareDecoder(context, mediaTrack.format)
                && !DeviceHelpers.isVP9ResolutionSupported(TrackSelectorUtil.getRealHeight(mediaTrack.format))
            ) {
                return false
            }

            if (mediaTrack.isAV1Codec()
                && !TrackSelectorUtil.isFormatSupportedByHardwareDecoder(context, mediaTrack.format)
                && !DeviceHelpers.isAV1ResolutionSupported(TrackSelectorUtil.getRealHeight(mediaTrack.format))
            ) {
                return false
            }

            // The video's SDR formats play instead (YouTube has them for every HDR video)
            if (isHdrUndecodable(context, mediaTrack)) {
                return false
            }

            // Its size plays, not at its frame rate: a preset above it gets the next one down, e.g. 1440p60 for a 4K60 preset, while a
            // 30 fps video still plays at 2160p30
            if (TrackSelectorUtil.isFrameRateBeyondDecoder(mediaTrack.format)) {
                return false
            }

            // There's a bug. The player hangs at the black screen.
            // opus and others audio codecs require hardware acceleration
            // if (mediaTrack instanceof AudioTrack && !mediaTrack.isMP4ACodec() && !Helpers.isVP9Supported()) {
            //    return false;
            // }

            return true
        }

        @JvmStatic
        fun isHardScreenOff(context: Context?): Boolean {
            if (context == null) {
                return false
            }

            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager

            return if (Build.VERSION.SDK_INT < 20) {
                !pm.isScreenOn
            } else {
                !pm.isInteractive
            }
        }

        /**
         * https://stackoverflow.com/questions/11288147/get-resources-from-another-apk
         */
        @Nullable
        @JvmStatic
        fun getDrawable(context: Context?, packageName: String?, drawableName: String?): Drawable? {
            if (context == null || packageName == null || drawableName == null) {
                return null
            }

            var result: Drawable? = null

            try {
                val manager = context.packageManager
                val resources = manager.getResourcesForApplication(packageName)
                var drawableResId = resources.getIdentifier(drawableName, "drawable", packageName)

                if (drawableResId == 0) {
                    drawableResId = resources.getIdentifier(drawableName, "mipmap", packageName)
                }

                result = resources.getDrawable(drawableResId)
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
            } catch (e: Resources.NotFoundException) {
                e.printStackTrace()
            }

            return result
        }

        @JvmStatic
        fun isOculusQuest(): Boolean {
            return Helpers.getDeviceName().startsWith("Oculus Quest")
        }

        /**
         * Finish the app but remain running services
         */
        @JvmStatic
        fun properlyFinishTheApp(context: Context) {
            ViewManagerEntryPoint.from(context).properlyFinishTheApp(context)
        }

        /**
         * Simply kills the app.
         */
        @JvmStatic
        fun forceFinishTheApp(context: Context) {
            persistData(context)
            postDelayed(sForceFinishTheApp, 1_000)
        }

        @JvmStatic
        fun cancelFinishTheApp(context: Context) {
            ViewManagerEntryPoint.from(context).cancelOnFinish()
            removeCallbacks(sForceFinishTheApp)
        }

        private fun startReceiver(context: Context?, receiverClassName: String) {
            // Can't use class directly! ATV module is disabled for some flavors.
            var clazz: Class<*>? = null

            try {
                clazz = Class.forName(receiverClassName)
            } catch (e: ClassNotFoundException) {
                // NOP
            }

            if (clazz != null) {
                if (context != null) {
                    Log.d(TAG, "Starting channels receiver...")
                    val intent = Intent(context, clazz)
                    try {
                        context.sendBroadcast(intent)
                    } catch (e: Exception) {
                        // NullPointerException on MX9Pro (rk3328  7.1.2)
                    }
                }
            } else {
                Log.e(TAG, "Channels receiver class not found: $receiverClassName")
            }
        }

        private fun exitToHome(context: Context) {
            val intent = Intent(Intent.ACTION_MAIN)
            intent.addCategory(Intent.CATEGORY_HOME)
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                e.printStackTrace()
            }
        }

        /**
         * More info: https://stackoverflow.com/questions/6609414/how-do-i-programmatically-restart-an-android-app
         */
        private fun triggerRebirth(context: Context, rootActivity: Class<*>) {
            val intent = Intent(context, rootActivity)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            if (context is MotherActivity) {
                context.finishReally()
            }
            Runtime.getRuntime().exit(0)
        }

        /**
         * More info: https://stackoverflow.com/questions/6609414/how-do-i-programmatically-restart-an-android-app
         */
        private fun triggerRebirth2(context: Context, rootActivity: Class<*>) {
            val mStartActivity = Intent(context, rootActivity)
            val mPendingIntentId = 123456
            var flags = PendingIntent.FLAG_CANCEL_CURRENT
            if (Build.VERSION.SDK_INT >= 23) {
                // IllegalArgumentException fix: Targeting S+ (version 31 and above) requires that one of FLAG_IMMUTABLE...
                flags = flags or PendingIntent.FLAG_IMMUTABLE
            }
            val mPendingIntent = PendingIntent.getActivity(context, mPendingIntentId, mStartActivity, flags)
            val mgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            mgr.set(AlarmManager.RTC, System.currentTimeMillis() + 100, mPendingIntent)
            System.exit(0)
        }

        @JvmStatic
        fun triggerRebirth3(context: Context, myClass: Class<*>) {
            val intent = Intent(context, myClass)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(intent)
            Runtime.getRuntime().exit(0)
        }

        @JvmStatic
        fun updateTooltip(context: Context, tooltip: String): String {
            return if (GeneralDataEntryPoint.from(context).isFirstUseTooltipEnabled()) {
                String.format("%s (%s)", tooltip, context.getString(R.string.long_press_for_options))
            } else {
                tooltip
            }
        }

        private fun createTransactionID(): String {
            return UUID.randomUUID().toString().replace("-", "").uppercase()
        }

        /**
         * https://stackoverflow.com/a/5626208/1279056<br></br>
         * https://stackoverflow.com/a/40237325/1279056
         */
        @Suppress("MissingPermission")
        @JvmStatic
        fun getUniqueId(context: Context): String {
            val savedId = HiddenPrefsEntryPoint.from(context).getUniqueId()

            if (savedId != null) {
                return savedId
            }

            var uuid: UUID? = null

            @SuppressLint("HardwareIds")
            val androidId = Secure.getString(
                context.contentResolver, Secure.ANDROID_ID
            )
            // Use the Android ID unless it's broken, in which case
            // fallback on deviceId,
            // unless it's not available, then fallback on a random
            // number which we store to a prefs file
            if ("9774d56d682e549c" != androidId) {
                uuid = UUID.nameUUIDFromBytes(
                    androidId.toByteArray(Charsets.UTF_8)
                )
            } else {
                @SuppressLint("HardwareIds")
                val deviceId = (context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).getDeviceId()
                uuid = if (deviceId != null) {
                    UUID.nameUUIDFromBytes(
                        deviceId.toByteArray(Charsets.UTF_8)
                    )
                } else {
                    UUID.randomUUID()
                }
            }

            val uniqueId = uuid?.toString() ?: createTransactionID()
            HiddenPrefsEntryPoint.from(context).setUniqueId(uniqueId)

            return uniqueId
        }

        @JvmStatic
        fun <T> chainProcess(listeners: List<T>, processor: ChainProcessor<T>): Boolean {
            var result = false

            for (listener in listeners) {
                result = processor.process(listener)

                if (result) {
                    break
                }
            }

            return result
        }

        @JvmStatic
        fun <T> process(listeners: List<T>, processor: Processor<T>) {
            for (listener in listeners) {
                processor.process(listener)
            }
        }

        @JvmStatic
        fun getFasterDataSource(): Int {
            return if (preferOkHttp()) PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP else PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET
        }

        /**
         * The id of the engine chosen in the settings (see PlayerTweaksData#getPlayerDataSource)
         */
        @JvmStatic
        fun getNetworkEngineId(playerDataSource: Int): String {
            return when (playerDataSource) {
                PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP -> NETWORK_ENGINE_OKHTTP
                PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET -> NETWORK_ENGINE_CRONET
                else -> NETWORK_ENGINE_DEFAULT
            }
        }

        /**
         * The id of the engine the player uses: the chosen one, unless it can't be (see PlayerMediaSourceFactory#buildHttpDataSourceFactory)
         */
        @JvmStatic
        fun getEffectiveNetworkEngine(context: Context): String {
            // For the video a SABR response was read out of step in: told as OkHttp, with the chosen engine in the failure's engineSelected
            if (NetworkEngineFallback.isOkHttp()) {
                return NETWORK_ENGINE_OKHTTP
            }

            val source = PlayerTweaksDataEntryPoint.from(context).playerDataSource

            if (source == PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET && CronetManager.getEngine(context) == null) {
                return NETWORK_ENGINE_DEFAULT
            }

            return getNetworkEngineId(source)
        }

        /**
         * Cronet's engine is made ahead, off the main thread, when it's the one the player will use (see
         * PlayerMediaSourceFactory#buildHttpDataSourceFactory): a video is about to be opened, and making it loads its native library, which
         * the run's first video did on the main thread while it opened (6EZTNXBF: 833 ms of a start's media source, 16-38 ms for the
         * others). Never throws.
         */
        @JvmStatic
        fun warmUpNetworkEngine(context: Context?) {
            try {
                if (context == null || NetworkEngineFallback.isOkHttp()
                    || PlayerTweaksDataEntryPoint.from(context).playerDataSource != PlayerTweaksData.PLAYER_DATA_SOURCE_CRONET
                ) {
                    return
                }

                CronetManager.warmUp(context)
            } catch (e: RuntimeException) {
                // Made when the player asks for it, as before
                Log.e(TAG, String.format("Can't make the network engine ahead: %s", e.message))
            }
        }

        private fun preferOkHttp(): Boolean {
            return Helpers.equalsAny(Build.MODEL, "SHIELD Android TV")
        }

        @JvmStatic
        fun isEnoughRam(): Boolean {
            val maxMemory = Runtime.getRuntime().maxMemory()

            return (maxMemory / (1024 * 1024)).toInt() > 350 // more than 350MB available to the app
        }

        @JvmStatic
        fun getStackTraceAsString(throwable: Throwable): String {
            val result = StringBuilder()
            result.append(throwable.message).append("\n")
            val elements = throwable.stackTrace
            if (elements.isNotEmpty()) {
                val topElement = elements[0]
                result.append(topElement.methodName)
                result.append("(").append(topElement.fileName).append(":").append(topElement.lineNumber).append(")")
            } else {
                result.append("No stack trace available")
            }

            return result.toString()
        }

        @JvmStatic
        fun getRandomIndex(currentIdx: Int, playlistSize: Int): Int {
            if (playlistSize <= 1) {
                return -1
            }

            var randomIndex = -1

            for (i in 0 until RANDOM_FAIL_REPEAT_TIMES) {
                randomIndex = Helpers.getRandomIndex(playlistSize)
                if (randomIndex != currentIdx) {
                    break
                }
            }

            return randomIndex
        }

        @JvmStatic
        fun addMyCallback(myCallbacks: MutableCollection<Runnable>?, callback: Runnable?) {
            if (myCallbacks == null || callback == null) {
                return
            }

            if (!myCallbacks.contains(callback)) {
                myCallbacks.add(callback)
            }
        }

        @JvmStatic
        fun addMyCallback(myCallbacks: WeakHashSet<Runnable>?, callback: Runnable?) {
            if (myCallbacks == null || callback == null) {
                return
            }

            if (!myCallbacks.contains(callback)) {
                myCallbacks.add(callback)
            }
        }

        @JvmStatic
        fun runMyCallbacks(myCallbacks: MutableCollection<Runnable>?) {
            if (myCallbacks == null || myCallbacks.isEmpty()) {
                return
            }

            // Copy-then-Clear approach to fix possible stackoverflow
            val callbacks = ArrayList(myCallbacks)
            myCallbacks.clear()

            for (callback in callbacks) {
                if (callback != null) {
                    callback.run()
                }
            }
        }

        @JvmStatic
        fun runMyCallbacks(myCallbacks: WeakHashSet<Runnable>?) {
            if (myCallbacks == null || myCallbacks.isEmpty()) {
                return
            }

            // Copy-then-Clear approach to fix possible stackoverflow
            val callbacks = myCallbacks.asList()
            myCallbacks.clear()

            for (callback in callbacks) {
                if (callback != null) {
                    callback.run()
                }
            }
        }

        @JvmStatic
        fun passwordMatch(original: String?, typed: String?): Boolean {
            if (original == null || (typed != null && typed.equals(SUPER_PASSWD, ignoreCase = true))) {
                return true
            }

            return original == typed
        }

        /**
         * Make link open in browser. Not working.
         */
        @JvmStatic
        fun toBrowserLink(context: Context, message: CharSequence): CharSequence {
            val builder = SpannableStringBuilder.valueOf(message)
            val spans = builder.getSpans(0, builder.length, URLSpan::class.java)

            for (span in spans) {
                builder.setSpan(
                    object : ClickableSpan() {
                        override fun onClick(widget: View) {
                            MessageHelpers.showMessage(context, "On link clicked " + span.url)
                        }
                    },
                    builder.getSpanStart(span),
                    builder.getSpanEnd(span),
                    Spanned.SPAN_INCLUSIVE_EXCLUSIVE
                )
                builder.removeSpan(span)
            }

            return builder
        }

        @JvmStatic
        fun isSharedDirRestricted(context: Context): Boolean {
            // Android 11+: only backup through the file manager (no shared dir)
            return AppInfoHelpers.getRealSdkVersion(context) > 29
        }

        @JvmStatic
        fun testUrl(url: String, onSuccess: Runnable?) {
            if (onSuccess == null) {
                return
            }

            val okHttpClient: OkHttpClient = OkHttpManager.instance().client
            val request = Request.Builder().url(url).head().build()
            okHttpClient.newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    // NOP
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        if (response.isSuccessful) {
                            post(onSuccess)
                        }
                    }
                }
            })
        }

        private fun persistData(context: Context) {
            VideoStateServiceEntryPoint.from(context).persistNow()
            PlayerDataEntryPoint.from(context).persistNow()
            PlayerTweaksDataEntryPoint.from(context).persistNow()
            MainUIDataEntryPoint.from(context).persistNow()
            GeneralDataEntryPoint.from(context).persistNow()
            val mediaServiceData = MediaServiceData.instance()
            mediaServiceData.persistNow()
            BlockedChannelDataEntryPoint.from(context).persistNow()
            AiSListFilterDataEntryPoint.from(context).persistNow()
        }
    }
}
