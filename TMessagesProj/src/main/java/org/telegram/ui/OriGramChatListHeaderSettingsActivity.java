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
import org.telegram.messenger.OriGramListHeaderOrder;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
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
    private static final String ORDER = "origram_list_header_button_order";
    private static final String DOWNLOADS = "origram_list_header_downloads_always";
    private static final String DOWNLOADS_MENU = "origram_list_header_downloads_menu";
    private static final String STORY_COUNT = "origram_list_header_story_count";
    private static final String STORIES_MENU = "origram_list_header_stories_menu";

    private ActionBar preview;
    private OriGramToggleButton center, folder, downloads, downloadsMenu, storyCount, storiesMenu;
    private OriGramActionButton reset, left, right;
    private final ActionBarMenuItem[] sampleButtons = new ActionBarMenuItem[3];
    private int selected = OriGramListHeaderOrder.DOWNLOADS;
    private TextView allSample, personalSample, storiesSample;
    private boolean personalSelected = true, previewStories;

    private static SharedPreferences prefs() {
        return MessagesController.getGlobalMainSettings();
    }

    static boolean isCentered() {
        return prefs().getBoolean(CENTER, false);
    }

    static boolean usesFolderTitle() {
        return prefs().getBoolean(FOLDER, false);
    }

    static boolean alwaysShowDownloads() {
        return prefs().getBoolean(DOWNLOADS, false);
    }

    static boolean downloadsInMenu() {
        return prefs().getBoolean(DOWNLOADS_MENU, false);
    }

    static boolean showStoryCount() {
        return prefs().getBoolean(STORY_COUNT, false);
    }

    static boolean storiesInMenu() {
        return prefs().getBoolean(STORIES_MENU, false);
    }

    private static int[] order() {
        return OriGramListHeaderOrder.parse(prefs().getString(ORDER, ""));
    }

    /** Reorder the existing views without detaching progress observers or rebuilding menus. */
    static void applyButtonOrder(ActionBarMenu menu, ActionBarMenuItem lock, ActionBarMenuItem downloads, ActionBarMenuItem options) {
        ActionBarMenuItem[] buttons = {lock, downloads, options};
        for (ActionBarMenuItem button : buttons) {
            if (button == null || button.getParent() != menu) return;
        }
        int[] order = order();
        boolean alreadyOrdered = true;
        for (int i = 1; i < order.length; i++) {
            if (menu.indexOfChild(buttons[order[i - 1]]) > menu.indexOfChild(buttons[order[i]])) {
                alreadyOrdered = false;
                break;
            }
        }
        if (!alreadyOrdered) {
            for (int id : order) menu.bringChildToFront(buttons[id]);
            menu.requestLayout();
            menu.invalidate();
        }
    }

    private void move(int direction) {
        int[] order = order();
        if (OriGramListHeaderOrder.move(order, selected, direction)) {
            prefs().edit().putString(ORDER, OriGramListHeaderOrder.encode(order)).apply();
            refresh();
        }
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
        ActionBarMenu previewMenu = preview.createMenu();
        sampleButtons[OriGramListHeaderOrder.LOCK] = previewMenu.addItem(1, R.drawable.outline_header_lock_24);
        sampleButtons[OriGramListHeaderOrder.DOWNLOADS] = previewMenu.addItem(3, R.drawable.msg_download);
        sampleButtons[OriGramListHeaderOrder.OPTIONS] = previewMenu.addItem(4, R.drawable.ic_ab_other);
        String[] descriptions = {getString(R.string.AccDescrPasscodeLock), getString(R.string.DownloadsTabs), getString(R.string.AccDescrMoreOptions)};
        for (int i = 0; i < sampleButtons.length; i++) {
            final int id = i;
            sampleButtons[i].setContentDescription(descriptions[i]);
            sampleButtons[i].setOnClickListener(v -> {
                selected = id;
                refresh();
            });
        }
        preview.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { /* Preview never navigates. */ }
        });
        sample.addView(preview, new LinearLayout.LayoutParams(-1, -2));

        storiesSample = new TextView(context);
        storiesSample.setTextSize(13);
        storiesSample.setGravity(Gravity.CENTER);
        storiesSample.setPadding(dp(8), dp(6), dp(8), dp(6));
        storiesSample.setOnClickListener(v -> {
            previewStories = !previewStories;
            refresh();
        });
        sample.addView(storiesSample, new LinearLayout.LayoutParams(-1, dp(36)));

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
        downloads = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_downloads_always"));
        downloads.setOnClickListener(v -> {
            prefs().edit().putBoolean(DOWNLOADS, !alwaysShowDownloads()).apply();
            refresh();
        });
        downloadsMenu = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_downloads_menu"));
        downloadsMenu.setOnClickListener(v -> {
            prefs().edit().putBoolean(DOWNLOADS_MENU, !downloadsInMenu()).apply();
            refresh();
        });
        storyCount = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_story_count"));
        storyCount.setOnClickListener(v -> {
            prefs().edit().putBoolean(STORY_COUNT, !showStoryCount()).apply();
            previewStories = true;
            refresh();
        });
        storiesMenu = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_stories_menu"));
        storiesMenu.setOnClickListener(v -> {
            prefs().edit().putBoolean(STORIES_MENU, !storiesInMenu()).apply();
            refresh();
        });
        left = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_left"));
        right = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_right"));
        left.setOnClickListener(v -> move(-1));
        right.setOnClickListener(v -> move(1));
        reset = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("list_header_reset"));
        reset.setOnClickListener(v -> {
            prefs().edit().remove(CENTER).remove(FOLDER).remove(ORDER).remove(DOWNLOADS).remove(DOWNLOADS_MENU)
                    .remove(STORY_COUNT).remove(STORIES_MENU).apply();
            refresh();
        });
        for (View control : new View[]{center, folder, left, right, downloads, downloadsMenu, storyCount, storiesMenu, reset}) content.addView(control, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, center, folder);
        OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("list_header_buttons")), left, right);
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, downloads, downloadsMenu);
        OriGramSettingsCapsules.wrap(content, getResourceProvider(),
                OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("list_header_open_stories")), storyCount, storiesMenu);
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
        String sampleTitle = folderTitle ? (personalSelected ? ogText("list_header_sample_folder") : getString(R.string.FilterAllChats)) : "OriGram";
        preview.setTitle(previewStories && showStoryCount() ? org.telegram.messenger.LocaleController.formatPluralString("Stories", 3) : sampleTitle);
        storiesSample.setText(ogText(previewStories ? "list_header_sample_stories_on" : "list_header_sample_stories_off"));
        allSample.setSelected(!personalSelected);
        personalSample.setSelected(personalSelected);
        int accent = getThemedColor(Theme.key_windowBackgroundWhiteBlueText);
        int normal = getThemedColor(Theme.key_windowBackgroundWhiteGrayText);
        storiesSample.setTextColor(previewStories ? accent : normal);
        storiesSample.setSelected(previewStories);
        allSample.setTextColor(personalSelected ? normal : accent);
        personalSample.setTextColor(personalSelected ? accent : normal);
        center.setChecked(centered);
        folder.setChecked(folderTitle);
        applyButtonOrder(preview.menu, sampleButtons[0], sampleButtons[1], sampleButtons[2]);
        for (int i = 0; i < sampleButtons.length; i++) {
            sampleButtons[i].setSelected(i == selected);
            sampleButtons[i].setIconColor(i == selected ? accent : getThemedColor(Theme.key_actionBarDefaultIcon));
        }
        int[] order = order();
        left.setEnabled(OriGramListHeaderOrder.move(order.clone(), selected, -1));
        right.setEnabled(OriGramListHeaderOrder.move(order.clone(), selected, 1));
        downloads.setChecked(alwaysShowDownloads());
        downloadsMenu.setChecked(downloadsInMenu());
        storyCount.setChecked(showStoryCount());
        storiesMenu.setChecked(storiesInMenu());
        reset.setEnabled(centered || folderTitle || alwaysShowDownloads() || downloadsInMenu() || showStoryCount() || storiesInMenu()
                || !java.util.Arrays.equals(order, OriGramListHeaderOrder.parse("")));
    }

    @Override public void onResume() {
        super.onResume();
        if (preview != null) refresh();
    }
}
