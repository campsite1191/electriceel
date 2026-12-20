package com.liskovsoft.mediaserviceinterfaces.data

/**
 * The answer of AiSList to a channel reported as one that publishes AI-generated content.<br/>
 * https://github.com/Override92/AiSList
 */
interface AiSListReport {
    /**
     * The report was taken for review
     */
    fun isAccepted(): Boolean

    /**
     * The HTTP status, 0 when the server wasn't reached
     */
    fun getStatus(): Int

    /**
     * The server's message or null
     */
    fun getMessage(): String?

    /**
     * Why it wasn't taken, and the server's host, e.g. "HTTP 503 (api.aisloplist.com)", "timed out (api.aisloplist.com)": null when
     * it was
     */
    fun getFailure(): String?
}
