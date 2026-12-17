package com.liskovsoft.leanbackassistant.search

import android.annotation.TargetApi
import android.app.SearchManager

@TargetApi(21)
class MockDatabase {
    companion object {
        const val KEY_NAME = SearchManager.SUGGEST_COLUMN_TEXT_1
        const val KEY_DESCRIPTION = SearchManager.SUGGEST_COLUMN_TEXT_2
        const val KEY_ICON = SearchManager.SUGGEST_COLUMN_RESULT_CARD_IMAGE
        const val KEY_DATA_TYPE = SearchManager.SUGGEST_COLUMN_CONTENT_TYPE
        const val KEY_IS_LIVE = SearchManager.SUGGEST_COLUMN_IS_LIVE
        const val KEY_VIDEO_WIDTH = SearchManager.SUGGEST_COLUMN_VIDEO_WIDTH
        const val KEY_VIDEO_HEIGHT = SearchManager.SUGGEST_COLUMN_VIDEO_HEIGHT
        const val KEY_AUDIO_CHANNEL_CONFIG = SearchManager.SUGGEST_COLUMN_AUDIO_CHANNEL_CONFIG
        const val KEY_PURCHASE_PRICE = SearchManager.SUGGEST_COLUMN_PURCHASE_PRICE
        const val KEY_RENTAL_PRICE = SearchManager.SUGGEST_COLUMN_RENTAL_PRICE
        const val KEY_RATING_STYLE = SearchManager.SUGGEST_COLUMN_RATING_STYLE
        const val KEY_RATING_SCORE = SearchManager.SUGGEST_COLUMN_RATING_SCORE
        const val KEY_PRODUCTION_YEAR = SearchManager.SUGGEST_COLUMN_PRODUCTION_YEAR
        const val KEY_COLUMN_DURATION = SearchManager.SUGGEST_COLUMN_DURATION
        const val KEY_ACTION = SearchManager.SUGGEST_COLUMN_INTENT_ACTION
    }
}
