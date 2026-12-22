package com.campsite1191.cove.media.googlecommon.common.models.gen

import kotlinx.serialization.Serializable

@Serializable
internal data class ErrorResponse(
    val error: ErrorRoot? = null
) {
    @Serializable
    data class ErrorRoot(
        val code: Int? = null,
        val message: String? = null,
        val status: String? = null,
        val errors: List<ErrorItem?>? = null
    ) {
        @Serializable
        data class ErrorItem(
            val message: String? = null,
            val domain: String? = null,
            val reason: String? = null
        )
    }
}

@Serializable
internal data class AuthErrorResponse(
    val error: String? = null,
    val error_description: String? = null
)