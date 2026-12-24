package com.campsite1191.cove.model.search

/**
 * The filter and sort choices of a search, one field per category of the filter dialog: upload date,
 * duration, type and sort are single choices, features is a bit mask (live, 4K, HDR). Zero is the
 * default of every category (any, relevance).
 */
data class SearchFilterSelection(
    val uploadDate: Int = 0,
    val duration: Int = 0,
    val type: Int = 0,
    val features: Int = 0,
    val sort: Int = 0
) {
    /**
     * The categories as the single SearchOptions bit mask of the request.
     */
    val options: Int
        get() = uploadDate or duration or type or features or sort

    /**
     * Any filter or sort order other than the default is set
     */
    val isActive: Boolean
        get() = options != 0
}
