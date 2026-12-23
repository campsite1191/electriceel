package com.campsite1191.cove.media.youtubeapi.search

import com.campsite1191.cove.media.youtubeapi.service.internal.MediaServicePrefs
import com.campsite1191.cove.util.helpers.Helpers

internal object SearchTagStorage : MediaServicePrefs.ProfileChangeListener {
    const val SEARCH_TAG_DATA = "search_tag_data"
    private val _tags: MutableList<String> = Helpers.createSafeLRUList(50)

    val tags: List<String>
        get() = _tags.reversed()

    init {
        MediaServicePrefs.addListener(this)
        restoreData()
    }

    fun saveTag(tag: String?) {
        if (tag == null) {
            return
        }

        _tags.add(tag)

        persistData()
    }

    fun removeTag(tag: String?) {
        if (tag == null) {
            return
        }

        _tags.remove(tag)

        persistData()
    }

    fun clear() {
        _tags.clear()

        persistData()
    }

    override fun onProfileChanged() {
        restoreData()
    }

    /**
     * The tags were changed by another device (see ServiceProfileData): taken, and saved again
     */
    fun onDataSynced(data: String?) {
        restoreData(data)
        persistData()
    }

    private fun restoreData() {
        restoreData(MediaServicePrefs.getProfileData(SEARCH_TAG_DATA))
    }

    private fun restoreData(data: String?) {
        _tags.clear()

        val split = Helpers.splitData(data)

        val tags = Helpers.parseStrList(split, 0)

        _tags.addAll(tags)
    }

    private fun persistData() {
        MediaServicePrefs.setProfileData(SEARCH_TAG_DATA, Helpers.mergeData(_tags))
    }
}
