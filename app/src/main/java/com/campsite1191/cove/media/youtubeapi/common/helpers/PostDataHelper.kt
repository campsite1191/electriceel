package com.campsite1191.cove.media.youtubeapi.common.helpers

import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.youtubeapi.app.AppService

object PostDataHelper {
    @JvmStatic
    fun createQueryTV_UA(data: String?): String = createQuery(AppClient.TV.browseTemplate, null, data, "uk", "UA")

    @JvmStatic
    fun createQueryTV(data: String?): String = createQuery(AppClient.TV.browseTemplate, data)

    /**
     * Contains live chat key
     */
    @JvmStatic
    fun createQueryTVLegacy(data: String?): String = createQuery(AppClient.TV_LEGACY.browseTemplate, data)

    @JvmStatic
    fun createQueryWeb(data: String?): String = createQuery(AppClient.WEB.browseTemplate, data)

    @JvmStatic
    fun createQueryMWeb(data: String?): String = createQuery(AppClient.MWEB.browseTemplate, data)

    @JvmStatic
    fun createQueryAndroid(data: String?): String = createQuery(AppClient.ANDROID.browseTemplate, data)

    @JvmStatic
    fun createQueryKids(data: String?): String = createQuery(AppClient.TV_KIDS.browseTemplate, data)

    @JvmStatic
    fun createQueryRemix(data: String?): String = createQuery(AppClient.WEB_MUSIC.browseTemplate, data)

    @JvmStatic
    fun createQuery(client: AppClient, data: String?): String = createQuery(client.browseTemplate, data)

    @JvmStatic
    fun createQuery(postTemplate: String, data: String?): String = createQuery(postTemplate, null, data, null, null)

    @JvmStatic
    fun createQuery(client: AppClient, data1: String?, data2: String?): String = createQuery(client.baseTemplate, data1, data2)

    @JvmStatic
    fun createQuery(postTemplate: String, data1: String?, data2: String?): String = createQuery(postTemplate, data1, data2, null, null)

    private fun createQuery(postTemplate: String, data1: String?, data2: String?, language: String?, country: String?): String {
        val localeManager = LocaleManager.instance()
        val appService = AppService.instance()
        val lang = language ?: localeManager.getLanguage()
        val countryCode = country ?: localeManager.getCountry()

        return String.format(
            postTemplate, lang, countryCode,
            localeManager.getUtcOffsetMinutes(), appService.getVisitorData(), data1 ?: "", data2 ?: ""
        )
    }
}
