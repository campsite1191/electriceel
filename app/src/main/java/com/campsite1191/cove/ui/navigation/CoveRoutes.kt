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
 * A settings screen, optionally opened on one page.
 *
 * Not a destination yet: the settings screens move onto the NavHost in a later slice.
 */
@Serializable
data class SettingsRoute(val path: String? = null)
