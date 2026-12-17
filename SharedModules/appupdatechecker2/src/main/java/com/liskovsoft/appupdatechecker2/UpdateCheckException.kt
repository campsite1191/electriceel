package com.liskovsoft.appupdatechecker2

import androidx.annotation.Nullable
import java.util.ArrayList
import java.util.Collections

/**
 * An update check that failed, with each URL it tried and what came back from it: what a report of the failure needs (the app's
 * diagnostics), where the error alone told the last URL's exception and nothing of the server's answer. Its cause is the last try's
 * error.
 */
open class UpdateCheckException : Exception {
    /**
     * The update manifest (the JSON of the versions): not downloaded, not JSON, or not a manifest
     */
    /**
     * Of a body that wasn't what was asked for (see Try#bodyStart): enough for a page's title or a server's error
     */
    private val mStage: String?
    private val mTries: List<Try>

    @Nullable
    private val mVersionName: String?

    /**
     * One URL tried
     */
    class Try(
        @JvmField val url: String?,
        /**
         * From the request to the end of the body, or to the error
         */
        @JvmField val durationMs: Long,
        /**
         * Of the server's answer, -1 when none came
         */
        @JvmField val httpCode: Int,
        @Nullable @JvmField val contentType: String?,
        /**
         * Of the body read, -1 when none was
         */
        @JvmField val bytes: Long,
        /**
         * The start of a body that wasn't what was asked for (e.g. a captive portal's page): null for one that was, or when none was read
         */
        @Nullable @JvmField val bodyStart: String?,
        /**
         * Why it failed, null for a try that got what it asked for
         */
        @Nullable @JvmField val error: Throwable?,
    ) {
        /**
         * The same try, failed after all: e.g. a manifest downloaded whole that isn't one
         */
        fun withError(error: Throwable?, @Nullable bodyStart: String?): Try {
            return Try(url, durationMs, httpCode, contentType, bytes, bodyStart, error)
        }
    }

    /**
     * Caused by the last try's error
     *
     * @param versionName of the apk downloaded (STAGE_APK), null when not known
     */
    constructor(stage: String?, message: String?, tries: List<Try>, @Nullable versionName: String?) :
            this(stage, message, tries, versionName, lastError(tries))

    constructor(
        stage: String?,
        message: String?,
        tries: List<Try>,
        @Nullable versionName: String?,
        @Nullable cause: Throwable?,
    ) : super(message, cause) {
        mStage = stage
        mTries = Collections.unmodifiableList(ArrayList(tries))
        mVersionName = versionName
    }

    /**
     * STAGE_MANIFEST, STAGE_APK or STAGE_INSTALL
     */
    open fun getStage(): String? {
        return mStage
    }

    /**
     * In the order tried
     */
    open fun getTries(): List<Try> {
        return mTries
    }

    @Nullable
    open fun getVersionName(): String? {
        return mVersionName
    }

    companion object {
        /**
         * The update manifest (the JSON of the versions): not downloaded, not JSON, or not a manifest
         */
        const val STAGE_MANIFEST = "manifest"

        /**
         * The apk of the newer version the manifest named: not downloaded, or not an update of the app
         */
        const val STAGE_APK = "apk"

        /**
         * The apk downloaded, not given to the installer: no room for its copies (see InstallSpace)
         */
        const val STAGE_INSTALL = "install"

        /**
         * Of a body that wasn't what was asked for (see Try#bodyStart): enough for a page's title or a server's error
         */
        const val BODY_START_CHARS = 200

        /**
         * The first {@link #BODY_START_CHARS} of a body, its runs of white space as one: null for none
         */
        @JvmStatic
        @Nullable
        fun bodyStart(@Nullable body: String?): String? {
            if (body == null) {
                return null
            }

            val text = body.replace(Regex("\\s+"), " ").trim()

            return if (text.length > BODY_START_CHARS) text.substring(0, BODY_START_CHARS) + "…" else text
        }

        @JvmStatic
        @Nullable
        private fun lastError(tries: List<Try>): Throwable? {
            for (i in tries.size - 1 downTo 0) {
                if (tries[i].error != null) {
                    return tries[i].error
                }
            }

            return null
        }
    }
}
