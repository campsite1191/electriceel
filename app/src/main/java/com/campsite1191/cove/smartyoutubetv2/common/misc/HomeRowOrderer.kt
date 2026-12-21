package com.campsite1191.cove.smartyoutubetv2.common.misc

import com.campsite1191.cove.media.mediaserviceinterfaces.data.MediaGroup
import com.campsite1191.cove.smartyoutubetv2.common.prefs.HomeRowsData.Row
import io.reactivex.Observable

/**
 * Puts the rows of Home in the order of HomeRowsData as they come: YouTube's, page after page, and the added ones, each on its own.<br/>
 * A row is let through once the rows before it in the order are. One shown is never moved down by a row that comes later.
 * A row that's first in the order waits for nothing, one after a row of a later page of YouTube waits for that page.
 */
class HomeRowOrderer(private val mHiddenKinds: Set<Int>, order: List<Row>) {
    private val mPlaces: MutableList<Place> = ArrayList()
    private val mPlacesByKind: MutableMap<Int, Place> = HashMap()
    private val mPlacesByRow: MutableMap<Row, Place> = HashMap()
    private val mYouTubePlace: Place
    private var mCurrent = 0 // the first place not let through whole

    /**
     * Where the rows of an entry of the order go
     */
    private class Place(private val mIsSingle: Boolean) {
        val mRows: MutableList<MediaGroup> = ArrayList()
        var mReleased = 0
        var mIsClosed = false

        fun add(row: MediaGroup) {
            mRows.add(row)

            // The next one of the kind goes with the rest of YouTube's rows
            if (mIsSingle) {
                mIsClosed = true
            }
        }
    }

    /**
     * The rows of a row added to Home
     */
    fun interface AddedRowSource {
        /**
         * The row, nothing or an error when there's none (e.g. the channel's gone)
         */
        fun getRow(row: Row): Observable<MediaGroup>?
    }

    private fun interface Step {
        fun run(): List<MediaGroup>
    }

    init {
        var youTubePlace: Place? = null

        for (row in order) {
            // There can be more than one Shorts row
            val place = Place(row.type == Row.TYPE_KIND && row.kind != MediaGroup.ROW_KIND_SHORTS)
            mPlaces.add(place)

            if (row.type == Row.TYPE_YOUTUBE) {
                youTubePlace = place
            } else if (row.type == Row.TYPE_KIND) {
                // Taken out of Home, nothing comes to it (see addYouTubeRows): the rows after it don't wait for YouTube's last page
                place.mIsClosed = mHiddenKinds.contains(row.kind)
                mPlacesByKind[row.kind] = place
            } else {
                mPlacesByRow[row] = place
            }
        }

        if (youTubePlace == null) {
            youTubePlace = Place(false)
            mPlaces.add(youTubePlace)
        }

        mYouTubePlace = youTubePlace
    }

    /**
     * A page of YouTube's rows. Each one that's on every load goes to its place, the rest to YouTube's.
     *
     * @return the rows let through
     */
    fun addYouTubeRows(rows: List<MediaGroup?>?): List<MediaGroup> {
        if (rows != null) {
            for (row in rows) {
                if (row == null) {
                    continue
                }

                val kind = row.rowKind

                if (mHiddenKinds.contains(kind)) {
                    continue
                }

                val place = mPlacesByKind[kind]
                (if (place != null && !place.mIsClosed) place else mYouTubePlace).add(row)
            }
        }

        return release()
    }

    /**
     * YouTube has no more rows: the ones it didn't send this time won't come
     *
     * @return the rows let through
     */
    fun completeYouTube(): List<MediaGroup> {
        mYouTubePlace.mIsClosed = true

        for (place in mPlacesByKind.values) {
            place.mIsClosed = true
        }

        return release()
    }

    /**
     * @param group the rows of the added row, or null when there are none
     * @return the rows let through
     */
    fun addRow(row: Row, group: MediaGroup?): List<MediaGroup> {
        val place = mPlacesByRow[row]

        if (place == null || place.mIsClosed) {
            return emptyList()
        }

        if (group != null) {
            place.add(group)
        }

        place.mIsClosed = true

        return release()
    }

    /**
     * Every row has been let through
     */
    fun isComplete(): Boolean = mCurrent == mPlaces.size

    private fun release(): List<MediaGroup> {
        val result: MutableList<MediaGroup> = ArrayList()

        while (mCurrent < mPlaces.size) {
            val place = mPlaces[mCurrent]

            result.addAll(place.mRows.subList(place.mReleased, place.mRows.size))
            place.mReleased = place.mRows.size

            if (!place.mIsClosed) {
                break
            }

            mCurrent++
        }

        return result
    }

    companion object {
        /**
         * YouTube's rows of Home and the added ones in the order. An error of YouTube's comes after the added rows.
         */
        @JvmStatic
        fun order(hiddenKinds: Set<Int>, order: List<Row>, youTubeRows: Observable<List<MediaGroup>>,
                  source: AddedRowSource): Observable<List<MediaGroup>> {
            val orderer = HomeRowOrderer(hiddenKinds, order)
            val steps: MutableList<Observable<Step>> = ArrayList()

            val completeYouTube = Step { orderer.completeYouTube() }
            steps.add(youTubeRows
                .map { rows -> Step { orderer.addYouTubeRows(rows) } }
                .onErrorResumeNext { error: Throwable ->
                    Observable.just(completeYouTube).concatWith(Observable.error<Step>(error))
                }
                .concatWith(Observable.just(completeYouTube)))

            for (row in order) {
                if (!row.isAdded()) {
                    continue
                }

                val noRow = Step { orderer.addRow(row, null) }
                val rowSource = source.getRow(row)
                steps.add(if (rowSource == null) Observable.just(noRow) else rowSource
                    .take(1)
                    .map { group -> Step { orderer.addRow(row, group) } }
                    .onErrorReturnItem(noRow)
                    .defaultIfEmpty(noRow))
            }

            // The steps after the merge: one at a time, in the order they come in
            return Observable.mergeDelayError(steps)
                .map { step -> step.run() }
                .filter { rows -> rows.isNotEmpty() }
        }
    }
}
