package com.campsite1191.cove.config.prefs

import android.content.Context
import com.campsite1191.cove.R
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.media.mediaserviceinterfaces.data.SponsorSegment
import com.campsite1191.cove.playback.models.controllers.SponsorBlockController.SegmentAction
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each account has its own, except the alt server: the shared modules read it from GlobalPreferences
 */
@Singleton
class SponsorBlockData @Inject constructor(
    @ApplicationContext context: Context,
    private val appPrefs: AppPrefs,
    private val globalPreferences: GlobalPreferences
) : ProfileChangeListener {
    private val colorCategories: MutableSet<String> = LinkedHashSet()
    private val actionsSet: MutableSet<SegmentAction> = LinkedHashSet()
    private var isDontSkipSegmentAgainEnabled = false
    private var isPaidContentNotificationEnabled = false
    private val segmentLocalizedMapping: MutableMap<String, Int> = HashMap()
    private val segmentColorMapping: MutableMap<String, Int> = HashMap()
    private val allCategoriesSet: MutableSet<String> = LinkedHashSet()

    init {
        initLocalizedMapping()
        initColorMapping()
        initAllCategories()
        restoreState()
        appPrefs.addListener(this)
    }

    private fun initLocalizedMapping() {
        segmentLocalizedMapping.clear()
        segmentLocalizedMapping[SponsorSegment.CATEGORY_SPONSOR] = R.string.content_block_sponsor
        segmentLocalizedMapping[SponsorSegment.CATEGORY_INTRO] = R.string.content_block_intro
        segmentLocalizedMapping[SponsorSegment.CATEGORY_OUTRO] = R.string.content_block_outro
        segmentLocalizedMapping[SponsorSegment.CATEGORY_SELF_PROMO] = R.string.content_block_self_promo
        segmentLocalizedMapping[SponsorSegment.CATEGORY_INTERACTION] = R.string.content_block_interaction
        segmentLocalizedMapping[SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC] = R.string.content_block_music_off_topic
        segmentLocalizedMapping[SponsorSegment.CATEGORY_PREVIEW_RECAP] = R.string.content_block_preview_recap
        segmentLocalizedMapping[SponsorSegment.CATEGORY_POI_HIGHLIGHT] = R.string.content_block_highlight
        segmentLocalizedMapping[SponsorSegment.CATEGORY_FILLER] = R.string.content_block_filler
    }

    private fun initColorMapping() {
        segmentColorMapping.clear()
        segmentColorMapping[SponsorSegment.CATEGORY_SPONSOR] = R.color.green
        segmentColorMapping[SponsorSegment.CATEGORY_INTRO] = R.color.cyan
        segmentColorMapping[SponsorSegment.CATEGORY_OUTRO] = R.color.blue
        segmentColorMapping[SponsorSegment.CATEGORY_SELF_PROMO] = R.color.yellow
        segmentColorMapping[SponsorSegment.CATEGORY_INTERACTION] = R.color.magenta
        segmentColorMapping[SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC] = R.color.orange_peel
        segmentColorMapping[SponsorSegment.CATEGORY_PREVIEW_RECAP] = R.color.light_blue
        segmentColorMapping[SponsorSegment.CATEGORY_POI_HIGHLIGHT] = R.color.light_pink
        segmentColorMapping[SponsorSegment.CATEGORY_FILLER] = R.color.electric_violet
    }

    private fun initAllCategories() {
        allCategoriesSet.clear()
        allCategoriesSet.add(SponsorSegment.CATEGORY_SPONSOR)
        allCategoriesSet.add(SponsorSegment.CATEGORY_INTRO)
        allCategoriesSet.add(SponsorSegment.CATEGORY_OUTRO)
        allCategoriesSet.add(SponsorSegment.CATEGORY_INTERACTION)
        allCategoriesSet.add(SponsorSegment.CATEGORY_SELF_PROMO)
        allCategoriesSet.add(SponsorSegment.CATEGORY_MUSIC_OFF_TOPIC)
        allCategoriesSet.add(SponsorSegment.CATEGORY_PREVIEW_RECAP)
        allCategoriesSet.add(SponsorSegment.CATEGORY_POI_HIGHLIGHT)
        allCategoriesSet.add(SponsorSegment.CATEGORY_FILLER)
    }

    fun getLocalizedRes(segmentCategory: String?): Int = requireNotNull(segmentLocalizedMapping[segmentCategory])

    fun getColorRes(segmentCategory: String?): Int = requireNotNull(segmentColorMapping[segmentCategory])

    val allCategories: Set<String> get() = allCategoriesSet.toSet()

    val enabledCategories: Set<String>
        get() {
            val enabledCategories: MutableSet<String> = HashSet()

            for (action in actionsSet) {
                if (action.actionType != ACTION_DO_NOTHING) {
                    enabledCategories.add(action.segmentCategory ?: continue)
                }
            }

            enabledCategories.addAll(colorCategories)

            return enabledCategories.toSet()
        }

    fun enableColorMarker(segmentCategory: String) {
        colorCategories.add(segmentCategory)
        persistState()
    }

    fun disableColorMarker(segmentCategory: String?) {
        colorCategories.remove(segmentCategory)
        persistState()
    }

    fun isColorMarkerEnabled(segmentCategory: String?): Boolean = colorCategories.contains(segmentCategory)

    val isColorMarkersEnabled: Boolean get() = colorCategories.isNotEmpty()

    val actions: Set<SegmentAction> get() = actionsSet.toSet()

    fun getAction(segmentCategory: String?): Int {
        for (action in actionsSet) {
            if (Helpers.equals(action.segmentCategory, segmentCategory)) {
                return action.actionType
            }
        }

        return ACTION_UNDEFINED
    }

    fun setAction(segmentCategory: String?, actionType: Int) {
        for (action in actionsSet) {
            if (Helpers.equals(action.segmentCategory, segmentCategory)) {
                action.actionType = actionType
                break
            }
        }

        persistState()
    }

    val isActionsEnabled: Boolean
        get() {
            for (action in actionsSet) {
                if (action.actionType != ACTION_DO_NOTHING) {
                    return true
                }
            }

            return false
        }

    fun isDontSkipSegmentAgainEnabled(): Boolean = isDontSkipSegmentAgainEnabled

    fun applyDontSkipSegmentAgainEnabled(enabled: Boolean) {
        isDontSkipSegmentAgainEnabled = enabled
        persistState()
    }

    fun isPaidContentNotificationEnabled(): Boolean = isPaidContentNotificationEnabled

    fun applyPaidContentNotificationEnabled(enabled: Boolean) {
        isPaidContentNotificationEnabled = enabled
        persistState()
    }

    var ignoredDurationMs: Long = 0
        private set

    fun applyIgnoredDurationMs(durationMs: Long) {
        ignoredDurationMs = durationMs
        persistState()
    }

    fun isAltServerEnabled(): Boolean = globalPreferences.contentBlockAltServerEnabled

    fun enableAltServer(enabled: Boolean) {
        globalPreferences.contentBlockAltServerEnabled = enabled
    }

    private fun restoreState() {
        val data = appPrefs.getProfileData(SPONSOR_BLOCK_DATA)

        val split = Helpers.splitData(data)

        // index 0: the removed global switch
        // categories: index 2
        // don't skip segment
        // colorMarkers: index 4
        val savedActions = Helpers.parseStr(split, 6)
        val savedColorCategories = Helpers.parseStr(split, 7)
        isDontSkipSegmentAgainEnabled = Helpers.parseBoolean(split, 8, true)
        // excluded channels: index 9 (removed)
        isPaidContentNotificationEnabled = Helpers.parseBoolean(split, 10, true)
        ignoredDurationMs = Helpers.parseLong(split, 11, 5_000L)

        colorCategories.clear()

        if (savedColorCategories != null) {
            colorCategories.addAll(requireNotNull(Helpers.splitArray(savedColorCategories)).toList())
        } else {
            colorCategories.addAll(allCategoriesSet)
        }

        // Another account's are left otherwise
        actionsSet.clear()

        if (savedActions != null) {
            for (action in requireNotNull(Helpers.splitArray(savedActions))) {
                val segmentAction = SegmentAction.from(action)

                if (segmentAction != null) {
                    actionsSet.add(segmentAction)
                }
            }
        }

        // Easy add new segments
        for (segmentCategory in allCategoriesSet) {
            if (getAction(segmentCategory) == ACTION_UNDEFINED) {
                actionsSet.add(SegmentAction.from(segmentCategory, getDefaultAction(segmentCategory)))
            }
        }
    }

    private fun persistState() {
        val savedColorCategories = Helpers.mergeArray(*colorCategories.toTypedArray())
        val savedActions = Helpers.mergeArray(*actionsSet.toTypedArray())

        appPrefs.setProfileData(
            SPONSOR_BLOCK_DATA,
            Helpers.mergeData(
                null, null, null, null,
                null, null, savedActions, savedColorCategories, isDontSkipSegmentAgainEnabled,
                null, isPaidContentNotificationEnabled, ignoredDurationMs
            )
        )
    }

    /**
     * The account (or the per account switch) has changed, the values are the new account's
     */
    override fun onProfileChanged() {
        restoreState()
    }

    override fun onProfileDataSynced(keys: Set<String>) {
        if (keys.contains(SPONSOR_BLOCK_DATA)) {
            onProfileChanged()
        }
    }

    companion object {
        const val ACTION_UNDEFINED = -1
        const val ACTION_SKIP_ONLY = 0
        const val ACTION_SKIP_WITH_TOAST = 1
        const val ACTION_SHOW_DIALOG = 2
        const val ACTION_DO_NOTHING = 3
        const val SPONSOR_BLOCK_DATA = "content_block_data"

        /**
         * The action of a category the settings never had: a dialog for the ones the user picks to skip, skipping for the rest.
         * Filler does nothing: it's very extreme and recommended to be left off.
         */
        private fun getDefaultAction(segmentCategory: String): Int = when (segmentCategory) {
            SponsorSegment.CATEGORY_INTRO,
            SponsorSegment.CATEGORY_PREVIEW_RECAP,
            SponsorSegment.CATEGORY_POI_HIGHLIGHT -> ACTION_SHOW_DIALOG

            SponsorSegment.CATEGORY_FILLER -> ACTION_DO_NOTHING

            else -> ACTION_SKIP_WITH_TOAST
        }
    }
}
