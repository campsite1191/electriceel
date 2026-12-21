package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

import androidx.media3.common.Format
import com.campsite1191.cove.smartyoutubetv2.sabr.protos.misc.FormatId
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.util.ArrayList

open class FormatSelector {
    @JvmField
    val displayName: String
    @JvmField
    val formatIds: MutableList<FormatId> = ArrayList()
    @JvmField
    val formats: MutableList<Format> = ArrayList()
    @JvmField
    val discardMedia: Boolean

    constructor(displayName: String, discardMedia: Boolean) {
        this.displayName = displayName
        this.discardMedia = discardMedia
    }

    constructor(displayName: String, discardMedia: Boolean, vararg formatIds: FormatId?) {
        this.displayName = displayName
        this.discardMedia = discardMedia

        if (formatIds != null) {
            this.formatIds.addAll(formatIds.filterNotNull())
        }
    }

    constructor(displayName: String, discardMedia: Boolean, vararg formats: Format?) {
        this.displayName = displayName
        this.discardMedia = discardMedia

        if (formats != null) {
            for (format in formats) {
                this.formatIds.add(createFormatId(format!!))
            }
            this.formats.addAll(formats.filterNotNull())
        }
    }

    open fun getMimePrefix(): String? {
        return null
    }

    open fun match(formatId: FormatId, mimeType: String?): Boolean {
        return formatIds.contains(formatId)
                || (formatIds.isEmpty() && getMimePrefix() != null && mimeType != null && mimeType.lowercase(java.util.Locale.getDefault()).startsWith(getMimePrefix()!!))
                || Helpers.findFirst(formatIds) { fmt -> fmt.hasItag() && formatId.hasItag() && fmt.getItag() == formatId.getItag() } != null
    }

    open fun isDiscardMedia(): Boolean {
        return discardMedia
    }

    open fun getSelectedFormat(): Format? {
        return if (!formats.isEmpty()) formats.get(0) else null
    }

    open fun getSelectedFormatId(): FormatId? {
        return if (!formatIds.isEmpty()) formatIds.get(0) else null
    }

    companion object {
        private fun createFormatId(format: Format): FormatId {
            val builder = FormatId.newBuilder()
                    .setItag(Helpers.parseInt(format.id))

            val sabrMetadata = SabrFormatMetadata.from(format)

            // ExoPlayer uses -1 for an unset last-modified value. Encoding that
            // sentinel produces an invalid SABR format tuple; protobuf's omitted/0
            // default is what GoogleVideo uses when YouTube does not provide LMT.
            if (sabrMetadata != null && sabrMetadata.lastModified > 0) {
                builder.setLastModified(sabrMetadata.lastModified)
            }

            if (sabrMetadata != null && sabrMetadata.xTags != null && !sabrMetadata.xTags.isEmpty()) {
                builder.setXtags(sabrMetadata.xTags)
            }

            return builder.build()
        }
    }
}
