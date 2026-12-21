package com.campsite1191.cove.media.googlecommon.common.models.auth.info

import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath

class AccountsList {
    @JsonPath("$.contents[0].accountSectionListRenderer.contents[0].accountItemSectionRenderer.contents[*].accountItem")
    private var mAccounts: List<AccountInt>? = null

    fun getAccounts(): List<AccountInt>? = mAccounts
}
