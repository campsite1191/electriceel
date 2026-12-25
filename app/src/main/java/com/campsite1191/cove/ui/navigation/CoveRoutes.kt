package com.campsite1191.cove.ui.navigation

import kotlinx.serialization.Serializable

/**
 * The app's start destination: the modern browse shell.
 *
 * Type-safe routes: a destination is a class (Navigation Compose + kotlinx.serialization),
 * and its arguments are its properties. No string routes.
 */
@Serializable
data object BrowseRoute

/**
 * The search screen, opened over the browse shell.
 *
 * Its query and voice ask stay in SearchPresenter until the fragment shows, as with its activity.
 */
@Serializable
data object SearchRoute

/**
 * A channel page, opened over the browse shell.
 *
 * Its channel id is the one ChannelPresenter shows: the presenter keeps the page's state until the fragment shows.
 */
@Serializable
data class ChannelRoute(val channelId: String? = null)

/**
 * A channel's uploads, or a playlist, opened over the browse shell or a channel page.
 *
 * Its channel id and playlist id are the ones ChannelUploadsPresenter shows: the presenter keeps the screen's
 * state until the fragment shows.
 */
@Serializable
data class ChannelUploadsRoute(val channelId: String? = null, val playlistId: String? = null)

/** A settings screen, optionally opened on one page. */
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
