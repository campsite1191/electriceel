package com.campsite1191.cove.media.googlecommon.common.models.auth.info

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.models.V2.TextItem
import com.campsite1191.cove.media.googlecommon.common.models.items.Thumbnail

class AccountInt {
    @JsonPath("$.accountName")
    private var mName: TextItem? = null

    @JsonPath("$.accountByline")
    private var mEmail: TextItem? = null

    @JsonPath("$.channelHandle")
    private var mChannelName: TextItem? = null

    @JsonPath("$.accountPhoto.thumbnails[*]")
    private var mAccountThumbnails: List<Thumbnail>? = null

    @JsonPath("$.isSelected")
    private var mIsSelected: Boolean = false

    @JsonPath("$.isDisabled")
    private var mIsDisabled: Boolean = false

    @JsonPath("$.hasChannel")
    private var mHasChannel: Boolean = false

    @JsonPath("$.serviceEndpoint.selectActiveIdentityEndpoint.supportedTokens[*].pageIdToken.pageId")
    private var mPageIdTokens: List<String>? = null

    fun getName(): String? = mName?.toString()

    fun getEmail(): String? = mEmail?.toString()

    fun getChannelName(): String? = mChannelName?.toString()

    fun getThumbnails(): List<Thumbnail>? = mAccountThumbnails

    fun isSelected(): Boolean = mIsSelected

    fun isDisabled(): Boolean = mIsDisabled

    /**
     * Every YouTube account has a channel<br/>
     * This method could be served as a simple testing<br/>
     * whether the account is belongs to YouTube
     */
    fun hasChannel(): Boolean = mHasChannel

    /**
     * This token token used along with the access token to support restricted videos
     */
    fun getPageIdToken(): String? = mPageIdTokens?.get(0)
}
