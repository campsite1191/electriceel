package com.campsite1191.cove.media.googlecommon.common.constants

import com.campsite1191.cove.media.googlecommon.common.constants.data.ConstantsResult
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper

internal object ConstantsService {
    private val mConstantsApi = RetrofitHelper.create(ConstantsApi::class.java)

    @JvmStatic
    val constants: ConstantsResult? by lazy { RetrofitHelper.get(mConstantsApi.getConstants()) }
}
