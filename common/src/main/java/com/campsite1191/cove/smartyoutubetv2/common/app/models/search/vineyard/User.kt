package com.campsite1191.cove.smartyoutubetv2.common.app.models.search.vineyard

import android.os.Parcel
import android.os.Parcelable

class User : Parcelable {
    @JvmField
    var username: String? = null

    @JvmField
    var following: Int = 0

    @JvmField
    var followerCount: Int = 0

    @JvmField
    var verified: Int = 0

    @JvmField
    var description: String? = null

    @JvmField
    var avatarUrl: String? = null

    @JvmField
    var twitterId: Int = 0

    @JvmField
    var userId: String? = null

    @JvmField
    var twitterConnected: Int = 0

    @JvmField
    var likeCount: Int = 0

    @JvmField
    var facebookConnected: Int = 0

    @JvmField
    var postCount: Int = 0

    @JvmField
    var phoneNumber: String? = null

    @JvmField
    var location: String? = null

    @JvmField
    var followingCount: Int = 0

    @JvmField
    var email: String? = null

    @JvmField
    var error: String? = null

    constructor()

    protected constructor(inParcel: Parcel) {
        username = inParcel.readString()
        following = inParcel.readInt()
        followerCount = inParcel.readInt()
        verified = inParcel.readInt()
        description = inParcel.readString()
        avatarUrl = inParcel.readString()
        twitterId = inParcel.readInt()
        userId = inParcel.readString()
        twitterConnected = inParcel.readInt()
        likeCount = inParcel.readInt()
        facebookConnected = inParcel.readInt()
        postCount = inParcel.readInt()
        phoneNumber = inParcel.readString()
        location = inParcel.readString()
        followingCount = inParcel.readInt()
        email = inParcel.readString()
        error = inParcel.readString()
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(username)
        dest.writeInt(following)
        dest.writeInt(followerCount)
        dest.writeInt(verified)
        dest.writeString(description)
        dest.writeString(avatarUrl)
        dest.writeInt(twitterId)
        dest.writeString(userId)
        dest.writeInt(twitterConnected)
        dest.writeInt(likeCount)
        dest.writeInt(facebookConnected)
        dest.writeInt(postCount)
        dest.writeString(phoneNumber)
        dest.writeString(location)
        dest.writeInt(followingCount)
        dest.writeString(email)
        dest.writeString(error)
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o == null || javaClass != o.javaClass) return false

        val user = o as User

        if (following != user.following) return false
        if (followerCount != user.followerCount) return false
        if (verified != user.verified) return false
        if (twitterId != user.twitterId) return false
        if (twitterConnected != user.twitterConnected) return false
        if (likeCount != user.likeCount) return false
        if (facebookConnected != user.facebookConnected) return false
        if (postCount != user.postCount) return false
        if (followingCount != user.followingCount) return false
        if (username != user.username) return false
        if (description != user.description) return false
        if (avatarUrl != user.avatarUrl) return false
        if (userId != user.userId) return false
        if (phoneNumber != user.phoneNumber) return false
        if (location != user.location) return false
        if (email != user.email) return false
        return error == user.error
    }

    override fun hashCode(): Int {
        var result = username?.hashCode() ?: 0
        result = 31 * result + following
        result = 31 * result + followerCount
        result = 31 * result + verified
        result = 31 * result + (description?.hashCode() ?: 0)
        result = 31 * result + (avatarUrl?.hashCode() ?: 0)
        result = 31 * result + twitterId
        result = 31 * result + (userId?.hashCode() ?: 0)
        result = 31 * result + twitterConnected
        result = 31 * result + likeCount
        result = 31 * result + facebookConnected
        result = 31 * result + postCount
        result = 31 * result + (phoneNumber?.hashCode() ?: 0)
        result = 31 * result + (location?.hashCode() ?: 0)
        result = 31 * result + followingCount
        result = 31 * result + (email?.hashCode() ?: 0)
        result = 31 * result + (error?.hashCode() ?: 0)
        return result
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<User> = object : Parcelable.Creator<User> {
            override fun createFromParcel(source: Parcel): User = User(source)

            override fun newArray(size: Int): Array<User?> = arrayOfNulls(size)
        }
    }
}
