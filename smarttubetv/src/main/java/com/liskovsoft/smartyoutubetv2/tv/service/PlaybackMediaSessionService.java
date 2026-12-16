package com.liskovsoft.smartyoutubetv2.tv.service;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.media3.common.Player;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionResult;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.ListenableFuture;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.List;

/**
 * The player's media session, held by a service instead of the playback fragment: system media
 * controls, Bluetooth/CEC controllers and the media notification connect to the service's session
 * even while the fragment is stopped, and the service promotes itself to a foreground media
 * playback service while playing (see MediaSessionService). The fragment owns the player and the
 * callback (its queue, its dialogs): it tells them here when its player is (re)made, and the
 * session is kept across engine restarts, its player swapped.
 */
public class PlaybackMediaSessionService extends MediaSessionService {
    public static final String ACTION_NEXT = "com.liskovsoft.smartyoutubetv2.tv.ACTION_NEXT";
    public static final String ACTION_PREVIOUS = "com.liskovsoft.smartyoutubetv2.tv.ACTION_PREVIOUS";
    public static final SessionCommand COMMAND_NEXT = new SessionCommand(ACTION_NEXT, new Bundle());
    public static final SessionCommand COMMAND_PREVIOUS = new SessionCommand(ACTION_PREVIOUS, new Bundle());

    private static PlaybackMediaSessionService sInstance;
    private static MediaSession.Callback sPendingCallback;
    private static Player sPendingPlayer;

    @Nullable
    private MediaSession mSession;
    @Nullable
    private MediaSession.Callback mCallback;

    private final MediaSession.Callback mForwardingCallback = new MediaSession.Callback() {
        @Override
        public int onPlayerCommandRequest(MediaSession session, MediaSession.ControllerInfo controller, int command) {
            MediaSession.Callback callback = mCallback;

            return callback != null ? callback.onPlayerCommandRequest(session, controller, command) : command;
        }

        @Override
        public boolean onMediaButtonEvent(MediaSession session, MediaSession.ControllerInfo controller,
                                          android.content.Intent mediaButtonIntent) {
            MediaSession.Callback callback = mCallback;

            return callback != null && callback.onMediaButtonEvent(session, controller, mediaButtonIntent);
        }

        @Override
        public ListenableFuture<SessionResult> onCustomCommand(MediaSession session, MediaSession.ControllerInfo controller,
                                                               SessionCommand command, Bundle args) {
            MediaSession.Callback callback = mCallback;

            return callback != null ? callback.onCustomCommand(session, controller, command, args)
                    : MediaSession.Callback.super.onCustomCommand(session, controller, command, args);
        }

        @Override
        public MediaSession.ConnectionResult onConnect(MediaSession session, MediaSession.ControllerInfo controller) {
            MediaSession.Callback callback = mCallback;

            return callback != null ? callback.onConnect(session, controller)
                    : MediaSession.Callback.super.onConnect(session, controller);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;

        synchronized (PlaybackMediaSessionService.class) {
            mCallback = sPendingCallback;

            if (sPendingPlayer != null) {
                setPlayerInternal(sPendingPlayer);
                sPendingPlayer = null;
            }
        }
    }

    @Override
    public void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }

        super.onDestroy();
    }

    @Nullable
    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mSession;
    }

    @Nullable
    public static synchronized MediaSession getSessionInstance() {
        return sInstance != null ? sInstance.mSession : null;
    }

    public static synchronized void setCallback(MediaSession.Callback callback) {
        if (sInstance != null) {
            sInstance.mCallback = callback;
        } else {
            sPendingCallback = callback;
        }
    }

    public static synchronized void clearCallback(MediaSession.Callback callback) {
        if (sPendingCallback == callback) {
            sPendingCallback = null;
        }

        if (sInstance != null && sInstance.mCallback == callback) {
            sInstance.mCallback = null;
        }
    }

    public static synchronized void setPlayer(Player player) {
        if (sInstance != null) {
            sInstance.setPlayerInternal(player);
        } else {
            sPendingPlayer = player;
        }
    }

    private void setPlayerInternal(Player player) {
        if (mSession == null) {
            List<CommandButton> buttons = customButtons();
            mSession = new MediaSession.Builder(this, player)
                    .setCallback(mForwardingCallback)
                    .setCustomLayout(buttons)
                    .setMediaButtonPreferences(buttons)
                    .build();
        } else {
            mSession.setPlayer(player);
        }
    }

    private static List<CommandButton> customButtons() {
        return ImmutableList.of(
                new CommandButton.Builder()
                        .setSessionCommand(COMMAND_PREVIOUS)
                        .setDisplayName("Previous")
                        .setIconResId(R.drawable.modern_ic_skip_previous_filled)
                        .setEnabled(true)
                        .build(),
                new CommandButton.Builder()
                        .setSessionCommand(COMMAND_NEXT)
                        .setDisplayName("Next")
                        .setIconResId(R.drawable.modern_ic_skip_next_filled)
                        .setEnabled(true)
                        .build());
    }
}
