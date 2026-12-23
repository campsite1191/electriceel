package com.campsite1191.cove.playback.exoplayer.selector

import android.content.Context
import android.util.Log
import android.util.Pair
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection.Definition
import androidx.media3.exoplayer.trackselection.MappingTrackSelector
import androidx.media3.exoplayer.trackselection.MappingTrackSelector.MappedTrackInfo
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack

/**
 * DefaultTrackSelector whose picks are the app's (see TrackSelectorManager), when a callback is set: the policy
 * ranking, the dialog's picks and the tracks' limits replace the stock scoring. Without a callback, the stock
 * selection runs, and the tracks it selected are reported back.
 */
class RestoreTrackSelector(context: Context) : DefaultTrackSelector(context) {
    private var mCallback: TrackSelectorCallback? = null

    interface TrackSelectorCallback {
        fun onSelectVideoTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>?
        fun onSelectAudioTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>?
        fun onSelectSubtitleTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>?
        fun updateVideoTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition)
        fun updateAudioTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition)
        fun updateSubtitleTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition)
    }

    fun setOnTrackSelectCallback(callback: TrackSelectorCallback?) {
        mCallback = callback
    }

    // Media3's select*Track returns the renderer's index as the pair's second (definitions[second] in selectAllTracks):
    // a custom pick's index is its type's renderer (see groupsForType), not a score as in ExoPlayer 2.
    private fun rendererIndexForType(mappedTrackInfo: MappedTrackInfo, trackType: Int): Int {
        for (i in 0 until mappedTrackInfo.rendererCount) {
            if (mappedTrackInfo.getRendererType(i) == trackType) {
                return i
            }
        }

        return C.INDEX_UNSET
    }

    override fun selectVideoTrack(
        mappedTrackInfo: MappedTrackInfo,
        formatSupports: Array<Array<IntArray>>,
        mixedMimeTypeAdaptationSupports: IntArray,
        params: Parameters,
        selectedAudioLanguage: String?
    ): Pair<Definition, Int>? {
        val groups = groupsForType(mappedTrackInfo, C.TRACK_TYPE_VIDEO)
        val callback = mCallback

        if (callback != null) {
            val resultPair = callback.onSelectVideoTrack(groups, params)

            return if (resultPair != null) {
                Log.d(TAG, "selectVideoTrack: choose custom video processing")
                Pair(resultPair.first, rendererIndexForType(mappedTrackInfo, C.TRACK_TYPE_VIDEO))
            } else {
                null // video disabled
            }
        }

        Log.d(TAG, "selectVideoTrack: choose default video processing")

        val definitionPair = super.selectVideoTrack(
            mappedTrackInfo,
            formatSupports,
            mixedMimeTypeAdaptationSupports,
            params,
            selectedAudioLanguage
        )

        // Don't invoke if track already has been selected by the app
        if (callback != null && definitionPair != null) {
            callback.updateVideoTrackSelection(groups, params, definitionPair.first)
        }

        return definitionPair
    }

    override fun selectAudioTrack(
        mappedTrackInfo: MappedTrackInfo,
        formatSupports: Array<Array<IntArray>>,
        mixedMimeTypeAdaptationSupports: IntArray,
        params: Parameters
    ): Pair<Definition, Int>? {
        val groups = groupsForType(mappedTrackInfo, C.TRACK_TYPE_AUDIO)
        val callback = mCallback

        if (callback != null) {
            val resultPair = callback.onSelectAudioTrack(groups, params)
            return if (resultPair != null) {
                Log.d(TAG, "selectAudioTrack: choose custom audio processing")
                Pair(resultPair.first, rendererIndexForType(mappedTrackInfo, C.TRACK_TYPE_AUDIO))
            } else {
                null // audio disabled
            }
        }

        Log.d(TAG, "selectAudioTrack: choose default audio processing")

        val definitionPair = super.selectAudioTrack(
            mappedTrackInfo,
            formatSupports,
            mixedMimeTypeAdaptationSupports,
            params
        )

        // Don't invoke if track already has been selected by the app
        if (callback != null && definitionPair != null) {
            callback.updateAudioTrackSelection(groups, params, definitionPair.first)
        }

        return definitionPair
    }

    override fun selectTextTrack(
        mappedTrackInfo: MappedTrackInfo,
        formatSupports: Array<Array<IntArray>>,
        params: Parameters,
        selectedAudioLanguage: String?
    ): Pair<Definition, Int>? {
        val groups = groupsForType(mappedTrackInfo, C.TRACK_TYPE_TEXT)
        val callback = mCallback

        if (callback != null) {
            val resultPair = callback.onSelectSubtitleTrack(groups, params)
            if (resultPair != null) {
                Log.d(TAG, "selectTextTrack: choose custom subtitle processing")
                return Pair(resultPair.first, rendererIndexForType(mappedTrackInfo, C.TRACK_TYPE_TEXT))
            }
        }

        Log.d(TAG, "selectTextTrack: choose default subtitle processing")

        val definitionPair = super.selectTextTrack(mappedTrackInfo, formatSupports, params, selectedAudioLanguage)

        // Don't invoke if track already has been selected by the app
        if (callback != null && definitionPair != null) {
            callback.updateSubtitleTrackSelection(groups, params, definitionPair.first)
        }

        return definitionPair
    }

    companion object {
        private val TAG = RestoreTrackSelector::class.java.simpleName

        private fun groupsForType(mappedTrackInfo: MappedTrackInfo, trackType: Int): TrackGroupArray {
            for (i in 0 until mappedTrackInfo.rendererCount) {
                if (mappedTrackInfo.getRendererType(i) == trackType) {
                    return mappedTrackInfo.getTrackGroups(i)
                }
            }

            return TrackGroupArray.EMPTY
        }
    }
}
