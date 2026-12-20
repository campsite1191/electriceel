package com.liskovsoft.youtubeapi.block;

import com.liskovsoft.sharedutils.prefs.GlobalPreferences;
import com.liskovsoft.youtubeapi.block.data.HashedSegmentList;
import com.liskovsoft.youtubeapi.block.data.HashedSegments;
import com.liskovsoft.youtubeapi.block.data.SegmentList;
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper;
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper;
import retrofit2.Call;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;

public class SponsorBlockService {
    private static SponsorBlockService sInstance;
    private final SponsorBlockApi mSponsorBlockApi;

    private SponsorBlockService() {
        mSponsorBlockApi = RetrofitHelper.create(SponsorBlockApi.class);
    }

    public static SponsorBlockService instance() {
        if (sInstance == null) {
            sInstance = new SponsorBlockService();
        }

        return sInstance;
    }

    public SegmentList getSegmentList(String videoId) {
        return getSegmentList(videoId, null);
    }

    /**
     * Asks by the hash of the video id (its first 4 hex chars), so the server isn't told which video is watched, and keeps
     * the answer of this video only.
     */
    public SegmentList getSegmentList(String videoId, Set<String> categories) {
        String videoIdHash = sha256Hex(videoId);
        String hashPrefix = videoIdHash.substring(0, 4);
        String categoriesJsonArray = categories != null && categories.size() > 0 ?
                ServiceHelper.toJsonArrayString(categories) : null;

        Call<HashedSegmentList> wrapper;

        if (isAltServerEnabled()) {
            wrapper = categoriesJsonArray != null ?
                    mSponsorBlockApi.getSegments2(hashPrefix, categoriesJsonArray) :
                    mSponsorBlockApi.getSegments2(hashPrefix);
        } else {
            wrapper = categoriesJsonArray != null ?
                    mSponsorBlockApi.getSegments(hashPrefix, categoriesJsonArray) :
                    mSponsorBlockApi.getSegments(hashPrefix);
        }

        HashedSegmentList hashedSegmentList = RetrofitHelper.get(wrapper);

        if (hashedSegmentList != null && hashedSegmentList.getEntries() != null) {
            for (HashedSegments entry : hashedSegmentList.getEntries()) {
                if (videoIdHash.equals(entry.getVideoId())) {
                    return SegmentList.from(entry.getSegments());
                }
            }
        }

        return null;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);

            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }

            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every JVM has SHA-256
        }
    }

    private boolean isAltServerEnabled() {
        return GlobalPreferences.isInitialized() && GlobalPreferences.sInstance.isContentBlockAltServerEnabled();
    }
}
