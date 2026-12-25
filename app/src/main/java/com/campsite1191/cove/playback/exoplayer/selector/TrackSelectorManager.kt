package com.campsite1191.cove.playback.exoplayer.selector

import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.util.Log
import android.util.*
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector.Parameters
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector.SelectionOverride
import androidx.media3.exoplayer.trackselection.ExoTrackSelection.Definition
import androidx.media3.exoplayer.trackselection.MappingTrackSelector
import androidx.media3.exoplayer.trackselection.MappingTrackSelector.MappedTrackInfo
import com.campsite1191.cove.config.prefs.PlayerData
import com.campsite1191.cove.config.prefs.PlayerTweaksData
import com.campsite1191.cove.di.PlayerDataEntryPoint
import com.campsite1191.cove.di.PlayerTweaksDataEntryPoint
import com.campsite1191.cove.playback.exoplayer.selector.RestoreTrackSelector.TrackSelectorCallback
import com.campsite1191.cove.playback.exoplayer.selector.track.AudioTrack
import com.campsite1191.cove.playback.exoplayer.selector.track.MediaTrack
import com.campsite1191.cove.playback.exoplayer.selector.track.VideoTrack
import com.campsite1191.cove.util.Utils
import com.campsite1191.cove.util.helpers.Helpers
import java.util.TreeSet

/**
 * The track selection of the player: which format plays, from the dialog's picks, the policy ranking
 * (see VideoTrack#compareByPolicy, AudioTrack#compareByPolicy) and the tracks' own limits.
 */
open class TrackSelectorManager(context: Context) : TrackSelectorCallback {
    private val context: Context = context.applicationContext
    private val blacklist = HashMap<String, Int>()

    private var trackSelectorValue: DefaultTrackSelector? = null

    private val renderers = arrayOfNulls<Renderer>(3)
    private val selectedTracks = arrayOfNulls<MediaTrack>(3)
    private var isMergedSource = false

    // Selection modes: nothing persists across videos. The policy ranking applies unless the user picked a
    // track in the dialog for this video, or the track is off (audio only / sound off).
    private var videoMode = SELECTION_MODE_POLICY
    private var videoDialogPick: MediaTrack? = null
    private var videoDialogPickVideoId: String? = null
    private var audioMode = SELECTION_MODE_POLICY
    private var audioDialogPick: MediaTrack? = null
    private var audioDialogPickVideoId: String? = null
    private var currentVideoId: String? = null

    fun invalidate() {
        renderers.fill(null)
    }

    /**
     * Shows the selection dialog for a given renderer.
     * @param rendererIndex The index of the renderer:
     *                      one of [RENDERER_INDEX_VIDEO], [RENDERER_INDEX_AUDIO], [RENDERER_INDEX_SUBTITLE]
     */
    private fun getAvailableTracks(rendererIndex: Int): Set<MediaTrack>? {
        initRenderer(rendererIndex)

        return renderers[rendererIndex]?.sortedTracks
    }

    /**
     * Creates renderer structure.
     */
    private fun initRenderer(rendererIndex: Int) {
        if (renderers[rendererIndex]?.mediaTracks != null) {
            return
        }

        val trackSelector = trackSelectorValue

        if (trackSelector == null) {
            Log.e(TAG, String.format("Can't init renderer %s. TrackSelector is null!", rendererIndex))
            return
        }

        initTrackGroups(rendererIndex, trackSelector.currentMappedTrackInfo, trackSelector.parameters)
        initMediaTracks(rendererIndex)
    }

    /**
     * Creates renderer structure.
     * @param trackInfo supplied externally from [RestoreTrackSelector]
     * @param parameters supplied externally from [RestoreTrackSelector]
     */
    private fun initRenderer(rendererIndex: Int, trackInfo: MappedTrackInfo?, parameters: Parameters?) {
        if (renderers[rendererIndex]?.mediaTracks != null) {
            return
        }

        initTrackGroups(rendererIndex, trackInfo, parameters)
        initMediaTracks(rendererIndex)
    }

    /**
     * Creates renderer structure.
     * @param groups supplied externally from [RestoreTrackSelector]
     * @param parameters supplied externally from [RestoreTrackSelector]
     */
    private fun initRenderer(rendererIndex: Int, groups: TrackGroupArray?, parameters: Parameters) {
        val renderer = renderers[rendererIndex]

        // Of other groups, it's of a source before: the main thread can make it again after invalidate() (e.g. the track list asked for
        // with the mapped tracks of the period before) while this one is selected for. Its tracks' indexes aren't these groups'
        // (FARAJV5R #4: index 1 of 1 group, after a SABR reload).
        if (renderer != null && renderer.mediaTracks != null && (groups == null || groups == renderer.trackGroups)) {
            return
        }

        initTrackGroups(rendererIndex, groups, parameters)
        initMediaTracks(rendererIndex)
    }

    private fun initTrackGroups(rendererIndex: Int, trackInfo: MappedTrackInfo?, parameters: Parameters?) {
        if (trackInfo == null) {
            Log.e(TAG, "Can't perform track selection. Mapped track info isn't initialized yet!")
            return
        }

        if (parameters == null) {
            Log.e(TAG, "Can't perform track selection. Track parameters isn't initialized yet!")
            return
        }

        initTrackGroups(rendererIndex, trackInfo.getTrackGroups(rendererIndex), parameters)
    }

    private fun initTrackGroups(rendererIndex: Int, trackGroups: TrackGroupArray?, parameters: Parameters) {
        val renderer = Renderer()
        renderers[rendererIndex] = renderer

        renderer.trackGroups = trackGroups
        renderer.isDisabled = parameters.getRendererDisabled(rendererIndex)
    }

    private fun initMediaTracks(rendererIndex: Int) {
        val renderer = renderers[rendererIndex] ?: return
        val trackGroups = renderer.trackGroups ?: return

        val mediaTracks = arrayOfNulls<TrackRow>(trackGroups.length)
        renderer.mediaTracks = mediaTracks
        // Fix for java.util.ConcurrentModificationException inside of ExoFormatItem.from: the sorted set is not synchronized, its
        // reads are of this thread's snapshot only (see #setSelection).
        val sortedTracks = TreeSet(MediaTrackFormatComparator())

        // AUTO OPTION: add disable track option
        val noMediaTrack = MediaTrack.forRendererIndex(rendererIndex) ?: return
        // Temporal selection. Real selection will be override later on setSelection() routine.
        noMediaTrack.isSelected = true
        sortedTracks.add(noMediaTrack)
        renderer.selectedTrack = noMediaTrack

        for (groupIndex in 0 until trackGroups.length) {
            val group = trackGroups.get(groupIndex)
            val trackGroup = arrayOfNulls<MediaTrack>(group.length)
            mediaTracks[groupIndex] = trackGroup

            for (trackIndex in 0 until group.length) {
                val format = group.getFormat(trackIndex)

                val mediaTrack = MediaTrack.forRendererIndex(rendererIndex) ?: continue
                mediaTrack.format = format
                mediaTrack.groupIndex = groupIndex
                mediaTrack.trackIndex = trackIndex

                if (isErrorInAudio(mediaTrack)) {
                    continue
                }

                if (!isTrackUnique(mediaTrack)) {
                    continue
                }

                // Not even unlocked: nothing decodes it
                if (TrackSelectorUtil.hasNoDecoder(format)) {
                    continue
                }

                if (!PlayerTweaksDataEntryPoint.from(context).isAllFormatsUnlocked && !Utils.isFormatSupported(context, mediaTrack)) {
                    // The formats dialog says why its HDR ones are missing (see hasHiddenHdrFormats)
                    renderer.hasHiddenHdr = renderer.hasHiddenHdr || Utils.isHdrUndecodable(context, mediaTrack)
                    continue
                }

                // Selected track or not will be decided later in setSelection() routine

                trackGroup[trackIndex] = mediaTrack
                sortedTracks.add(mediaTrack)
            }
        }

        // Late assign to fix ConcurrentModificationException
        renderer.sortedTracks = sortedTracks

        blacklist.clear()
    }

    /**
     * We need to circle through the tracks to remove previously selected marks
     */
    private fun setSelection(rendererIndex: Int, trackGroupIndex: Int, vararg trackIndexes: Int) {
        // Read once: the main thread may rebuild the renderer meanwhile (see #initRenderer), its tracks set one at a time, the sorted ones
        // last. The playback thread's selection (see #createRendererSelection) would read them null.
        val renderer = renderers[rendererIndex] ?: return
        val mediaTracks = renderer.mediaTracks ?: return
        val sortedTracks = renderer.sortedTracks ?: return

        // Adaptive selection should be disabled in RestoreTrackSelector (e.g trackIndexes.length == 1)

        // We need to circle through the tracks to remove previously selected marks.
        renderer.selectedTrack = null
        for (groupIndex in mediaTracks.indices) {
            val trackGroup = mediaTracks[groupIndex] ?: continue

            for (trackIndex in trackGroup.indices) {
                val mediaTrack = trackGroup[trackIndex] ?: continue

                mediaTrack.isSelected = groupIndex == trackGroupIndex &&
                    Helpers.equalsAny(trackIndex, *trackIndexes) && !renderer.isDisabled

                if (mediaTrack.isSelected) {
                    renderer.selectedTrack = mediaTrack
                }
            }
        }

        // Special handling for tracks with auto option
        val noMediaTrack = sortedTracks.first()
        noMediaTrack.isSelected = renderer.selectedTrack == null
        renderer.isDisabled = renderer.selectedTrack == null
        renderer.selectedTrack = renderer.selectedTrack ?: noMediaTrack
    }

    open val videoTracks: Set<MediaTrack>? get() = getAvailableTracks(RENDERER_INDEX_VIDEO)

    val audioTracks: Set<MediaTrack>? get() = getAvailableTracks(RENDERER_INDEX_AUDIO)

    val subtitleTracks: Set<MediaTrack>? get() = getAvailableTracks(RENDERER_INDEX_SUBTITLE)

    /**
     * The video has formats in HDR that aren't in getVideoTracks, as no hardware decoder plays them in HDR (see
     * Utils#isHdrUndecodable), and none in HDR that is: e.g. not VP9's shown and AV1's hidden on a device without an AV1 decoder
     */
    fun hasHiddenHdrFormats(): Boolean {
        initRenderer(RENDERER_INDEX_VIDEO)

        val renderer = renderers[RENDERER_INDEX_VIDEO]
        val sortedTracks = renderer?.sortedTracks

        if (renderer == null || !renderer.hasHiddenHdr || sortedTracks == null) {
            return false
        }

        for (track in sortedTracks) {
            if (TrackSelectorUtil.isHdrFormat(track.format)) {
                return false
            }
        }

        return true
    }

    private fun createSelection(groups: TrackGroupArray, selectedTrack: MediaTrack?): Pair<Definition, MediaTrack>? {
        if (selectedTrack == null) {
            Log.e(TAG, "Can't create selection. Selected track is null.")
            return null
        }

        if (renderers[selectedTrack.rendererIndex] == null) {
            Log.e(TAG, "Can't create selection. Renderer isn't initialized.")
            return null
        }

        var definitionPair: Pair<Definition, MediaTrack>? = null

        val matchedTrack = findBestMatch(selectedTrack)

        if (matchedTrack == null) {
            Log.e(TAG, "Can't create selection. Renderer is being rebuilt.")
            return null
        }

        if (!isInGroups(matchedTrack, groups)) {
            Log.e(TAG, String.format("Can't create selection. The track %s isn't in the groups", matchedTrack))
        } else if (matchedTrack.groupIndex != -1) {
            val definition = Definition(groups.get(matchedTrack.groupIndex), matchedTrack.trackIndex)
            definitionPair = Pair(definition, matchedTrack)
            setSelection(matchedTrack.rendererIndex, matchedTrack.groupIndex, matchedTrack.trackIndex)
        } else {
            Log.e(TAG, String.format("Can't create selection. No match for the track %s", selectedTrack))
        }

        return definitionPair
    }

    /**
     * Its indexes are of these groups' (see initRenderer). A group index of -1 is none.
     */
    private fun isInGroups(track: MediaTrack, groups: TrackGroupArray?): Boolean {
        if (track.groupIndex == -1) {
            return true
        }

        return groups != null && track.groupIndex >= 0 && track.groupIndex < groups.length && track.trackIndex >= 0 &&
            track.trackIndex < groups.get(track.groupIndex).length
    }

    private fun createRendererSelection(rendererIndex: Int, groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>? {
        if (params.hasSelectionOverride(rendererIndex, groups)) {
            // The selector applies its override (e.g. the user's pick of the open before, for the same groups): the track it selects is
            // the renderer's selected one too. Not set, an attempt read its audio as null for 1h58m of opus (W6QH9SXZ #2).
            initRenderer(rendererIndex, groups, params)
            val override = params.getSelectionOverride(rendererIndex, groups)

            if (renderers[rendererIndex]?.mediaTracks != null) {
                setSelection(rendererIndex, override?.groupIndex ?: -1, *(override?.tracks ?: IntArray(0)))
            }

            return null
        }

        // The effective origin (dialog pick of this video, else the policy, else off), not whatever a
        // previous video left in selectedTracks (see getVideoOrigin / getAudioOrigin)
        val origin = when (rendererIndex) {
            RENDERER_INDEX_VIDEO -> videoOrigin
            RENDERER_INDEX_AUDIO -> audioOrigin
            else -> selectedTracks[rendererIndex]
        } ?: return null

        initRenderer(rendererIndex, groups, params)
        val renderer = renderers[rendererIndex]
        var selection = createSelection(groups, origin)

        // The main thread dropped or rebuilt the renderer meanwhile (see #findBestMatch): made again for these groups and matched once
        // more. No selection disables the renderer (see RestoreTrackSelector#selectVideoTrack), and nothing may select again after.
        if (selection == null && (renderer == null || renderer.mediaTracks == null || renderers[rendererIndex] != renderer)) {
            initRenderer(rendererIndex, groups, params)
            selection = createSelection(groups, origin)
        }

        return selection
    }

    private fun updateRendererSelection(rendererIndex: Int, groups: TrackGroupArray, params: Parameters, definition: Definition) {
        initRenderer(rendererIndex, groups, params)

        val overridden = getOverride(rendererIndex, groups, params, definition)

        setSelection(rendererIndex, groups.indexOf(overridden.group), *overridden.tracks)
    }

    private fun getOverride(rendererIndex: Int, rendererTrackGroups: TrackGroupArray, params: Parameters, original: Definition): Definition {
        var definition = original

        if (params.hasSelectionOverride(rendererIndex, rendererTrackGroups)) {
            val override = params.getSelectionOverride(rendererIndex, rendererTrackGroups)

            if (override != null) {
                definition = Definition(rendererTrackGroups.get(override.groupIndex), override.tracks, override.type)
            }
        }

        return definition
    }

    override fun onSelectVideoTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>? = createRendererSelection(RENDERER_INDEX_VIDEO, groups, params)

    override fun onSelectAudioTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>? = createRendererSelection(RENDERER_INDEX_AUDIO, groups, params)

    override fun onSelectSubtitleTrack(groups: TrackGroupArray, params: Parameters): Pair<Definition, MediaTrack>? = createRendererSelection(RENDERER_INDEX_SUBTITLE, groups, params)

    override fun updateVideoTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition) {
        updateRendererSelection(RENDERER_INDEX_VIDEO, groups, params, definition)
    }

    override fun updateAudioTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition) {
        updateRendererSelection(RENDERER_INDEX_AUDIO, groups, params, definition)
    }

    override fun updateSubtitleTrackSelection(groups: TrackGroupArray, params: Parameters, definition: Definition) {
        updateRendererSelection(RENDERER_INDEX_SUBTITLE, groups, params, definition)
    }

    open fun selectTrack(track: MediaTrack?) {
        selectTrackInternal(track, true)
    }

    /**
     * Back to the policy ranking for the video (see VideoTrack#compareByPolicy), dropping any dialog pick.
     */
    fun selectVideoByPolicy() {
        videoMode = SELECTION_MODE_POLICY
        clearVideoDialogPick()
        selectTrackInternal(MediaTrack.forRendererIndex(RENDERER_INDEX_VIDEO), false)
    }

    /**
     * Back to the policy ranking for the audio (see AudioTrack#compareByPolicy), dropping any dialog pick.
     */
    fun selectAudioByPolicy() {
        audioMode = SELECTION_MODE_POLICY
        clearAudioDialogPick()
        selectTrackInternal(MediaTrack.forRendererIndex(RENDERER_INDEX_AUDIO), false)
    }

    private fun selectTrackInternal(track: MediaTrack?, updateMode: Boolean) {
        if (track == null) {
            return
        }

        val rendererIndex = track.rendererIndex

        if (updateMode && rendererIndex == RENDERER_INDEX_VIDEO) {
            // A real track: the dialog's pick for this video only (kept in memory, never persisted).
            // A plain fake track: the video is off (audio only).
            if (track.format != null) {
                videoMode = SELECTION_MODE_PICK
                videoDialogPick = track
                videoDialogPickVideoId = currentVideoId
            } else {
                videoMode = SELECTION_MODE_OFF
                clearVideoDialogPick()
            }
        }

        if (updateMode && rendererIndex == RENDERER_INDEX_AUDIO) {
            if (track.format != null) {
                audioMode = SELECTION_MODE_PICK
                audioDialogPick = track
                audioDialogPickVideoId = currentVideoId
            } else {
                audioMode = SELECTION_MODE_OFF
                clearAudioDialogPick()
            }
        }

        if (updateMode && track.format == null && (rendererIndex == RENDERER_INDEX_VIDEO || rendererIndex == RENDERER_INDEX_AUDIO)) {
            // Off: stock state only, the renderer is disabled and no override freezes the choice
            initRenderer(rendererIndex)
            renderers[rendererIndex]?.let {
                it.isDisabled = true
                it.selectedTrack = null
            }
            trackSelectorValue?.let {
                it.setParameters(
                    it.buildUponParameters()
                        .setRendererDisabled(rendererIndex, true)
                        .clearSelectionOverrides(rendererIndex)
                )
            }
            selectedTracks[rendererIndex] = track
            return
        }

        initRenderer(rendererIndex)

        selectedTracks[rendererIndex] = track

        if (renderers[rendererIndex]?.mediaTracks == null || renderers[rendererIndex]?.sortedTracks == null) {
            Log.e(TAG, "Renderer isn't initialized. Waiting for later selection...")
            return
        }

        // enable renderer
        renderers[rendererIndex]?.let { it.isDisabled = false }

        val matchedTrack = findBestMatch(track)

        if (matchedTrack == null) {
            Log.e(TAG, "Renderer is being rebuilt. Waiting for later selection...")
            return
        }

        setSelection(matchedTrack.rendererIndex, matchedTrack.groupIndex, matchedTrack.trackIndex)

        // save immediately
        applyOverride(rendererIndex)
    }

    /**
     * Video/audio tracks should be selected at this point. Reselect if not done yet.
     */
    fun fixTracksSelection() {
        for (track in selectedTracks) {
            if (track == null || track.rendererIndex == RENDERER_INDEX_SUBTITLE) {
                continue
            }

            if (!hasSelection(track.rendererIndex)) {
                Log.e(TAG, String.format("Oops. Track %s isn't selected before. Fixing...", track.rendererIndex))

                // The effective origin, so a previous video's pick in selectedTracks isn't resurrected
                if (track.rendererIndex == RENDERER_INDEX_VIDEO && videoMode == SELECTION_MODE_POLICY) {
                    selectVideoByPolicy()
                } else if (track.rendererIndex == RENDERER_INDEX_AUDIO && audioMode == SELECTION_MODE_POLICY) {
                    selectAudioByPolicy()
                } else {
                    selectTrack(
                        when (track.rendererIndex) {
                            RENDERER_INDEX_VIDEO -> videoOrigin
                            RENDERER_INDEX_AUDIO -> audioOrigin
                            else -> track
                        }
                    )
                }
            }
        }
    }

    /**
     * The video now playing: a dialog pick of another video is gone (nothing persists across videos)
     */
    fun updateCurrentVideoId(videoId: String?) {
        currentVideoId = videoId

        if (videoMode == SELECTION_MODE_PICK && !Helpers.equals(videoDialogPickVideoId, videoId)) {
            clearVideoDialogPick()
            videoMode = SELECTION_MODE_POLICY
        }

        if (audioMode == SELECTION_MODE_PICK && !Helpers.equals(audioDialogPickVideoId, videoId)) {
            clearAudioDialogPick()
            audioMode = SELECTION_MODE_POLICY
        }
    }

    private fun clearVideoDialogPick() {
        videoDialogPick = null
        videoDialogPickVideoId = null
    }

    private fun clearAudioDialogPick() {
        audioDialogPick = null
        audioDialogPickVideoId = null
    }

    /**
     * What a video selection is made from: this video's dialog pick, else a plain fake track (the mode decides
     * what it means: the policy ranking, or nothing when the video is off).
     */
    private val videoOrigin: MediaTrack? get() {
        if (videoMode == SELECTION_MODE_PICK && videoDialogPick != null &&
            Helpers.equals(videoDialogPickVideoId, currentVideoId)
        ) {
            return videoDialogPick
        }

        if (videoMode == SELECTION_MODE_PICK) { // a pick of another video
            clearVideoDialogPick()
            videoMode = SELECTION_MODE_POLICY
        }

        return MediaTrack.forRendererIndex(RENDERER_INDEX_VIDEO)
    }

    /**
     * What an audio selection is made from: this video's dialog pick, else a plain fake track (the mode decides
     * what it means: the policy ranking, or nothing when the sound is off).
     */
    private val audioOrigin: MediaTrack? get() {
        if (audioMode == SELECTION_MODE_PICK && audioDialogPick != null &&
            Helpers.equals(audioDialogPickVideoId, currentVideoId)
        ) {
            return audioDialogPick
        }

        if (audioMode == SELECTION_MODE_PICK) { // a pick of another video
            clearAudioDialogPick()
            audioMode = SELECTION_MODE_POLICY
        }

        return MediaTrack.forRendererIndex(RENDERER_INDEX_AUDIO)
    }

    fun updateTrackSelector(selector: DefaultTrackSelector) {
        Log.d(TAG, "Initializing TrackSelector...")
        trackSelectorValue = selector

        if (selector is RestoreTrackSelector) {
            selector.updateOnTrackSelectCallback(this)
        }

        // The stock path's constraints (taken when no callback is set, and for adaptation): the physical
        // display's viewport, so it never picks above what the screen shows
        selector.setParameters(
            selector.buildUponParameters()
                .setViewportSizeToPhysicalDisplaySize(context, true)
        )
    }

    fun release() {
        trackSelectorValue?.let {
            Log.d(TAG, "Destroying TrackSelector...")
            if (it is RestoreTrackSelector) {
                it.updateOnTrackSelectCallback(null)
            }
        }

        trackSelectorValue = null

        invalidate()
    }

    fun updateMergedSource(mergedSource: Boolean) {
        isMergedSource = mergedSource
    }

    /**
     * The video match: the policy ranking's top (see VideoTrack#compareByPolicy) in policy mode, nothing
     * for a plain fake track (the video is off), and for a dialog pick of this video (or a temp/error-fix track
     * with a format) the exact rendition by id, else the next in policy order at or below the pick.
     */
    private fun findBestVideoMatch(originTrack: MediaTrack, renderer: Renderer): MediaTrack {
        val candidates = ArrayList<MediaTrack>()

        for (trackGroup in requireNotNull(renderer.mediaTracks)) {
            if (trackGroup == null) {
                continue
            }

            for (mediaTrack in trackGroup) {
                if (mediaTrack?.format != null) {
                    candidates.add(mediaTrack)
                }
            }
        }

        if (candidates.isEmpty()) {
            return createAutoSelection(RENDERER_INDEX_VIDEO)
        }

        if (originTrack.format == null) {
            return if (videoMode == SELECTION_MODE_POLICY) {
                bestByVideoPolicy(candidates)
            } else {
                createAutoSelection(RENDERER_INDEX_VIDEO)
            }
        }

        val exact = findExactVideoById(candidates, originTrack)

        if (exact != null) {
            return exact
        }

        // Next in policy order at or below the pick (the lowest of those above it, if none is)
        val sorted = ArrayList(candidates)
        sorted.sortWith { track1, track2 -> VideoTrack.compareByPolicy(track2, track1) }

        for (candidate in sorted) {
            if (VideoTrack.compareByPolicy(candidate, originTrack) <= 0) {
                return candidate
            }
        }

        return sorted[sorted.size - 1]
    }

    private fun findExactVideoById(candidates: List<MediaTrack>, originTrack: MediaTrack): MediaTrack? {
        val originId = originTrack.format?.id ?: return null

        var result: MediaTrack? = null

        for (candidate in candidates) {
            if (!Helpers.equals(candidate.format?.id, originId)) {
                continue
            }

            if (result == null ||
                (
                    MediaTrack.bitrateEquals(originTrack, candidate) &&
                        !MediaTrack.bitrateEquals(originTrack, result)
                    ) ||
                (
                    MediaTrack.bitrateEquals(originTrack, candidate)
                        == MediaTrack.bitrateEquals(originTrack, result) &&
                        VideoTrack.compareByPolicy(candidate, result) > 0
                    )
            ) {
                result = candidate
            }
        }

        return result
    }

    private fun bestByVideoPolicy(candidates: List<MediaTrack>): MediaTrack {
        // Unlocking all formats adds the device's unsupported ones to the dialog only: the auto pick stays playable
        val skipUnsupported = PlayerTweaksDataEntryPoint.from(context).isAllFormatsUnlocked
        var result: MediaTrack? = null
        var best: MediaTrack? = null

        for (candidate in candidates) {
            if (best == null || VideoTrack.compareByPolicy(candidate, best) > 0) {
                best = candidate
            }

            if (skipUnsupported && !Utils.isFormatSupported(context, candidate)) {
                continue
            }

            if (result == null || VideoTrack.compareByPolicy(candidate, result) > 0) {
                result = candidate
            }
        }

        return result ?: (best ?: createAutoSelection(RENDERER_INDEX_VIDEO))
    }

    /**
     * The audio match: in policy mode the policy ranking's top (see AudioTrack#compareByPolicy) within the
     * language tiers, nothing when the sound is off, and for a dialog pick of this video the exact rendition
     * (same itag and variant), else the next in policy order at or below the pick.
     */
    private fun findBestAudioMatch(originTrack: MediaTrack, renderer: Renderer): MediaTrack {
        val candidates = flattenTracks(requireNotNull(renderer.mediaTracks))

        if (candidates.isEmpty()) {
            return createAutoSelection(RENDERER_INDEX_AUDIO)
        }

        if (originTrack.format == null) {
            if (audioMode != SELECTION_MODE_POLICY) {
                return createAutoSelection(RENDERER_INDEX_AUDIO)
            }

            return bestByAudioPolicy(
                withoutDrcAndVoiceBoost(
                    flattenTracks(filterByLanguageForPolicy(requireNotNull(renderer.mediaTracks))),
                    candidates
                )
            )
        }

        val exact = findExactAudio(candidates, originTrack)

        if (exact != null) {
            return exact
        }

        // The pick's copy isn't in this video: the original of the same itag, whatever its bitrate
        val copy = findAudioCopy(candidates, originTrack)

        if (copy != null) {
            return copy
        }

        val pool = pickPool(candidates, originTrack)
        val sorted = ArrayList(pool)
        sorted.sortWith { track1, track2 -> AudioTrack.compareByPolicy(track2, track1) }

        for (candidate in sorted) {
            if (AudioTrack.compareByPolicy(candidate, originTrack) <= 0) {
                return candidate
            }
        }

        return sorted[sorted.size - 1]
    }

    private fun flattenTracks(trackGroups: TrackGrid): List<MediaTrack> {
        val result = ArrayList<MediaTrack>()

        for (trackGroup in trackGroups) {
            if (trackGroup == null) {
                continue
            }

            for (mediaTrack in trackGroup) {
                if (mediaTrack?.format != null) {
                    result.add(mediaTrack)
                }
            }
        }

        return result
    }

    /**
     * Policy candidates without the DRC/voice-boost variants (explicit picks only): the filtered ones, else
     * every candidate, so something always plays.
     */
    private fun withoutDrcAndVoiceBoost(filtered: List<MediaTrack>, candidates: List<MediaTrack>): List<MediaTrack> {
        val result = ArrayList<MediaTrack>()

        for (candidate in filtered) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                result.add(candidate)
            }
        }

        return if (result.isEmpty()) candidates else result
    }

    private fun findExactAudio(candidates: List<MediaTrack>, originTrack: MediaTrack): MediaTrack? {
        val originId = originTrack.format?.id ?: return null

        var result: MediaTrack? = null

        for (candidate in candidates) {
            // Same itag in another language is a different track: the pick's language has to match too
            if (!Helpers.equals(candidate.format?.id, originId) ||
                !Helpers.equals(candidate.format?.language, originTrack.format?.language) ||
                !TrackSelectorUtil.isSameVariant(originTrack.format, candidate.format)
            ) {
                continue
            }

            if (result == null ||
                (
                    MediaTrack.bitrateEquals(originTrack, candidate) &&
                        !MediaTrack.bitrateEquals(originTrack, result)
                    ) ||
                (
                    MediaTrack.bitrateEquals(originTrack, candidate)
                        == MediaTrack.bitrateEquals(originTrack, result) &&
                        AudioTrack.compareByPolicy(candidate, result) > 0
                    )
            ) {
                result = candidate
            }
        }

        return result
    }

    /**
     * The original copy of the pick's itag (same language first): a DRC/voice-boost pick on a video without
     * that copy plays the original, whatever its bitrate (see AudioCopyFallbackTest). Null when no copy exists.
     */
    private fun findAudioCopy(candidates: List<MediaTrack>, originTrack: MediaTrack): MediaTrack? {
        if (originTrack.format?.id == null) {
            return null
        }

        val sameLanguage = ArrayList<MediaTrack>()
        val sameBase = ArrayList<MediaTrack>()
        val anyCopy = ArrayList<MediaTrack>()

        for (candidate in candidates) {
            if (!TrackSelectorUtil.isSameITag(originTrack.format, candidate.format)) {
                continue
            }

            anyCopy.add(candidate)

            if (Helpers.equals(candidate.format?.language, originTrack.format?.language)) {
                sameLanguage.add(candidate)
            } else if (Helpers.equals(
                    TrackSelectorUtil.languageBase(candidate.format?.language),
                    TrackSelectorUtil.languageBase(originTrack.format?.language)
                )
            ) {
                sameBase.add(candidate)
            }
        }

        var pool = if (sameLanguage.isNotEmpty()) {
            sameLanguage
        } else if (sameBase.isNotEmpty()) {
            sameBase
        } else {
            anyCopy
        }

        // Voice boost is opt-in: never a copy fallback for a plain origin (another codec's plain track or the
        // next-below fallback below wins instead)
        if (!TrackSelectorUtil.isVb(originTrack.format)) {
            val nonVoiceBoost = ArrayList<MediaTrack>()

            for (candidate in pool) {
                if (!TrackSelectorUtil.isVb(candidate.format)) {
                    nonVoiceBoost.add(candidate)
                }
            }

            pool = nonVoiceBoost
        }

        if (pool.isEmpty()) {
            return null
        }

        val plain = ArrayList<MediaTrack>()

        for (candidate in pool) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                plain.add(candidate)
            }
        }

        return bestByAudioPolicy(if (plain.isEmpty()) pool else plain)
    }

    /**
     * The pool a dialog pick falls back within: same language, same variant first.
     */
    private fun pickPool(candidates: List<MediaTrack>, originTrack: MediaTrack): List<MediaTrack> {
        var pool = ArrayList<MediaTrack>()

        for (candidate in candidates) {
            if (Helpers.equals(candidate.format?.language, originTrack.format?.language)) {
                pool.add(candidate)
            }
        }

        if (pool.isEmpty()) {
            val base = TrackSelectorUtil.languageBase(originTrack.format?.language)

            for (candidate in candidates) {
                if (Helpers.equals(TrackSelectorUtil.languageBase(candidate.format?.language), base)) {
                    pool.add(candidate)
                }
            }
        }

        if (pool.isEmpty()) {
            pool = ArrayList(candidates)
        }

        val sameVariant = ArrayList<MediaTrack>()

        for (candidate in pool) {
            if (TrackSelectorUtil.isSameVariant(originTrack.format, candidate.format)) {
                sameVariant.add(candidate)
            }
        }

        if (sameVariant.isNotEmpty()) {
            return sameVariant
        }

        val plain = ArrayList<MediaTrack>()

        for (candidate in pool) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                plain.add(candidate)
            }
        }

        return if (plain.isEmpty()) pool else plain
    }

    private fun bestByAudioPolicy(candidates: List<MediaTrack>): MediaTrack {
        var result: MediaTrack? = null

        for (candidate in candidates) {
            if (result == null || AudioTrack.compareByPolicy(candidate, result) > 0) {
                result = candidate
            }
        }

        return result ?: createAutoSelection(RENDERER_INDEX_AUDIO)
    }

    /**
     * The language tiers for the policy: original over the preferred language (human dub over auto-dub);
     * descriptive tracks never by policy. The first tier with a track wins.
     */
    private fun filterByLanguageForPolicy(trackGroups: TrackGrid): TrackGrid {
        if (trackGroups.size <= 1) {
            return trackGroups
        }

        val preferredLanguage = fixLangCode(PlayerDataEntryPoint.from(context).audioLanguage)
        val hasPreferred = !preferredLanguage.isNullOrEmpty()

        val original = ArrayList<TrackRow?>()
        val preferredHuman = ArrayList<TrackRow?>()
        val preferredAutoDub = ArrayList<TrackRow?>()
        val nonDescriptive = ArrayList<TrackRow?>()

        for (trackGroup in trackGroups) {
            val language = groupLanguage(trackGroup)
            val isDescriptive = Helpers.contains(language, DESCRIPTIVE_LANGUAGE)
            val isAutoDub = Helpers.contains(language, AUTO_DUBBED_LANGUAGE)

            if (!isDescriptive && Helpers.contains(language, DEFAULT_LANGUAGE)) {
                original.add(trackGroup)
            } else if (!isDescriptive && !isAutoDub && hasPreferred &&
                Helpers.startsWith(language, preferredLanguage)
            ) {
                preferredHuman.add(trackGroup)
            } else if (!isDescriptive && hasPreferred && Helpers.startsWith(language, preferredLanguage)) {
                preferredAutoDub.add(trackGroup)
            }

            if (!isDescriptive) {
                nonDescriptive.add(trackGroup)
            }
        }

        if (original.isNotEmpty()) {
            return original.toTypedArray()
        }

        if (preferredHuman.isNotEmpty()) {
            return preferredHuman.toTypedArray()
        }

        if (preferredAutoDub.isNotEmpty()) {
            return preferredAutoDub.toTypedArray()
        }

        return if (nonDescriptive.isEmpty()) trackGroups else nonDescriptive.toTypedArray()
    }

    private fun groupLanguage(trackGroup: TrackRow?): String? {
        if (trackGroup != null) {
            for (mediaTrack in trackGroup) {
                if (mediaTrack?.format?.language != null) {
                    return mediaTrack.format?.language
                }
            }
        }

        return null
    }

    private fun findBestMatch(originTrack: MediaTrack): MediaTrack? {
        Log.d(TAG, "findBestMatch: Starting: " + originTrack.format)

        val renderer = renderers[originTrack.rendererIndex]

        var result = createAutoSelection(originTrack.rendererIndex)

        // Checked by the caller, then dropped or rebuilt by the other thread (see #setSelection): no match, the selection is made later
        // (see #createRendererSelection). Not the auto track: selected, it would disable the renderer.
        if (renderer?.mediaTracks == null) {
            Log.e(TAG, "findBestMatch: the renderer was released or is being rebuilt")
            return null
        }

        if (originTrack is VideoTrack) {
            val videoResult = findBestVideoMatch(originTrack, renderer)
            Log.d(TAG, "findBestMatch: Found: " + videoResult.format)
            return videoResult
        }

        if (originTrack is AudioTrack) {
            val audioResult = findBestAudioMatch(originTrack, renderer)
            Log.d(TAG, "findBestMatch: Found: " + audioResult.format)
            return audioResult
        }

        if (originTrack.format != null) { // not auto selection
            var prevResult: MediaTrack = result
            var tmpResult: MediaTrack? = null

            val mediaTracks = filterByLanguage(requireNotNull(renderer.mediaTracks), originTrack)

            outerLoop@ for (groupIndex in mediaTracks.indices) {
                prevResult = result

                // Very rare NPE fix
                val trackGroup = mediaTracks[groupIndex]

                if (trackGroup == null) {
                    Log.e(TAG, String.format("Track selection error. Media track group %s is empty.", groupIndex))
                    continue
                }

                for (mediaTrack in trackGroup) {
                    if (mediaTrack == null || hasPlaybackGlitch(mediaTrack)) {
                        continue
                    }

                    // Fix muted audio on stream with higher bitrate than the target
                    // Voice boost is opt-in. Fall back to it only when nothing else is playable.
                    if (tmpResult == null || (
                            TrackSelectorUtil.isUnwantedVb(originTrack.format, tmpResult.format) &&
                                !TrackSelectorUtil.isUnwantedVb(originTrack.format, mediaTrack.format)
                            )
                    ) {
                        tmpResult = mediaTrack
                    }

                    val bounds = originTrack.inBounds(mediaTrack)

                    // Multiple ru track fix (same id!) Example: https://www.youtube.com/watch?v=l3htINlc2ic
                    if (bounds == 0 && MediaTrack.bitrateEquals(originTrack, mediaTrack)) {
                        result = mediaTrack
                        break@outerLoop
                    }

                    if (bounds >= 0) {
                        val compare = mediaTrack.compare(result)

                        if (compare == 0 && MediaTrack.preferByVariant(originTrack, result, mediaTrack)) {
                            if (MediaTrack.codecEquals(mediaTrack, originTrack)) {
                                result = mediaTrack
                            } else if (!MediaTrack.codecEquals(result, originTrack) &&
                                !MediaTrack.preferByCodec(result, mediaTrack)
                            ) {
                                result = mediaTrack
                            }
                        } else if (compare > 0) {
                            if (!MediaTrack.preferByCodec(result, mediaTrack)) {
                                result = mediaTrack
                            }
                        }
                    }
                }

                // Don't let change the codec beside needed one.
                // Handle situation where same codecs in different groups (e.g. subtitles).
                if (MediaTrack.codecEquals(result, originTrack)) {
                    if (MediaTrack.codecEquals(prevResult, originTrack) && prevResult.compare(result) > 0) {
                        result = prevResult
                    }
                } else if (MediaTrack.codecEquals(prevResult, originTrack)) {
                    result = prevResult
                } else if (prevResult.compare(result) == 0) { // Formats are the same except the codecs
                    if (MediaTrack.preferByCodec(prevResult, result)) {
                        result = prevResult
                    }
                }
            }

            // Fix muted audio/video on stream with higher bitrate than the target
            if ((result is AudioTrack || result is VideoTrack) && result.isEmpty() && tmpResult != null) {
                result = requireNotNull(tmpResult)
            }
        }

        Log.d(TAG, "findBestMatch: Found: " + result.format)

        return result
    }

    private fun applyOverride(rendererIndex: Int) {
        val renderer = renderers[rendererIndex] ?: return
        val trackSelector = trackSelectorValue ?: return

        trackSelector.setParameters(trackSelector.buildUponParameters().setRendererDisabled(rendererIndex, renderer.isDisabled))

        val selectedTrack = renderer.selectedTrack

        if (selectedTrack != null && selectedTrack.groupIndex != -1) {
            Log.d(TAG, String.format("Setting override for renderer %s, group %s, track %s...", rendererIndex, selectedTrack.groupIndex, selectedTrack.trackIndex))

            trackSelector.setParameters(
                trackSelector.buildUponParameters().setSelectionOverride(
                    rendererIndex,
                    requireNotNull(renderer.trackGroups),
                    SelectionOverride(selectedTrack.groupIndex, selectedTrack.trackIndex)
                )
            )
        } else {
            Log.e(TAG, String.format("Something went wrong. Selected track not found for renderer=%s", rendererIndex))
            // Auto quality button selected
            trackSelector.setParameters(trackSelector.buildUponParameters().clearSelectionOverrides(rendererIndex))
        }
    }

    private fun createAutoSelection(rendererIndex: Int): MediaTrack = MediaTrack.forRendererIndex(rendererIndex)
        ?: throw IllegalStateException("No track type for renderer $rendererIndex")

    private fun hasSelection(rendererIndex: Int): Boolean = renderers[rendererIndex]?.selectedTrack != null

    /**
     * Trying to filter languages preferred by the user
     */
    private fun filterByLanguage(trackGroupList: TrackGrid, originTrack: MediaTrack): TrackGrid {
        if (originTrack !is AudioTrack || trackGroupList.size <= 2) { // non-translated list has max 2 groups
            return trackGroupList
        }

        val audioLanguage = fixLangCode(PlayerDataEntryPoint.from(context).audioLanguage)

        var resultLanguage: String? = null
        var originLanguage: String? = null

        if (originTrack.format != null && !TextUtils.isEmpty(originTrack.format?.language)) {
            originLanguage = originTrack.format?.language
        }

        if (originTrack.isSaved) {
            resultLanguage = if (TextUtils.isEmpty(audioLanguage)) null else audioLanguage // None/Default selection ("")
            originLanguage = null // fallback to the default language
        }

        var resultTracks: ArrayList<TrackRow?>? = null
        var originTracks: ArrayList<TrackRow?>? = null
        var resultTracksFallback: ArrayList<TrackRow?>? = null

        // Tracks are grouped by the language/formats
        for (trackGroup in trackGroupList) {
            if (trackGroup != null && trackGroup.size >= 1) {
                var resultGroup: ArrayList<MediaTrack?>? = null
                var originGroup: ArrayList<MediaTrack?>? = null
                var fallbackGroup: ArrayList<MediaTrack?>? = null

                for (mediaTrack in trackGroup) {
                    if (mediaTrack?.format == null) {
                        continue
                    }

                    if (resultLanguage != null && Helpers.startsWith(mediaTrack.format?.language, resultLanguage)) { // en-us
                        if (resultGroup == null) {
                            resultGroup = ArrayList()
                        }

                        resultGroup.add(mediaTrack)
                    } else if (originLanguage != null && Helpers.startsWith(mediaTrack.format?.language, originLanguage)) {
                        if (originGroup == null) {
                            originGroup = ArrayList()
                        }

                        originGroup.add(mediaTrack)
                    } else if (Helpers.contains(mediaTrack.format?.language, DEFAULT_LANGUAGE)) { // original, descriptive, dubbed, secondary
                        if (fallbackGroup == null) {
                            fallbackGroup = ArrayList()
                        }

                        fallbackGroup.add(mediaTrack)
                    }
                }

                resultGroup?.let {
                    if (resultTracks == null) {
                        resultTracks = ArrayList()
                    }
                    resultTracks?.add(it.toTypedArray())
                }

                originGroup?.let {
                    if (originTracks == null) {
                        originTracks = ArrayList()
                    }
                    originTracks?.add(it.toTypedArray())
                }

                fallbackGroup?.let {
                    if (resultTracksFallback == null) {
                        resultTracksFallback = ArrayList()
                    }
                    resultTracksFallback?.add(it.toTypedArray())
                }
            }
        }

        if (resultTracks != null && requireNotNull(resultTracks).isNotEmpty()) {
            return requireNotNull(resultTracks).toTypedArray()
        }

        if (originTracks != null && requireNotNull(originTracks).isNotEmpty()) {
            return requireNotNull(originTracks).toTypedArray()
        }

        if (resultTracksFallback != null && requireNotNull(resultTracksFallback).isNotEmpty()) {
            return requireNotNull(resultTracksFallback).toTypedArray()
        }

        // No track is labelled original. Don't let an unrecognized original lose to a dub or an audio description.
        val notDubbedTracks = excludeByLanguage(trackGroupList, DUBBED_LANGUAGE, DESCRIPTIVE_LANGUAGE)

        if (notDubbedTracks.isNotEmpty()) {
            return notDubbedTracks
        }

        // An unrecognized original is labelled dubbed. AI dubs are always labelled as such.
        val notAutoDubbedTracks = excludeByLanguage(trackGroupList, AUTO_DUBBED_LANGUAGE, DESCRIPTIVE_LANGUAGE)

        if (notAutoDubbedTracks.isNotEmpty()) {
            return notAutoDubbedTracks
        }

        return trackGroupList
    }

    /**
     * Drops the tracks whose language label contains any of the given audio contents, e.g. "de (dubbed-auto)"
     */
    private fun excludeByLanguage(trackGroupList: TrackGrid, vararg audioContents: String): TrackGrid {
        val resultTracks = ArrayList<TrackRow?>()

        for (trackGroup in trackGroupList) {
            if (trackGroup == null) {
                continue
            }

            val resultGroup = ArrayList<MediaTrack?>()

            for (mediaTrack in trackGroup) {
                if (mediaTrack?.format != null && !Helpers.containsAny(mediaTrack.format?.language, *audioContents)) {
                    resultGroup.add(mediaTrack)
                }
            }

            if (resultGroup.isNotEmpty()) {
                resultTracks.add(resultGroup.toTypedArray())
            }
        }

        return resultTracks.toTypedArray()
    }

    fun getSelectedTrack(rendererIndex: Int): MediaTrack? {
        initRenderer(rendererIndex)

        return renderers[rendererIndex]?.selectedTrack
    }

    private fun hasPlaybackGlitch(mediaTrack: MediaTrack): Boolean {
        val format = mediaTrack.format ?: return false

        // Shorts on Fire TV Cube has green screen or crashed
        return mediaTrack.isAV1Codec() &&
            !TrackSelectorUtil.isWideScreen(format) &&
            Helpers.equals(Helpers.deviceName, "AFTGAZL (gazelle)")
    }

    private fun fixLangCode(langCode: String?): String? = when (langCode) {
        "in" -> "id"

        // Wrong Indonesian -> correct Indonesian
        else -> langCode
    }

    private fun isErrorInAudio(mediaTrack: MediaTrack): Boolean {
        val format = mediaTrack.format ?: return false

        if (!PlayerTweaksDataEntryPoint.from(context).isUnsafeAudioFormatsEnabled) {
            return isUnsafeFormat(mediaTrack)
        }

        when (Build.MODEL) {
            "Smart TV Pro" -> return isUnsafeFormat(mediaTrack) // TCL
        }

        return false
    }

    private fun isUnsafeFormat(mediaTrack: MediaTrack): Boolean = mediaTrack.isMP4ACodec() && (mediaTrack.format?.bitrate ?: 0) >= 195_000

    private fun isTrackUnique(mediaTrack: MediaTrack): Boolean {
        if (!isMergedSource) {
            return true
        }

        val format = mediaTrack.format ?: return false

        // Remove hls un-complete formats altogether
        if (format.codecs.isNullOrEmpty() || format.bitrate <= 0) {
            return false
        }

        val hdrTag = if (TrackSelectorUtil.isHdrFormat(format)) "hdr" else ""
        // Voice boost is a copy of the original audio. Don't let one replace the other.
        val vbTag = if (TrackSelectorUtil.isVb(format)) "vb" else ""

        // As Java's concatenation: width + height add up, then the frame rate joins as a number
        val formatId = (format.width + format.height + format.frameRate).toString() + format.sampleMimeType + hdrTag + vbTag + format.language

        val bitrate = blacklist[formatId]

        return if (bitrate == null || bitrate < format.bitrate ||
            (mediaTrack is AudioTrack && Math.abs(bitrate - format.bitrate) > 10_000)
        ) {
            val diff = if (mediaTrack is AudioTrack) 0 else 500_000 // video bitrate min diff
            blacklist[formatId] = format.bitrate + diff
            true
        } else {
            false
        }
    }

    private class Renderer {
        var isDisabled: Boolean = false

        /**
         * Formats in HDR were left out: no hardware decoder plays them in HDR (see Utils#isHdrUndecodable)
         */
        var hasHiddenHdr: Boolean = false
        var trackGroups: TrackGroupArray? = null
        var mediaTracks: Array<TrackRow?>? = null
        var sortedTracks: TreeSet<MediaTrack>? = null
        var selectedTrack: MediaTrack? = null
    }

    private class MediaTrackFormatComparator : Comparator<MediaTrack> {
        override fun compare(mediaTrack1: MediaTrack, mediaTrack2: MediaTrack): Int {
            val format1 = mediaTrack1.format
            val format2 = mediaTrack2.format

            if (format1 == null) { // assume it's auto option
                return -1
            }

            if (format2 == null) { // assume it's auto option
                return 1
            }

            // sort video tracks by the policy ranking (the order picks and fallbacks walk, see findBestVideoMatch)
            if (mediaTrack1.rendererIndex == RENDERER_INDEX_VIDEO && mediaTrack2.rendererIndex == RENDERER_INDEX_VIDEO) {
                val policy = VideoTrack.compareByPolicy(mediaTrack2, mediaTrack1)
                return if (policy == 0) 1 else policy // NOTE: don't return 0 or track will be removed
            }

            // sort subtitles/audio tracks by language code
            if (format1.language != null && format2.language != null) {
                val result = requireNotNull(format1.language).compareTo(requireNotNull(format2.language))
                if (result != 0) {
                    return result
                }
            }

            val leftVal = format2.width + format2.frameRate.toInt() + MediaTrack.getCodecWeight(format2.codecs)
            val rightVal = format1.width + format1.frameRate.toInt() + MediaTrack.getCodecWeight(format1.codecs)

            val delta = leftVal - rightVal
            if (delta == 0) {
                val delta2 = format2.bitrate - format1.bitrate
                return if (delta2 == 0) 1 else delta2 // NOTE: don't return 0 or track will be removed
            }

            return delta
        }
    }

    companion object {
        const val RENDERER_INDEX_UNKNOWN = -1
        const val RENDERER_INDEX_VIDEO = 0
        const val RENDERER_INDEX_AUDIO = 1
        const val RENDERER_INDEX_SUBTITLE = 2
        private const val TAG = "TrackSelectorManager"
        private const val DEFAULT_LANGUAGE = "original" // original, descriptive, dubbed, secondary
        private const val DUBBED_LANGUAGE = "dubbed" // dubbed, dubbed-auto
        private const val AUTO_DUBBED_LANGUAGE = "dubbed-auto"
        private const val DESCRIPTIVE_LANGUAGE = "descriptive" // audio description
        private const val SELECTION_MODE_OFF = 0
        private const val SELECTION_MODE_POLICY = 1
        private const val SELECTION_MODE_PICK = 2
    }
}

private typealias TrackRow = Array<MediaTrack?>
private typealias TrackGrid = Array<TrackRow?>
