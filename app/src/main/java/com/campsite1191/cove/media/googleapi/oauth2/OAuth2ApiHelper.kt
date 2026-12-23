package com.campsite1191.cove.media.googleapi.oauth2

/**
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device#allowedscopes<br></br>
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device#step-4:-poll-googles-authorization-server
 */
internal object OAuth2ApiHelper {
    const val GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
    const val GRANT_TYPE_REFRESH = "refresh_token"

    // const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.appdata https://www.googleapis.com/auth/drive.file"
    const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val YOUTUBE_SCOPE = "https://www.googleapis.com/auth/youtube https://www.googleapis.com/auth/youtube.readonly"
    const val SIGN_IN_DATA_SCOPE = "email openid profile"
}
