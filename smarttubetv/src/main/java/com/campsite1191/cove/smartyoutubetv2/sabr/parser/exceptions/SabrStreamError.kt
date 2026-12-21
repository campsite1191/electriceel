package com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions


open class SabrStreamError : RuntimeException {
    /**
     * The media server that said it (e.g. rr3---sn-4g5e6nzl.googlevideo.com), set where its chunk failed (see
     * DefaultSabrChunkSource#onChunkLoadError): what the user is told names it. Null when not known.
     */
    private var host: String? = null

    constructor(msg: String) : super(msg)

    fun getHost(): String? {
        return host
    }

    fun setHost(host: String?) {
        this.host = host
    }
}
