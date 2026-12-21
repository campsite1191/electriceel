package com.campsite1191.cove.media.youtubeapi.app.playerdata

import com.campsite1191.cove.media.youtubeapi.common.helpers.AppClient

class PlayerUrlResolver private constructor() {
    companion object {
        private const val TV_PLAYER_PATH = "/tv-player-"
        private const val MAIN_PLAYER_PATH = "/player_ias.vflset/en_US/base.js"

        @JvmStatic
        fun resolve(playerUrl: String?, client: AppClient?): String? {
            if (playerUrl == null || client == null || client.isTVClient || !playerUrl.contains(TV_PLAYER_PATH)) {
                return playerUrl
            }

            val playerVariantStart = playerUrl.indexOf(TV_PLAYER_PATH)
            return playerUrl.substring(0, playerVariantStart) + MAIN_PLAYER_PATH
        }
    }
}
