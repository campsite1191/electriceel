package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.content.Context;
import android.os.Build.VERSION;

import androidx.annotation.NonNull;
import androidx.multidex.MultiDexApplication;

import coil3.ImageLoader;
import coil3.SingletonImageLoader;
import coil3.disk.DiskCache;
import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelUploadsView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.common.app.views.KeywordWordsView;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SearchView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SettingsCardsView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.app.views.WebBrowserView;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.AppExits;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.AudioOutputProbe;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.AudioTracksSinceBoot;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.DataApiCallLog;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.HostRecency;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.LastState;
import com.liskovsoft.smartyoutubetv2.common.diagnostics.MediaNetworks;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.PlayerMediaSourceFactory;
import com.liskovsoft.smartyoutubetv2.common.misc.ShownVideoFilter;
import com.liskovsoft.smartyoutubetv2.common.misc.WatchLaterManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.NetworkData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.keywords.KeywordWordsActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernBrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.channel.ModernChannelActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.channel.ModernChannelUploadsActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogLook;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback.ModernPlaybackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernSearchActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings.ModernSettingsCardsActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.signin.ModernSignInActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.webbrowser.WebBrowserActivity;

import org.conscrypt.Conscrypt;

import java.lang.Thread.UncaughtExceptionHandler;
import java.security.Provider;
import java.security.Security;

public class MainApplication extends MultiDexApplication implements SingletonImageLoader.Factory {
    static {
        // fix YouTube bandwidth throttling (best - false)???
        // false is better for streams (less buffering)
        System.setProperty("http.keepAlive", "false");
        // fix ipv6 infinite video buffering???
        // Better to remove this fix at all. Users complain about infinite loading.
        //System.setProperty("java.net.preferIPv6Addresses", "true");
        // Another IPv6 fix (no effect)
        // https://stackoverflow.com/questions/1920623/sometimes-httpurlconnection-getinputstream-executes-too-slowly
        //System.setProperty("java.net.preferIPv4Stack" , "true");
    }

    @Override
    public void onCreate() {
        super.onCreate();

        // ByeByeDPI fix
        // https://android-review.googlesource.com/c/platform/external/conscrypt/+/89408/
        // NOTE: Android 10+ (API 29+) uses system Conscrypt TLS; custom Security providers are unnecessary
        // NOTE: May cause 'Unexpected playback error null'
        //if (Build.VERSION.SDK_INT < 29 && Conscrypt.isAvailable()) {
        //    Security.insertProviderAt(Conscrypt.newProvider(), 1);
        //}

        // Important: Initialize the native Conscrypt provider BEFORE reading any configs/SharedPreferences.
        // Otherwise, early disk I/O shifts the ClassLoader on some Android TV devices, causing silent JNI linking errors.
        Provider conscryptProvider = null;
        try {
            conscryptProvider = Conscrypt.newProvider();
        } catch (Throwable e) {
            // UnsatisfiedLinkError
        }

        if (conscryptProvider != null && NetworkData.instance(this).isConscryptEnabled()) {
            try {
                Security.insertProviderAt(conscryptProvider, 1);
            } catch (Throwable e) {
                // UnsatisfiedLinkError
            }
        }

        setupGlobalExceptionHandler();
        // Here, not in Splash: a process Android brings back straight into a screen (e.g. Browse after a kill) never runs Splash, and an
        // undeliverable error it would swallow (a cancelled request's IOException) crashed it (53M2PA8E)
        RxHelper.setupGlobalErrorHandler();
        // A process killed before it showed anything (e.g. started for a job) says so on the next start (see AppExits)
        LastState.onProcessStart(this);
        // When the TV or the receiver last came or went, for a refused AudioTrack (see ErrorFixerController)
        AudioOutputProbe.init(this);
        // The players' AudioTracks counted since the device booted, for a refused one (see DeviceCapabilities#buildState)
        AudioTracksSinceBoot.init(this);
        // When each server's name was looked up before, told on a slow lookup (see Connections)
        HostRecency.init(this);
        // When each media network last failed or redirected, told on a start's rows; its failures skipped by a new process too
        MediaNetworks.init(this);
        // Each YouTube Data API request made with the user's own key, kept for Submit data: Home's lookups come before any video
        DataApiCallLog.init(this);
        // The versions of the images that changed, read off the main thread before a card needs them (see ImageRefresh)
        ImageRefresh.init(this);
        // The app's own dialogs take the look of the app: the shared code has no UI of its own
        SimpleEditDialog.setLookProvider(ModernDialogLook::ofScheme);
        setupViewManager();

        // A change of what the filters hide or mark shows at once on the cards of every screen (see ShownVideoFilter)
        ShownVideoFilter.setApplier(VideoGroupObjectAdapter::refilterAll);
        // A change of Watch later too
        WatchLaterManager.setOnChanged(changes -> ShownVideoFilter.apply(this));
        // A live stream with only a SABR URL is asked its head over it, before the player exists (e.g. a prefetch)
        PlayerMediaSourceFactory.installSabrLiveHead();
    }

    /**
     * The images are temporary, as for Glide (see GlideCachingModule): no disk cache, the memory one only.
     */
    @Override
    public ImageLoader newImageLoader(Context context) {
        return new ImageLoader.Builder(context)
                .diskCache((DiskCache) null)
                .build();
    }

    /**
     * Hidden, the UI's images only make the process a bigger target for the low memory killer: it kills one with a foreground service
     * running too (e.g. the remote control's, see AppExits). The images shown stay: Glide keeps the ones in use, and by itself only
     * halves its cache for a hidden UI. The TV poToken's WebView isn't kept past its token (see TvPoTokenProvider#closeMinted).
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);

        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            Glide.get(this).clearMemory();
        }
    }

    /**
     * Each view with its activity. The modern look is the app's only one.
     */
    private void setupViewManager() {
        ViewManager viewManager = ViewManager.instance(this);
        viewManager.unregisterAll();
        viewManager.setRoot(ModernBrowseActivity.class);

        viewManager.register(SplashView.class, SplashActivity.class, null); // no parent, because it's root activity
        viewManager.register(BrowseView.class, ModernBrowseActivity.class, null); // no parent, because it's root activity
        viewManager.register(PlaybackView.class, ModernPlaybackActivity.class, ModernBrowseActivity.class);
        viewManager.register(AppDialogView.class, ModernDialogActivity.class, ModernBrowseActivity.class);
        viewManager.register(SearchView.class, ModernSearchActivity.class, ModernBrowseActivity.class);
        viewManager.register(SignInView.class, ModernSignInActivity.class, ModernBrowseActivity.class);
        viewManager.register(ChannelView.class, ModernChannelActivity.class, ModernBrowseActivity.class);
        viewManager.register(ChannelUploadsView.class, ModernChannelUploadsActivity.class, ModernBrowseActivity.class);
        viewManager.register(WebBrowserView.class, WebBrowserActivity.class, ModernBrowseActivity.class);
        viewManager.register(KeywordWordsView.class, KeywordWordsActivity.class, ModernBrowseActivity.class);
        viewManager.register(SettingsCardsView.class, ModernSettingsCardsActivity.class, ModernBrowseActivity.class);
    }

    private void setupGlobalExceptionHandler() {
        UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();

        if (defaultHandler == null) {
            return;
        }

        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            if (shouldIgnore(e)) {
                MessageHelpers.showLongMessage(this, e.getMessage());
                return;
            }

            // To the player failure log, before the app dies (see Settings → Debugging)
            AppExits.recordCrash(this, t, e);
            applyCrashFixes(e);
            //e = wrapWithAdditionalInfo(e);

            defaultHandler.uncaughtException(t, e);
        });
    }

    private boolean shouldIgnore(Throwable e) {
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

        return Helpers.containsAny(e.getMessage(),
                "KatnissVoiceInteractionService", "ListenableFuture", "Missing android.support.FILE_PROVIDER_PATHS meta-data",
                "Error receiving broadcast Intent { act=android.hardware.usb.action.USB_DEVICE_ATTACHED flg=0x10 }")
                || e.getClass().getName().startsWith("org.chromium");
    }

    private Throwable wrapWithAdditionalInfo(Throwable e) {
        if (Helpers.equalsAny(e.getMessage(),
                "parameter must be a descendant of this view",
                "Attempt to invoke virtual method 'android.view.ViewGroup$LayoutParams android.view.View.getLayoutParams()' on a null object reference")) {
            Class<?> view = ViewManager.instance(getApplicationContext()).getTopView();
            BrowseSection section = null;

            if (view == BrowseView.class) {
                section = BrowsePresenter.instance(getApplicationContext()).getCurrentSection();
            }

            e = new RuntimeException("A crash in the view " + view.getSimpleName() + ", section id " + (section != null ? section.getId() : "-1"), e);
        }
        return e;
    }

    private void applyCrashFixes(Throwable e) {
        if (e instanceof OutOfMemoryError || e.getCause() instanceof OutOfMemoryError) {
            Class<?> view = ViewManager.instance(getApplicationContext()).getTopView();
            if (view == PlaybackView.class) {
                PlayerTweaksData tweaksData = PlayerTweaksData.instance(getApplicationContext());
                PlayerData playerData = PlayerData.instance(getApplicationContext());
                int playerDataSource = tweaksData.getPlayerDataSource();
                int videoBufferType = playerData.getVideoBufferType();
                if (playerDataSource == PlayerTweaksData.PLAYER_DATA_SOURCE_OKHTTP) {
                    tweaksData.setPlayerDataSource(PlayerTweaksData.PLAYER_DATA_SOURCE_DEFAULT);
                    tweaksData.persistNow();
                } else if (videoBufferType == PlayerData.BUFFER_HIGH || videoBufferType == PlayerData.BUFFER_HIGHEST) {
                    playerData.setVideoBufferType(PlayerData.BUFFER_MEDIUM);
                    playerData.persistNow();
                }
            }
        }
    }
}
