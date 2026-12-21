package com.campsite1191.cove.media.mediaserviceinterfaces.oauth

/**
 * Properties rather than getters: the app's picker (ModernAccountPickerView) reads them as such, and Java callers still call
 * getId()/getName()/... (a Kotlin property is a getter on the JVM).
 */
interface Account {
    val id: Int
    val name: String?
    val email: String?
    val avatarImageUrl: String?
    val isSelected: Boolean
    val isEmpty: Boolean

    /**
     * The settings of the account are kept under it: unique among the accounts, kept as long as the account is.
     * The first account with a name has the name, each other with the same name the name and a number.
     */
    val profileName: String

    /**
     * The profile the account shared with the others of its name before each had one of its own: its settings start as a
     * copy of it. Null when it never shared one.
     */
    val sharedProfileName: String?

    /**
     * The account has a YouTube channel. Without one YouTube refuses to create a playlist through the TV sign-in.
     */
    fun hasChannel(): Boolean
}
