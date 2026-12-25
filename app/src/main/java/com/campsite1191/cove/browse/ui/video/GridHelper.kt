package com.campsite1191.cove.browse.ui.video

import com.campsite1191.cove.browse.adapter.VideoGroupObjectAdapter
import com.campsite1191.cove.model.VideoGroup
import com.campsite1191.cove.util.helpers.Helpers

class GridHelper private constructor() {
    fun interface RowFreezer {
        fun freeze(freeze: Boolean)
    }

    companion object {
        const val MIN_ADAPTER_SIZE = 6

        fun findRelatedAdapter(
            mediaGroupAdapters: Map<Int, VideoGroupObjectAdapter>?,
            group: VideoGroup?,
            freezer: RowFreezer
        ): VideoGroupObjectAdapter? {
            if (group == null || mediaGroupAdapters == null) {
                return null
            }

            val mediaGroupId = group.id
            var existingAdapter = mediaGroupAdapters[mediaGroupId]

            // Find out could we continue an existing one (vertical scroll YouTube layout)
            if (existingAdapter == null) {
                val minAdapterSize = MIN_ADAPTER_SIZE

                for (adapter in mediaGroupAdapters.values) {
                    if (canMergeWithGroup(adapter, group)) {
                        // Remain other rows of the same type untitled (usually the such rows share the same titles)
                        group.title = null

                        if (adapter.size() < minAdapterSize && group.size < minAdapterSize) {
                            val missingCount = minAdapterSize - adapter.size()
                            if (group.size > missingCount) {
                                // Split the group to match 'minAdapterSize'
                                val missingGroup = VideoGroup.from(group.videos.subList(0, missingCount))
                                missingGroup.id = missingGroup.hashCode()
                                group.removeAllBefore(missingCount)
                                freezer.freeze(true)
                                adapter.add(missingGroup)
                                freezer.freeze(false)
                            } else {
                                existingAdapter = adapter // continue inside a caller
                            }
                            break
                        }
                    }
                }
            }

            return existingAdapter
        }

        private fun canMergeWithGroup(adapter: VideoGroupObjectAdapter, group: VideoGroup): Boolean {
            if (adapter.isEmpty()) {
                return false
            }

            val lastGroup = adapter.all.get(adapter.size() - 1).group
            return lastGroup != null &&
                lastGroup.mediaGroup != null &&
                lastGroup.mediaGroup?.nextPageKey == null &&
                group.mediaGroup != null &&
                group.mediaGroup?.nextPageKey == null &&
                lastGroup.type == group.type &&
                lastGroup.isShorts() == group.isShorts() &&
                (Helpers.equals(lastGroup.title, group.title) || lastGroup.title == null)
        }
    }
}
