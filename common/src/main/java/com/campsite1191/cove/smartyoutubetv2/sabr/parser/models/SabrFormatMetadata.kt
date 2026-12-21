package com.campsite1191.cove.smartyoutubetv2.sabr.parser.models

import android.os.Parcel
import android.os.Parcelable
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import java.util.Objects

/** Carries YouTube's SABR format discriminator through ExoPlayer track selection. */
class SabrFormatMetadata(
    @JvmField val xTags: String?,
    @JvmField val audioTrackId: String?,
    @JvmField val lastModified: Long,
    @JvmField val isDrc: Boolean,
    @JvmField val isVb: Boolean,
    /** AI-upscaled video (super resolution): the server's upscale of a lower resolution, marked 'sr=1' in the xTags. */
    @JvmField val isSr: Boolean = false
) : Metadata.Entry {
    constructor(xTags: String?, audioTrackId: String?) : this(xTags, audioTrackId, Format.NO_VALUE.toLong(), false, false)

    constructor(xTags: String?, audioTrackId: String?, lastModified: Long, isDrc: Boolean, isVb: Boolean) :
            this(xTags, audioTrackId, lastModified, isDrc, isVb, false)

    private constructor(parcel: Parcel) : this(
        parcel.readString(),
        parcel.readString(),
        parcel.readLong(),
        parcel.readInt() != 0,
        parcel.readInt() != 0,
        parcel.readInt() != 0
    )

    // Parcelable (Media3's Metadata.Entry no longer extends it, but Format's bundle round-trip uses it)
    fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(xTags)
        dest.writeString(audioTrackId)
        dest.writeLong(lastModified)
        dest.writeInt(if (isDrc) 1 else 0)
        dest.writeInt(if (isVb) 1 else 0)
        dest.writeInt(if (isSr) 1 else 0)
    }

    fun describeContents(): Int {
        return 0
    }

    override fun equals(obj: Any?): Boolean {
        return this === obj || obj is SabrFormatMetadata
                && Objects.equals(xTags, obj.xTags)
                && Objects.equals(audioTrackId, obj.audioTrackId)
                && lastModified == obj.lastModified
                && isDrc == obj.isDrc
                && isVb == obj.isVb
                && isSr == obj.isSr
    }

    override fun hashCode(): Int {
        return Objects.hash(xTags, audioTrackId, lastModified, isDrc, isVb, isSr)
    }

    companion object {
        /** The SABR metadata of a format, or null when it carries none. */
        @JvmStatic
        fun from(format: Format): SabrFormatMetadata? {
            if (format.metadata == null) {
                return null
            }

            for (i in 0 until format.metadata!!.length()) {
                val entry = format.metadata!!.get(i)

                if (entry is SabrFormatMetadata) {
                    return entry
                }
            }

            return null
        }

        @JvmField
        val CREATOR: Parcelable.Creator<SabrFormatMetadata> = object : Parcelable.Creator<SabrFormatMetadata> {
            override fun createFromParcel(parcel: Parcel): SabrFormatMetadata {
                return SabrFormatMetadata(parcel)
            }

            override fun newArray(size: Int): Array<SabrFormatMetadata?> {
                return arrayOfNulls(size)
            }
        }
    }
}
