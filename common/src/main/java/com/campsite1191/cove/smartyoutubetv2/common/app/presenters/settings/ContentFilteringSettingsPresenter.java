package com.campsite1191.cove.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;

import com.campsite1191.cove.smartyoutubetv2.common.R;
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter;
import com.campsite1191.cove.smartyoutubetv2.common.app.presenters.base.BasePresenter;

import java.util.ArrayList;
import java.util.List;

/**
 * The Content Filtering section of the settings, as cards on its own screen
 */
public class ContentFilteringSettingsPresenter extends BasePresenter<Void> implements SettingsCardsPresenter.Cards {
    private ContentFilteringSettingsPresenter(Context context) {
        super(context);
    }

    public static ContentFilteringSettingsPresenter instance(Context context) {
        return new ContentFilteringSettingsPresenter(context);
    }

    public void show() {
        SettingsCardsPresenter.instance(getContext()).show(this);
    }

    @Override
    public String getTitle(Context context) {
        return context.getString(R.string.settings_content_filtering);
    }

    @Override
    public List<SettingsItem> getItems(Context context) {
        List<SettingsItem> items = new ArrayList<>();
        items.add(new SettingsItem(context.getString(R.string.content_filtering_filtering),
                () -> FilteringSettingsPresenter.instance(context).show(), R.drawable.settings_content_filtering)
                .setPanel(rows -> FilteringSettingsPresenter.instance(context).appendRows(rows))
                .setDescription(context.getString(R.string.card_desc_filtering)));
        items.add(new SettingsItem(context.getString(R.string.hide_unwanted_content),
                () -> HideContentSettingsPresenter.instance(context).show(), R.drawable.settings_hide_content)
                .setPanel(rows -> HideContentSettingsPresenter.instance(context).appendRows(rows))
                .setDescription(context.getString(R.string.card_desc_hide_content)));
        items.add(new SettingsItem(context.getString(R.string.content_block_provider),
                () -> SponsorBlockSettingsPresenter.instance(context).show(), R.drawable.settings_block)
                .setPanel(rows -> SponsorBlockSettingsPresenter.instance(context).appendRows(rows))
                .setDescription(context.getString(R.string.card_desc_sponsorblock)));
        items.add(new SettingsItem(context.getString(R.string.aislist_provider),
                () -> AiSListSettingsPresenter.instance(context).show(), R.drawable.settings_aislist)
                .setPanel(rows -> AiSListSettingsPresenter.instance(context).appendRows(rows))
                .setDescription(context.getString(R.string.card_desc_aislist)));

        // Each card only builds its panel: shown again unseen when settings change under it (see SettingsItem.setRebuildable)
        for (SettingsItem item : items) {
            item.setRebuildable();
        }

        return items;
    }
}
