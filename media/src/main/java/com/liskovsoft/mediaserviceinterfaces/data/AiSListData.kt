package com.liskovsoft.mediaserviceinterfaces.data

/**
 * Community lists of channels that publish AI-generated content.<br/>
 * https://github.com/Override92/AiSList
 */
interface AiSListData {
    /**
     * Channels with high confidence of using AI-generated content.<br/>
     * Lowercase handles with the leading "@".
     */
    fun getBlocklist(): Set<String>

    /**
     * Channels with moderate confidence of using AI-generated content.<br/>
     * Lowercase handles with the leading "@".
     */
    fun getWarnlist(): Set<String>

    /**
     * Time of the last successful download or 0.
     */
    fun getUpdatedTimeMs(): Long
}
