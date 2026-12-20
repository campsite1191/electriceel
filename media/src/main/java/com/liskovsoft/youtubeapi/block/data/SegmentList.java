package com.liskovsoft.youtubeapi.block.data;

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath;

import java.util.List;

public class SegmentList {
    @JsonPath("$[*]")
    private List<Segment> mSegments;

    public List<Segment> getSegments() {
        return mSegments;
    }

    public static SegmentList from(List<Segment> segments) {
        SegmentList list = new SegmentList();
        list.mSegments = segments;
        return list;
    }
}
