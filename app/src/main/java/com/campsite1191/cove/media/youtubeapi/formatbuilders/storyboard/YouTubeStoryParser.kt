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

        fun from(storyboardSpec: String?): YouTubeStoryParser = YouTubeStoryParser(storyboardSpec)
    }

    private val specValue: String? = spec
    private var segmentDurationUsValue: Int = 0
    private var startSegmentNumValue: Int = 0

    fun extractStory(): Storyboard? {
        val spec = specValue ?: return null

        return parseStoryboardSpec(spec)
    }

    fun updateSegmentDurationUs(segmentDurationUs: Int) {
        segmentDurationUsValue = segmentDurationUs
    }

    fun updateStartSegmentNum(startSegmentNum: Int) {
        startSegmentNumValue = startSegmentNum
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

        storyboard.baseUrl = sizes[0]

        val size = Size()
        size.widthValue = sizes[1].toInt()
        size.heightValue = sizes[2].toInt()
        size.colsCount = sizes[3].toInt()
        size.rowsCount = sizes[4].toInt()
        size.durationEachMSValue = segmentDurationUsValue / 1_000
        size.startNumValue = startSegmentNumValue

        storyboard.sizesValue.add(size)

        return storyboard
    }

    // EX: https:\/\/i.ytimg.com\/sb\/Pk2oW4SDDxY\/storyboard3_L$L\/$N.jpg|48#27#100#10#10#0#default#vpw4l5h3xmm2AkCT6nMZbvFIyJw|80#45#90#10#10#2000#M$M#hCWDvBSbgeV52mPYmOHjgdLFI1o|160#90#90#5#5#2000#M$M#ys1MKEnwYXA1QAcFiugAA_cZ81Q
    private fun parseRegularStoryboard(spec: String, sections: List<String>): Storyboard? {
        val storyboard = Storyboard()
        storyboard.baseUrl = sections[0]

        for (i in 1 until sections.size) {
            val sizes = sections[i].split(SPEC_DELIM)
            if (sizes.size != 8) {
                Log.e(TAG, "Error inside spec: $spec")
                return null
            }

            val size = Size()
            size.widthValue = sizes[0].toInt()
            size.heightValue = sizes[1].toInt()
            size.quality = sizes[2].toInt()
            size.colsCount = sizes[3].toInt()
            size.rowsCount = sizes[4].toInt()
            size.durationEachMSValue = sizes[5].toInt()
            size.imageName = sizes[6]
            size.signature = sizes[7]

            storyboard.sizesValue.add(size)
        }

        return storyboard
    }

    inner class Storyboard {
        internal var baseUrl: String? = null
        internal val sizesValue: MutableList<Size> = ArrayList()
        private var cachedIdx: Int = -1
        private var cachedLenMS: Int = -1

        fun getGroupUrl(imgNum: Int): String {
            // EX: https:\/\/i.ytimg.com\/sb\/2XY3AvVgDns\/storyboard3_L$L\/$N.jpg
            // EX: https://i.ytimg.com/sb/k4YRWT_Aldo/storyboard3_L2/M0.jpg?sigh=RVdv4fMsE-eDcsCUzIy-iCQNteI

            var link = requireNotNull(baseUrl).replace("\\", "")
            val bestIdx = chooseBestSizeIdx()
            val bestSize = sizesValue[bestIdx]

            link = link.replace(INDEX_VAR, bestIdx.toString())
            if (bestSize.imageName != null) {
                link = link.replace(IMG_NAME_VAR, requireNotNull(bestSize.imageName))
            }
            link = link.replace(IMG_NUM_VAR, imgNum.toString())

            if (bestSize.signature != null) {
                link += if (link.contains("?")) {
                    "&"
                } else {
                    "?"
                }

                link += "$SIGNATURE_PARAM=${bestSize.signature}"
            }

            return link
        }

        /**
         * Get duration of all thumbnails group
         * @return duration
         */
        val groupDurationMS: Int get() {
            if (cachedLenMS != -1) {
                return cachedLenMS
            }

            val size = sizesValue[chooseBestSizeIdx()]

            val lenMS = size.rowsCount * size.colsCount * size.durationEachMSValue

            cachedLenMS = lenMS

            return lenMS
        }

        val groupSize: Size get() {
            val bestIdx = chooseBestSizeIdx()
            return sizesValue[bestIdx]
        }

        private fun chooseBestSizeIdx(): Int {
            if (cachedIdx != -1) {
                return cachedIdx
            }

            var widest = 0
            var widestIdx = -1

            for (size in sizesValue) {
                if (widest < size.widthValue || (widest == size.widthValue && sizesValue[widestIdx].colsCount < size.colsCount)) {
                    if (size.colsCount >= MIN_WIDTH) {
                        widest = size.widthValue
                        widestIdx = sizesValue.indexOf(size)
                    }
                }
            }

            if (widestIdx == -1) {
                widestIdx = 0
            }

            cachedIdx = widestIdx

            return widestIdx
        }
    }

    inner class Size {
        internal var widthValue: Int = 0
        internal var heightValue: Int = 0
        internal var quality: Int = 0
        internal var colsCount: Int = 0
        internal var rowsCount: Int = 0
        internal var durationEachMSValue: Int = 0 // duration of each thumbnail
        internal var startNumValue: Int = 0
        internal var imageName: String? = null
        internal var signature: String? = null

        /**
         * Duration of each thumbnail in ms
         * @return thumbnail duration
         */
        val durationEachMS: Int get() = durationEachMSValue

        val startNum: Int get() = startNumValue

        val widthProp: Int get() = widthValue

        val heightProp: Int get() = heightValue

        val rowCount: Int get() = rowsCount

        val colCount: Int get() = colsCount

        override fun toString(): String = String.format("{width: %s, height: %s, quality: %s}", widthValue, heightValue, quality)
    }
}
