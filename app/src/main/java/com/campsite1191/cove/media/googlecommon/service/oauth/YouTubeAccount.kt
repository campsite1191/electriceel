package com.campsite1191.cove.media.googlecommon.service.oauth

import com.campsite1191.cove.media.googlecommon.common.helpers.YouTubeHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.media.mediaserviceinterfaces.oauth.Account
import com.campsite1191.cove.sharedutils.helpers.Helpers

class YouTubeAccount : Account {
    private var mId: Int = 0
    private var mName: String? = null
    private var mEmail: String? = null
    private var mImageUrl: String? = null
    private var mIsSelected: Boolean = false
    private var mRefreshToken: String? = null
    private var mHasChannel: Boolean = false
    private var mPageIdToken: String? = null
    private var mChannelName: String? = null
    private var mProfileName: String? = null
    private var mSharedProfileName: String? = null

    override fun toString(): String {
        return Helpers.mergeData(
            mId, mName, mImageUrl, mIsSelected, mRefreshToken, mEmail, mHasChannel, mPageIdToken, mChannelName,
            mProfileName, mSharedProfileName
        )
    }

    override val id: Int get() = mId

    override val name: String? get() = mName

    override val email: String? get() = mEmail

    override val avatarImageUrl: String? get() = mImageUrl

    override val isSelected: Boolean get() = mIsSelected

    override val isEmpty: Boolean get() = name == null && email == null

    /**
     * Named after the account until it has one of its own (see YouTubeAccountManager)
     */
    override val profileName: String get() = mProfileName ?: getNameProfileName()

    override val sharedProfileName: String? get() = mSharedProfileName

    /**
     * The profile named after the account: every account had it before each had one of its own
     */
    fun getNameProfileName(): String = mName?.replace(" ", "_") ?: ANONYMOUS_PROFILE_NAME

    fun hasProfileName(): Boolean = mProfileName != null

    fun setProfileName(profileName: String?, sharedProfileName: String?) {
        mProfileName = profileName
        mSharedProfileName = sharedProfileName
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

    fun getChannelName(): String? = mChannelName

    fun getRefreshToken(): String? = mRefreshToken

    fun setRefreshToken(token: String?) {
        mRefreshToken = token
    }

    fun setSelected(selected: Boolean) {
        mIsSelected = selected
    }

    /**
     * Every YouTube account has a channel<br></br>
     * This method could be served as a simple testing<br></br>
     * whether the account is belongs to YouTube
     */
    override fun hasChannel(): Boolean = mHasChannel

    /**
     * This token token used along with the access token to support restricted videos
     */
    fun getPageIdToken(): String? = mPageIdToken

    fun merge(account: Account) {
        if (!equals(account)) {
            return
        }

        val originAccount = account as YouTubeAccount

        if (mRefreshToken == null) {
            mRefreshToken = originAccount.getRefreshToken()
        }
        if (mPageIdToken == null) {
            mPageIdToken = originAccount.getPageIdToken()
        }
        if (mEmail == null) {
            mEmail = originAccount.email
        }
        if (mProfileName == null) {
            mProfileName = originAccount.mProfileName
            mSharedProfileName = originAccount.mSharedProfileName
        }
    }

    companion object {
        /**
         * The profile of the signed out user, and of an account without a name
         */
        const val ANONYMOUS_PROFILE_NAME = "anonymous"

        @JvmStatic
        fun from(accountInt: AccountInt): YouTubeAccount {
            val account = YouTubeAccount()

            account.mName = accountInt.getName()
            account.mEmail = accountInt.getEmail()
            account.mImageUrl = YouTubeHelper.findOptimalResThumbnailUrl(accountInt.getThumbnails())
            account.mIsSelected = accountInt.isSelected()
            account.mHasChannel = accountInt.hasChannel()
            account.mPageIdToken = accountInt.getPageIdToken()
            account.mChannelName = accountInt.getChannelName()

            return account
        }

        @JvmStatic
        fun from(spec: String?): YouTubeAccount? {
            if (spec == null) {
                return null
            }

            val split = Helpers.splitData(spec)

            val account = YouTubeAccount()

            account.mId = Helpers.parseInt(split, 0)
            account.mName = Helpers.parseStr(split, 1)
            account.mImageUrl = Helpers.parseStr(split, 2)
            account.mIsSelected = Helpers.parseBoolean(split, 3)
            account.mRefreshToken = Helpers.parseStr(split, 4)
            account.mEmail = Helpers.parseStr(split, 5)
            account.mHasChannel = Helpers.parseBoolean(split, 6, true)
            account.mPageIdToken = Helpers.parseStr(split, 7)
            account.mChannelName = Helpers.parseStr(split, 8)
            account.mProfileName = Helpers.parseStr(split, 9)
            account.mSharedProfileName = Helpers.parseStr(split, 10)

            account.mImageUrl = YouTubeHelper.avatarBlockFix(account.mImageUrl)

            if (account.mRefreshToken == null) { // the account is broken
                return null
            }

            return account
        }

        @JvmStatic
        fun fromToken(token: String?): YouTubeAccount {
            val account = YouTubeAccount()

            account.mRefreshToken = token
            account.mIsSelected = true

            return account
        }
    }
}
