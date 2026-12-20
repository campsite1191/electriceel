package com.campsite1191.cove.smartyoutubetv2.common.app.models.errors

/**
 * Data of the pinned "Update" section: the new version and its changelog, and the install action.<br/>
 * A type of its own so the views can tell the long changelog from the short error messages: they show Install update at the top,
 * then the heading and the changes apart, left-justified, the changes scrolled.
 */
abstract class UpdateFoundData : ErrorFragmentData {
    /**
     * The app and its new version, e.g. "Electric Eel 32.80.9.2 Changelog"
     */
    abstract val title: String?

    /**
     * The changes of each version newer than the installed one, under its name, the newest first, never null: each version is shown
     * as its name, its changes under it, and an empty line before the next version
     */
    abstract val changesByVersion: Map<String, List<String>>

    /**
     * The heading and the changes as one text: each version's name, then its changes a line each, an empty line between versions
     */
    override val message: String
        get() {
            val message = StringBuilder(title).append(':')

            var isFirst = true

            for ((versionName, changes) in changesByVersion) {
                message.append(if (isFirst) "\n" else "\n\n").append(versionName)
                isFirst = false

                for (change in changes) {
                    message.append('\n').append(CHANGE_PREFIX).append(change)
                }
            }

            return message.toString()
        }

    companion object {
        /**
         * Before each change where the changes are lines of a text
         */
        const val CHANGE_PREFIX = "- "
    }
}
