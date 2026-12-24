package com.campsite1191.cove.ui.navigation

import kotlinx.serialization.Serializable

/**
 * The app's start destination: the browse shell.
 *
 * Type-safe routes: a destination is a class (Navigation Compose + kotlinx.serialization),
 * and its arguments are its properties. No string routes.
 */
@Serializable
data object BrowseRoute

/** The search screen, opened over the browse shell. */
@Serializable
data object SearchRoute

/** A channel page. */
@Serializable
data class ChannelRoute(val channelId: String? = null)

/** A channel's uploads, or a playlist. */
@Serializable
data class ChannelUploadsRoute(val channelId: String? = null, val playlistId: String? = null)

/** A settings section, optionally opened on one page. */
@Serializable
data class SettingsRoute(val path: String? = null)

/** The playback screen. */
@Serializable
data object PlaybackRoute

/** The sign-in screen, opened while a YouTube or Google sign-in is waiting. */
@Serializable
data object SignInRoute

/** The filtered keyword list opened from a menu. Its data stays in KeywordWordsPresenter. */
@Serializable
data object KeywordWordsRoute

/** An in-app web page opened by the shared link helper. Its URL stays in WebBrowserPresenter. */
@Serializable
data object WebBrowserRoute
