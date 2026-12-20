package com.liskovsoft.youtubeapi.block.data;

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath;

import java.util.List;

/**
 * One video of a hashed skipSegments answer: the full SHA-256 of its id, and its segments
 */
public class HashedSegments {
    @JsonPath("$.videoID")
    private String mVideoId;

    @JsonPath("$.segments[*]")
    private List<Segment> mSegments;

    public String getVideoId() {
        return mVideoId;
    }

    public List<Segment> getSegments() {
        return mSegments;
    }
}
