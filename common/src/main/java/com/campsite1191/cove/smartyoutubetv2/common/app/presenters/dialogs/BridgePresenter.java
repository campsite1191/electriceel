package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;
import com.campsite1191.cove.sharedutils.helpers.Helpers;
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers;
import android.util.Log;
import com.campsite1191.cove.smartyoutubetv2.common.R;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.misc.MotherActivity;
import com.campsite1191.cove.smartyoutubetv2.common.prefs.GeneralData;
import com.campsite1191.cove.smartyoutubetv2.common.utils.LoadingManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

abstract class BridgePresenter extends BasePresenter<Void> implements MotherActivity.OnResult {
    private static final String TAG = BridgePresenter.class.getSimpleName();
    private final GeneralData mGeneralData;
    private boolean mRemoveOldApkFirst;
    private String mBridgePath;
    private boolean mForceInstall;

    public BridgePresenter(Context context) {
        super(context);

        mGeneralData = GeneralData.instance(context);
    }

    public void start() {
        if (!mGeneralData.isBridgeCheckEnabled()) {
            onFinish();
            return;
        }
        
        runBridgeInstaller(false);
    }

    private void startDialog() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        OptionItem updateCheckOption = UiOptionItem.from(
                getContext().getString(R.string.enable_voice_search),
                option -> installBridgeIfNeeded());

        settingsPresenter.appendSingleSwitch(
                UiOptionItem.from(getContext().getString(R.string.show_again),
                optionItem -> mGeneralData.setBridgeCheckEnabled(optionItem.isSelected()),
                mGeneralData.isBridgeCheckEnabled())
        );
        settingsPresenter.appendSingleButton(updateCheckOption);

        //settingsPresenter.setOnFinish(getOnFinish());
        settingsPresenter.showDialog(getContext().getString(R.string.enable_voice_search));
    }

    public void runBridgeInstaller(boolean force) {
        mForceInstall = force;

        if (!checkLauncher()) {
            onFinish();
            return;
        }

        if (mForceInstall) {
            LoadingManager.showLoading(getContext(), true);
        }

        // Original tube installed
        mRemoveOldApkFirst = isOldApkInstalled();
        // Download apk first and start dialog when download complete
        downloadPackageFromUrl(getContext(), getPackageUrl());
    }

    private boolean isOldApkInstalled() {
        PackageInfo info = getPackageSignature(getPackageName());

        return info != null && !Helpers.equalsAny(info.signatures[0].hashCode(), getPackageSignatureHash());
    }

    private PackageInfo getPackageSignature(String pkgName) {
        PackageManager manager = getContext().getPackageManager();
        PackageInfo packageInfo = null;

        try {
            packageInfo = manager.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES);
        } catch (NameNotFoundException e) {
            e.printStackTrace();
        }

        return packageInfo;
    }

    private void downloadPackageFromUrl(Context context, String pkgUrl) {
        Log.d(TAG, "Installing bridge apk");

        new Thread(() -> {
            File apk = new File(context.getCacheDir(), "bridge.apk");

            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(pkgUrl).openConnection();
                connection.connect();

                try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(apk)) {
                    byte[] buffer = new byte[8 * 1024];
                    int read;

                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }

                Helpers.postOnUiThread(() -> onDownloadCompleted(apk.getAbsolutePath()));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void onDownloadCompleted(String path) {
        mBridgePath = path;

        if (mBridgePath != null) {
            if (mForceInstall) {
                installBridgeIfNeeded();
            } else {
                startDialog();
            }
        }
    }

    private void installBridgeFromPath(Context context) {
        Helpers.installPackage(context, mBridgePath);
    }

    @Override
    public void onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == Helpers.REMOVE_PACKAGE_CODE && !isOldApkInstalled()) {
            installBridgeFromPath(getContext());
        } else {
            MessageHelpers.showMessage(getContext(), "The package " + getPackageName() + " cannot be uninstalled!");
        }
    }

    private void installBridgeIfNeeded() {
        LoadingManager.showLoading(getContext(), false);

        if (mRemoveOldApkFirst) {
            if (getContext() instanceof MotherActivity) {
                ((MotherActivity) getContext()).addOnResult(this);

                Helpers.removePackageAndGetResult((Activity) getContext(), getPackageName());
            }
        } else {
            installBridgeFromPath(getContext());
        }
    }

    protected abstract String getPackageName();
    protected abstract String getPackageUrl();
    protected abstract Integer[] getPackageSignatureHash();
    protected abstract boolean checkLauncher();
}
