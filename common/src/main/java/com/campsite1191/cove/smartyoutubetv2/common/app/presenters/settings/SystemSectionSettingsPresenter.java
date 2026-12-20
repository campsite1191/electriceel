package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;

import com.campsite1191.cove.smartyoutubetv2.common.R;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;

import java.util.ArrayList;
import java.util.List;

/**
 * The System section of the settings (was General), as cards on its own screen. General is a screen of cards too: the general settings panel,
 * broken up.
 */
public class SystemSectionSettingsPresenter extends BasePresenter<Void> implements SettingsCardsPresenter.Cards {
    private SystemSectionSettingsPresenter(Context context) {
        super(context);
    }

    public static SystemSectionSettingsPresenter instance(Context context) {
        return new SystemSectionSettingsPresenter(context);
    }

    public void show() {
        SettingsCardsPresenter.instance(getContext()).show(this);
    }

    @Override
    public String getTitle(Context context) {
        return context.getString(R.string.settings_system);
    }

    @Override
    public List<SettingsItem> getItems(Context context) {
        List<SettingsItem> items = new ArrayList<>();
        items.add(new SettingsItem(context.getString(R.string.settings_general),
                () -> SystemGeneralSettingsPresenter.instance(context).show(), R.drawable.settings_general)
                .setCards(SystemGeneralSettingsPresenter.instance(context)));

        return items;
    }
}
