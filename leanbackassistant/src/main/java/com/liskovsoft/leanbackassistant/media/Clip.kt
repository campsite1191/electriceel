package com.liskovsoft.leanbackassistant.media

import android.os.Parcel
import android.os.Parcelable
import androidx.tvprovider.media.tv.BasePreviewProgram.AspectRatio
import java.net.URI
import java.net.URISyntaxException

/**
 * Clip class represents video entity with title, description, image thumbs and video url.
 */
class Clip : Parcelable {
    val clipId: String?
    val contentId: String?
    val title: String?
    val description: String?
    val durationMs: Long
    internal val backgroundImageUrl: String?
    val cardImageUrl: String?
    val videoUrl: String?
    val previewVideoUrl: String?
    val isVideoProtected: Boolean
    val isLive: Boolean
    private val category: String?
    @get:AspectRatio
    val aspectRatio: Int
    var programId: Long = -1
    private var viewCount = 0

    internal constructor(
        title: String?,
        description: String?,
        durationMs: Long,
        backgroundImageUrl: String?,
        cardImageUrl: String?,
        videoUrl: String?,
        previewVideoUrl: String?,
        isVideoProtected: Boolean,
        isLive: Boolean,
        category: String?,
        clipId: String?,
        contentId: String?,
        aspectRatio: Int
    ) {
        this.clipId = clipId
        this.contentId = contentId
        this.title = title
        this.description = description
        this.durationMs = durationMs
        this.backgroundImageUrl = backgroundImageUrl
        this.cardImageUrl = cardImageUrl
        this.videoUrl = videoUrl
        this.previewVideoUrl = previewVideoUrl
        this.isVideoProtected = isVideoProtected
        this.isLive = isLive
        this.category = category
        this.aspectRatio = aspectRatio
    }

    private constructor(parcel: Parcel) {
        clipId = parcel.readString()
        contentId = parcel.readString()
        title = parcel.readString()
        description = parcel.readString()
        durationMs = parcel.readLong()
        backgroundImageUrl = parcel.readString()
        cardImageUrl = parcel.readString()
        videoUrl = parcel.readString()
        previewVideoUrl = parcel.readString()
        isVideoProtected = parcel.readByte() == 1.toByte()
        isLive = parcel.readByte() == 1.toByte()
        category = parcel.readString()
        aspectRatio = 0
        programId = parcel.readLong()
        viewCount = parcel.readInt()
    }

    internal fun getBackgroundImageURI(): URI? {
        return try {
            URI(backgroundImageUrl)
        } catch (e: URISyntaxException) {
            null
        }
    }

    internal fun getCardImageURI(): URI? {
        return try {
            URI(cardImageUrl)
        } catch (e: URISyntaxException) {
            null
        }
    }

    internal fun incrementViewCount(): Int {
        return ++viewCount
    }

    internal fun setViewCount(viewCount: Int) {
        this.viewCount = viewCount
    }

    override fun describeContents(): Int {
        return 0
    }

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(clipId)
        dest.writeString(contentId)
        dest.writeString(title)
        dest.writeString(description)
        dest.writeLong(durationMs)
        dest.writeString(backgroundImageUrl)
        dest.writeString(cardImageUrl)
        dest.writeString(videoUrl)
        dest.writeString(previewVideoUrl)
        dest.writeByte((if (isVideoProtected) 1 else 0).toByte())
        dest.writeByte((if (isLive) 1 else 0).toByte())
        dest.writeString(category)
        dest.writeLong(programId)
        dest.writeInt(viewCount)
    }

    override fun toString(): String {
        return "Clip{" +
                "clipId=$clipId" +
                ", contentId='$contentId'" +
                ", title='$title'" +
                ", videoUrl='$videoUrl'" +
                ", backgroundImageUrl='$backgroundImageUrl'" +
                ", backgroundImageURI='${getBackgroundImageURI()}'" +
                ", cardImageUrl='$cardImageUrl'" +
                ", aspectRatio='$aspectRatio'" +
                ", programId='$programId'" +
                ", viewCount='$viewCount'" +
                '}'
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<Clip> = object : Parcelable.Creator<Clip> {
            override fun createFromParcel(source: Parcel): Clip {
                return Clip(source)
            }

            override fun newArray(size: Int): Array<Clip?> {
                return arrayOfNulls(size)
            }
        }
    }
}
