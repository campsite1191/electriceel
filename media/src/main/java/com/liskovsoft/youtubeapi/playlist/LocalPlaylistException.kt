package com.liskovsoft.youtubeapi.playlist

/**
 * YouTube refused the new playlist of a signed in user, so it was kept on this device only
 */
class LocalPlaylistException(cause: Throwable) : IllegalStateException(cause.message, cause)
