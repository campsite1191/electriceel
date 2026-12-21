package com.campsite1191.cove.media.googlecommon.common.helpers.tests

import com.campsite1191.cove.media.googleapi.oauth2.OAuth2Service
import com.campsite1191.cove.media.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.campsite1191.cove.media.googlecommon.common.models.auth.AccessToken
import com.campsite1191.cove.media.googlecommon.common.models.auth.UserCode
import com.campsite1191.cove.media.googlecommon.common.models.auth.info.AccountInt
import com.campsite1191.cove.sharedutils.okhttp.OkHttpManager
import com.campsite1191.cove.media.youtubeapi.auth.V2.AuthService
import java.io.File
import java.io.FileWriter
import java.io.IOException

class TestHelpers : TestHelpersBase() {
    companion object {
        // The base's constants, so that TestHelpers.X still resolves as the Java statics did
        const val VIDEO_ID_PREMIUM = TestHelpersBase.VIDEO_ID_PREMIUM
        const val VIDEO_ID_MUSIC = TestHelpersBase.VIDEO_ID_MUSIC
        const val PLAYLIST_ID = TestHelpersBase.PLAYLIST_ID
        const val PLAYLIST_VIDEO_INDEX = TestHelpersBase.PLAYLIST_VIDEO_INDEX
        const val VIDEO_ID_1 = TestHelpersBase.VIDEO_ID_1
        const val VIDEO_ID_2 = TestHelpersBase.VIDEO_ID_2
        const val VIDEO_ID_3 = TestHelpersBase.VIDEO_ID_3
        const val VIDEO_ID_CAPTIONS = TestHelpersBase.VIDEO_ID_CAPTIONS
        const val VIDEO_ID_SUBSCRIBED = TestHelpersBase.VIDEO_ID_SUBSCRIBED
        const val VIDEO_ID_UNAVAILABLE = TestHelpersBase.VIDEO_ID_UNAVAILABLE
        const val VIDEO_ID_AGE_RESTRICTED = TestHelpersBase.VIDEO_ID_AGE_RESTRICTED
        const val VIDEO_ID_LIVE = TestHelpersBase.VIDEO_ID_LIVE
        const val VIDEO_ID_MUSIC_2 = TestHelpersBase.VIDEO_ID_MUSIC_2
        const val VIDEO_ID_CARTOON = TestHelpersBase.VIDEO_ID_CARTOON
        const val CHANNEL_ID = TestHelpersBase.CHANNEL_ID
        const val CHANNEL_ID_2 = TestHelpersBase.CHANNEL_ID_2
        const val CHANNEL_ID_3 = TestHelpersBase.CHANNEL_ID_3
        const val CHANNEL_ID_UNSUBSCRIBED = TestHelpersBase.CHANNEL_ID_UNSUBSCRIBED

        // Outside the repos, so it's never committed. Written by signIn().
        private val TEST_TOKEN_FILE = File(System.getProperty("user.home"), ".config/MediaServiceCore/test_refresh_token")

        // Google Drive's (OAuth2Service): another client and scope than YouTube's. Written by signInDrive().
        private val TEST_DRIVE_TOKEN_FILE = File(System.getProperty("user.home"), ".config/MediaServiceCore/test_drive_refresh_token")

        private var mAuthorization: String? = null // type: Bearer
        private var mOAuth2Authorization: String? = null // type: Bearer

        @JvmStatic
        fun getPageIdToken(): String = "102307470137119736718"

        /**
         * The account in ApiKeys or, when there's none, the one signed in with [signIn]
         */
        @JvmStatic
        fun getAuthorization(): String {
            mAuthorization?.let { return it }

            val token: AccessToken?

            if (ApiKeys.RAW_JSON_AUTH_DATA_V2.isNotEmpty()) {
                token = AuthService.instance().updateAccessTokenRaw(ApiKeys.RAW_JSON_AUTH_DATA_V2)
            } else {
                val refreshToken = readRefreshToken()
                    ?: throw IllegalStateException("No test account is signed in. Sign one in once with TestAccountSignIn.")

                token = AuthService.instance().updateAccessToken(refreshToken)
            }

            if (token == null) {
                throw IllegalStateException("Token is null")
            }

            if (token.getAccessToken() == null) {
                // e.g. invalid_grant after the account took the access back: sign in again
                throw IllegalStateException("Authorization is null: " + token.getError())
            }

            mAuthorization = String.format("%s %s", token.getTokenType(), token.getAccessToken())

            return mAuthorization!!
        }

        /**
         * Signs the tests in to a YouTube account, like the TV app does: prints an address and a code to enter there, in a
         * browser signed in to the account, then waits up to 10 minutes for it. The refresh token is kept outside the repos
         * for [getAuthorization], and is never printed.
         * @param email the account to sign in to. Another one isn't kept.
         */
        @JvmStatic
        @Throws(InterruptedException::class, IOException::class)
        fun signIn(email: String) {
            val authService = AuthService.instance()
            val userCode: UserCode? = authService.getUserCode()

            if (userCode == null || userCode.getUserCode() == null) {
                throw IllegalStateException("Can't get a sign-in code")
            }

            System.out.printf("Sign in to %s: go to %s and enter %s%n", email, userCode.getVerificationUrl(), userCode.getUserCode())

            val token: AccessToken = authService.getAccessTokenWait(userCode.getDeviceCode())
            val authorization = String.format("%s %s", token.getTokenType(), token.getAccessToken())

            // Needed to list the accounts
            RetrofitOkHttpHelper.authHeaders.put("Authorization", authorization)
            val signedInEmail = getSelectedEmail(authService.getAccounts())

            if (!email.equals(signedInEmail, ignoreCase = true)) {
                RetrofitOkHttpHelper.authHeaders.remove("Authorization")
                throw IllegalStateException(
                    if (signedInEmail == null) "Can't tell which account was signed in to. Nothing was kept."
                    else String.format("Signed in to %s, not %s. Nothing was kept.", signedInEmail, email)
                )
            }

            writeRefreshToken(token.getRefreshToken())
            mAuthorization = authorization

            System.out.printf("Signed in to %s. The token is in %s%n", signedInEmail, TEST_TOKEN_FILE)
        }

        private fun getSelectedEmail(accounts: List<AccountInt>?): String? {
            if (accounts == null) {
                return null
            }

            for (account in accounts) {
                if (account.isSelected()) {
                    return account.getEmail()
                }
            }

            return null
        }

        private fun readRefreshToken(): String? = readRefreshToken(TEST_TOKEN_FILE)

        private fun readRefreshToken(file: File): String? {
            if (!file.isFile) {
                return null
            }

            try {
                file.bufferedReader().use { reader ->
                    val token = reader.readLine()
                    return if (token != null && token.trim().isNotEmpty()) token.trim() else null
                }
            } catch (e: IOException) {
                throw IllegalStateException("Can't read $file", e)
            }
        }

        @Throws(IOException::class)
        private fun writeRefreshToken(refreshToken: String?) {
            writeRefreshToken(TEST_TOKEN_FILE, refreshToken)
        }

        @Throws(IOException::class)
        private fun writeRefreshToken(file: File, refreshToken: String?) {
            val dir = file.parentFile

            if (dir != null && !dir.isDirectory && !dir.mkdirs()) {
                throw IOException("Can't create $dir")
            }

            // Owner only, before the token is in it
            if (!file.exists() && !file.createNewFile()) {
                throw IOException("Can't create $file")
            }

            file.setReadable(false, false)
            file.setWritable(false, false)
            file.setReadable(true, true)
            file.setWritable(true, true)

            FileWriter(file).use { writer ->
                writer.write("$refreshToken\n")
            }
        }

        /**
         * The Google Drive account in ApiKeys or, when there's none, the one signed in with [signInDrive]
         */
        @JvmStatic
        fun getDriveRefreshToken(): String {
            if (ApiKeys.REFRESH_TOKEN.isNotEmpty()) {
                return ApiKeys.REFRESH_TOKEN
            }

            return readRefreshToken(TEST_DRIVE_TOKEN_FILE)
                ?: throw IllegalStateException("No Google Drive test account is signed in. Sign one in once with TestAccountSignIn#signInDrive.")
        }

        /**
         * Signs the Drive tests in, like the app's Google Drive backup does: prints an address and a code to enter there, in a browser
         * signed in to the test account, then waits up to about 16 minutes for it. The refresh token is kept outside the repos for
         * [getDriveRefreshToken], and is never printed. Drive's scope (its own files only) doesn't tell the account: sign in
         * to the right one.
         */
        @JvmStatic
        @Throws(InterruptedException::class, IOException::class)
        fun signInDrive() {
            val service = OAuth2Service.instance()
            val userCode: UserCode? = service.getUserCode()

            if (userCode == null || userCode.getUserCode() == null) {
                throw IllegalStateException("Can't get a sign-in code")
            }

            System.out.printf("Sign in to Google Drive: go to %s and enter %s%n", userCode.getVerificationUrl(), userCode.getUserCode())

            val token: AccessToken = service.getAccessTokenWait(userCode.getDeviceCode())
            writeRefreshToken(TEST_DRIVE_TOKEN_FILE, token.getRefreshToken())
            mOAuth2Authorization = String.format("%s %s", token.getTokenType(), token.getAccessToken())

            System.out.printf("Signed in to Google Drive. The token is in %s%n", TEST_DRIVE_TOKEN_FILE)
        }

        @JvmStatic
        fun getOAuth2Authorization(): String {
            mOAuth2Authorization?.let { return it }

            val token: AccessToken? = OAuth2Service.instance().updateAccessToken(getDriveRefreshToken())

            if (token == null) {
                throw IllegalStateException("Token is null")
            }

            if (token.getAccessToken() == null) {
                throw IllegalStateException("Authorization is null")
            }

            mOAuth2Authorization = String.format("%s %s", token.getTokenType(), token.getAccessToken())

            return mOAuth2Authorization!!
        }

        @JvmStatic
        fun urlExists(url: String?): Boolean {
            // disable profiler because it could cause out of memory error
            val response = OkHttpManager.instance(false).doHeadRequest(url!!)
            return response != null && response.isSuccessful
        }
    }
}
