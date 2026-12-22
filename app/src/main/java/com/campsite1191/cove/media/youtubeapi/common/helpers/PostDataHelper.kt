package com.campsite1191.cove.media.youtubeapi.common.helpers

import com.campsite1191.cove.media.googlecommon.common.locale.LocaleManager
import com.campsite1191.cove.media.googlecommon.common.converters.json.toJsonRequestBody
import com.campsite1191.cove.media.youtubeapi.app.AppService
import okhttp3.RequestBody

object PostDataHelper {
    @JvmStatic
    fun createQueryTV_UA(data: String?): RequestBody = createQuery(AppClient.TV.browseTemplate, null, data, "uk", "UA")

    @JvmStatic
    fun createQueryTV(data: String?): RequestBody = createQuery(AppClient.TV.browseTemplate, data)

    /**
     * Contains live chat key
     */
    @JvmStatic
    fun createQueryTVLegacy(data: String?): RequestBody = createQuery(AppClient.TV_LEGACY.browseTemplate, data)

    @JvmStatic
    fun createQueryWeb(data: String?): RequestBody = createQuery(AppClient.WEB.browseTemplate, data)

    @JvmStatic
    fun createQueryMWeb(data: String?): RequestBody = createQuery(AppClient.MWEB.browseTemplate, data)

    @JvmStatic
    fun createQueryAndroid(data: String?): RequestBody = createQuery(AppClient.ANDROID.browseTemplate, data)

    @JvmStatic
    fun createQueryKids(data: String?): RequestBody = createQuery(AppClient.TV_KIDS.browseTemplate, data)

    @JvmStatic
    fun createQueryRemix(data: String?): RequestBody = createQuery(AppClient.WEB_MUSIC.browseTemplate, data)

    @JvmStatic
    fun createQuery(client: AppClient, data: String?): RequestBody = createQuery(client.browseTemplate, data)

    @JvmStatic
    fun createQuery(postTemplate: String, data: String?): RequestBody = createQuery(postTemplate, null, data, null, null)

    @JvmStatic
    fun createQuery(client: AppClient, data1: String?, data2: String?): RequestBody = createQuery(client.baseTemplate, data1, data2)

    @JvmStatic
    fun createQuery(postTemplate: String, data1: String?, data2: String?): RequestBody = createQuery(postTemplate, data1, data2, null, null)

    private fun createQuery(postTemplate: String, data1: String?, data2: String?, language: String?, country: String?): RequestBody {
        val localeManager = LocaleManager.instance()
        val appService = AppService.instance()
        val lang = language ?: localeManager.getLanguage()
        val countryCode = country ?: localeManager.getCountry()

        return String.format(
            postTemplate, lang, countryCode,
            localeManager.getUtcOffsetMinutes(), appService.getVisitorData(), data1 ?: "", data2 ?: ""
        ).toJsonRequestBody()
    }
}
