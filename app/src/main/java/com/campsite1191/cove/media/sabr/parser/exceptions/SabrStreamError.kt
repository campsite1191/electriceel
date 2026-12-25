package com.campsite1191.cove.media.sabr.parser.exceptions

open class SabrStreamError : RuntimeException {
    /**
     * The media server that said it (e.g. rr3---sn-4g5e6nzl.googlevideo.com), set where its chunk failed (see
     * DefaultSabrChunkSource#onChunkLoadError): what the user is told names it. Null when not known.
     */
    private var host: String? = null

    constructor(msg: String) : super(msg)

    val hostValue: String? get() = host

    fun updateHost(host: String?) {
        this.host = host
    }
}
