package com.liskovsoft.youtubeapi.next.v1.models;

import com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath;
import com.liskovsoft.googlecommon.common.models.items.Thumbnail;

import java.util.List;

public class VideoOwner {
    public static final String BADGE_ICON_VERIFIED = "CHECK_CIRCLE_THICK";
    public static final String BADGE_STYLE_VERIFIED = "BADGE_STYLE_TYPE_VERIFIED";
    @JsonPath("$.thumbnail.thumbnails[*]")
    private List<Thumbnail> mThumbnails;
    @JsonPath({"$.title.simpleText", "$.title.runs[0].text"})
    private String mVideoAuthor;
    @JsonPath({"$.subscriptionButton.subscribed", "$.subscribed", "$.subscribeButton.subscribeButtonRenderer.subscribed"})
    private Boolean mIsSubscribed;
    @JsonPath({"$.navigationEndpoint.browseEndpoint.browseId", "$.subscribeButton.subscribeButtonRenderer.channelId"})
    private String mChannelId;
    @JsonPath({"$.subscriberCountText.simpleText", "$.subscriberCountText.runs[0].text", "$.subscribeButton.subscribeButtonRenderer.subscriberCountText.runs[0].text"})
    private String mSubscriberCount;
    @JsonPath({"$.longSubscriberCountText.runs[0].text", "$.subscribeButton.subscribeButtonRenderer.longSubscriberCountText.runs[0].text"})
    private String mSubscriberCountLong;
    @JsonPath({"$.shortSubscriberCountText.runs[0].text", "$.subscribeButton.subscribeButtonRenderer.shortSubscriberCountText.runs[0].text"})
    private String mSubscriberCountShort;
    @JsonPath("$.badges[*].metadataBadgeRenderer.icon.iconType")
    private List<String> mBadgeIconTypes;
    @JsonPath("$.badges[*].metadataBadgeRenderer.style")
    private List<String> mBadgeStyles;

    public String getVideoAuthor() {
        return mVideoAuthor;
    }

    public Boolean isSubscribed() {
        return mIsSubscribed;
    }

    public String getChannelId() {
        return mChannelId;
    }

    public String getSubscriberCount() {
        return mSubscriberCount;
    }

    public String getSubscriberCountLong() {
        return mSubscriberCountLong;
    }

    public String getSubscriberCountShort() {
        return mSubscriberCountShort;
    }

    public List<Thumbnail> getThumbnails() {
        return mThumbnails;
    }

    /**
     * The channel has YouTube's verified badge (the check after its name): its owner badge is the check icon, or says it
     * is the verified one (the icon alone isn't translated, the style may be missing).
     */
    public boolean isVerified() {
        if (mBadgeIconTypes != null && mBadgeIconTypes.contains(BADGE_ICON_VERIFIED)) {
            return true;
        }

        return mBadgeStyles != null && mBadgeStyles.contains(BADGE_STYLE_VERIFIED);
    }
}
