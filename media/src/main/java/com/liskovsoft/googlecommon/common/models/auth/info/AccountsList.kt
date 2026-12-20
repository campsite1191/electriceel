package com.liskovsoft.googlecommon.common.models.auth.info

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath

class AccountsList {
    @JsonPath("$.contents[0].accountSectionListRenderer.contents[0].accountItemSectionRenderer.contents[*].accountItem")
    private var mAccounts: List<AccountInt>? = null

    fun getAccounts(): List<AccountInt>? = mAccounts
}
