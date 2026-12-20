package com.campsite1191.cove.smartyoutubetv2.common.misc;

import android.content.Context;
import android.util.Pair;

import com.campsite1191.cove.mediaserviceinterfaces.MediaItemService;
import com.campsite1191.cove.mediaserviceinterfaces.ServiceManager;
import com.campsite1191.cove.sharedutils.helpers.Helpers;
import android.util.Log;
import com.campsite1191.cove.sharedutils.rx.RxHelper;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.MainUIData;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

public class UnlocalizedTitleProcessor implements OnDataChange, BrowseProcessor {
    private static final String TAG = UnlocalizedTitleProcessor.class.getSimpleName();
    private final OnItemReady mOnItemReady;
    private final MediaItemService mItemService;
    private final MainUIData mMainUIData;
    private boolean mIsUnlocalizedTitlesEnabled;
    private Disposable mResult;

    public UnlocalizedTitleProcessor(Context context, OnItemReady onItemReady) {
        mOnItemReady = onItemReady;
        ServiceManager service = YouTubeServiceManager.instance();
        mItemService = service.getMediaItemService();
        mMainUIData = MainUIData.instance(context);
        mMainUIData.setOnChange(this);
        initData();
    }

    @Override
    public void onDataChange() {
        initData();
    }

    private void initData() {
        mIsUnlocalizedTitlesEnabled = mMainUIData.isUnlocalizedTitlesEnabled();
    }

    @Override
    public void process(VideoGroup videoGroup) {
        if (!mIsUnlocalizedTitlesEnabled || videoGroup == null || videoGroup.isEmpty()) {
            return;
        }

        List<String> videoIds = getVideoIds(videoGroup);

        // Each one asked already (e.g. processed again when the filters showed cards again, see BasePresenter.onFiltersApplied)
        if (videoIds.isEmpty()) {
            return;
        }

        mResult = Observable.fromIterable(videoIds)
                .flatMap(videoId -> mItemService.getUnlocalizedTitleObserve(videoId)
                        .map(newTitle -> new Pair<>(videoId, newTitle)))
                .subscribe(title -> {
                    Video video = videoGroup.findVideoById(title.first);
                    if (video == null) {
                        return;
                    }
                    // Its own field: DeArrow's title goes before it, and a DeArrow answer without a title doesn't clear it
                    video.unlocalizedTitle = title.second; // sometimes player titles localized while cards not
                    if (!Helpers.equals(video.title, video.unlocalizedTitle)) {
                        mOnItemReady.onItemReady(video);
                    }
                },
                error -> {
                    Log.d(TAG, "Unlocalized title: Cannot process the video");
                });
    }

    @Override
    public void dispose() {
        RxHelper.disposeActions(mResult);
    }

    private List<String> getVideoIds(VideoGroup videoGroup) {
        List<String> result = new ArrayList<>();

        for (Video video : videoGroup.getVideos()) {
            // Not DeArrow's flag: DeArrow goes first (see BrowseProcessorManager) and marks every video
            if (video.unlocalizedTitleProcessed) {
                continue;
            }
            video.unlocalizedTitleProcessed = true;

            // A card without a video (e.g. a channel's) has no title to look up, and a null id ends Observable.fromIterable with an
            // error, which left the rest of the row untranslated
            if (video.videoId != null) {
                result.add(video.videoId);
            }
        }

        return result;
    }
}
