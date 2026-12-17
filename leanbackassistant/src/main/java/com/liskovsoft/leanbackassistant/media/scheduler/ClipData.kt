package com.liskovsoft.leanbackassistant.media.scheduler

class ClipData private constructor(b: Builder) {
    val clipId: String? = b.clipId
    val contentId: String? = b.contentId
    val duration: Long = b.duration
    val progress: Long = b.progress
    val title: String? = b.title
    val description: String? = b.description
    val cardImageUrl: String? = b.cardImageUrl

    class Builder {
        internal var clipId: String? = null
        internal var contentId: String? = null
        internal var duration: Long = 0
        internal var progress: Long = 0
        internal var title: String? = null
        internal var description: String? = null
        internal var cardImageUrl: String? = null

        fun setClipId(id: String?): Builder {
            clipId = id
            return this
        }

        fun setContentId(contentId: String?): Builder {
            this.contentId = contentId
            return this
        }

        fun setDuration(duration: Long): Builder {
            this.duration = duration
            return this
        }

        fun setProgress(progress: Long): Builder {
            this.progress = progress
            return this
        }

        fun setTitle(title: String?): Builder {
            this.title = title
            return this
        }

        fun setDescription(description: String?): Builder {
            this.description = description
            return this
        }

        fun setCardImageUrl(cardImageUrl: String?): Builder {
            this.cardImageUrl = cardImageUrl
            return this
        }

        fun build(): ClipData {
            return ClipData(this)
        }
    }
}
