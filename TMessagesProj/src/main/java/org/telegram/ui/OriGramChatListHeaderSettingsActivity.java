package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.MenuDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramToggleButton;

/** Local header presentation, independent of the bottom navigation and folder settings. */
public final class OriGramChatListHeaderSettingsActivity extends BaseFragment {
    private static final String CENTER = "origram_list_header_center";
    private static final String FOLDER = "origram_list_header_folder_title";

    private ActionBar preview;
    private OriGramToggleButton center, folder;
    private OriGramActionButton reset;
    private TextView allSample, personalSample;
    private boolean personalSelected = true;

    private static SharedPreferences prefs() {
        return MessagesController.getGlobalMainSettings();
    }

    static boolean isCentered() {
        return prefs().getBoolean(CENTER, false);
    }

    static boolean usesFolderTitle() {
        return prefs().getBoolean(FOLDER, false);
    }

    @Override public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(ogText("list_header_editor"));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });

        ScrollView root = new ScrollView(context);
        root.setFillViewport(true);
        root.setVerticalScrollBarEnabled(false);
        root.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundGray));
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(16));
        root.addView(content, new ScrollView.LayoutParams(-1, -2));

        LinearLayout sample = new LinearLayout(context);
        sample.setOrientation(LinearLayout.VERTICAL);
        sample.setBackground(Theme.createRoundRectDrawable(dp(20), getThemedColor(Theme.key_windowBackgroundWhite)));
        sample.setClipToOutline(true);
        preview = new ActionBar(context, getResourceProvider());
        preview.setOccupyStatusBar(false);
        preview.setBackButtonDrawable(new MenuDrawable());
        preview.setItemsColor(getThemedColor(Theme.key_actionBarDefaultIcon), false);
        preview.setTitleColor(getThemedColor(Theme.key_actionBarDefaultTitle));
        preview.createMenu().addItem(4, R.drawable.ic_ab_other);
        preview.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { /* Preview never navigates. */ }
        });
        sample.addView(preview, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(8), dp(4), dp(8), dp(8));
        allSample = sampleFolder(context, getString(R.string.FilterAllChats), false);
        personalSample = sampleFolder(context, ogText("list_header_sample_folder"), true);
        tabs.addView(allSample, new LinearLayout.LayoutParams(0, dp(36), 1f));
        tabs.addView(personalSample, new LinearLayout.LayoutParams(0, dp(36), 1f));
        sample.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(-1, -2);
        sampleParams.bottomMargin = dp(12);
        content.addView(sample, sampleParams);

        center = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_center"));
        center.setOnClickListener(v -> {
            prefs().edit().putBoolean(CENTER, !isCentered()).apply();
            refresh();
        });
        folder = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_folder"));
        folder.setOnClickListener(v -> {
            prefs().edit().putBoolean(FOLDER, !usesFolderTitle()).apply();
            refresh();
        });
        reset = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("list_header_reset"));
        reset.setOnClickListener(v -> {
            prefs().edit().remove(CENTER).remove(FOLDER).apply();
            refresh();
        });
        for (View control : new View[]{center, folder, reset}) content.addView(control, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, center, folder);
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, reset);

        TextView info = new TextView(context);
        info.setText(ogText("list_header_info"));
        info.setTextSize(13);
        info.setGravity(Gravity.CENTER);
        info.setTextColor(OriGramSettingsCapsules.secondaryTextColor(getResourceProvider()));
        info.setPadding(dp(8), dp(8), dp(8), dp(8));
        content.addView(info, new LinearLayout.LayoutParams(-1, -2));
        refresh();
        fragmentView = root;
        return root;
    }

    private TextView sampleFolder(Context context, String title, boolean personal) {
        TextView view = new TextView(context);
        view.setText(title);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setTextSize(14);
        view.setOnClickListener(v -> {
            personalSelected = personal;
            refresh();
        });
        return view;
    }

    private void refresh() {
        boolean centered = isCentered(), folderTitle = usesFolderTitle();
        preview.setCenterTitleAndGlass(centered);
        preview.setTitle(folderTitle ? (personalSelected ? ogText("list_header_sample_folder") : getString(R.string.FilterAllChats)) : "OriGram");
        allSample.setSelected(!personalSelected);
        personalSample.setSelected(personalSelected);
        int accent = getThemedColor(Theme.key_windowBackgroundWhiteBlueText);
        int normal = getThemedColor(Theme.key_windowBackgroundWhiteGrayText);
        allSample.setTextColor(personalSelected ? normal : accent);
        personalSample.setTextColor(personalSelected ? accent : normal);
        center.setChecked(centered);
        folder.setChecked(folderTitle);
        reset.setEnabled(centered || folderTitle);
    }

    @Override public void onResume() {
        super.onResume();
        if (preview != null) refresh();
    }
}
