package com.liskovsoft.mediaserviceinterfaces.data

interface CommentGroup {
    fun getComments(): List<CommentItem?>?

    fun getNextCommentsKey(): String?

    /**
     * Of an answer with no comment in it: what it lacked, e.g. "no itemSectionContinuation", "20 items, none a comment". Null when it has
     * some, or when not known.
     */
    fun getEmptyReason(): String? = null
}
