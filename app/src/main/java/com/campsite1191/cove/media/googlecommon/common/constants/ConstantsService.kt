package com.campsite1191.cove.media.googlecommon.common.constants

import com.campsite1191.cove.media.googlecommon.common.constants.data.ConstantsResult
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitHelper

internal object ConstantsService {
    private val constantsApi = RetrofitHelper.create(ConstantsApi::class.java)

    val constants: ConstantsResult? by lazy { RetrofitHelper.get(constantsApi.getConstants()) }
}
