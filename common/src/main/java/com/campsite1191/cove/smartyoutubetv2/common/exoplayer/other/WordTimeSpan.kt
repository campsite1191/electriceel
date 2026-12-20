package com.campsite1191.cove.smartyoutubetv2.common.exoplayer.other

/**
 * Over a word of a cue's text: when the word starts to be said, as the subtitles time it. YouTube's automatic captions time each
 * word of a line but the first, which starts with the cue (see WebvttCueParser). Not a style: nothing draws it.
 * Media3's WebVTT parser no longer produces these spans.
 *
 * @property timeUs In the subtitle's own time, as its cues' times are.
 */
class WordTimeSpan(@JvmField val timeUs: Long)
