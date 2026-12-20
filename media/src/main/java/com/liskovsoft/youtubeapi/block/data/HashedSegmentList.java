package com.liskovsoft.youtubeapi.block.data;

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath;

import java.util.List;

/**
 * The answer to a hashed skipSegments request: every video whose id hash begins with the prefix
 */
public class HashedSegmentList {
    @JsonPath("$[*]")
    private List<HashedSegments> mEntries;

    public List<HashedSegments> getEntries() {
        return mEntries;
    }
}
