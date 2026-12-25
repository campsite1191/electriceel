package com.campsite1191.cove.ui.main

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.imageLoader
import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.browse.ui.keywords.KeywordWordsActivity
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.BrowseEntryPoint
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.di.ShownVideoFilterEntryPoint
import com.campsite1191.cove.di.WatchLaterEntryPoint
import com.campsite1191.cove.media.googlecommon.common.js.WebViewJsHost
import com.campsite1191.cove.model.BrowseSection
import com.campsite1191.cove.playback.exoplayer.PlayerMediaSourceFactory
import com.campsite1191.cove.playback.models.manager.PlayerConstants
import com.campsite1191.cove.ui.modern.browse.BrowseActivity
import com.campsite1191.cove.ui.modern.channel.ChannelActivity
import com.campsite1191.cove.ui.modern.channel.ChannelUploadsActivity
import com.campsite1191.cove.ui.modern.dialogs.DialogActivity
import com.campsite1191.cove.ui.modern.dialogs.ModernDialogLook
import com.campsite1191.cove.ui.modern.playback.ModernPlaybackActivity
import com.campsite1191.cove.ui.modern.search.SearchActivity
import com.campsite1191.cove.ui.modern.settings.SettingsCardsActivity
import com.campsite1191.cove.ui.modern.signin.SignInActivity
import com.campsite1191.cove.ui.webbrowser.WebBrowserActivity
import com.campsite1191.cove.util.ImageRefresh
import com.campsite1191.cove.util.SimpleEditDialog
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.helpers.MessageHelpers
import com.campsite1191.cove.util.proxy.ProxySettings
import com.campsite1191.cove.view.AppDialogView
import com.campsite1191.cove.view.BrowseView
import com.campsite1191.cove.view.ChannelUploadsView
import com.campsite1191.cove.view.ChannelView
import com.campsite1191.cove.view.KeywordWordsView
import com.campsite1191.cove.view.PlaybackView
import com.campsite1191.cove.view.SearchView
import com.campsite1191.cove.view.SettingsCardsView
import com.campsite1191.cove.view.SignInView
import com.campsite1191.cove.view.ViewManager
import com.campsite1191.cove.view.WebBrowserView
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import okhttp3.OkHttp

@HiltAndroidApp
class MainApplication :
    Application(),
    SingletonImageLoader.Factory {
    @JvmField @Inject var viewManagerBacking: ViewManager? = null
    private val viewManager: ViewManager get() = requireNotNull(viewManagerBacking)

    override fun onCreate() {
        super.onCreate()

        // The startup provider that gives OkHttp its context doesn't run under Robolectric, where cookies are read without it
        OkHttp.initialize(this)
        // The proxy the settings have, for the OkHttp stack, the WebViews and the player: applied now, and at each change
        ProxySettings.init(this)
        // The WebView-backed JS runtime of the player data and challenge solvers gives its app context to the hidden WebView
        WebViewJsHost.init(this)

        setupGlobalExceptionHandler()
        // The versions of the images that changed, read off the main thread before a card needs them (see ImageRefresh)
        ImageRefresh.init(this)
        // The app's own dialogs take the look of the app: the shared code has no UI of its own
        SimpleEditDialog.lookProvider = SimpleEditDialog.LookProvider(ModernDialogLook::ofScheme)
        setupViewManager()

        // A change of what the filters hide or mark shows at once on the cards of every screen (see ShownVideoFilter)
        val shownVideoFilter = ShownVideoFilterEntryPoint.from(this)
        shownVideoFilter.updateApplier(VideoGroupObjectAdapter::refilterAll)
        // A change of Watch later too
        WatchLaterEntryPoint.from(this).updateOnChanged { shownVideoFilter.apply() }
        // A live stream with only a SABR URL is asked its head over it, before the player exists (e.g. a prefetch)
        PlayerMediaSourceFactory.installSabrLiveHead()
    }

    /**
     * The images are temporary: no disk cache, the memory one only (see ImageRefresh).
     */
    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .diskCache(null as DiskCache?)
        .build()

    /**
     * Hidden, the UI's images only make the process a bigger target for the low memory killer: it kills one with a foreground service
     * running too. The images shown stay: Coil keeps the ones in use, and by itself only
     * halves its cache for a hidden UI. The TV poToken's WebView isn't kept past its token (see TvPoTokenProvider#closeMinted).
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)

        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            imageLoader.memoryCache?.clear()
        }
    }

    /**
     * Each view with its activity. The modern look is the app's only one.
     */
    private fun setupViewManager() {
        viewManager.unregisterAll()
        viewManager.updateRoot(BrowseActivity::class.java)

        viewManager.register(BrowseView::class.java, BrowseActivity::class.java, null) // no parent, because it's root activity
        viewManager.register(PlaybackView::class.java, ModernPlaybackActivity::class.java, BrowseActivity::class.java)
        viewManager.register(AppDialogView::class.java, DialogActivity::class.java, BrowseActivity::class.java)
        viewManager.register(SearchView::class.java, SearchActivity::class.java, BrowseActivity::class.java)
        viewManager.register(SignInView::class.java, SignInActivity::class.java, BrowseActivity::class.java)
        viewManager.register(ChannelView::class.java, ChannelActivity::class.java, BrowseActivity::class.java)
        viewManager.register(ChannelUploadsView::class.java, ChannelUploadsActivity::class.java, BrowseActivity::class.java)
        viewManager.register(WebBrowserView::class.java, WebBrowserActivity::class.java, BrowseActivity::class.java)
        viewManager.register(KeywordWordsView::class.java, KeywordWordsActivity::class.java, BrowseActivity::class.java)
        viewManager.register(SettingsCardsView::class.java, SettingsCardsActivity::class.java, BrowseActivity::class.java)
    }

    private fun setupGlobalExceptionHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler() ?: return

        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            if (shouldIgnore(e)) {
                MessageHelpers.showLongMessage(this, e.message)
                return@setDefaultUncaughtExceptionHandler
            }

            applyCrashFixes(e)
            // e = wrapWithAdditionalInfo(e);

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
            "KatnissVoiceInteractionService",
            "ListenableFuture",
            "Missing android.support.FILE_PROVIDER_PATHS meta-data",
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
            val view = viewManager.topView
            var section: BrowseSection? = null

            if (view == BrowseView::class.java) {
                section = BrowseEntryPoint.from(applicationContext).currentSection
            }

            e = RuntimeException("A crash in the view " + (view?.simpleName ?: "null") + ", section id " + (section?.id ?: "-1"), e)
        }
        return e
    }

    private fun applyCrashFixes(e: Throwable) {
        if (e is OutOfMemoryError || e.cause is OutOfMemoryError) {
            val view = viewManager.topView
            if (view == PlaybackView::class.java) {
                val tweaksData = PlayerTweaksDataEntryPoint.from(applicationContext)
                val playerData = PlayerDataEntryPoint.from(applicationContext)
                val playerDataSource = tweaksData.playerDataSource
                val videoBufferType = playerData.videoBufferType
                if (playerDataSource == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                    tweaksData.playerDataSource = PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT
                    tweaksData.persistNow()
                } else if (videoBufferType == PlayerConstants.BUFFER_HIGH || videoBufferType == PlayerConstants.BUFFER_HIGHEST) {
                    playerData.updateVideoBufferType(PlayerConstants.BUFFER_MEDIUM)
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
            // System.setProperty("java.net.preferIPv6Addresses", "true");
            // Another IPv6 fix (no effect)
            // https://stackoverflow.com/questions/1920623/sometimes-httpurlconnection-getinputstream-executes-too-slowly
            // System.setProperty("java.net.preferIPv4Stack" , "true");
        }
    }
}
