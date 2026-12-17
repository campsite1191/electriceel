package com.liskovsoft.leanbackassistant.search

import android.app.SearchManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.BaseColumns
import android.util.Log
import com.liskovsoft.leanbackassistant.R
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.sharedutils.rx.AppSchedulerProvider
import com.liskovsoft.sharedutils.rx.SchedulerProvider
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.CompositeDisposable

/**
 * Provides global search on the app's movie service.<br></br>
 * The assistant will query this provider for results.<br></br>
 * This class enables on-device search.
 */
class VideoContentProvider : ContentProvider() {
    private lateinit var mUriMatcher: UriMatcher

    private val queryProjection: Array<String> = arrayOf(
        BaseColumns._ID,
        MockDatabase.KEY_NAME,
        MockDatabase.KEY_DESCRIPTION,
        MockDatabase.KEY_ICON,
        MockDatabase.KEY_DATA_TYPE,
        MockDatabase.KEY_IS_LIVE,
        MockDatabase.KEY_VIDEO_WIDTH,
        MockDatabase.KEY_VIDEO_HEIGHT,
        MockDatabase.KEY_AUDIO_CHANNEL_CONFIG,
        MockDatabase.KEY_PURCHASE_PRICE,
        MockDatabase.KEY_RENTAL_PRICE,
        MockDatabase.KEY_RATING_STYLE,
        MockDatabase.KEY_RATING_SCORE,
        MockDatabase.KEY_PRODUCTION_YEAR,
        MockDatabase.KEY_COLUMN_DURATION,
        MockDatabase.KEY_ACTION,
        SearchManager.SUGGEST_COLUMN_INTENT_DATA_ID
    )
    private var mDisposable: CompositeDisposable? = null
    private var mSchedulerProvider: SchedulerProvider? = null
    private var mSearch: MediaGroup? = null

    override fun onCreate(): Boolean {
        mUriMatcher = buildUriMatcher()

        // Init the global ctx in case the app isn't started yet
        GlobalPreferences.instance(context)

        return true
    }

    private fun buildUriMatcher(): UriMatcher {
        val authority = getAuthority()

        val uriMatcher = UriMatcher(UriMatcher.NO_MATCH)
        uriMatcher.addURI(authority, "/search/" + SearchManager.SUGGEST_URI_PATH_QUERY, SEARCH_SUGGEST)
        uriMatcher.addURI(authority, "/search/" + SearchManager.SUGGEST_URI_PATH_QUERY + "/*", SEARCH_SUGGEST)

        return uriMatcher
    }

    private fun getAuthority(): String? {
        val ctx = context ?: return null
        val authority = ctx.resources.getString(R.string.search_authority)
        Log.d(TAG, "Authority found: $authority")
        return authority
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        Log.d(TAG, uri.toString())

        if (mUriMatcher.match(uri) == SEARCH_SUGGEST) {
            Log.d(TAG, "Search suggestions requested.")
            return search(uri.lastPathSegment, SEARCH_LIMIT)
        } else {
            Log.d(TAG, "Unknown uri to query: $uri")
            throw IllegalArgumentException("Unknown Uri: $uri")
        }
    }

    private fun search(query: String?, limit: Int): Cursor {
        val matrixCursor = MatrixCursor(queryProjection)

        val searchRows = YouTubeServiceManager.instance().contentService.getSearch(query)
        mSearch = if (searchRows != null && searchRows.isNotEmpty()) searchRows[0] else null

        val search = mSearch
        if (search != null) {
            val mediaItems = search.mediaItems

            Log.d(TAG, "Search result received: $mediaItems")

            sCachedMediaItems.clear()

            apply(matrixCursor, mediaItems, limit)
        } else {
            Log.e(TAG, "Search is empty")
        }

        return matrixCursor
    }

    private fun nextSearch(cursor: MatrixCursor, limit: Int) {
        mSearch = YouTubeServiceManager.instance().contentService.continueGroup(mSearch)

        val search = mSearch
        if (search != null) {
            val mediaItems = search.mediaItems

            Log.d(TAG, "Next search result received: $mediaItems")

            apply(cursor, mediaItems, limit)
        } else {
            Log.e(TAG, "Next search is empty")
        }
    }

    private fun apply(matrixCursor: MatrixCursor, mediaItems: List<MediaItem>?, limit: Int) {
        if (mediaItems != null) {
            var idx = 0

            for (mediaItem in mediaItems) {
                matrixCursor.addRow(convertVideoIntoRow(mediaItem))
                idx++
            }

            sCachedMediaItems.addAll(mediaItems)

            if (idx < limit) {
                nextSearch(matrixCursor, limit - idx)
            }
        }
    }

    private fun getSchedulerProvider(): SchedulerProvider {
        val current = mSchedulerProvider
        if (current != null) {
            return current
        }

        val created = AppSchedulerProvider()
        mSchedulerProvider = created
        return created
    }

    private fun getCompositeDisposable(): CompositeDisposable {
        val current = mDisposable
        if (current != null) {
            return current
        }

        val created = CompositeDisposable()
        mDisposable = created
        return created
    }

    private fun convertVideoIntoRow(mediaItem: MediaItem): Array<Any?> {
        return arrayOf<Any?>(
            mediaItem.id,
            mediaItem.title,
            mediaItem.secondTitle,
            mediaItem.cardImageUrl,
            mediaItem.contentType,
            mediaItem.isLive,
            mediaItem.width,
            mediaItem.height,
            mediaItem.audioChannelConfig,
            mediaItem.purchasePrice,
            mediaItem.rentalPrice,
            mediaItem.ratingStyle,
            mediaItem.ratingScore,
            mediaItem.productionDate,
            mediaItem.durationMs,
            "GLOBALSEARCH",
            mediaItem.id
        )
    }

    override fun getType(uri: Uri): String? {
        return null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        throw UnsupportedOperationException("Insert is not implemented.")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        throw UnsupportedOperationException("Delete is not implemented.")
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        throw UnsupportedOperationException("Update is not implemented.")
    }

    companion object {
        private const val TAG = "VideoContentProvider"
        private const val SEARCH_LIMIT = 20
        private const val SEARCH_SUGGEST = 1
        private val sCachedMediaItems = ArrayList<MediaItem>()

        @JvmStatic
        fun findVideoWithId(id: Int): MediaItem? {
            if (sCachedMediaItems == null) {
                return null
            }

            for (video in sCachedMediaItems) {
                if (video != null && video.id == id) {
                    return video
                }
            }

            return null
        }
    }
}
