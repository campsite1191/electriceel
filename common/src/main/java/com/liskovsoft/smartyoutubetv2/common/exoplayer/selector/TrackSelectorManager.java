package com.liskovsoft.smartyoutubetv2.common.exoplayer.selector;

import android.content.Context;
import android.os.Build;
import android.text.TextUtils;
import android.util.Pair;

import com.google.android.exoplayer2.Format;
import com.google.android.exoplayer2.source.TrackGroup;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector.Parameters;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector.SelectionOverride;
import com.google.android.exoplayer2.trackselection.MappingTrackSelector.MappedTrackInfo;
import com.google.android.exoplayer2.trackselection.TrackSelection;
import com.google.android.exoplayer2.trackselection.TrackSelection.Definition;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.AudioTrack;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.VideoTrack;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector.TrackSelectorCallback;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

public class TrackSelectorManager implements TrackSelectorCallback {
    private final Context mContext;
    public static final int RENDERER_INDEX_UNKNOWN = -1;
    public static final int RENDERER_INDEX_VIDEO = 0;
    public static final int RENDERER_INDEX_AUDIO = 1;
    public static final int RENDERER_INDEX_SUBTITLE = 2;
    private static final String TAG = TrackSelectorManager.class.getSimpleName();
    private static final String DEFAULT_LANGUAGE = "original"; // original, descriptive, dubbed, secondary
    private static final String DUBBED_LANGUAGE = "dubbed"; // dubbed, dubbed-auto
    private static final String AUTO_DUBBED_LANGUAGE = "dubbed-auto";
    private static final String DESCRIPTIVE_LANGUAGE = "descriptive"; // audio description
    private final Map<String, Integer> mBlacklist = new HashMap<>();

    private DefaultTrackSelector mTrackSelector;

    private final Renderer[] mRenderers = new Renderer[3];
    private final MediaTrack[] mSelectedTracks = new MediaTrack[3];
    private boolean mIsMergedSource;

    // Selection modes: nothing persists across videos. The policy ranking (see VideoTrack#compareByPolicy,
    // AudioTrack#compareByPolicy) applies unless the user picked a track in the dialog for this video,
    // or the track is off (audio only / sound off).
    private static final int SELECTION_MODE_OFF = 0;
    private static final int SELECTION_MODE_POLICY = 1;
    private static final int SELECTION_MODE_PICK = 2;
    private int mVideoMode = SELECTION_MODE_POLICY;
    private MediaTrack mVideoDialogPick;
    private String mVideoDialogPickVideoId;
    private int mAudioMode = SELECTION_MODE_POLICY;
    private MediaTrack mAudioDialogPick;
    private String mAudioDialogPickVideoId;
    private String mCurrentVideoId;

    public TrackSelectorManager(Context context) {
        mContext = context.getApplicationContext();
    }

    public void invalidate() {
        Arrays.fill(mRenderers, null);
    }

    /**
     * Shows the selection dialog for a given renderer.
     * @param rendererIndex The index of the renderer. <br/>
     *                      One of the {@link #RENDERER_INDEX_VIDEO}, {@link #RENDERER_INDEX_AUDIO}, {@link #RENDERER_INDEX_SUBTITLE}
     */
    private Set<MediaTrack> getAvailableTracks(int rendererIndex) {
        initRenderer(rendererIndex);

        if (mRenderers[rendererIndex] == null) {
            return null;
        }

        return mRenderers[rendererIndex].sortedTracks;
    }

    /**
     * Creates renderer structure.
     * @param rendererIndex The index of the renderer. <br/>
     *                      One of the {@link #RENDERER_INDEX_VIDEO}, {@link #RENDERER_INDEX_AUDIO}, {@link #RENDERER_INDEX_SUBTITLE}
     */
    private void initRenderer(int rendererIndex) {
        if (mRenderers[rendererIndex] != null && mRenderers[rendererIndex].mediaTracks != null) {
            return;
        }

        if (mTrackSelector == null) {
            Log.e(TAG, "Can't init renderer %s. TrackSelector is null!", rendererIndex);
            return;
        }

        initTrackGroups(rendererIndex, mTrackSelector.getCurrentMappedTrackInfo(), mTrackSelector.getParameters());
        initMediaTracks(rendererIndex);
    }

    /**
     * Creates renderer structure.
     * @param rendererIndex The index of the renderer. <br/>
     *                      One of the {@link #RENDERER_INDEX_VIDEO}, {@link #RENDERER_INDEX_AUDIO}, {@link #RENDERER_INDEX_SUBTITLE}
     * @param trackInfo supplied externally from {@link RestoreTrackSelector}
     * @param parameters supplied externally from {@link RestoreTrackSelector}
     */
    private void initRenderer(int rendererIndex, MappedTrackInfo trackInfo, Parameters parameters) {
        if (mRenderers[rendererIndex] != null && mRenderers[rendererIndex].mediaTracks != null) {
            return;
        }

        initTrackGroups(rendererIndex, trackInfo, parameters);
        initMediaTracks(rendererIndex);
    }

    /**
     * Creates renderer structure.
     * @param rendererIndex The index of the renderer. <br/>
     *                      One of the {@link #RENDERER_INDEX_VIDEO}, {@link #RENDERER_INDEX_AUDIO}, {@link #RENDERER_INDEX_SUBTITLE}
     * @param groups supplied externally from {@link RestoreTrackSelector}
     * @param parameters supplied externally from {@link RestoreTrackSelector}
     */
    private void initRenderer(int rendererIndex, TrackGroupArray groups, Parameters parameters) {
        Renderer renderer = mRenderers[rendererIndex];

        // Of other groups, it's of a source before: the main thread can make it again after invalidate() (e.g. the track list asked for
        // with the mapped tracks of the period before) while this one is selected for. Its tracks' indexes aren't these groups'
        // (FARAJV5R #4: index 1 of 1 group, after a SABR reload).
        if (renderer != null && renderer.mediaTracks != null && (groups == null || groups.equals(renderer.trackGroups))) {
            return;
        }

        initTrackGroups(rendererIndex, groups, parameters);
        initMediaTracks(rendererIndex);
    }

    private void initTrackGroups(int rendererIndex, MappedTrackInfo trackInfo, Parameters parameters) {
        if (trackInfo == null) {
            Log.e(TAG, "Can't perform track selection. Mapped track info isn't initialized yet!");
            return;
        }

        if (parameters == null) {
            Log.e(TAG, "Can't perform track selection. Track parameters isn't initialized yet!");
            return;
        }

        TrackGroupArray trackGroups = trackInfo.getTrackGroups(rendererIndex);

        initTrackGroups(rendererIndex, trackGroups, parameters);
    }

    private void initTrackGroups(int rendererIndex, TrackGroupArray trackGroups, Parameters parameters) {
        Renderer renderer = new Renderer();
        mRenderers[rendererIndex] = renderer;

        renderer.trackGroups = trackGroups;
        renderer.isDisabled = parameters.getRendererDisabled(rendererIndex);
    }

    private void initMediaTracks(int rendererIndex) {
        if (mRenderers[rendererIndex] == null) {
            return;
        }

        Renderer renderer = mRenderers[rendererIndex];
        renderer.mediaTracks = new MediaTrack[renderer.trackGroups.length][];
        // Fix for java.util.ConcurrentModificationException inside of:
        // com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem.from (ExoFormatItem.java:44)
        // Won't help: renderer.sortedTracks = Collections.synchronizedSortedSet(new TreeSet<>(new MediaTrackFormatComparator()));
        SortedSet<MediaTrack> sortedTracks = new TreeSet<>(new MediaTrackFormatComparator());

        // AUTO OPTION: add disable track option
        MediaTrack noMediaTrack = MediaTrack.forRendererIndex(rendererIndex);
        // Temporal selection.
        // Real selection will be override later on setSelection() routine.
        noMediaTrack.isSelected = true;
        sortedTracks.add(noMediaTrack);
        renderer.selectedTrack = noMediaTrack;

        //if (rendererIndex == RENDERER_INDEX_SUBTITLE) {
        //    // AUTO OPTION: add disable subs option
        //    MediaTrack noSubsTrack = MediaTrack.forRendererIndex(rendererIndex);
        //    // Temporal selection.
        //    // Real selection will be override later on setSelection() routine.
        //    noSubsTrack.isSelected = true;
        //    sortedTracks.add(noSubsTrack);
        //    renderer.selectedTrack = noSubsTrack;
        //} else if (rendererIndex == RENDERER_INDEX_AUDIO) {
        //    MediaTrack noAudioTrack = MediaTrack.forRendererIndex(rendererIndex);
        //    noAudioTrack.isSelected = true;
        //    sortedTracks.add(noAudioTrack);
        //    renderer.selectedTrack = noAudioTrack;
        //} else if (rendererIndex == RENDERER_INDEX_VIDEO) {
        //    MediaTrack noVideoTrack = MediaTrack.forRendererIndex(rendererIndex);
        //    noVideoTrack.isSelected = true;
        //    sortedTracks.add(noVideoTrack);
        //    renderer.selectedTrack = noVideoTrack;
        //}

        for (int groupIndex = 0; groupIndex < renderer.trackGroups.length; groupIndex++) {
            TrackGroup group = renderer.trackGroups.get(groupIndex);
            renderer.mediaTracks[groupIndex] = new MediaTrack[group.length];

            for (int trackIndex = 0; trackIndex < group.length; trackIndex++) {
                Format format = group.getFormat(trackIndex);

                MediaTrack mediaTrack = MediaTrack.forRendererIndex(rendererIndex);
                mediaTrack.format = format;
                mediaTrack.groupIndex = groupIndex;
                mediaTrack.trackIndex = trackIndex;

                if (isErrorInAudio(mediaTrack)) {
                    continue;
                }

                if (!isTrackUnique(mediaTrack)) {
                    continue;
                }

                // Not even unlocked: nothing decodes it
                if (TrackSelectorUtil.hasNoDecoder(format)) {
                    continue;
                }

                if (!PlayerTweaksData.instance(mContext).isAllFormatsUnlocked() && !Utils.isFormatSupported(mediaTrack)) {
                    // The formats dialog says why its HDR ones are missing (see hasHiddenHdrFormats)
                    renderer.hasHiddenHdr |= Utils.isHdrUndecodable(mediaTrack);
                    continue;
                }

                // Selected track or not will be decided later in setSelection() routine

                renderer.mediaTracks[groupIndex][trackIndex] = mediaTrack;
                sortedTracks.add(mediaTrack);
            }
        }

        // Late assign to fix ConcurrentModificationException
        renderer.sortedTracks = sortedTracks;

        mBlacklist.clear();
    }

    /**
     * We need to circle through the tracks to remove previously selected marks
     */
    private void setSelection(int rendererIndex, int trackGroupIndex, int... trackIndexes) {
        // Read once: the main thread may rebuild the renderer meanwhile (see #initRenderer), its tracks set one at a time, the sorted ones
        // last. The playback thread's selection (see #createRendererSelection) would read them null.
        Renderer renderer = mRenderers[rendererIndex];

        if (renderer == null || renderer.mediaTracks == null || renderer.sortedTracks == null) {
            return;
        }

        // Adaptive selection should be disabled in RestoreTrackSelector (e.g trackIndexes.length == 1)

        // We need to circle through the tracks to remove previously selected marks.

        renderer.selectedTrack = null;
        for (int groupIndex = 0; groupIndex < renderer.mediaTracks.length; groupIndex++) {
            MediaTrack[] trackGroup = renderer.mediaTracks[groupIndex];

            if (trackGroup == null) {
                continue;
            }

            for (int trackIndex = 0; trackIndex < trackGroup.length; trackIndex++) {
                MediaTrack mediaTrack = trackGroup[trackIndex];

                if (mediaTrack == null) {
                    continue;
                }

                mediaTrack.isSelected = groupIndex == trackGroupIndex && Helpers.equalsAny(trackIndex, trackIndexes) && !renderer.isDisabled;

                if (mediaTrack.isSelected) {
                    renderer.selectedTrack = mediaTrack;
                }
            }
        }

        // Special handling for tracks with auto option
        MediaTrack noMediaTrack = renderer.sortedTracks.first();
        noMediaTrack.isSelected = renderer.selectedTrack == null;
        renderer.isDisabled = renderer.selectedTrack == null;
        renderer.selectedTrack = renderer.selectedTrack == null ? noMediaTrack : renderer.selectedTrack;

        //// Special handling for tracks with auto option
        //if (rendererIndex == RENDERER_INDEX_SUBTITLE && renderer.selectedTrack == null) { // no subs selected
        //    MediaTrack noSubsTrack = renderer.sortedTracks.first();
        //    noSubsTrack.isSelected = true;
        //    renderer.selectedTrack = noSubsTrack;
        //} else if (rendererIndex == RENDERER_INDEX_AUDIO && renderer.selectedTrack == null) { // no audio selected
        //    MediaTrack noAudioTrack = renderer.sortedTracks.first();
        //    noAudioTrack.isSelected = true;
        //    renderer.selectedTrack = noAudioTrack;
        //    renderer.isDisabled = true;
        //} else if (rendererIndex == RENDERER_INDEX_VIDEO && renderer.selectedTrack == null) { // no video selected
        //    MediaTrack noVideoTrack = renderer.sortedTracks.first();
        //    noVideoTrack.isSelected = true;
        //    renderer.selectedTrack = noVideoTrack;
        //    renderer.isDisabled = true;
        //}
    }

    private void enableAutoSelection(int rendererIndex) {
        mRenderers[rendererIndex].isDisabled = false;
        mRenderers[rendererIndex].selectedTrack = null;
    }

    public Set<MediaTrack> getVideoTracks() {
        return getAvailableTracks(RENDERER_INDEX_VIDEO);
    }

    public Set<MediaTrack> getAudioTracks() {
        return getAvailableTracks(RENDERER_INDEX_AUDIO);
    }

    public Set<MediaTrack> getSubtitleTracks() {
        return getAvailableTracks(RENDERER_INDEX_SUBTITLE);
    }

    /**
     * The video has formats in HDR that aren't in getVideoTracks, as no hardware decoder plays them in HDR (see
     * Utils#isHdrUndecodable), and none in HDR that is: e.g. not VP9's shown and AV1's hidden on a device without an AV1 decoder
     */
    public boolean hasHiddenHdrFormats() {
        initRenderer(RENDERER_INDEX_VIDEO);

        Renderer renderer = mRenderers[RENDERER_INDEX_VIDEO];

        if (renderer == null || !renderer.hasHiddenHdr || renderer.sortedTracks == null) {
            return false;
        }

        for (MediaTrack track : renderer.sortedTracks) {
            if (TrackSelectorUtil.isHdrFormat(track.format)) {
                return false;
            }
        }

        return true;
    }

    private Pair<Definition, MediaTrack> createSelection(TrackGroupArray groups, MediaTrack selectedTrack) {
        if (selectedTrack == null) {
            Log.e(TAG, "Can't create selection. Selected track is null.");
            return null;
        }

        if (mRenderers[selectedTrack.rendererIndex] == null) {
            Log.e(TAG, "Can't create selection. Renderer isn't initialized.");
            return null;
        }

        Pair<Definition, MediaTrack> definitionPair = null;

        MediaTrack matchedTrack = findBestMatch(selectedTrack);

        if (matchedTrack == null) {
            Log.e(TAG, "Can't create selection. Renderer is being rebuilt.");
            return null;
        }

        if (!isInGroups(matchedTrack, groups)) {
            Log.e(TAG, "Can't create selection. The track %s isn't in the groups", matchedTrack);
        } else if (matchedTrack.groupIndex != -1) {
            Definition definition = new Definition(groups.get(matchedTrack.groupIndex), matchedTrack.trackIndex);
            definitionPair = new Pair<>(definition, matchedTrack);
            setSelection(matchedTrack.rendererIndex, matchedTrack.groupIndex, matchedTrack.trackIndex);
        } else {
            Log.e(TAG, "Can't create selection. No match for the track %s", selectedTrack);
        }

        return definitionPair;
    }

    /**
     * Its indexes are of these groups' (see initRenderer). A group index of -1 is none.
     */
    private static boolean isInGroups(MediaTrack track, TrackGroupArray groups) {
        if (track.groupIndex == -1) {
            return true;
        }

        return groups != null && track.groupIndex >= 0 && track.groupIndex < groups.length && track.trackIndex >= 0
                && track.trackIndex < groups.get(track.groupIndex).length;
    }

    private Pair<Definition, MediaTrack> createRendererSelection(int rendererIndex, TrackGroupArray groups, Parameters params) {
        if (params.hasSelectionOverride(rendererIndex, groups)) {
            // The selector applies its override (e.g. the user's pick of the open before, for the same groups): the track it selects is
            // the renderer's selected one too. Not set, an attempt read its audio as null for 1h58m of opus (W6QH9SXZ #2).
            initRenderer(rendererIndex, groups, params);
            SelectionOverride override = params.getSelectionOverride(rendererIndex, groups);

            if (mRenderers[rendererIndex] != null && mRenderers[rendererIndex].mediaTracks != null) {
                setSelection(rendererIndex, override != null ? override.groupIndex : -1, override != null ? override.tracks : new int[0]);
            }

            return null;
        }

        // The effective origin (dialog pick of this video, else the policy, else off), not whatever a
        // previous video left in mSelectedTracks (see getVideoOrigin / getAudioOrigin)
        final MediaTrack origin = rendererIndex == RENDERER_INDEX_VIDEO ? getVideoOrigin()
                : rendererIndex == RENDERER_INDEX_AUDIO ? getAudioOrigin()
                : mSelectedTracks[rendererIndex];

        if (origin == null) {
            return null;
        }

        initRenderer(rendererIndex, groups, params);
        Renderer renderer = mRenderers[rendererIndex];
        Pair<Definition, MediaTrack> selection = createSelection(groups, origin);

        // The main thread dropped or rebuilt the renderer meanwhile (see #findBestMatch): made again for these groups and matched once
        // more. No selection disables the renderer (see RestoreTrackSelector#selectVideoTrack), and nothing may select again after.
        if (selection == null && (renderer == null || renderer.mediaTracks == null || mRenderers[rendererIndex] != renderer)) {
            initRenderer(rendererIndex, groups, params);
            selection = createSelection(groups, origin);
        }

        return selection;
    }

    private void updateRendererSelection(int rendererIndex, TrackGroupArray groups, Parameters params, Definition definition) {
        initRenderer(rendererIndex, groups, params);

        definition = getOverride(rendererIndex, groups, params, definition);
        
        setSelection(rendererIndex, groups.indexOf(definition.group), definition.tracks);
    }

    private Definition getOverride(int rendererIndex, TrackGroupArray rendererTrackGroups, Parameters params, Definition original) {
        Definition definition = original;

        if (params.hasSelectionOverride(rendererIndex, rendererTrackGroups)) {
            SelectionOverride override = params.getSelectionOverride(rendererIndex, rendererTrackGroups);

            if (override != null) {
                definition = new TrackSelection.Definition(
                                rendererTrackGroups.get(override.groupIndex),
                                override.tracks,
                                override.reason,
                                override.data);
            }
        }

        return definition;
    }

    @Override
    public Pair<Definition, MediaTrack> onSelectVideoTrack(TrackGroupArray groups, Parameters params) {
        return createRendererSelection(RENDERER_INDEX_VIDEO, groups, params);
    }

    @Override
    public Pair<Definition, MediaTrack> onSelectAudioTrack(TrackGroupArray groups, Parameters params) {
        return createRendererSelection(RENDERER_INDEX_AUDIO, groups, params);
    }

    @Override
    public Pair<Definition, MediaTrack> onSelectSubtitleTrack(TrackGroupArray groups, Parameters params) {
        return createRendererSelection(RENDERER_INDEX_SUBTITLE, groups, params);
    }

    @Override
    public void updateVideoTrackSelection(TrackGroupArray groups, Parameters params, Definition definition) {
        updateRendererSelection(RENDERER_INDEX_VIDEO, groups, params, definition);
    }

    @Override
    public void updateAudioTrackSelection(TrackGroupArray groups, Parameters params, Definition definition) {
        updateRendererSelection(RENDERER_INDEX_AUDIO, groups, params, definition);
    }

    @Override
    public void updateSubtitleTrackSelection(TrackGroupArray groups, Parameters params, Definition definition) {
        updateRendererSelection(RENDERER_INDEX_SUBTITLE, groups, params, definition);
    }

    public void selectTrack(MediaTrack track) {
        selectTrackInternal(track, true);
    }

    /**
     * Back to the policy ranking for the video (see VideoTrack#compareByPolicy), dropping any dialog pick.
     */
    public void selectVideoByPolicy() {
        mVideoMode = SELECTION_MODE_POLICY;
        clearVideoDialogPick();
        selectTrackInternal(MediaTrack.forRendererIndex(RENDERER_INDEX_VIDEO), false);
    }

    /**
     * Back to the policy ranking for the audio (see AudioTrack#compareByPolicy), dropping any dialog pick.
     */
    public void selectAudioByPolicy() {
        mAudioMode = SELECTION_MODE_POLICY;
        clearAudioDialogPick();
        selectTrackInternal(MediaTrack.forRendererIndex(RENDERER_INDEX_AUDIO), false);
    }

    private void selectTrackInternal(final MediaTrack track, final boolean updateMode) {
        if (track == null) {
            return;
        }

        int rendererIndex = track.rendererIndex;

        if (updateMode && rendererIndex == RENDERER_INDEX_VIDEO) {
            // A real track: the dialog's pick for this video only (kept in memory, never persisted).
            // A plain fake track: the video is off (audio only).
            if (track.format != null) {
                mVideoMode = SELECTION_MODE_PICK;
                mVideoDialogPick = track;
                mVideoDialogPickVideoId = mCurrentVideoId;
            } else {
                mVideoMode = SELECTION_MODE_OFF;
                clearVideoDialogPick();
            }
        }

        if (updateMode && rendererIndex == RENDERER_INDEX_AUDIO) {
            if (track.format != null) {
                mAudioMode = SELECTION_MODE_PICK;
                mAudioDialogPick = track;
                mAudioDialogPickVideoId = mCurrentVideoId;
            } else {
                mAudioMode = SELECTION_MODE_OFF;
                clearAudioDialogPick();
            }
        }

        initRenderer(rendererIndex);

        mSelectedTracks[rendererIndex] = track;

        if (mRenderers[rendererIndex] == null || mRenderers[rendererIndex].mediaTracks == null || mRenderers[rendererIndex].sortedTracks == null) {
            Log.e(TAG, "Renderer isn't initialized. Waiting for later selection...");
            return;
        }

        // enable renderer
        mRenderers[rendererIndex].isDisabled = false;

        MediaTrack matchedTrack = findBestMatch(track);

        if (matchedTrack == null) {
            Log.e(TAG, "Renderer is being rebuilt. Waiting for later selection...");
            return;
        }

        setSelection(matchedTrack.rendererIndex, matchedTrack.groupIndex, matchedTrack.trackIndex);

        // save immediately
        applyOverride(rendererIndex);
    }

    /**
     *  Video/audio tracks should be selected at this point.<br/>
     *  Reselect if not done yet.
     */
    public void fixTracksSelection() {
        for (MediaTrack track : mSelectedTracks) {
            if (track == null || track.rendererIndex == RENDERER_INDEX_SUBTITLE) {
                continue;
            }

            if (!hasSelection(track.rendererIndex)) {
                Log.e(TAG, "Oops. Track %s isn't selected before. Fixing...", track.rendererIndex);

                // The effective origin, so a previous video's pick in mSelectedTracks isn't resurrected
                if (track.rendererIndex == RENDERER_INDEX_VIDEO && mVideoMode == SELECTION_MODE_POLICY) {
                    selectVideoByPolicy();
                } else if (track.rendererIndex == RENDERER_INDEX_AUDIO && mAudioMode == SELECTION_MODE_POLICY) {
                    selectAudioByPolicy();
                } else {
                    selectTrack(track.rendererIndex == RENDERER_INDEX_VIDEO ? getVideoOrigin()
                            : track.rendererIndex == RENDERER_INDEX_AUDIO ? getAudioOrigin() : track);
                }
            }
        }
    }

    /**
     * The video now playing: a dialog pick of another video is gone (nothing persists across videos)
     */
    public void setCurrentVideoId(final String videoId) {
        mCurrentVideoId = videoId;

        if (mVideoMode == SELECTION_MODE_PICK && !Helpers.equals(mVideoDialogPickVideoId, videoId)) {
            clearVideoDialogPick();
            mVideoMode = SELECTION_MODE_POLICY;
        }

        if (mAudioMode == SELECTION_MODE_PICK && !Helpers.equals(mAudioDialogPickVideoId, videoId)) {
            clearAudioDialogPick();
            mAudioMode = SELECTION_MODE_POLICY;
        }
    }

    private void clearVideoDialogPick() {
        mVideoDialogPick = null;
        mVideoDialogPickVideoId = null;
    }

    private void clearAudioDialogPick() {
        mAudioDialogPick = null;
        mAudioDialogPickVideoId = null;
    }

    /**
     * What a video selection is made from: this video's dialog pick, else a plain fake track (the mode decides
     * what it means: the policy ranking, or nothing when the video is off).
     */
    private MediaTrack getVideoOrigin() {
        if (mVideoMode == SELECTION_MODE_PICK && mVideoDialogPick != null
                && Helpers.equals(mVideoDialogPickVideoId, mCurrentVideoId)) {
            return mVideoDialogPick;
        }

        if (mVideoMode == SELECTION_MODE_PICK) { // a pick of another video
            clearVideoDialogPick();
            mVideoMode = SELECTION_MODE_POLICY;
        }

        return MediaTrack.forRendererIndex(RENDERER_INDEX_VIDEO);
    }

    /**
     * What an audio selection is made from: this video's dialog pick, else a plain fake track (the mode decides
     * what it means: the policy ranking, or nothing when the sound is off).
     */
    private MediaTrack getAudioOrigin() {
        if (mAudioMode == SELECTION_MODE_PICK && mAudioDialogPick != null
                && Helpers.equals(mAudioDialogPickVideoId, mCurrentVideoId)) {
            return mAudioDialogPick;
        }

        if (mAudioMode == SELECTION_MODE_PICK) { // a pick of another video
            clearAudioDialogPick();
            mAudioMode = SELECTION_MODE_POLICY;
        }

        return MediaTrack.forRendererIndex(RENDERER_INDEX_AUDIO);
    }

    public void setTrackSelector(DefaultTrackSelector selector) {
        Log.d(TAG, "Initializing TrackSelector...");
        mTrackSelector = selector;

        if (selector instanceof RestoreTrackSelector) {
            ((RestoreTrackSelector) selector).setOnTrackSelectCallback(this);
        }
    }

    public void release() {
        if (mTrackSelector != null) {
            Log.d(TAG, "Destroying TrackSelector...");
            if (mTrackSelector instanceof RestoreTrackSelector) {
                ((RestoreTrackSelector) mTrackSelector).setOnTrackSelectCallback(null);
            }
            mTrackSelector = null;
        }

        invalidate();
    }

    public void setMergedSource(boolean mergedSource) {
        mIsMergedSource = mergedSource;
    }

    /**
     * The video match: the policy ranking's top (see VideoTrack#compareByPolicy) in policy mode, nothing
     * for a plain fake track (the video is off), and for a dialog pick of this video (or a temp/error-fix track
     * with a format) the exact rendition by id, else the next in policy order at or below the pick.
     */
    private MediaTrack findBestVideoMatch(final MediaTrack originTrack, final Renderer renderer) {
        final var candidates = new ArrayList<MediaTrack>();

        for (final var trackGroup : renderer.mediaTracks) {
            if (trackGroup == null) {
                continue;
            }

            for (final var mediaTrack : trackGroup) {
                if (mediaTrack != null && mediaTrack.format != null) {
                    candidates.add(mediaTrack);
                }
            }
        }

        if (candidates.isEmpty()) {
            return createAutoSelection(RENDERER_INDEX_VIDEO);
        }

        if (originTrack.format == null) {
            return mVideoMode == SELECTION_MODE_POLICY ? bestByVideoPolicy(candidates)
                    : createAutoSelection(RENDERER_INDEX_VIDEO);
        }

        final var exact = findExactVideoById(candidates, originTrack);

        if (exact != null) {
            return exact;
        }

        // Next in policy order at or below the pick (the lowest of those above it, if none is)
        final var sorted = new ArrayList<>(candidates);
        sorted.sort((track1, track2) -> VideoTrack.compareByPolicy(track2, track1));

        for (final var candidate : sorted) {
            if (VideoTrack.compareByPolicy(candidate, originTrack) <= 0) {
                return candidate;
            }
        }

        return sorted.get(sorted.size() - 1);
    }

    private MediaTrack findExactVideoById(final List<MediaTrack> candidates, final MediaTrack originTrack) {
        if (originTrack.format.id == null) {
            return null;
        }

        MediaTrack result = null;

        for (final var candidate : candidates) {
            if (!Helpers.equals(candidate.format.id, originTrack.format.id)) {
                continue;
            }

            if (result == null
                    || (MediaTrack.bitrateEquals(originTrack, candidate)
                            && !MediaTrack.bitrateEquals(originTrack, result))
                    || (MediaTrack.bitrateEquals(originTrack, candidate)
                            == MediaTrack.bitrateEquals(originTrack, result)
                            && VideoTrack.compareByPolicy(candidate, result) > 0)) {
                result = candidate;
            }
        }

        return result;
    }

    private MediaTrack bestByVideoPolicy(final List<MediaTrack> candidates) {
        // Unlocking all formats adds the device's unsupported ones to the dialog only: the auto pick stays playable
        final boolean skipUnsupported = PlayerTweaksData.instance(mContext).isAllFormatsUnlocked();
        MediaTrack result = null;
        MediaTrack best = null;

        for (final var candidate : candidates) {
            if (best == null || VideoTrack.compareByPolicy(candidate, best) > 0) {
                best = candidate;
            }

            if (skipUnsupported && !Utils.isFormatSupported(candidate)) {
                continue;
            }

            if (result == null || VideoTrack.compareByPolicy(candidate, result) > 0) {
                result = candidate;
            }
        }

        return result != null ? result : (best != null ? best : createAutoSelection(RENDERER_INDEX_VIDEO));
    }

    /**
     * The audio match: in policy mode the policy ranking's top (see AudioTrack#compareByPolicy) within the
     * language tiers, nothing when the sound is off, and for a dialog pick of this video the exact rendition
     * (same itag and variant), else the next in policy order at or below the pick.
     */
    private MediaTrack findBestAudioMatch(final MediaTrack originTrack, final Renderer renderer) {
        final var candidates = flattenTracks(renderer.mediaTracks);

        if (candidates.isEmpty()) {
            return createAutoSelection(RENDERER_INDEX_AUDIO);
        }

        if (originTrack.format == null) {
            if (mAudioMode != SELECTION_MODE_POLICY) {
                return createAutoSelection(RENDERER_INDEX_AUDIO);
            }

            return bestByAudioPolicy(withoutDrcAndVoiceBoost(flattenTracks(filterByLanguageForPolicy(renderer.mediaTracks)),
                    candidates));
        }

        final var exact = findExactAudio(candidates, originTrack);

        if (exact != null) {
            return exact;
        }

        // The pick's copy isn't in this video: the original of the same itag, whatever its bitrate
        final var copy = findAudioCopy(candidates, originTrack);

        if (copy != null) {
            return copy;
        }

        final var pool = pickPool(candidates, originTrack);
        final var sorted = new ArrayList<>(pool);
        sorted.sort((track1, track2) -> AudioTrack.compareByPolicy(track2, track1));

        for (final var candidate : sorted) {
            if (AudioTrack.compareByPolicy(candidate, originTrack) <= 0) {
                return candidate;
            }
        }

        return sorted.get(sorted.size() - 1);
    }

    private static List<MediaTrack> flattenTracks(final MediaTrack[][] trackGroups) {
        final var result = new ArrayList<MediaTrack>();

        for (final var trackGroup : trackGroups) {
            if (trackGroup == null) {
                continue;
            }

            for (final var mediaTrack : trackGroup) {
                if (mediaTrack != null && mediaTrack.format != null) {
                    result.add(mediaTrack);
                }
            }
        }

        return result;
    }

    /**
     * Policy candidates without the DRC/voice-boost variants (explicit picks only): the filtered ones, else
     * every candidate, so something always plays.
     */
    private static List<MediaTrack> withoutDrcAndVoiceBoost(final List<MediaTrack> filtered, final List<MediaTrack> candidates) {
        final var result = new ArrayList<MediaTrack>();

        for (final var candidate : filtered) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                result.add(candidate);
            }
        }

        return result.isEmpty() ? candidates : result;
    }

    private MediaTrack findExactAudio(final List<MediaTrack> candidates, final MediaTrack originTrack) {
        if (originTrack.format.id == null) {
            return null;
        }

        MediaTrack result = null;

        for (final var candidate : candidates) {
            // Same itag in another language is a different track: the pick's language has to match too
            if (!Helpers.equals(candidate.format.id, originTrack.format.id)
                    || !Helpers.equals(candidate.format.language, originTrack.format.language)
                    || !TrackSelectorUtil.isSameVariant(originTrack.format, candidate.format)) {
                continue;
            }

            if (result == null
                    || (MediaTrack.bitrateEquals(originTrack, candidate)
                            && !MediaTrack.bitrateEquals(originTrack, result))
                    || (MediaTrack.bitrateEquals(originTrack, candidate)
                            == MediaTrack.bitrateEquals(originTrack, result)
                            && AudioTrack.compareByPolicy(candidate, result) > 0)) {
                result = candidate;
            }
        }

        return result;
    }

    /**
     * The original copy of the pick's itag (same language first): a DRC/voice-boost pick on a video without
     * that copy plays the original, whatever its bitrate (see AudioCopyFallbackTest). Null when no copy exists.
     */
    private MediaTrack findAudioCopy(final List<MediaTrack> candidates, final MediaTrack originTrack) {
        if (originTrack.format.id == null) {
            return null;
        }

        final var sameLanguage = new ArrayList<MediaTrack>();
        final var sameBase = new ArrayList<MediaTrack>();
        final var anyCopy = new ArrayList<MediaTrack>();

        for (final var candidate : candidates) {
            if (!TrackSelectorUtil.isSameITag(originTrack.format, candidate.format)) {
                continue;
            }

            anyCopy.add(candidate);

            if (Helpers.equals(candidate.format.language, originTrack.format.language)) {
                sameLanguage.add(candidate);
            } else if (Helpers.equals(TrackSelectorUtil.languageBase(candidate.format.language),
                    TrackSelectorUtil.languageBase(originTrack.format.language))) {
                sameBase.add(candidate);
            }
        }

        var pool = !sameLanguage.isEmpty() ? sameLanguage : !sameBase.isEmpty() ? sameBase : anyCopy;

        // Voice boost is opt-in: never a copy fallback for a plain origin (another codec's plain track or the
        // next-below fallback below wins instead)
        if (!TrackSelectorUtil.isVb(originTrack.format)) {
            final var nonVoiceBoost = new ArrayList<MediaTrack>();

            for (final var candidate : pool) {
                if (!TrackSelectorUtil.isVb(candidate.format)) {
                    nonVoiceBoost.add(candidate);
                }
            }

            pool = nonVoiceBoost;
        }

        if (pool.isEmpty()) {
            return null;
        }

        final var plain = new ArrayList<MediaTrack>();

        for (final var candidate : pool) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                plain.add(candidate);
            }
        }

        return bestByAudioPolicy(plain.isEmpty() ? pool : plain);
    }

    /**
     * The pool a dialog pick falls back within: same language, same variant first.
     */
    private List<MediaTrack> pickPool(final List<MediaTrack> candidates, final MediaTrack originTrack) {
        var pool = new ArrayList<MediaTrack>();

        for (final var candidate : candidates) {
            if (Helpers.equals(candidate.format.language, originTrack.format.language)) {
                pool.add(candidate);
            }
        }

        if (pool.isEmpty()) {
            final var base = TrackSelectorUtil.languageBase(originTrack.format.language);

            for (final var candidate : candidates) {
                if (Helpers.equals(TrackSelectorUtil.languageBase(candidate.format.language), base)) {
                    pool.add(candidate);
                }
            }
        }

        if (pool.isEmpty()) {
            pool = new ArrayList<>(candidates);
        }

        final var sameVariant = new ArrayList<MediaTrack>();

        for (final var candidate : pool) {
            if (TrackSelectorUtil.isSameVariant(originTrack.format, candidate.format)) {
                sameVariant.add(candidate);
            }
        }

        if (!sameVariant.isEmpty()) {
            return sameVariant;
        }

        final var plain = new ArrayList<MediaTrack>();

        for (final var candidate : pool) {
            if (!TrackSelectorUtil.isDrc(candidate.format) && !TrackSelectorUtil.isVb(candidate.format)) {
                plain.add(candidate);
            }
        }

        return plain.isEmpty() ? pool : plain;
    }

    private MediaTrack bestByAudioPolicy(final List<MediaTrack> candidates) {
        MediaTrack result = null;

        for (final var candidate : candidates) {
            if (result == null || AudioTrack.compareByPolicy(candidate, result) > 0) {
                result = candidate;
            }
        }

        return result != null ? result : createAutoSelection(RENDERER_INDEX_AUDIO);
    }

    /**
     * The language tiers for the policy: original over the preferred language (human dub over auto-dub);
     * descriptive tracks never by policy. The first tier with a track wins.
     */
    private MediaTrack[][] filterByLanguageForPolicy(final MediaTrack[][] trackGroups) {
        if (trackGroups.length <= 1) {
            return trackGroups;
        }

        final var preferredLanguage = fixLangCode(PlayerData.instance(mContext).getAudioLanguage());
        final var hasPreferred = preferredLanguage != null && !preferredLanguage.isEmpty();

        final var original = new ArrayList<MediaTrack[]>();
        final var preferredHuman = new ArrayList<MediaTrack[]>();
        final var preferredAutoDub = new ArrayList<MediaTrack[]>();
        final var nonDescriptive = new ArrayList<MediaTrack[]>();

        for (final var trackGroup : trackGroups) {
            final var language = groupLanguage(trackGroup);
            final var isDescriptive = Helpers.contains(language, DESCRIPTIVE_LANGUAGE);
            final var isAutoDub = Helpers.contains(language, AUTO_DUBBED_LANGUAGE);

            if (!isDescriptive && Helpers.contains(language, DEFAULT_LANGUAGE)) {
                original.add(trackGroup);
            } else if (!isDescriptive && !isAutoDub && hasPreferred
                    && Helpers.startsWith(language, preferredLanguage)) {
                preferredHuman.add(trackGroup);
            } else if (!isDescriptive && hasPreferred && Helpers.startsWith(language, preferredLanguage)) {
                preferredAutoDub.add(trackGroup);
            }

            if (!isDescriptive) {
                nonDescriptive.add(trackGroup);
            }
        }

        if (!original.isEmpty()) {
            return original.toArray(new MediaTrack[0][]);
        }

        if (!preferredHuman.isEmpty()) {
            return preferredHuman.toArray(new MediaTrack[0][]);
        }

        if (!preferredAutoDub.isEmpty()) {
            return preferredAutoDub.toArray(new MediaTrack[0][]);
        }

        return nonDescriptive.isEmpty() ? trackGroups : nonDescriptive.toArray(new MediaTrack[0][]);
    }

    private static String groupLanguage(final MediaTrack[] trackGroup) {
        if (trackGroup != null) {
            for (final var mediaTrack : trackGroup) {
                if (mediaTrack != null && mediaTrack.format != null && mediaTrack.format.language != null) {
                    return mediaTrack.format.language;
                }
            }
        }

        return null;
    }

    private MediaTrack findBestMatch(MediaTrack originTrack) {
        Log.d(TAG, "findBestMatch: Starting: " + originTrack.format);

        Renderer renderer = mRenderers[originTrack.rendererIndex];

        MediaTrack result = createAutoSelection(originTrack.rendererIndex);

        // Checked by the caller, then dropped or rebuilt by the other thread (see #setSelection): no match, the selection is made later
        // (see #createRendererSelection). Not the auto track: selected, it would disable the renderer.
        if (renderer == null || renderer.mediaTracks == null) {
            Log.e(TAG, "findBestMatch: the renderer was released or is being rebuilt");
            return null;
        }

        if (originTrack instanceof VideoTrack) {
            final var videoResult = findBestVideoMatch(originTrack, renderer);
            Log.d(TAG, "findBestMatch: Found: " + videoResult.format);
            return videoResult;
        }

        if (originTrack instanceof AudioTrack) {
            final var audioResult = findBestAudioMatch(originTrack, renderer);
            Log.d(TAG, "findBestMatch: Found: " + audioResult.format);
            return audioResult;
        }

        if (originTrack.format != null) { // not auto selection
            MediaTrack prevResult;
            MediaTrack tmpResult = null;

            MediaTrack[][] mediaTracks = filterByLanguage(renderer.mediaTracks, originTrack);

            outerloop:
            for (int groupIndex = 0; groupIndex < mediaTracks.length; groupIndex++) {
                prevResult = result;

                // Very rare NPE fix
                MediaTrack[] trackGroup = mediaTracks[groupIndex];

                if (trackGroup == null) {
                    Log.e(TAG, "Track selection error. Media track group %s is empty.", groupIndex);
                    continue;
                }

                for (MediaTrack mediaTrack : trackGroup) {
                    if (mediaTrack == null || hasPlaybackGlitch(mediaTrack)) {
                        continue;
                    }

                    // Fix muted audio on stream with higher bitrate than the target
                    // Voice boost is opt-in. Fall back to it only when nothing else is playable.
                    if (tmpResult == null || (TrackSelectorUtil.isUnwantedVb(originTrack.format, tmpResult.format)
                            && !TrackSelectorUtil.isUnwantedVb(originTrack.format, mediaTrack.format))) {
                        tmpResult = mediaTrack;
                    }

                    int bounds = originTrack.inBounds(mediaTrack);

                    // Multiple ru track fix (same id!) Example: https://www.youtube.com/watch?v=l3htINlc2ic
                    if (bounds == 0 && MediaTrack.bitrateEquals(originTrack, mediaTrack)) {
                        result = mediaTrack;
                        break outerloop;
                    }

                    if (bounds >= 0) {
                        int compare = mediaTrack.compare(result);

                        //if (compare == 0) {
                        //    if (MediaTrack.codecEquals(mediaTrack, originTrack)) {
                        //        result = mediaTrack;
                        //    }
                        //} else if (compare > 0) {
                        //    if (!MediaTrack.preferByCodec(result, mediaTrack)) {
                        //        result = mediaTrack;
                        //    }
                        //}

                        if (compare == 0 && MediaTrack.preferByVariant(originTrack, result, mediaTrack)) {
                            if (MediaTrack.codecEquals(mediaTrack, originTrack)) {
                                result = mediaTrack;
                            } else if (!MediaTrack.codecEquals(result, originTrack) &&
                                    !MediaTrack.preferByCodec(result, mediaTrack)) {
                                result = mediaTrack;
                            }
                        } else if (compare > 0) {
                            if (!MediaTrack.preferByCodec(result, mediaTrack)) {
                                result = mediaTrack;
                            }
                        }
                    }
                }

                // Don't let change the codec beside needed one.
                // Handle situation where same codecs in different groups (e.g. subtitles).
                if (MediaTrack.codecEquals(result, originTrack)) {
                    if (MediaTrack.codecEquals(prevResult, originTrack) && prevResult.compare(result) > 0) {
                        result = prevResult;
                    }
                } else if (MediaTrack.codecEquals(prevResult, originTrack)) {
                    result = prevResult;
                } else if (prevResult.compare(result) == 0) { // Formats are the same except the codecs
                    if (MediaTrack.preferByCodec(prevResult, result)) {
                        result = prevResult;
                    }
                }
            }

            // Fix muted audio/video on stream with higher bitrate than the target
            if ((result instanceof AudioTrack || result instanceof VideoTrack) && result.isEmpty() && tmpResult != null) {
                result = tmpResult;
            }
        }

        Log.d(TAG, "findBestMatch: Found: " + result.format);

        return result;
    }

    private void applyOverride(int rendererIndex) {
        Renderer renderer = mRenderers[rendererIndex];

        if (renderer == null) {
            return;
        }

        mTrackSelector.setParameters(mTrackSelector.buildUponParameters().setRendererDisabled(rendererIndex, renderer.isDisabled));

        MediaTrack selectedTrack = renderer.selectedTrack;

        if (selectedTrack != null && selectedTrack.groupIndex != -1) {
            Log.d(TAG, "Setting override for renderer %s, group %s, track %s...", rendererIndex, selectedTrack.groupIndex, selectedTrack.trackIndex);

            mTrackSelector.setParameters(mTrackSelector.buildUponParameters().setSelectionOverride(
                    rendererIndex, renderer.trackGroups, new SelectionOverride(selectedTrack.groupIndex, selectedTrack.trackIndex)
            ));
        } else {
            Log.e(TAG, "Something went wrong. Selected track not found for renderer=%s", rendererIndex);
            mTrackSelector.setParameters(mTrackSelector.buildUponParameters().clearSelectionOverrides(rendererIndex)); // Auto quality button selected
        }
    }

    private MediaTrack createAutoSelection(int rendererIndex) {
        return MediaTrack.forRendererIndex(rendererIndex);
    }

    private boolean hasSelection(int rendererIndex) {
        return mRenderers[rendererIndex] != null && mRenderers[rendererIndex].selectedTrack != null;
    }

    /**
     * Trying to filter languages preferred by the user
     */
    private MediaTrack[][] filterByLanguage(MediaTrack[][] trackGroupList, MediaTrack originTrack) {
        if (!(originTrack instanceof AudioTrack) || trackGroupList.length <= 2) { // non-translated list has max 2 groups
            return trackGroupList;
        }

        String audioLanguage = fixLangCode(PlayerData.instance(mContext).getAudioLanguage());

        String resultLanguage = null;
        String originLanguage = null;

        if (originTrack.format != null && !TextUtils.isEmpty(originTrack.format.language)) {
            originLanguage = originTrack.format.language;
        }

        if (originTrack.isSaved) {
            resultLanguage = TextUtils.isEmpty(audioLanguage) ? null : audioLanguage; // None/Default selection ("")
            originLanguage = null; // fallback to the default language
        }

        List<MediaTrack[]> resultTracks = null;
        List<MediaTrack[]> originTracks = null;
        List<MediaTrack[]> resultTracksFallback = null;

        //// Tracks are grouped by the language/formats
        //for (MediaTrack[] trackGroup : trackGroupList) {
        //    if (trackGroup != null && trackGroup.length >= 1) {
        //        MediaTrack mediaTrack = null;
        //
        //        // All tracks in the group have same language. Pick up first non empty.
        //        for (MediaTrack track : trackGroup) {
        //            if (track != null) {
        //                mediaTrack = track;
        //                break;
        //            }
        //        }
        //
        //        if (mediaTrack != null && mediaTrack.format != null) {
        //            if (resultLanguage != null && Helpers.startsWith(mediaTrack.format.language, resultLanguage)) { // en-us
        //                if (resultTracks == null) {
        //                    resultTracks = new ArrayList<>();
        //                }
        //
        //                resultTracks.add(trackGroup);
        //            } else if (originLanguage != null && Helpers.startsWith(mediaTrack.format.language, originLanguage)) {
        //                if (originTracks == null) {
        //                    originTracks = new ArrayList<>();
        //                }
        //
        //                originTracks.add(trackGroup);
        //            } else if (Helpers.contains(mediaTrack.format.language, DEFAULT_LANGUAGE)) { // original, descriptive, dubbed, secondary
        //                if (resultTracksFallback == null) {
        //                    resultTracksFallback = new ArrayList<>();
        //                }
        //
        //                resultTracksFallback.add(trackGroup);
        //            }
        //        }
        //    }
        //}

        // Tracks are grouped by the language/formats
        for (MediaTrack[] trackGroup : trackGroupList) {
            if (trackGroup != null && trackGroup.length >= 1) {
                List<MediaTrack> resultGroup = null;
                List<MediaTrack> originGroup = null;
                List<MediaTrack> fallbackGroup = null;
                for (MediaTrack mediaTrack : trackGroup) {
                    if (mediaTrack == null || mediaTrack.format == null) {
                         continue;
                    }

                    if (resultLanguage != null && Helpers.startsWith(mediaTrack.format.language, resultLanguage)) { // en-us
                        if (resultGroup == null) {
                            resultGroup = new ArrayList<>();
                        }

                        resultGroup.add(mediaTrack);
                    } else if (originLanguage != null && Helpers.startsWith(mediaTrack.format.language, originLanguage)) {
                        if (originGroup == null) {
                            originGroup = new ArrayList<>();
                        }

                        originGroup.add(mediaTrack);
                    } else if (Helpers.contains(mediaTrack.format.language, DEFAULT_LANGUAGE)) { // original, descriptive, dubbed, secondary
                        if (fallbackGroup == null) {
                            fallbackGroup = new ArrayList<>();
                        }

                        fallbackGroup.add(mediaTrack);
                    }
                }

                if (resultGroup != null) {
                    if (resultTracks == null) {
                        resultTracks = new ArrayList<>();
                    }
                    resultTracks.add(resultGroup.toArray(new MediaTrack[0]));
                }

                if (originGroup != null) {
                    if (originTracks == null) {
                        originTracks = new ArrayList<>();
                    }
                    originTracks.add(originGroup.toArray(new MediaTrack[0]));
                }

                if (fallbackGroup != null) {
                    if (resultTracksFallback == null) {
                        resultTracksFallback = new ArrayList<>();
                    }
                    resultTracksFallback.add(fallbackGroup.toArray(new MediaTrack[0]));
                }
            }
        }

        if (resultTracks != null && !resultTracks.isEmpty()) {
            return resultTracks.toArray(new MediaTrack[0][]);
        }

        if (originTracks != null && !originTracks.isEmpty()) {
            return originTracks.toArray(new MediaTrack[0][]);
        }

        if (resultTracksFallback != null && !resultTracksFallback.isEmpty()) {
            return resultTracksFallback.toArray(new MediaTrack[0][]);
        }

        // No track is labelled original. Don't let an unrecognized original lose to a dub or an audio description.
        MediaTrack[][] notDubbedTracks = excludeByLanguage(trackGroupList, DUBBED_LANGUAGE, DESCRIPTIVE_LANGUAGE);

        if (notDubbedTracks.length > 0) {
            return notDubbedTracks;
        }

        // An unrecognized original is labelled dubbed. AI dubs are always labelled as such.
        MediaTrack[][] notAutoDubbedTracks = excludeByLanguage(trackGroupList, AUTO_DUBBED_LANGUAGE, DESCRIPTIVE_LANGUAGE);

        if (notAutoDubbedTracks.length > 0) {
            return notAutoDubbedTracks;
        }

        return trackGroupList;
    }

    /**
     * Drops the tracks whose language label contains any of the given audio contents, e.g. "de (dubbed-auto)"
     */
    private static MediaTrack[][] excludeByLanguage(MediaTrack[][] trackGroupList, String... audioContents) {
        List<MediaTrack[]> resultTracks = new ArrayList<>();

        for (MediaTrack[] trackGroup : trackGroupList) {
            if (trackGroup == null) {
                continue;
            }

            List<MediaTrack> resultGroup = new ArrayList<>();

            for (MediaTrack mediaTrack : trackGroup) {
                if (mediaTrack != null && mediaTrack.format != null && !Helpers.containsAny(mediaTrack.format.language, audioContents)) {
                    resultGroup.add(mediaTrack);
                }
            }

            if (!resultGroup.isEmpty()) {
                resultTracks.add(resultGroup.toArray(new MediaTrack[0]));
            }
        }

        return resultTracks.toArray(new MediaTrack[0][]);
    }

    // Track array manipulation.
    private static int[] getTracksAdding(SelectionOverride override, int addedTrack) {
        int[] tracks = override.tracks;
        tracks = Arrays.copyOf(tracks, tracks.length + 1);
        tracks[tracks.length - 1] = addedTrack;
        return tracks;
    }

    private static int[] getTracksRemoving(SelectionOverride override, int removedTrack) {
        int[] tracks = new int[override.length - 1];
        int trackCount = 0;
        for (int i = 0; i < tracks.length + 1; i++) {
            int track = override.tracks[i];
            if (track != removedTrack) {
                tracks[trackCount++] = track;
            }
        }
        return tracks;
    }

    /**
     * Get the number of tracks with the same resolution.
     * <p>I assume that the tracks already have been sorted in descendants order. <br/>
     * <p>Details: {@code com.liskovsoft.smartyoutubetv.flavors.exoplayer.youtubeinfoparser.mpdbuilder.MyMPDBuilder}
     * @param group the group
     * @param trackIndex current track in group
     * @return
     */
    private int getRelatedTrackOffsets(TrackGroup group, int trackIndex) {
        int prevHeight = 0;
        int offset = 0;
        for (int i = trackIndex; i > 0; i--) {
            Format format = group.getFormat(i);
            if (prevHeight == 0) {
                prevHeight = format.height;
            } else if (prevHeight == format.height) {
                offset++;
            } else {
                break;
            }
        }
        return offset;
    }

    private static class Renderer {
        public boolean isDisabled;
        /**
         * Formats in HDR were left out: no hardware decoder plays them in HDR (see Utils#isHdrUndecodable)
         */
        public boolean hasHiddenHdr;
        public TrackGroupArray trackGroups;
        public MediaTrack[][] mediaTracks;
        public SortedSet<MediaTrack> sortedTracks;
        public MediaTrack selectedTrack;
    }

    private static class MediaTrackFormatComparator implements Comparator<MediaTrack> {
        @Override
        public int compare(MediaTrack mediaTrack1, MediaTrack mediaTrack2) {
            Format format1 = mediaTrack1.format;
            Format format2 = mediaTrack2.format;

            if (format1 == null) { // assume it's auto option
                return -1;
            }

            if (format2 == null) { // assume it's auto option
                return 1;
            }

            // sort video tracks by the policy ranking (the order picks and fallbacks walk, see findBestVideoMatch)
            if (mediaTrack1.rendererIndex == RENDERER_INDEX_VIDEO
                    && mediaTrack2.rendererIndex == RENDERER_INDEX_VIDEO) {
                int policy = VideoTrack.compareByPolicy(mediaTrack2, mediaTrack1);
                return policy == 0 ? 1 : policy; // NOTE: don't return 0 or track will be removed
            }

            // sort subtitles/audio tracks by language code
            if (format1.language != null && format2.language != null) {
                int result = format1.language.compareTo(format2.language);
                if (result != 0) {
                    return result;
                }
            }

            int leftVal = format2.width + (int) format2.frameRate + MediaTrack.getCodecWeight(format2.codecs);
            int rightVal = format1.width + (int) format1.frameRate + MediaTrack.getCodecWeight(format1.codecs);

            int delta = leftVal - rightVal;
            if (delta == 0) {
                int delta2 = format2.bitrate - format1.bitrate;
                return delta2 == 0 ? 1 : delta2; // NOTE: don't return 0 or track will be removed
            }

            return delta;
        }
    }

    private boolean isTrackUnique(MediaTrack mediaTrack) {
        if (!mIsMergedSource) {
            return true;
        }

        Format format = mediaTrack.format;

        // Remove hls un-complete formats altogether
        if (format.codecs == null || format.codecs.isEmpty() || format.bitrate <= 0) {
            return false;
        }

        String hdrTag = TrackSelectorUtil.isHdrFormat(format) ? "hdr" : "";
        // Voice boost is a copy of the original audio. Don't let one replace the other.
        String vbTag = TrackSelectorUtil.isVb(format) ? "vb" : "";

        String formatId = format.width + format.height + format.frameRate + format.sampleMimeType + hdrTag + vbTag + format.language;

        Integer bitrate = mBlacklist.get(formatId);

        //if (bitrate == null || (bitrate < format.bitrate || mediaTrack instanceof AudioTrack)) {
        //  mBlacklist.put(formatId, format.bitrate + 500_000);
        //  return true;
        //}

        if (bitrate == null || bitrate < format.bitrate || (mediaTrack instanceof AudioTrack && Math.abs(bitrate - format.bitrate) > 10_000)) {
            int diff = mediaTrack instanceof AudioTrack ? 0 : 500_000; // video bitrate min diff
            mBlacklist.put(formatId, format.bitrate + diff);
            return true;
        }

        return false;
    }

    /**
     *  Trying to fix error 'AudioSink.InitializationException: AudioTrack init failed'<br/>
     *  By removing mp4a tracks with high bitrate.
     */
    private boolean isErrorInAudio(MediaTrack mediaTrack) {
        if (mediaTrack == null || mediaTrack.format == null) {
            return false;
        }

        if (!PlayerTweaksData.instance(mContext).isUnsafeAudioFormatsEnabled()) {
            return isUnsafeFormat(mediaTrack);
        }

        switch (Build.MODEL) {
            case "Smart TV Pro": // Smart TV Pro (G03_4K_GB) - TCL
                return isUnsafeFormat(mediaTrack);
        }

        return false;
    }

    private boolean isUnsafeFormat(MediaTrack mediaTrack) {
        return mediaTrack.isMP4ACodec() && mediaTrack.format.bitrate >= 195_000;
    }

    private String fixLangCode(String langCode) {
        if (langCode == null) {
            return null;
        }

        switch (langCode) {
            case "in": // Wrong Indonesian
                return "id"; // Correct Indonesian
            default:
                return langCode;
        }
    }

    public MediaTrack getSelectedTrack(int rendererIndex) {
        initRenderer(rendererIndex);

        Renderer renderer = mRenderers[rendererIndex];

        if (renderer == null) {
            return null;
        }

        return renderer.selectedTrack;
    }

    private boolean hasPlaybackGlitch(MediaTrack mediaTrack) {
        // Shorts on Fire TV Cube has green screen or crashed
        return mediaTrack.isAV1Codec()
                && !TrackSelectorUtil.isWideScreen(mediaTrack.format)
                && Helpers.equals(Helpers.getDeviceName(), "AFTGAZL (gazelle)");
    }
}
