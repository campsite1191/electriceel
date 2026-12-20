package com.campsite1191.cove.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;

import com.campsite1191.cove.mediaserviceinterfaces.ServiceManager;
import android.util.Log;
import com.campsite1191.cove.sharedutils.rx.RxHelper;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.utils.ErrorMessages;
import com.campsite1191.cove.youtubeapi.service.YouTubeServiceManager;

import io.reactivex.disposables.Disposable;

public class YTSignInPresenter extends SignInPresenter {
    private static final String TAG = YTSignInPresenter.class.getSimpleName();
    public static final String SIGN_IN_URL = "https://yt.be/activate"; // 18+, no search history
    private static final String QR_SIGN_IN_URL = "https://youtube.com/qr/activate/";
    //private static final String SIGN_IN_URL = "https://youtube.com/tv/activate"; // 18+, no search history
    //private static final String SIGN_IN_URL = "https://youtube.com/activate"; // age restricted, supports search history
    @SuppressLint("StaticFieldLeak")
    private static YTSignInPresenter sInstance;
    private final ServiceManager mService;
    private Disposable mSignInAction;

    private YTSignInPresenter(Context context) {
        super(context);
        mService = YouTubeServiceManager.instance();
    }

    public static YTSignInPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new YTSignInPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void unhold() {
        RxHelper.disposeActions(mSignInAction);
        sInstance = null;
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        unhold();
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();
        RxHelper.disposeActions(mSignInAction);
        updateUserCode();
    }

    @Override
    public void onActionClicked() {
        if (getView() != null) {
            getView().close();
        }
    }

    private void updateUserCode() {
        mSignInAction = mService.getSignInService().signInObserve()
                .subscribe(
                        userCode ->
                                getView().showCode(userCode, SIGN_IN_URL, QR_SIGN_IN_URL + userCode.replace(" ", "-")),
                        error -> {
                            Log.e(TAG, String.format("Sign in error: %s", error.getMessage()));
                            if (getView() != null) {
                                getView().showCode(ErrorMessages.describe(error), "");
                            }
                        },
                        () -> {
                            // Success
                            if (getView() != null) {
                                getView().close();
                            }

                            AccountSelectionPresenter.instance(getContext()).show(true);
                        }
                 );
    }
}
