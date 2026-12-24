package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.di.HideContentDataEntryPoint
import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServiceData

/**
 * Marks or hides the videos of Home in a category: music, gaming, sports, news or tech, by the category the uploader picked
 * or a topic YouTube finds in the video (see VideoCategoryManager). Only with the user's own Data API key.<br></br>
 * Home only: the categories are looked up there alone. Shown by default, hidden while the Hide content option it replaces
 * is checked. Picking a mode unchecks it.<br></br>
 * Each category is saved apart, under its own name. Each account has its own values.
 */
class CategoryFilterData internal constructor(context: Context, private val index: Int) : SectionFilterData(context, KEYS[index]) {
    private val appContext: Context = context.applicationContext

    /**
     * Hidden while the Hide content option it replaces is checked (each account has its own),
     * shown otherwise: a category is a kind of content someone may want as it is
     */
    override val defaultMode: Int get() = if (MediaServiceData.instance().isContentHiddenInSettings(HIDDEN_CONTENT[index])) {
        SectionFilterData.MODE_HIDE
    } else {
        SectionFilterData.MODE_SHOW
    }

    /**
     * The picked mode is the one in use from now on: the Hide content option it replaces is unchecked
     */
    override fun onModePicked() {
        if (MediaServiceData.instance().isContentHiddenInSettings(HIDDEN_CONTENT[index])) {
            HideContentDataEntryPoint.from(appContext).setContentHidden(HIDDEN_CONTENT[index], false)
        }
    }

    override fun isFilteredSection(sectionId: Int): Boolean = sectionId == MediaGroup.TYPE_HOME

    val titleResId: Int get() = TITLES[index]

    val descResId: Int get() = DESCRIPTIONS[index]

    val markDescResId: Int get() = MARK_DESCRIPTIONS[index]

    /**
     * The label of a marked video
     */
    val labelResId: Int get() = LABELS[index]

    companion object {
        // The names the categories are saved under. Don't change them.
        const val MUSIC_KEY = "MusicCategoryData"
        const val GAMING_KEY = "GamingCategoryData"
        const val SPORTS_KEY = "SportsCategoryData"
        const val NEWS_KEY = "NewsCategoryData"
        const val TECH_KEY = "TechCategoryData"

        // By the index of the category: music, gaming, sports, news and tech, in the order of the settings.
        // A video's category marks are bits by this index (see Video.categoryMarks).
        internal val KEYS = arrayOf(MUSIC_KEY, GAMING_KEY, SPORTS_KEY, NEWS_KEY, TECH_KEY)

        // The Hide content option each category replaces
        private val HIDDEN_CONTENT = intArrayOf(
            MediaServiceData.CONTENT_MUSIC_HOME,
            MediaServiceData.CONTENT_GAMING_HOME,
            MediaServiceData.CONTENT_SPORTS_HOME,
            MediaServiceData.CONTENT_NEWS_HOME,
            MediaServiceData.CONTENT_TECH_HOME
        )
        private val TITLES = intArrayOf(
            R.string.categories_music,
            R.string.categories_gaming,
            R.string.categories_sports,
            R.string.categories_news,
            R.string.categories_tech
        )
        private val DESCRIPTIONS = intArrayOf(
            R.string.categories_music_desc,
            R.string.categories_gaming_desc,
            R.string.categories_sports_desc,
            R.string.categories_news_desc,
            R.string.categories_tech_desc
        )
        private val MARK_DESCRIPTIONS = intArrayOf(
            R.string.categories_music_mark_desc,
            R.string.categories_gaming_mark_desc,
            R.string.categories_sports_mark_desc,
            R.string.categories_news_mark_desc,
            R.string.categories_tech_mark_desc
        )

        // The label of a marked video: the title, unless it's too long for a card
        private val LABELS = intArrayOf(
            R.string.categories_music,
            R.string.categories_gaming,
            R.string.categories_sports,
            R.string.news_label,
            R.string.tech_label
        )
    }
}
