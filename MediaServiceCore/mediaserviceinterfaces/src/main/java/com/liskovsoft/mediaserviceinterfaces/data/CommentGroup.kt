package com.liskovsoft.mediaserviceinterfaces.data

@JvmSuppressWildcards
interface CommentGroup {
    val comments: List<CommentItem?>?
    val nextCommentsKey: String?

    /**
     * Of an answer with no comment in it: what it lacked, e.g. "no itemSectionContinuation", "20 items, none a comment". Null when it has
     * some, or when not known.
     */
    val emptyReason: String?
        get() = null
}
