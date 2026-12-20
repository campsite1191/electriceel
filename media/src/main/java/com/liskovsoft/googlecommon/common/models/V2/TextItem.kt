package com.liskovsoft.googlecommon.common.models.V2

import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper

class TextItem {
    @JsonPath("$.runs[0].text")
    private var mText1: String? = null

    @JsonPath("$.runs[1].text")
    private var mText2: String? = null

    @JsonPath("$.runs[2].text")
    private var mText3: String? = null

    @JsonPath("$.simpleText")
    private var mFullText: String? = null

    fun getText(): CharSequence? = ServiceHelper.combineText(mText1, mText2, mText3, mFullText)

    override fun toString(): String = Helpers.toString(getText()) ?: ""
}
