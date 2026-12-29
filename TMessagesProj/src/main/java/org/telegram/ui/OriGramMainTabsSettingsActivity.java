package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.OriGramMainTabOrder;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.glass.GlassTabView;

/** One interactive native capsule preview; taps edit the selection, never open real pages. */
public final class OriGramMainTabsSettingsActivity extends BaseFragment {
    private int[] order;
    private int selected = OriGramMainTabOrder.CHATS;
    private boolean news, calls;
    private MainTabsLayout preview;
    private GlassTabView[] tabs;
    private OriGramActionButton left, right, reset;

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(ogText("main_tabs_editor"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        order = MainTabsActivity.oriGramTabOrder();
        news = getMessagesController().newsFeedAllowed();
        calls = getMessagesController().callsTabShown();

        ScrollView root = new ScrollView(context);
        root.setFillViewport(true);
        root.setVerticalScrollBarEnabled(false);
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(16));
        root.addView(content, new ScrollView.LayoutParams(-1, -2));

        FrameLayout host = new FrameLayout(context);
        host.setPadding(0, dp(8), 0, dp(8));
        preview = new MainTabsLayout(context, getResourceProvider());
        preview.setClipChildren(false);
        int pad = dp(DialogsActivity.MAIN_TABS_MARGIN + 4);
        preview.setPadding(pad, pad, pad, pad);
        preview.setMaxWidth(dp(328 + DialogsActivity.MAIN_TABS_MARGIN * 2));
        // A flat theme surface in the editor: no real page or blur source behind it.
        preview.setBackground(Theme.createRoundRectDrawable(dp(DialogsActivity.MAIN_TABS_HEIGHT / 2f),
                getThemedColor(Theme.key_windowBackgroundWhite)));
        tabs = new GlassTabView[OriGramMainTabOrder.PROFILE + 1];
        for (final int id : order) {
            GlassTabView tab = MainTabsActivity.createOriGramTab(context, getResourceProvider(), currentAccount, id);
            tabs[id] = tab;
            preview.addView(tab);
            preview.addTabToIgnoreClick(tab);
            preview.setViewVisible(tab, OriGramMainTabOrder.available(id, news, calls), false);
            tab.setOnClickListener(v -> {
                if (!OriGramMainTabOrder.available(id, news, calls)) return;
                selected = id;
                refresh(true);
            });
        }
        host.addView(preview, new FrameLayout.LayoutParams(-1, dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS), Gravity.CENTER));
        content.addView(host, new LinearLayout.LayoutParams(-1, -2));

        left = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_left"));
        right = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_right"));
        reset = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_reset"));
        left.setOnClickListener(v -> move(-1));
        right.setOnClickListener(v -> move(1));
        reset.setOnClickListener(v -> {
            MainTabsActivity.resetOriGramTabOrder();
            order = MainTabsActivity.oriGramTabOrder();
            refresh(true);
        });
        for (View control : new View[]{left, right, reset}) content.addView(control, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("main_tabs_choose")), host, left, right, reset);

        TextView info = new TextView(context);
        info.setText(ogText("main_tabs_order_info"));
        info.setTextSize(13);
        info.setGravity(Gravity.CENTER);
        info.setTextColor(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider()));
        info.setPadding(dp(12), dp(4), dp(12), dp(8));
        content.addView(info, new LinearLayout.LayoutParams(-1, -2));

        fragmentView = root;
        refresh(false);
        return root;
    }

    private void move(int direction) {
        if (!OriGramMainTabOrder.move(order, selected, direction, news, calls)) return;
        MainTabsActivity.saveOriGramTabOrder(order);
        refresh(true);
    }

    private void refresh(boolean animated) {
        if (preview == null) return;
        MainTabsActivity.applyOriGramTabOrder(preview, tabs, order);
        preview.setTabSelected(tabs[selected], animated);
        left.setEnabled(OriGramMainTabOrder.move(order.clone(), selected, -1, news, calls));
        right.setEnabled(OriGramMainTabOrder.move(order.clone(), selected, 1, news, calls));
        reset.setEnabled(!java.util.Arrays.equals(order, OriGramMainTabOrder.parse("")));
    }

    @Override public void onResume() {
        super.onResume();
        if (preview == null) return;
        news = getMessagesController().newsFeedAllowed();
        calls = getMessagesController().callsTabShown();
        if (!OriGramMainTabOrder.available(selected, news, calls)) selected = OriGramMainTabOrder.CHATS;
        for (int id : order) preview.setViewVisible(tabs[id], OriGramMainTabOrder.available(id, news, calls), true);
        refresh(false);
    }
}
