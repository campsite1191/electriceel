package com.campsite1191.cove.media.googlecommon.service.oauth

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.util.helpers.Helpers

class YouTubeAccount : Account {
    private var accountId: Int = 0
    private var accountName: String? = null
    private var emailAddress: String? = null
    private var imageUrl: String? = null
    private var selectedAccount: Boolean = false
    private var refreshToken: String? = null
    private var hasYouTubeChannel: Boolean = false
    private var pageIdToken: String? = null
    private var channelName: String? = null
    private var accountProfileName: String? = null
    private var sharedAccountProfileName: String? = null

    override fun toString(): String = Helpers.mergeData(
        accountId, accountName, imageUrl, selectedAccount, refreshToken, emailAddress, hasYouTubeChannel, pageIdToken, channelName,
        accountProfileName, sharedAccountProfileName
    )

    override val id: Int get() = accountId

    override val name: String? get() = accountName

    override val email: String? get() = emailAddress

    override val avatarImageUrl: String? get() = imageUrl

    override val isSelected: Boolean get() = selectedAccount

    override val isEmpty: Boolean get() = name == null && email == null

    /**
     * Named after the account until it has one of its own (see YouTubeAccountManager)
     */
    override val profileName: String get() = accountProfileName ?: getNameProfileName()

    override val sharedProfileName: String? get() = sharedAccountProfileName

    /**
     * The profile named after the account: every account had it before each had one of its own
     */
    fun getNameProfileName(): String = accountName?.replace(" ", "_") ?: ANONYMOUS_PROFILE_NAME

    fun hasProfileName(): Boolean = accountProfileName != null

    fun setProfileName(profileName: String?, sharedProfileName: String?) {
        accountProfileName = profileName
        sharedAccountProfileName = sharedProfileName
    }

    override fun equals(obj: Any?): Boolean {
        if (obj is YouTubeAccount) {
            val token = obj.getRefreshToken()
            val pageId = obj.getPageIdToken()
            val name = obj.name
            val email = obj.email
            val channel = obj.getChannelName()
            val tokenEquals = Helpers.equals(token, getRefreshToken())
            val pageIdEquals = Helpers.equals(pageId, getPageIdToken())
            val nameEquals = Helpers.equals(name, this.name)
            val emailEquals = email == null || this.email == null || Helpers.equals(email, this.email)
            val channelEquals = channel == null || getChannelName() == null || Helpers.equals(channel, getChannelName())
            return (tokenEquals && pageIdEquals) || (nameEquals && emailEquals && channelEquals)
        }

        return super.equals(obj)
    }

    fun getChannelName(): String? = channelName

    fun getRefreshToken(): String? = refreshToken

    fun setRefreshToken(token: String?) {
        refreshToken = token
    }

    fun setSelected(selected: Boolean) {
        selectedAccount = selected
    }

    /**
     * Every YouTube account has a channel<br></br>
     * This method could be served as a simple testing<br></br>
     * whether the account is belongs to YouTube
     */
    override fun hasChannel(): Boolean = hasYouTubeChannel

    /**
     * This token token used along with the access token to support restricted videos
     */
    fun getPageIdToken(): String? = pageIdToken

    fun merge(account: Account) {
        if (!equals(account)) {
            return
        }

        val originAccount = account as YouTubeAccount

        if (refreshToken == null) {
            refreshToken = originAccount.getRefreshToken()
        }
        if (pageIdToken == null) {
            pageIdToken = originAccount.getPageIdToken()
        }
        if (emailAddress == null) {
            emailAddress = originAccount.email
        }
        if (accountProfileName == null) {
            accountProfileName = originAccount.accountProfileName
            sharedAccountProfileName = originAccount.sharedAccountProfileName
        }
    }

    companion object {
        /**
         * The profile of the signed out user, and of an account without a name
         */
        const val ANONYMOUS_PROFILE_NAME = "anonymous"

        fun from(accountInt: AccountInt): YouTubeAccount {
            val account = YouTubeAccount()

            account.accountName = accountInt.getName()
            account.emailAddress = accountInt.getEmail()
            account.imageUrl = YouTubeHelper.findOptimalResThumbnailUrl(accountInt.getThumbnails())
            account.selectedAccount = accountInt.isSelected()
            account.hasYouTubeChannel = accountInt.hasChannel()
            account.pageIdToken = accountInt.getPageIdToken()
            account.channelName = accountInt.getChannelName()

            return account
        }

        fun from(spec: String?): YouTubeAccount? {
            if (spec == null) {
                return null
            }

            val split = Helpers.splitData(spec)

            val account = YouTubeAccount()

            account.accountId = Helpers.parseInt(split, 0)
            account.accountName = Helpers.parseStr(split, 1)
            account.imageUrl = Helpers.parseStr(split, 2)
            account.selectedAccount = Helpers.parseBoolean(split, 3)
            account.refreshToken = Helpers.parseStr(split, 4)
            account.emailAddress = Helpers.parseStr(split, 5)
            account.hasYouTubeChannel = Helpers.parseBoolean(split, 6, true)
            account.pageIdToken = Helpers.parseStr(split, 7)
            account.channelName = Helpers.parseStr(split, 8)
            account.accountProfileName = Helpers.parseStr(split, 9)
            account.sharedAccountProfileName = Helpers.parseStr(split, 10)

            account.imageUrl = YouTubeHelper.avatarBlockFix(account.imageUrl)

            if (account.refreshToken == null) { // the account is broken
                return null
            }

            return account
        }

        fun fromToken(token: String?): YouTubeAccount {
            val account = YouTubeAccount()

            account.refreshToken = token
            account.selectedAccount = true

            return account
        }
    }
}
