package com.liskovsoft.smartyoutubetv2.sabr.parser.exceptions

import androidx.annotation.Nullable

open class SabrStreamError : RuntimeException {
    /**
     * The media server that said it (e.g. rr3---sn-4g5e6nzl.googlevideo.com), set where its chunk failed (see
     * DefaultSabrChunkSource#onChunkLoadError): what the user is told names it. Null when not known.
     */
    @Nullable
    private var host: String? = null

    constructor(msg: String) : super(msg)

    @Nullable
    fun getHost(): String? {
        return host
    }

    fun setHost(@Nullable host: String?) {
        this.host = host
    }
}
