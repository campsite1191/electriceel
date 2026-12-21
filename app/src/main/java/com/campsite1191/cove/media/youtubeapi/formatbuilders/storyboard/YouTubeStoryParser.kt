package com.campsite1191.cove.media.youtubeapi.formatbuilders.storyboard

import android.util.Log

/**
 * <b>Storyboard parser</b><br/>
 * <em>Storyboard</em> is a collection of timeline thumbnails<br/>
 * Parses input (get_video_info) to [Storyboard]
 */
class YouTubeStoryParser private constructor(spec: String?) {
    companion object {
        private val TAG = YouTubeStoryParser::class.java.simpleName
        private const val SPEC_DELIM = "#"
        private const val SECTION_DELIM = "\\|"

        // Lowest column count of a level worth using: 3 admits the sharper 320x180 level (3x3 sheets) over 160x90 (10x10)
        private const val MIN_WIDTH = 3
        private const val INDEX_VAR = "\$L"
        private const val IMG_NAME_VAR = "\$N"
        private const val IMG_NUM_VAR = "\$M"
        private const val SIGNATURE_PARAM = "sigh"

        @JvmStatic
        fun from(storyboardSpec: String?): YouTubeStoryParser {
            return YouTubeStoryParser(storyboardSpec)
        }
    }

    private val mSpec: String? = spec
    private var mSegmentDurationUs: Int = 0
    private var mStartSegmentNum: Int = 0

    fun extractStory(): Storyboard? {
        val spec = mSpec ?: return null

        return parseStoryboardSpec(spec)
    }

    fun setSegmentDurationUs(segmentDurationUs: Int) {
        mSegmentDurationUs = segmentDurationUs
    }

    fun setStartSegmentNum(startSegmentNum: Int) {
        mStartSegmentNum = startSegmentNum
    }

    private fun parseStoryboardSpec(spec: String): Storyboard? {
        // EX: https:\/\/i.ytimg.com\/sb\/Pk2oW4SDDxY\/storyboard3_L$L\/$N.jpg|48#27#100#10#10#0#default#vpw4l5h3xmm2AkCT6nMZbvFIyJw|80#45#90#10#10#2000#M$M#hCWDvBSbgeV52mPYmOHjgdLFI1o|160#90#90#5#5#2000#M$M#ys1MKEnwYXA1QAcFiugAA_cZ81Q
        // Live EX: https://i.ytimg.com/sb/CFsd4UxzpLo/storyboard_live_90_3x3_b1/M$M.jpg?rs=AOn4CLAa9egpicnNt15TtgKW270vNRy5Bw#159#90#3#3
        val sections = spec.split(Regex(SECTION_DELIM))

        return if (sections.size == 1) {
            parseLiveStoryboard(spec, sections)
        } else {
            parseRegularStoryboard(spec, sections)
        }
    }

    // Live EX: https://i.ytimg.com/sb/CFsd4UxzpLo/storyboard_live_90_3x3_b1/M$M.jpg?rs=AOn4CLAa9egpicnNt15TtgKW270vNRy5Bw#159#90#3#3
    private fun parseLiveStoryboard(spec: String, sections: List<String>): Storyboard? {
        val storyboard = Storyboard()
        val sizes = sections[0].split(SPEC_DELIM)
        if (sizes.size != 5) {
            Log.e(TAG, "Error inside spec: $spec")
            return null
        }

        storyboard.mBaseUrl = sizes[0]

        val size = Size()
        size.mWidth = sizes[1].toInt()
        size.mHeight = sizes[2].toInt()
        size.mColsCount = sizes[3].toInt()
        size.mRowsCount = sizes[4].toInt()
        size.mDurationEachMS = mSegmentDurationUs / 1_000
        size.mStartNum = mStartSegmentNum

        storyboard.mSizes.add(size)

        return storyboard
    }

    // EX: https:\/\/i.ytimg.com\/sb\/Pk2oW4SDDxY\/storyboard3_L$L\/$N.jpg|48#27#100#10#10#0#default#vpw4l5h3xmm2AkCT6nMZbvFIyJw|80#45#90#10#10#2000#M$M#hCWDvBSbgeV52mPYmOHjgdLFI1o|160#90#90#5#5#2000#M$M#ys1MKEnwYXA1QAcFiugAA_cZ81Q
    private fun parseRegularStoryboard(spec: String, sections: List<String>): Storyboard? {
        val storyboard = Storyboard()
        storyboard.mBaseUrl = sections[0]

        for (i in 1 until sections.size) {
            val sizes = sections[i].split(SPEC_DELIM)
            if (sizes.size != 8) {
                Log.e(TAG, "Error inside spec: $spec")
                return null
            }

            val size = Size()
            size.mWidth = sizes[0].toInt()
            size.mHeight = sizes[1].toInt()
            size.mQuality = sizes[2].toInt()
            size.mColsCount = sizes[3].toInt()
            size.mRowsCount = sizes[4].toInt()
            size.mDurationEachMS = sizes[5].toInt()
            size.mImageName = sizes[6]
            size.mSignature = sizes[7]

            storyboard.mSizes.add(size)
        }

        return storyboard
    }

    inner class Storyboard {
        internal var mBaseUrl: String? = null
        internal val mSizes: MutableList<Size> = ArrayList()
        private var mCachedIdx: Int = -1
        private var mCachedLenMS: Int = -1

        fun getGroupUrl(imgNum: Int): String {
            // EX: https:\/\/i.ytimg.com\/sb\/2XY3AvVgDns\/storyboard3_L$L\/$N.jpg
            // EX: https://i.ytimg.com/sb/k4YRWT_Aldo/storyboard3_L2/M0.jpg?sigh=RVdv4fMsE-eDcsCUzIy-iCQNteI

            var link = mBaseUrl!!.replace("\\", "")
            val bestIdx = chooseBestSizeIdx()
            val bestSize = mSizes[bestIdx]

            link = link.replace(INDEX_VAR, bestIdx.toString())
            if (bestSize.mImageName != null) {
                link = link.replace(IMG_NAME_VAR, bestSize.mImageName!!)
            }
            link = link.replace(IMG_NUM_VAR, imgNum.toString())

            if (bestSize.mSignature != null) {
                link += if (link.contains("?")) {
                    "&"
                } else {
                    "?"
                }

                link += "$SIGNATURE_PARAM=${bestSize.mSignature}"
            }

            return link
        }

        /**
         * Get duration of all thumbnails group
         * @return duration
         */
        fun getGroupDurationMS(): Int {
            if (mCachedLenMS != -1) {
                return mCachedLenMS
            }

            val size = mSizes[chooseBestSizeIdx()]

            val lenMS = size.mRowsCount * size.mColsCount * size.mDurationEachMS

            mCachedLenMS = lenMS

            return lenMS
        }

        fun getGroupSize(): Size {
            val bestIdx = chooseBestSizeIdx()
            return mSizes[bestIdx]
        }

        private fun chooseBestSizeIdx(): Int {
            if (mCachedIdx != -1) {
                return mCachedIdx
            }

            var widest = 0
            var widestIdx = -1

            for (size in mSizes) {
                if (widest < size.mWidth || (widest == size.mWidth && mSizes[widestIdx].mColsCount < size.mColsCount)) {
                    if (size.mColsCount >= MIN_WIDTH) {
                        widest = size.mWidth
                        widestIdx = mSizes.indexOf(size)
                    }
                }
            }

            if (widestIdx == -1) {
                widestIdx = 0
            }

            mCachedIdx = widestIdx

            return widestIdx
        }
    }

    inner class Size {
        internal var mWidth: Int = 0
        internal var mHeight: Int = 0
        internal var mQuality: Int = 0
        internal var mColsCount: Int = 0
        internal var mRowsCount: Int = 0
        internal var mDurationEachMS: Int = 0 // duration of each thumbnail
        internal var mStartNum: Int = 0
        internal var mImageName: String? = null
        internal var mSignature: String? = null

        /**
         * Duration of each thumbnail in ms
         * @return thumbnail duration
         */
        fun getDurationEachMS(): Int = mDurationEachMS

        fun getStartNum(): Int = mStartNum

        fun getWidth(): Int = mWidth

        fun getHeight(): Int = mHeight

        fun getRowCount(): Int = mRowsCount

        fun getColCount(): Int = mColsCount

        override fun toString(): String {
            return String.format("{width: %s, height: %s, quality: %s}", mWidth, mHeight, mQuality)
        }
    }
}
