package com.campsite1191.cove.model.errors

import androidx.compose.runtime.Immutable

/**
 * Typed error hierarchy mapped at network, auth, playback, and parse boundaries.
 */
@Immutable
sealed interface AppError {
    val host: String?
    val isRetryable: Boolean

    enum class NetworkKind {
        TIMED_OUT,
        NO_ADDRESS,
        REFUSED,
        UNREACHABLE,
        DISCONNECTED,
        TLS_FAILED,
        BROKEN,
        OTHER
    }

    @Immutable
    data class Network(
        val kind: NetworkKind,
        override val host: String? = null,
        val detail: String? = null
    ) : AppError {
        override val isRetryable: Boolean = kind != NetworkKind.TLS_FAILED
    }

    @Immutable
    data class Http(
        val statusCode: Int,
        override val host: String? = null,
        val serverMessage: String? = null
    ) : AppError {
        override val isRetryable: Boolean = statusCode in 500..599 || statusCode == 429
    }

    enum class AuthReason {
        SIGN_IN_REQUIRED,
        TOKEN_EXPIRED_OR_REVOKED,
        PERMISSION_DENIED,
        PASSWORD_REQUIRED
    }

    @Immutable
    data class Auth(
        val reason: AuthReason,
        override val host: String? = null,
        val detail: String? = null
    ) : AppError {
        override val isRetryable: Boolean = false
    }

    enum class PlaybackKind {
        SABR_RELOAD,
        SABR_BACKOFF,
        SABR_PROTOCOL,
        PO_TOKEN,
        DECODER,
        STUCK,
        LIVE_SEGMENTS_GONE,
        SOURCE_OTHER
    }

    @Immutable
    data class Playback(
        val kind: PlaybackKind,
        override val host: String? = null,
        val errorCode: Int = 0,
        val detail: String? = null
    ) : AppError {
        override val isRetryable: Boolean = kind == PlaybackKind.SABR_BACKOFF || kind == PlaybackKind.STUCK
    }

    @Immutable
    data class Parse(
        val detail: String,
        override val host: String? = null
    ) : AppError {
        override val isRetryable: Boolean = false
    }

    @Immutable
    data class Empty(
        val reason: String? = null
    ) : AppError {
        override val host: String? = null
        override val isRetryable: Boolean = false
    }

    @Immutable
    data class Unexpected(
        val detail: String
    ) : AppError {
        override val host: String? = null
        override val isRetryable: Boolean = false
    }
}
