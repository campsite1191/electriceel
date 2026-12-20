package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;
import com.campsite1191.cove.sharedutils.helpers.AppInfoHelpers;
import com.campsite1191.cove.sharedutils.helpers.Helpers;
import com.campsite1191.cove.sharedutils.helpers.MessageHelpers;
import com.campsite1191.cove.smartyoutubetv2.common.R;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsRows;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.ATVBridgePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.dialogs.AmazonBridgePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.campsite1191.cove.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public class AboutSettingsPresenter extends BasePresenter<Void> {
    public AboutSettingsPresenter(Context context) {
        super(context);
    }

    public static AboutSettingsPresenter instance(Context context) {
        return new AboutSettingsPresenter(context);
    }

    public void show() {
        AppDialogPresenter.instance(getContext()).showPanel(String.format("%s %s",
                getContext().getString(com.campsite1191.cove.media.R.string.app_name),
                AppInfoHelpers.getAppVersionName(getContext())), this::appendRows, null);
    }

    /**
     * The rows of the panel show shows (see SettingsPanel)
     */
    public void appendRows(SettingsRows settingsPresenter) {
        appendInstallBridge(settingsPresenter);
    }

    private void appendInstallBridge(SettingsRows settingsPresenter) {
        OptionItem installBridgeOption = UiOptionItem.from(
                getContext().getString(R.string.install_bridge),
                option -> startBridgePresenter());

        settingsPresenter.appendSingleButton(installBridgeOption);
    }

    private void startBridgePresenter() {
        MessageHelpers.showLongMessage(getContext(), R.string.enable_voice_search_desc);

        ATVBridgePresenter atvPresenter = ATVBridgePresenter.instance(getContext());
        atvPresenter.runBridgeInstaller(true);
        atvPresenter.unhold();

        AmazonBridgePresenter amazonPresenter = AmazonBridgePresenter.instance(getContext());
        amazonPresenter.runBridgeInstaller(true);
        amazonPresenter.unhold();
    }
}
