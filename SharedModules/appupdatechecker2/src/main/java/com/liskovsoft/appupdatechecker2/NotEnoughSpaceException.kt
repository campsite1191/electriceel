package com.liskovsoft.appupdatechecker2

import androidx.annotation.Nullable

/**
 * No room for the update (see InstallSpace): its download refused before it began, or its install before the installer was asked
 */
open class NotEnoughSpaceException(space: InstallSpace?) : IllegalStateException("Not enough space: $space") {
    private val mSpace: InstallSpace? = space

    open fun getSpace(): InstallSpace? {
        return mSpace
    }

    companion object {
        /**
         * Among the error and its causes, null when none is
         */
        @JvmStatic
        @Nullable
        fun find(@Nullable error: Throwable?): NotEnoughSpaceException? {
            var cause: Throwable? = error
            while (cause != null) {
                if (cause is NotEnoughSpaceException) {
                    return cause
                }

                if (cause.cause === cause) {
                    break
                }

                cause = cause.cause
            }

            return null
        }
    }
}
