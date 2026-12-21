package com.campsite1191.cove.smartyoutubetv2.common.autoframerate.internal

import android.os.Parcel
import android.os.Parcelable

/**
 * Convenience class to hold [DisplayHolder] Display object.
 */
class DisplayHolder {
    /**
     * Stub method to create the ModeInstance. In real world we need not to do it here.
     * @param modeId Mode Id
     * @param width Display mode's width
     * @param height Display mode's height
     * @param refreshRate Display mode's refresh rate
     *
     * @return [Mode] instance object.
     */
    fun getModeInstance(modeId: Int, width: Int, height: Int, refreshRate: Float): Mode =
        Mode(modeId, width, height, refreshRate)

    /**
     * Inner class [Mode] holds the mode information.
     */
    class Mode(
        val modeId: Int,
        val physicalWidth: Int,
        val physicalHeight: Int,
        val refreshRate: Float
    ) : Parcelable, Comparable<Mode> {
        private constructor(parcel: Parcel) : this(
            parcel.readInt(), parcel.readInt(), parcel.readInt(), parcel.readFloat()
        )

        override fun hashCode(): Int {
            var result = 1
            result = 31 * result + modeId
            result = 31 * result + physicalHeight
            result = 31 * result + physicalWidth
            result = 31 * result + java.lang.Float.floatToIntBits(refreshRate)
            return result
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) {
                return true
            }
            if (other == null || javaClass != other.javaClass) {
                return false
            }

            val mode = other as Mode
            return modeId == mode.modeId &&
                physicalHeight == mode.physicalHeight &&
                physicalWidth == mode.physicalWidth &&
                java.lang.Float.floatToIntBits(refreshRate) == java.lang.Float.floatToIntBits(mode.refreshRate)
        }

        /**
         * Returns `true` if this mode matches the given parameters.
         * @param width of the given display
         * @param height of the given display
         * @param refreshRate refresh rate of the current display
         * @return `true` if width, height and refresh rate matches with the current mode.
         */
        fun matches(width: Int, height: Int, refreshRate: Float): Boolean =
            physicalWidth == width &&
                physicalHeight == height &&
                java.lang.Float.floatToIntBits(this.refreshRate) == java.lang.Float.floatToIntBits(refreshRate)

        override fun toString(): String =
            "Mode [mModeId=$modeId, mHeight=$physicalHeight, mWidth=$physicalWidth, mRefreshRate=$refreshRate]"

        override fun describeContents(): Int = 0

        override fun writeToParcel(out: Parcel, parcelableFlags: Int) {
            out.writeInt(modeId)
            out.writeInt(physicalWidth)
            out.writeInt(physicalHeight)
            out.writeFloat(refreshRate)
        }

        /**
         * Sort in descendant order
         */
        override fun compareTo(other: Mode): Int =
            if (physicalWidth == other.physicalWidth) {
                ((other.refreshRate * 1_000) - (refreshRate * 1_000)).toInt()
            } else {
                other.physicalWidth - physicalWidth
            }

        companion object {
            @JvmField
            val CREATOR: Parcelable.Creator<Mode> = object : Parcelable.Creator<Mode> {
                override fun createFromParcel(parcel: Parcel): Mode = Mode(parcel)

                override fun newArray(size: Int): Array<Mode?> = arrayOfNulls(size)
            }
        }
    }
}
