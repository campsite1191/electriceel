package com.campsite1191.cove.config.prefs

import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account

/**
 * Signed in accounts for the settings each account has its own of: only the name (its profile) matters
 */
class TestAccounts private constructor() {
    companion object {
        @JvmField
        val FIRST: Account = named("First")

        @JvmField
        val SECOND: Account = named("Second")

        /**
         * AppPrefs outlives the test, so do the saved values: the shared ones and the ones of each account the tests use
         */
        @JvmStatic
        fun clearSaved(prefs: AppPrefs, key: String) {
            prefs.setData(key, "")
            prefs.setData("anonymous_$key", "")
            prefs.setData(FIRST.name + "_" + key, "")
            prefs.setData(SECOND.name + "_" + key, "")
        }

        /**
         * Every setting of the profiles the tests use, as before their first start: a profile picked is new (see
         * AppPrefs.isNewProfile), whatever another test saved
         */
        @JvmStatic
        fun clearProfiles(prefs: AppPrefs) {
            for (key in AppPrefs.getProfileKeys()) {
                clearSaved(prefs, key)
            }
        }

        @JvmStatic
        fun named(name: String): Account = withProfile(name, null, name.replace(" ", "_"), null)

        /**
         * @param profileName the settings are kept under it (see Account.getProfileName)
         * @param sharedProfileName shared with the others of its name before (see Account.getSharedProfileName)
         */
        @JvmStatic
        fun withProfile(name: String, email: String?, profileName: String, sharedProfileName: String?): Account =
            object : Account {
                override val id: Int = profileName.hashCode()

                override val name: String = name

                override val email: String? = email

                override val avatarImageUrl: String? = null

                override val isSelected: Boolean = true

                override val isEmpty: Boolean = false

                override val profileName: String = profileName

                override val sharedProfileName: String? = sharedProfileName

                override fun hasChannel(): Boolean = true
            }
    }
}
