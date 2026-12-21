package com.campsite1191.cove.ui.main

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import dagger.hilt.android.HiltAndroidApp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import com.bumptech.glide.Glide
import com.campsite1191.cove.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers
import com.campsite1191.cove.sharedutils.rx.RxHelper
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.BrowseSection
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.BrowsePresenter
import com.campsite1191.cove.smartyoutubetv2.common.app.views.AppDialogView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.BrowseView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelUploadsView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ChannelView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.KeywordWordsView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.PlaybackView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SearchView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SettingsCardsView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SignInView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.SplashView
import com.campsite1191.cove.smartyoutubetv2.common.app.views.ViewManager
import com.campsite1191.cove.smartyoutubetv2.common.app.views.WebBrowserView
import com.campsite1191.cove.smartyoutubetv2.common.exoplayer.PlayerMediaSourceFactory
import com.campsite1191.cove.smartyoutubetv2.common.misc.ShownVideoFilter
import com.campsite1191.cove.smartyoutubetv2.common.misc.WatchLaterManager
import com.campsite1191.cove.smartyoutubetv2.common.prefs.NetworkData
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerData
import com.campsite1191.cove.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.campsite1191.cove.smartyoutubetv2.common.utils.ImageRefresh
import com.campsite1191.cove.smartyoutubetv2.common.utils.SimpleEditDialog
import com.campsite1191.cove.ui.keywords.KeywordWordsActivity
import com.campsite1191.cove.ui.modern.browse.ModernBrowseActivity
import com.campsite1191.cove.ui.modern.channel.ModernChannelActivity
import com.campsite1191.cove.ui.modern.channel.ModernChannelUploadsActivity
import com.campsite1191.cove.ui.modern.dialogs.ModernDialogActivity
import com.campsite1191.cove.ui.modern.dialogs.ModernDialogLook
import com.campsite1191.cove.ui.modern.playback.ModernPlaybackActivity
import com.campsite1191.cove.ui.modern.search.ModernSearchActivity
import com.campsite1191.cove.ui.modern.settings.ModernSettingsCardsActivity
import com.campsite1191.cove.ui.modern.signin.ModernSignInActivity
import com.campsite1191.cove.ui.webbrowser.WebBrowserActivity
import org.conscrypt.Conscrypt
import java.security.Provider
import java.security.Security

@HiltAndroidApp
class MainApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()

        // ByeByeDPI fix
        // https://android-review.googlesource.com/c/platform/external/conscrypt/+/89408/
        // NOTE: Android 10+ (API 29+) uses system Conscrypt TLS; custom Security providers are unnecessary
        // NOTE: May cause 'Unexpected playback error null'
        //if (Build.VERSION.SDK_INT < 29 && Conscrypt.isAvailable()) {
        //    Security.insertProviderAt(Conscrypt.newProvider(), 1);
        //}

        // Important: Initialize the native Conscrypt provider BEFORE reading any configs/SharedPreferences.
        // Otherwise, early disk I/O shifts the ClassLoader on some Android TV devices, causing silent JNI linking errors.
        var conscryptProvider: Provider? = null
        try {
            conscryptProvider = Conscrypt.newProvider()
        } catch (e: Throwable) {
            // UnsatisfiedLinkError
        }

        if (conscryptProvider != null && NetworkData.instance(this).isConscryptEnabled()) {
            try {
                Security.insertProviderAt(conscryptProvider, 1)
            } catch (e: Throwable) {
                // UnsatisfiedLinkError
            }
        }

        setupGlobalExceptionHandler()
        // Here, not in Splash: a process Android brings back straight into a screen (e.g. Browse after a kill) never runs Splash, and an
        // undeliverable error it would swallow (a cancelled request's IOException) crashed it (53M2PA8E)
        RxHelper.setupGlobalErrorHandler()
        // The versions of the images that changed, read off the main thread before a card needs them (see ImageRefresh)
        ImageRefresh.init(this)
        // The app's own dialogs take the look of the app: the shared code has no UI of its own
        SimpleEditDialog.setLookProvider(ModernDialogLook::ofScheme)
        setupViewManager()

        // A change of what the filters hide or mark shows at once on the cards of every screen (see ShownVideoFilter)
        ShownVideoFilter.setApplier(VideoGroupObjectAdapter::refilterAll)
        // A change of Watch later too
        WatchLaterManager.setOnChanged { ShownVideoFilter.apply(this) }
        // A live stream with only a SABR URL is asked its head over it, before the player exists (e.g. a prefetch)
        PlayerMediaSourceFactory.installSabrLiveHead()
    }

    /**
     * The images are temporary, as for Glide (see GlideCachingModule): no disk cache, the memory one only.
     */
    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context)
            .diskCache(null as DiskCache?)
            .build()
    }

    /**
     * Hidden, the UI's images only make the process a bigger target for the low memory killer: it kills one with a foreground service
     * running too. The images shown stay: Glide keeps the ones in use, and by itself only
     * halves its cache for a hidden UI. The TV poToken's WebView isn't kept past its token (see TvPoTokenProvider#closeMinted).
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)

        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            Glide.get(this).clearMemory()
        }
    }

    /**
     * Each view with its activity. The modern look is the app's only one.
     */
    private fun setupViewManager() {
        val viewManager = ViewManager.instance(this)
        viewManager.unregisterAll()
        viewManager.setRoot(ModernBrowseActivity::class.java)

        viewManager.register(SplashView::class.java, SplashActivity::class.java, null) // no parent, because it's root activity
        viewManager.register(BrowseView::class.java, ModernBrowseActivity::class.java, null) // no parent, because it's root activity
        viewManager.register(PlaybackView::class.java, ModernPlaybackActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(AppDialogView::class.java, ModernDialogActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(SearchView::class.java, ModernSearchActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(SignInView::class.java, ModernSignInActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(ChannelView::class.java, ModernChannelActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(ChannelUploadsView::class.java, ModernChannelUploadsActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(WebBrowserView::class.java, WebBrowserActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(KeywordWordsView::class.java, KeywordWordsActivity::class.java, ModernBrowseActivity::class.java)
        viewManager.register(SettingsCardsView::class.java, ModernSettingsCardsActivity::class.java, ModernBrowseActivity::class.java)
    }

    private fun setupGlobalExceptionHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler() ?: return

        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (shouldIgnore(e)) {
                MessageHelpers.showLongMessage(this, e.message)
                return@setDefaultUncaughtExceptionHandler
            }

            applyCrashFixes(e)
            //e = wrapWithAdditionalInfo(e);

            defaultHandler.uncaughtException(t, e)
        }
    }

    private fun shouldIgnore(e: Throwable): Boolean {
        // IllegalStateException: Not allowed to start service Intent { act=android.service.voice.VoiceInteractionService
        // cmp=com.google.android.katniss/.search.serviceapi.KatnissVoiceInteractionService (has extras) }:
        // app is in background uid UidRecord{40e7240 u0a19 CEM idle change:cached procs:1 seq(0,0,0)}

        // java.lang.NoSuchMethodError: No interface method addListener(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)V
        // in class Lcom/google/common/util/concurrent/ListenableFuture; or its super classes
        // (declaration of 'com.google.common.util.concurrent.ListenableFuture' appears in /system/framework/libsetting.jar)

        // org.chromium.base.JniAndroid$UncaughtExceptionException
        // 1) Caused by java.lang.InterruptedException
        // 2) Caused by java.lang.SecurityException: The calling process has already registered an InputDevicesChangedListener.

        // IllegalArgumentException: Missing android.support.FILE_PROVIDER_PATHS meta-data (Shield Android TV 95%, MiTV-AFKR0 5%)

        // RuntimeException: Error receiving broadcast Intent { act=android.hardware.usb.action.USB_DEVICE_ATTACHED flg=0x10 }
        // Caused by NullPointerException: Attempt to invoke virtual method 'int android.hardware.usb.UsbDevice.getInterfaceCount()' on a null object reference

        return Helpers.containsAny(
            e.message,
            "KatnissVoiceInteractionService", "ListenableFuture", "Missing android.support.FILE_PROVIDER_PATHS meta-data",
            "Error receiving broadcast Intent { act=android.hardware.usb.action.USB_DEVICE_ATTACHED flg=0x10 }"
        ) || e.javaClass.name.startsWith("org.chromium")
    }

    private fun wrapWithAdditionalInfo(original: Throwable): Throwable {
        var e = original
        if (Helpers.equalsAny(
                e.message,
                "parameter must be a descendant of this view",
                "Attempt to invoke virtual method 'android.view.ViewGroup\$LayoutParams android.view.View.getLayoutParams()' on a null object reference"
            )
        ) {
            val view = ViewManager.instance(applicationContext).topView
            var section: BrowseSection? = null

            if (view == BrowseView::class.java) {
                section = BrowsePresenter.instance(applicationContext).currentSection
            }

            e = RuntimeException("A crash in the view " + (view?.simpleName ?: "null") + ", section id " + (section?.id ?: "-1"), e)
        }
        return e
    }

    private fun applyCrashFixes(e: Throwable) {
        if (e is OutOfMemoryError || e.cause is OutOfMemoryError) {
            val view = ViewManager.instance(applicationContext).topView
            if (view == PlaybackView::class.java) {
                val tweaksData = PlayerTweaksData.instance(applicationContext)
                val playerData = PlayerData.instance(applicationContext)
                val playerDataSource = tweaksData.playerDataSource
                val videoBufferType = playerData.videoBufferType
                if (playerDataSource == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                    tweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT)
                    tweaksData.persistNow()
                } else if (videoBufferType == PlayerConstants.BUFFER_HIGH || videoBufferType == PlayerConstants.BUFFER_HIGHEST) {
                    playerData.setVideoBufferType(PlayerConstants.BUFFER_MEDIUM)
                    playerData.persistNow()
                }
            }
        }
    }

    companion object {
        init {
            // fix YouTube bandwidth throttling (best - false)???
            // false is better for streams (less buffering)
            System.setProperty("http.keepAlive", "false")
            // fix ipv6 infinite video buffering???
            // Better to remove this fix at all. Users complain about infinite loading.
            //System.setProperty("java.net.preferIPv6Addresses", "true");
            // Another IPv6 fix (no effect)
            // https://stackoverflow.com/questions/1920623/sometimes-httpurlconnection-getinputstream-executes-too-slowly
            //System.setProperty("java.net.preferIPv4Stack" , "true");
        }
    }
}
