package com.campsite1191.cove.model.errors

import com.campsite1191.cove.media.googlecommon.common.helpers.ConnectionErrors
import com.campsite1191.cove.media.sabr.parser.exceptions.PoTokenError
import com.campsite1191.cove.media.sabr.parser.exceptions.SabrBackoffError
import com.campsite1191.cove.media.sabr.parser.exceptions.SabrProtocolError
import com.campsite1191.cove.media.sabr.parser.exceptions.SabrReloadPlayerError
import java.io.IOException
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl

class OkHttpRequestException(
    val requestUrl: HttpUrl,
    cause: IOException
) : IllegalStateException(
    "Interrupted OkHttp request to " + requestUrl.newBuilder().query(null).fragment(null).build(),
    cause
)

class ApiHttpException(
    val statusCode: Int,
    val host: String?,
    val serverMessage: String?,
    val isAuthError: Boolean,
    message: String
) : IllegalStateException(message)

/**
 * Maps boundary exceptions into the sealed [AppError] hierarchy.
 */
class AppErrorMapper private constructor() {
    companion object {
        fun from(throwable: Throwable?): AppError {
            if (throwable == null) {
                return AppError.Unexpected("Unknown error")
            }

            if (throwable is ApiHttpException) {
                return if (throwable.isAuthError || throwable.statusCode == 401 || throwable.statusCode == 403) {
                    AppError.Auth(
                        reason = AppError.AuthReason.TOKEN_EXPIRED_OR_REVOKED,
                        host = throwable.host,
                        detail = throwable.serverMessage ?: throwable.message
                    )
                } else {
                    AppError.Http(
                        statusCode = throwable.statusCode,
                        host = throwable.host,
                        serverMessage = throwable.serverMessage
                    )
                }
            }

            if (throwable is OkHttpRequestException) {
                val host = throwable.requestUrl.host
                return mapConnection(throwable.cause, host)
            }

            return when (throwable) {
                is SabrReloadPlayerError -> AppError.Playback(AppError.PlaybackKind.SABR_RELOAD, detail = throwable.message)
                is SabrBackoffError -> AppError.Playback(AppError.PlaybackKind.SABR_BACKOFF, detail = throwable.message)
                is PoTokenError -> AppError.Playback(AppError.PlaybackKind.PO_TOKEN, detail = throwable.message)
                is SabrProtocolError -> AppError.Playback(AppError.PlaybackKind.SABR_PROTOCOL, detail = throwable.message)
                is SerializationException -> AppError.Parse(throwable.message ?: "Serialization error")
                else -> mapByCauseOrMessage(throwable)
            }
        }

        private fun mapConnection(cause: Throwable?, fallbackHost: String?): AppError {
            val classified = ConnectionErrors.describeWithHost(cause)
            if (classified != null) {
                return AppError.Network(AppError.NetworkKind.OTHER, fallbackHost, classified)
            }
            return AppError.Network(AppError.NetworkKind.OTHER, fallbackHost, cause?.message)
        }

        private fun mapByCauseOrMessage(throwable: Throwable): AppError {
            val msg = throwable.message.orEmpty()
            if (msg.startsWith("AuthError")) {
                return AppError.Auth(AppError.AuthReason.TOKEN_EXPIRED_OR_REVOKED, detail = msg)
            }
            if (throwable is IOException || throwable.cause is IOException) {
                val io = (throwable as? IOException) ?: throwable.cause
                return AppError.Network(AppError.NetworkKind.OTHER, detail = io?.message ?: msg)
            }
            return AppError.Unexpected(msg.ifEmpty { throwable.javaClass.simpleName })
        }
    }
}
