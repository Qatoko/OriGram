package org.telegram.ui.bots;

import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.AvatarSpan;
import org.telegram.ui.Business.QuickRepliesController;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.HashMap;

public class BotBiometrySettings extends BaseFragment {

    public static void showPanel(BaseFragment owner) {
        if (owner == null || owner.isFinished || owner.getParentActivity() == null) return;
        Context context = owner.getParentActivity();
        Theme.ResourcesProvider provider = owner.getResourceProvider();
        int account = owner.getCurrentAccount();
        org.telegram.ui.ActionBar.BottomSheet sheet = new org.telegram.ui.ActionBar.BottomSheet(context, false, provider);
        org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView scroll =
                new org.telegram.ui.Components.OriGramSheetMotion.AnimatedScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        android.widget.LinearLayout content = new android.widget.LinearLayout(context);
        content.setOrientation(android.widget.LinearLayout.VERTICAL);
        content.setPadding(org.telegram.messenger.AndroidUtilities.dp(12), org.telegram.messenger.AndroidUtilities.dp(4),
                org.telegram.messenger.AndroidUtilities.dp(12), org.telegram.messenger.AndroidUtilities.dp(8));
        scroll.addView(content, new android.widget.ScrollView.LayoutParams(-1, -2));
        org.telegram.ui.Components.OriGramSettingsCapsules.addControlSheetTitle(content, provider, getString(R.string.PrivacyBiometryBots));
        android.widget.TextView status = new android.widget.TextView(context);
        status.setText(getString(R.string.Loading));
        status.setGravity(Gravity.CENTER);
        status.setTextColor(org.telegram.ui.Components.OriGramSettingsCapsules.secondaryTextColor(provider));
        content.addView(status, new android.widget.LinearLayout.LayoutParams(-1, -2));
        sheet.setCustomView(scroll);
        org.telegram.ui.Components.OriGramSettingsCapsules.configureCompactControlSheet(sheet, provider);
        sheet.setAllowNestedScroll(true);
        final boolean[] closed = {false};
        if (owner.showDialog(sheet, dialog -> closed[0] = true) == null) return;
        BotBiometry.getBots(context, account, bots -> {
            if (closed[0] || owner.isFinished) return;
            content.removeView(status);
            ArrayList<View> rows = new ArrayList<>();
            for (BotBiometry.Bot bot : bots) {
                SpannableStringBuilder name = new SpannableStringBuilder("a   ");
                AvatarSpan avatar = new AvatarSpan(null, account, 24);
                avatar.setUser(bot.user);
                name.setSpan(avatar, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                name.append(UserObject.getUserName(bot.user));
                org.telegram.ui.Components.OriGramToggleButton toggle =
                        new org.telegram.ui.Components.OriGramToggleButton(context, provider, name);
                toggle.setChecked(!bot.disabled);
                toggle.setOnClickListener(v -> {
                    bot.disabled = !bot.disabled;
                    BotBiometry.toggleBotDisabled(context, account, bot.user.id, bot.disabled);
                    toggle.setChecked(!bot.disabled);
                });
                content.addView(toggle, new android.widget.LinearLayout.LayoutParams(-1, -2));
                rows.add(toggle);
            }
            if (!rows.isEmpty()) org.telegram.ui.Components.OriGramSettingsCapsules.wrap(content, provider, null, rows.toArray(new View[0]));
            status.setText(getString(R.string.PrivacyBiometryBotsInfo));
            status.setTextSize(13);
            status.setPadding(org.telegram.messenger.AndroidUtilities.dp(8), org.telegram.messenger.AndroidUtilities.dp(4),
                    org.telegram.messenger.AndroidUtilities.dp(8), org.telegram.messenger.AndroidUtilities.dp(8));
            content.addView(status, new android.widget.LinearLayout.LayoutParams(-1, -2));
        });
    }

    private UniversalRecyclerView listView;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.PrivacyBiometryBots));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout contentView = new FrameLayout(context);
        ThemeBind.backgroundColor(contentView, Theme.key_windowBackgroundGray, resourceProvider);

        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick);
        listView.setSections();
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.FILL));

        BotBiometry.getBots(getContext(), currentAccount, bots -> {
            biometryBots.clear();
            biometryBots.addAll(bots);
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
        });

        return fragmentView = contentView;
    }

    private final ArrayList<BotBiometry.Bot> biometryBots = new ArrayList<>();
    private final HashMap<BotBiometry.Bot, SpannableStringBuilder> botName = new HashMap<>();

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < biometryBots.size(); ++i) {
            BotBiometry.Bot bot = biometryBots.get(i);
            SpannableStringBuilder name = botName.get(bot);
            if (name == null) {
                name = new SpannableStringBuilder();
                name.append("a   ");
                AvatarSpan avatarSpan = new AvatarSpan(null, currentAccount, 24);
                avatarSpan.setUser(bot.user);
                name.setSpan(avatarSpan, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                name.append(UserObject.getUserName(bot.user));
                botName.put(bot, name);
            }
            items.add(UItem.asCheck(i, name).setChecked(!bot.disabled));
        }
        items.add(UItem.asShadow(LocaleController.getString(R.string.PrivacyBiometryBotsInfo)));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.viewType == UniversalAdapter.VIEW_TYPE_CHECK) {
            if (item.id < 0 || item.id >= biometryBots.size()) return;
            BotBiometry.Bot bot = biometryBots.get(item.id);
            bot.disabled = !bot.disabled;
            BotBiometry.toggleBotDisabled(getContext(), currentAccount, bot.user.id, bot.disabled);
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

}
