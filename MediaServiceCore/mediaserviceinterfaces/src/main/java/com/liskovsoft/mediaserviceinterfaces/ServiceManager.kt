package com.liskovsoft.mediaserviceinterfaces

@JvmSuppressWildcards
interface ServiceManager {
    fun getSignInService(): SignInService
    fun getRemoteControlService(): RemoteControlService
    fun getContentService(): ContentService
    fun getMediaItemService(): MediaItemService
    fun getLiveChatService(): LiveChatService
    fun getCommentsService(): CommentsService
    fun getNotificationsService(): NotificationsService
    fun getChannelGroupService(): ChannelGroupService
    fun invalidateCache()

    /**
     * The formats kept are dropped: the next fetch of a video asks for them again (e.g. a reload that would get the same URLs)
     */
    fun invalidateFormatCache()
    fun refreshCacheIfNeeded()

    /**
     * In the background: gets ready what the first video's formats wait for (e.g. while the user browses). With one running already,
     * only the video's subtitle languages are checked.
     *
     * @param videoId of a video that likely has subtitles (e.g. the first one shown), null when there's none
     */
    fun warmUpPlayback(videoId: String?)

    /**
     * The next video's formats would wait for a poToken being made (e.g. the one in use expired). That's slow, and mostly on the main
     * thread.
     */
    fun isPoTokenToMake(): Boolean

    /**
     * The poToken in use expires soon, or BotGuard's cooldown is up: it's made again in the background now, as after a fetch, not by the
     * next video's fetch (e.g. as the app comes back after hours). Not while a video starts: then once it ends.
     */
    fun refreshPoTokenIfDue()

    /**
     * A poToken make that couldn't connect since this was last asked, e.g. "TLS failed (www.google.com)": BotGuard's requests go to
     * www.youtube.com and www.google.com, and a network may block one. It isn't made again for a while, the fetches not waiting for a
     * make that fails the same way. Null for none.
     */
    fun takePoTokenNetworkFailure(): String?

    /**
     * The TV poToken's make can't connect (e.g. BotGuard's server refused it, its TLS failed): made again now, it would fail the same way
     */
    fun isPoTokenMakeUnreachable(): Boolean

    /**
     * The player's data is due its refresh, or past it (e.g. the app browsed for long without a video): the next video may load a new
     * player, which is slow on a slow device. A warm-up refreshes it (see #warmUpPlayback).
     */
    fun isPlayerDataToRefresh(): Boolean

    /**
     * A video start begins (true) or ends, in any outcome (false): while one runs, a poToken refresh that falls due waits for its end,
     * as it runs on the main thread mostly. Called on any thread. A start told as running for a minute is taken as ended.
     */
    fun setStartInProgress(inProgress: Boolean)
    fun switchNextClient()

    /**
     * As #switchNextClient, telling what it did: the client's poToken may be made again instead, the client staying
     *
     * @return the client tried next when that's another one, e.g. WEB; null when it stays the one before, its poToken reset
     */
    fun switchNextClientOrPoToken(): String?
    fun switchNextClientNow()

    /**
     * The client's SABR stream held back the media pending its poToken's attestation, past its grace period (the attestation wall): it's
     * asked after the order's others for a while, in this run and the ones after it
     *
     * @param clientName one of the order's, e.g. WEB: another changes nothing
     */
    fun onAttestationWall(clientName: String?)

    /**
     * The client asked for a sign-in, not for the viewer's age, of a video another client then played, lately: YouTube's bot check
     * refuses the session on it, and the fetches ask it after the others for a while
     *
     * @param clientName one of the order's, e.g. VISIONOS: false for another
     */
    fun isClientAtBotCheck(clientName: String?): Boolean

    /**
     * The clients at the bot check now (see #isClientAtBotCheck), and since when, e.g. "TV, TV_SAMSUNG at the bot check 3 min ago": why
     * the run's fetches go to another client than the order's first. Null for none.
     */
    fun describeClientsAtBotCheck(): String?
    fun resetClient()

    /**
     * The video's formats are fetched again, asked of the client first and of the order's others after it (e.g. a client picked in the
     * player). For that video only, till another one is picked, it's cleared (see #clearPickedClient), or the client is switched past it
     * (see #switchNextClient).
     *
     * @param clientName one of the order's, e.g. WEB: another changes nothing
     */
    fun pickClient(videoId: String?, clientName: String?)

    /**
     * The videos are asked of the order's clients again (see #pickClient)
     */
    fun clearPickedClient()
    fun switchNextSubsFormat()
    fun reloadPlayerResponse(videoId: String?, reloadPlaybackToken: String?)

    /**
     * The SABR server rejected the poToken the video streamed with (attestation required): the next player request for the video
     * goes without it when the client can
     *
     * @param clientName of the video's formats, e.g. TV
     * @return false when the client can't go on without its poToken
     */
    fun rejectPoToken(clientName: String?): Boolean

    /**
     * Off (e.g. Child mode): the videos are fetched without the account, so the ones only a signed in adult may watch (18+) aren't played.
     * On by default. Called before each video's formats are fetched.
     */
    fun allowRestrictedVideos(allow: Boolean)
}
