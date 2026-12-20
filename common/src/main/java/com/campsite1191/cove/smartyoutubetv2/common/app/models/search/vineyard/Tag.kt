package com.campsite1191.cove.smartyoutubetv2.common.app.models.search.vineyard

import android.os.Parcel
import android.os.Parcelable
import androidx.annotation.NonNull
import java.util.ArrayList

class Tag : Comparable<Tag>, Parcelable {
    @JvmField
    var tagId: Long = 0

    @JvmField
    var tag: String? = null

    @JvmField
    var postCount: Long = 0

    constructor()

    constructor(tag: String?) {
        this.tag = tag
    }

    protected constructor(inParcel: Parcel) {
        tagId = inParcel.readLong()
        tag = inParcel.readString()
        postCount = inParcel.readLong()
    }

    override fun compareTo(@NonNull another: Tag): Int = (postCount - another.postCount).toInt()

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeLong(tagId)
        dest.writeString(tag)
        dest.writeLong(postCount)
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o == null || javaClass != o.javaClass) return false

        val tag1 = o as Tag

        if (tagId != tag1.tagId) return false
        if (postCount != tag1.postCount) return false
        return tag == tag1.tag
    }

    override fun hashCode(): Int {
        var result = (tagId xor (tagId ushr 32)).toInt()
        result = 31 * result + (tag?.hashCode() ?: 0)
        result = 31 * result + (postCount xor (postCount ushr 32)).toInt()
        return result
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<Tag> = object : Parcelable.Creator<Tag> {
            override fun createFromParcel(source: Parcel): Tag = Tag(source)

            override fun newArray(size: Int): Array<Tag?> = arrayOfNulls(size)
        }

        @JvmStatic
        fun from(tags: List<String>?): List<Tag>? {
            if (tags.isNullOrEmpty()) {
                return null
            }

            val result = ArrayList<Tag>()

            for (tag in tags) {
                result.add(Tag(tag))
            }

            return result
        }
    }
}
