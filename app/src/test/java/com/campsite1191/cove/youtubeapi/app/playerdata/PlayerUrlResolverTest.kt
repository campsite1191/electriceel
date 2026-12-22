package com.campsite1191.cove.media.youtubeapi.app.playerdata

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerUrlResolverTest {
    @Test
    fun webClientUsesMainPlayerForNChallenge() {
        assertEquals(MAIN_PLAYER, PlayerUrlResolver.resolve(TV_PLAYER, AppClient.WEB_EMBED))
    }

    @Test
    fun tvClientKeepsTvPlayerForNChallenge() {
        assertEquals(TV_PLAYER, PlayerUrlResolver.resolve(TV_PLAYER, AppClient.TV))
    }

    @Test
    fun mainPlayerIsNotRewritten() {
        assertEquals(MAIN_PLAYER, PlayerUrlResolver.resolve(MAIN_PLAYER, AppClient.WEB))
    }

    @Test
    fun es6TvVariantAlsoMapsToV8CompatibleMainPlayer() {
        val es6TvPlayer =
            "https://www.youtube.com/s/player/e937390a/tv-player-es6-tcl.vflset/tv-player-es6-tcl.js"

        assertEquals(MAIN_PLAYER, PlayerUrlResolver.resolve(es6TvPlayer, AppClient.WEB_SAFARI))
    }

    companion object {
        private const val TV_PLAYER =
            "https://www.youtube.com/s/player/e937390a/tv-player-ias.vflset/tv-player-ias.js"
        private const val MAIN_PLAYER =
            "https://www.youtube.com/s/player/e937390a/player_ias.vflset/en_US/base.js"
    }
}
