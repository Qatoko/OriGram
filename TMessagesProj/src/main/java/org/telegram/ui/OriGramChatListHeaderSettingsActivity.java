package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.widget.FrameLayout;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.OriGramListHeaderOrder;
import org.telegram.messenger.OriGramStoryHeaderLayout;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.MenuDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.OriGramActionButton;
import org.telegram.ui.Components.OriGramDropdown;
import org.telegram.ui.Components.OriGramInlineLabelIcon;
import org.telegram.ui.Components.OriGramSettingsCapsules;
import org.telegram.ui.Components.OriGramPreviewLayout;
import org.telegram.ui.Components.OriGramPreviewEditor;
import org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay;
import org.telegram.ui.Components.OriGramToggleButton;

/** Local header presentation, independent of the bottom navigation and folder settings. */
public final class OriGramChatListHeaderSettingsActivity extends BaseFragment {
    private static final String CENTER = "origram_list_header_center";
    private static final String REGULAR_TITLE = "origram_list_header_regular_title";
    private static final String FOLDER = "origram_list_header_folder_title";
    private static final String ORDER = "origram_list_header_button_order";
    private static final String DOWNLOADS = "origram_list_header_downloads_always";
    private static final String DOWNLOADS_MENU = "origram_list_header_downloads_menu";
    private static final String STORY_COUNT = "origram_list_header_story_count";
    private static final String STORIES_MENU = "origram_list_header_stories_menu";
    private static final String COMPACT_STORIES = "origram_list_header_compact_stories";
    private static final String STORIES_RIGHT = "origram_list_header_stories_right";
    private static final String STORY_POST_MENU = "origram_list_header_story_post_menu";
    private static final String ARCHIVE_MENU = "origram_list_header_archive_menu";
    private static final String SETTINGS_MENU = "origram_list_header_settings_menu";
    private static final String DRAFTS_MENU = "origram_list_header_drafts_menu";
    private static final String APPEARANCE_MENU = "origram_list_header_appearance_menu";
    private static final String[] ADDITIONAL_MENU_KEYS = {
            DOWNLOADS_MENU, STORIES_MENU, STORY_POST_MENU, ARCHIVE_MENU, APPEARANCE_MENU, SETTINGS_MENU
    };

    private ActionBar preview;
    private OriGramToggleButton center, folder, downloads, storyCount, storiesRight;
    private OriGramDropdown additionalMenu;
    private StoryHeaderSample storyHeaderSample;
    private OriGramActionButton reset, left, right;
    private final ActionBarMenuItem[] sampleButtons = new ActionBarMenuItem[3];
    private int selected = OriGramListHeaderOrder.LOCK;
    private TextView allSample, personalSample, orderHeading;
    private TextView buttonsMode, storiesMode;
    private OriGramPreviewEditor.TabStrip modeTabs;
    private OriGramSettingsCapsules.Group buttonGroup, storyGroup;
    private boolean personalSelected = true, previewStories;
    private int headerMotionGeneration;
    private androidx.core.view.OneShotPreDrawListener headerPreDraw;
    private HeaderReorderTouch activeHeaderTouch;
    private BaseFragment inlineOwner;

    private static SharedPreferences prefs() {
        return MessagesController.getGlobalMainSettings();
    }

    static boolean isCentered() {
        return prefs().getBoolean(CENTER, false);
    }

    static boolean regularTitle() {
        // Retired option: use the standard title weight.
        return false;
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

    static boolean compactStories() {
        // Retired option: use the standard group of story avatars.
        return false;
    }

    static boolean storiesOnRight() {
        return prefs().getBoolean(STORIES_RIGHT, false);
    }

    static boolean storyPostInMenu() {
        return prefs().getBoolean(STORY_POST_MENU, false);
    }

    static boolean archiveInMenu() {
        return prefs().getBoolean(ARCHIVE_MENU, false);
    }

    static boolean settingsInMenu() {
        return prefs().getBoolean(SETTINGS_MENU, false);
    }

    static boolean appearanceInMenu() {
        return prefs().getBoolean(APPEARANCE_MENU, false);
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

    /** Hidden downloads retain their stored slot but cannot participate in preview dragging. */
    private static int[] visibleButtonOrder() {
        int[] full = order();
        if (alwaysShowDownloads()) return full;
        int[] visible = new int[2];
        int i = 0;
        for (int id : full) if (id != OriGramListHeaderOrder.DOWNLOADS) visible[i++] = id;
        return visible;
    }

    private static void saveVisibleButtonOrder(int[] visible) {
        int[] full = order();
        if (visible.length == full.length) {
            full = visible;
        } else {
            int i = 0;
            for (int j = 0; j < full.length; j++)
                if (full[j] != OriGramListHeaderOrder.DOWNLOADS) full[j] = visible[i++];
        }
        prefs().edit().putString(ORDER, OriGramListHeaderOrder.encode(full)).apply();
    }

    private void move(int direction) {
        cancelHeaderInteraction();
        int[] order = visibleButtonOrder();
        if (OriGramListHeaderOrder.move(order, selected, direction)) {
            saveVisibleButtonOrder(order);
            refresh();
        }
    }

    private boolean headerAnimationsEnabled() {
        return preview != null && preview.isShown() && preview.hasWindowFocus()
                && (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled());
    }

    private void cancelHeaderTransition() {
        headerMotionGeneration++;
        if (headerPreDraw != null) {
            headerPreDraw.removeListener();
            headerPreDraw = null;
        }
    }

    private void settleHeaderButtons() {
        cancelHeaderTransition();
        for (ActionBarMenuItem button : sampleButtons) {
            if (button == null) continue;
            button.animate().cancel();
            button.setTranslationX(0f);
            button.setTranslationZ(0f);
        }
    }

    private void cancelHeaderInteraction() {
        if (activeHeaderTouch != null) activeHeaderTouch.cancel(false);
        settleHeaderButtons();
    }

    private void returnHeaderButtons() {
        cancelHeaderTransition();
        for (ActionBarMenuItem button : sampleButtons) {
            if (button == null) continue;
            button.animate().cancel();
            button.setTranslationZ(0f);
            if (headerAnimationsEnabled()) {
                button.animate().translationX(0f).setDuration(160).start();
            } else {
                button.setTranslationX(0f);
            }
        }
    }

    private final class HeaderReorderTouch implements View.OnTouchListener {
        private final int id;
        private float downX, downY;
        private boolean consuming, tracking, dragging, moved, vertical;
        private View trackedView;
        private int[] initialOrder;
        private int from, target;

        HeaderReorderTouch(int id) {
            this.id = id;
        }

        private void updateDrag(View view, float dx) {
            float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
            for (int id : initialOrder) {
                ActionBarMenuItem button = sampleButtons[id];
                min = Math.min(min, button.getLeft());
                max = Math.max(max, button.getRight());
            }
            float translation = Math.max(min - view.getLeft(), Math.min(max - view.getRight(), dx));
            view.setTranslationX(translation);
            float center = view.getLeft() + view.getWidth() / 2f + translation;
            int next = from;
            float nearest = Float.MAX_VALUE;
            for (int i = 0; i < initialOrder.length; i++) {
                ActionBarMenuItem button = sampleButtons[initialOrder[i]];
                float distance = Math.abs(center - (button.getLeft() + button.getWidth() / 2f));
                if (distance < nearest) {
                    nearest = distance;
                    next = i;
                }
            }
            if (next == target) return;
            target = next;
            for (int i = 0; i < initialOrder.length; i++) {
                if (i == from) continue;
                int slot = i;
                if (from < target && i > from && i <= target) slot = i - 1;
                if (from > target && i < from && i >= target) slot = i + 1;
                ActionBarMenuItem button = sampleButtons[initialOrder[i]];
                ActionBarMenuItem destination = sampleButtons[initialOrder[slot]];
                float offset = destination.getLeft() - button.getLeft()
                        + (destination.getWidth() - button.getWidth()) / 2f;
                button.animate().cancel();
                if (headerAnimationsEnabled()) {
                    button.animate().translationX(offset).setDuration(140).start();
                } else {
                    button.setTranslationX(offset);
                }
            }
        }

        private void cancel(boolean animated) {
            if (!tracking) return;
            boolean wasDragging = dragging;
            release();
            if (wasDragging && animated) returnHeaderButtons();
        }

        private void release() {
            if (activeHeaderTouch == this) activeHeaderTouch = null;
            tracking = dragging = false;
            if (trackedView != null) {
                trackedView.setPressed(false);
                if (trackedView.getParent() != null) trackedView.getParent().requestDisallowInterceptTouchEvent(false);
                trackedView = null;
            }
        }

        @Override public boolean onTouch(View view, MotionEvent event) {
            final int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                cancelHeaderInteraction();
                consuming = tracking = !previewStories;
                dragging = moved = vertical = false;
                if (!tracking) return false;
                activeHeaderTouch = this;
                trackedView = view;
                initialOrder = visibleButtonOrder();
                from = 0;
                for (int i = 0; i < initialOrder.length; i++) {
                    if (initialOrder[i] == id) from = i;
                }
                target = from;
                downX = event.getRawX();
                downY = event.getRawY();
                view.setPressed(true);
                return true;
            }
            // A sequence cancelled by lifecycle or multitouch must not fall through
            // to the native menu item and turn its remaining UP into a click.
            if (!consuming) return false;
            if (!tracking) {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) consuming = false;
                return true;
            }
            if (event.getPointerCount() != 1 || action == MotionEvent.ACTION_POINTER_DOWN
                    || action == MotionEvent.ACTION_CANCEL) {
                cancel(true);
                if (action == MotionEvent.ACTION_CANCEL) consuming = false;
                return true;
            }
            float dx = event.getRawX() - downX;
            float dy = event.getRawY() - downY;
            int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
            switch (action) {
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                    if (!dragging && Math.abs(dy) > slop && Math.abs(dy) >= Math.abs(dx)) vertical = true;
                    if (!dragging && !vertical && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        dragging = true;
                        view.setPressed(false);
                        view.setTranslationZ(dp(2));
                        if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging) {
                        updateDrag(view, dx);
                    } else if (moved) {
                        view.setPressed(false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean wasDragging = dragging;
                    if (wasDragging) updateDrag(view, dx);
                    release();
                    consuming = false;
                    if (wasDragging) {
                        finishHeaderDrag(id, initialOrder, from, target);
                    } else if (!moved && Math.abs(dx) <= slop && Math.abs(dy) <= slop) {
                        view.performClick();
                    }
                    return true;
                default:
                    return true;
            }
        }
    }

    private void finishHeaderDrag(int id, int[] initialOrder, int from, int to) {
        final ActionBarMenu menu = preview.menu;
        selected = id;
        if (from != to && java.util.Arrays.equals(initialOrder, visibleButtonOrder())) {
            int[] next = initialOrder.clone();
            float[] oldX = new float[sampleButtons.length];
            for (int i = 0; i < sampleButtons.length; i++) oldX[i] = sampleButtons[i].getX();
            int direction = to > from ? 1 : -1;
            for (int i = from; i != to; i += direction) OriGramListHeaderOrder.move(next, id, direction);
            saveVisibleButtonOrder(next);
            settleHeaderButtons();
            refresh();
            if (headerAnimationsEnabled()) {
                final int generation = headerMotionGeneration;
                headerPreDraw = androidx.core.view.OneShotPreDrawListener.add(menu, () -> {
                    headerPreDraw = null;
                    if (generation != headerMotionGeneration || preview == null || preview.menu != menu
                            || previewStories || !headerAnimationsEnabled()) return;
                    for (int i = 0; i < sampleButtons.length; i++) {
                        ActionBarMenuItem button = sampleButtons[i];
                        if (button.getParent() != menu) continue;
                        button.setTranslationX(oldX[i] - button.getLeft());
                        button.animate().translationX(0f).setDuration(160).start();
                    }
                });
            }
        } else {
            refresh();
            returnHeaderButtons();
        }
    }

    private final OriGramPreviewEditor.ResetMenu standaloneResetMenu = new OriGramPreviewEditor.ResetMenu();

    @Override public boolean onBackPressed(boolean invoked) {
        if (standaloneResetMenu.isOpen()) {
            if (invoked) standaloneResetMenu.close(true);
            return false;
        }
        return super.onBackPressed(invoked);
    }

    @Override public void onFragmentDestroy() {
        standaloneResetMenu.dispose();
        super.onFragmentDestroy();
    }

    @Override public View createView(Context context) {
        cancelHeaderInteraction();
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
        View sample = buildContent(context, content, false, null);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        content.addView(sample, 0, params);
        FrameLayout host = new FrameLayout(context);
        host.addView(root, new FrameLayout.LayoutParams(-1, -1));
        registerControlResets((control, action) -> standaloneResetMenu.bindControl(host, control,
                getResourceProvider(), action, () -> reset.performClick()));
        fragmentView = host;
        return host;
    }

    OriGramPreviewLayout.SinglePage createInline(Context context, BaseFragment owner, Runnable close,
                                                  SimpleActionBarMenuOverlay overlay) {
        inlineOwner = owner;
        OriGramPreviewLayout.SinglePage editor = new OriGramPreviewLayout.SinglePage(context,
                getResourceProvider(), ogText("list_header_editor"), close, false);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), 0, dp(12), 0);
        editor.setSample(buildContent(context, content, true, overlay));
        editor.setControls(content);
        editor.setResetAction(getResourceProvider(), () -> reset.performClick());
        registerControlResets(editor::registerReset);
        editor.setOnDispose(() -> {
            cancelHeaderInteraction();
            additionalMenu.setStandaloneOverlay(null);
            inlineOwner = null;
        });
        return editor;
    }

    private void registerControlResets(java.util.function.BiConsumer<View, Runnable> register) {
        register.accept(center, () -> resetKeys(CENTER));
        register.accept(folder, () -> resetKeys(FOLDER));
        register.accept(downloads, () -> resetKeys(DOWNLOADS));
        register.accept(storyCount, () -> resetKeys(STORY_COUNT));
        register.accept(storiesRight, () -> resetKeys(STORIES_RIGHT));
        register.accept(left, () -> resetKeys(ORDER));
        register.accept(right, () -> resetKeys(ORDER));
        register.accept(additionalMenu, () -> resetKeys(ADDITIONAL_MENU_KEYS));
    }

    private void resetKeys(String... keys) {
        cancelHeaderInteraction();
        SharedPreferences.Editor edit = prefs().edit();
        for (String key : keys) edit.remove(key);
        edit.apply();
        refresh();
    }

    private View buildContent(Context context, LinearLayout content, boolean inline,
                              SimpleActionBarMenuOverlay overlay) {
        LinearLayout sample = new LinearLayout(context);
        sample.setOrientation(LinearLayout.VERTICAL);
        sample.setBackground(Theme.createRoundRectDrawable(dp(16), getThemedColor(Theme.key_actionBarDefault)));
        sample.setClipToOutline(true);
        preview = createSampleBar(context, getResourceProvider());
        ActionBarMenu previewMenu = preview.createMenu();
        // Keep additional pointers in the same button gesture instead of
        // dispatching a separate tap to another demonstration button.
        preview.setMotionEventSplittingEnabled(false);
        previewMenu.setMotionEventSplittingEnabled(false);
        sampleButtons[OriGramListHeaderOrder.LOCK] = previewMenu.addItem(1, R.drawable.outline_header_lock_24);
        sampleButtons[OriGramListHeaderOrder.DOWNLOADS] = previewMenu.addItem(3, R.drawable.msg_download);
        sampleButtons[OriGramListHeaderOrder.OPTIONS] = previewMenu.addItem(4, R.drawable.ic_ab_other);
        String[] descriptions = {getString(R.string.AccDescrPasscodeLock), getString(R.string.DownloadsTabs), getString(R.string.AccDescrMoreOptions)};
        for (int i = 0; i < sampleButtons.length; i++) {
            final int id = i;
            sampleButtons[i].setContentDescription(descriptions[i]);
            sampleButtons[i].setOnTouchListener(new HeaderReorderTouch(id));
            sampleButtons[i].setOnClickListener(v -> {
                selected = id;
                refresh();
                if (id == OriGramListHeaderOrder.OPTIONS) showMenuSample();
            });
        }
        preview.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { /* Preview never navigates. */ }
        });
        FrameLayout headerSample = new FrameLayout(context) {
            @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
                super.onWindowFocusChanged(hasWindowFocus);
                if (!hasWindowFocus && preview != null && preview.menu == previewMenu) cancelHeaderInteraction();
            }

            @Override protected void onWindowVisibilityChanged(int visibility) {
                super.onWindowVisibilityChanged(visibility);
                if (visibility != View.VISIBLE && preview != null && preview.menu == previewMenu) cancelHeaderInteraction();
            }

            @Override protected void onVisibilityChanged(View changedView, int visibility) {
                super.onVisibilityChanged(changedView, visibility);
                if (visibility != View.VISIBLE && !isShown() && preview != null && preview.menu == previewMenu) cancelHeaderInteraction();
            }
        };
        headerSample.setMotionEventSplittingEnabled(false);
        headerSample.addView(preview, new FrameLayout.LayoutParams(-1, -2));
        storyHeaderSample = new StoryHeaderSample(context);
        storyHeaderSample.setVisibility(View.GONE);
        headerSample.addView(storyHeaderSample, new FrameLayout.LayoutParams(-1, -1));
        sample.addView(headerSample, new LinearLayout.LayoutParams(-1, -2));
        headerSample.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                if (preview == null || preview.menu != previewMenu) return;
                cancelHeaderInteraction();
            }
        });

        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(8), 0, dp(8), dp(4));
        allSample = sampleFolder(context, getString(R.string.FilterAllChats), false);
        personalSample = sampleFolder(context, ogText("list_header_sample_folder"), true);
        tabs.addView(allSample, new LinearLayout.LayoutParams(0, dp(36), 1f));
        tabs.addView(personalSample, new LinearLayout.LayoutParams(0, dp(36), 1f));
        sample.addView(tabs, new LinearLayout.LayoutParams(-1, -2));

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
        storyCount = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_story_count"));
        storyCount.setOnClickListener(v -> {
            prefs().edit().putBoolean(STORY_COUNT, !showStoryCount()).apply();
            previewStories = true;
            refresh();
        });
        storiesRight = new OriGramToggleButton(context, getResourceProvider(), ogText("list_header_stories_right"));
        storiesRight.setOnClickListener(v -> {
            prefs().edit().putBoolean(STORIES_RIGHT, !storiesOnRight()).apply();
            previewStories = true;
            refresh();
        });
        additionalMenu = new OriGramDropdown(context, getResourceProvider(),
                ogText("list_header_menu_sample"), new String[]{
                getString(R.string.DownloadsTabs), ogText("list_header_open_stories"),
                getString(R.string.AddStory), getString(R.string.ArchivedChats),
                SettingsActivity.oriGramPersonalizationTitle(),
                getString(R.string.Settings)},
                i -> prefs().getBoolean(ADDITIONAL_MENU_KEYS[i], false), i -> {
                    String key = ADDITIONAL_MENU_KEYS[i];
                    prefs().edit().putBoolean(key, !prefs().getBoolean(key, false)).apply();
                    if (STORIES_MENU.equals(key)) previewStories = true;
                    refresh();
                }, true, null);
        additionalMenu.setLabelIcon(R.drawable.ic_ab_other);
        additionalMenu.setChoiceIcons(R.drawable.msg_download, R.drawable.msg_stories_timer,
                R.drawable.msg_stories_add, R.drawable.msg_archive, R.drawable.msg_theme,
                R.drawable.msg_settings_old);
        center.setLabelIcon(R.drawable.origram_control_text);
        folder.setLabelIcon(R.drawable.msg_folders);
        downloads.setLabelIcon(R.drawable.msg_download);
        storyCount.setLabelIcon(R.drawable.msg_stories_timer);
        storiesRight.setLabelIcon(R.drawable.origram_control_swipe_right);
        if (inline) additionalMenu.setStandaloneOverlay(overlay);
        left = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_left"));
        right = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("main_tabs_move_right"));
        OriGramInlineLabelIcon.apply(left, R.drawable.origram_control_swipe_left);
        OriGramInlineLabelIcon.apply(right, R.drawable.origram_control_swipe_right);
        left.setOnClickListener(v -> move(-1));
        right.setOnClickListener(v -> move(1));
        left.setMaxLines(2);
        right.setMaxLines(2);
        left.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        right.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        reset = new OriGramActionButton(context, getResourceProvider(), OriGramActionButton.Kind.ACTION, ogText("list_header_reset"));
        reset.setOnClickListener(v -> {
            cancelHeaderInteraction();
            prefs().edit().remove(CENTER).remove(FOLDER).remove(REGULAR_TITLE).remove(ORDER).remove(DOWNLOADS).remove(DOWNLOADS_MENU)
                    .remove(STORY_COUNT).remove(STORIES_MENU).remove(COMPACT_STORIES).remove(STORIES_RIGHT).remove(STORY_POST_MENU)
                    .remove(ARCHIVE_MENU).remove(SETTINGS_MENU).remove(DRAFTS_MENU).remove(APPEARANCE_MENU).apply();
            refresh();
        });
        // Editing modes are controls, not text inserted into the simulated chat header.
        modeTabs = new OriGramPreviewEditor.TabStrip(context,
                () -> OriGramSettingsCapsules.controlSurfaceColor(getResourceProvider()));
        modeTabs.setBackground(OriGramPreviewEditor.tabSurface(
                OriGramSettingsCapsules.sectionSurfaceColor(getResourceProvider())));
        modeTabs.setTabGestures(index -> setPreviewStories(index == 1));
        buttonsMode = sectionTab(context, ogText("list_header_buttons"), R.drawable.origram_control_list);
        storiesMode = sectionTab(context, ogText("list_header_open_stories"), R.drawable.msg_stories_add);
        buttonsMode.setOnClickListener(view -> setPreviewStories(false));
        storiesMode.setOnClickListener(view -> setPreviewStories(true));
        modeTabs.addView(buttonsMode, new LinearLayout.LayoutParams(0, -1, 1f));
        modeTabs.addView(storiesMode, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
        modeParams.bottomMargin = dp(OriGramSettingsCapsules.SECTION_GAP_DP);
        content.addView(modeTabs, modeParams);
        LinearLayout movement = pairedControls(context, left, right);
        for (View control : new View[]{center, folder, movement, downloads,
                storyCount, storiesRight, additionalMenu}) {
            content.addView(control, new LinearLayout.LayoutParams(-1, -2));
        }
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, center, folder);
        orderHeading = OriGramSettingsCapsules.heading(context, getResourceProvider(), ogText("list_header_buttons"));
        buttonGroup = OriGramSettingsCapsules.wrap(content, getResourceProvider(), orderHeading, movement, downloads);
        storyGroup = OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, storyCount, storiesRight);
        OriGramSettingsCapsules.wrap(content, getResourceProvider(), null, additionalMenu);

        // Keep the full explanation available to accessibility services without
        // filling the settings panel with a paragraph of demonstration instructions.
        movement.setContentDescription(ogText("list_header_info"));
        refresh();
        return sample;
    }

    private TextView sectionTab(Context context, String label, int icon) {
        TextView tab = new TextView(context);
        tab.setGravity(Gravity.CENTER);
        tab.setTextSize(OriGramSettingsCapsules.CONTROL_VALUE_SP);
        tab.setTypeface(org.telegram.messenger.AndroidUtilities.bold());
        tab.setText(label);
        tab.setMaxLines(1);
        tab.setEllipsize(TextUtils.TruncateAt.END);
        tab.setClickable(true);
        tab.setFocusable(true);
        OriGramInlineLabelIcon.apply(tab, icon);
        return tab;
    }

    private void setPreviewStories(boolean value) {
        if (previewStories == value) return;
        cancelHeaderInteraction();
        previewStories = value;
        refresh();
    }

    private static LinearLayout pairedControls(Context context, View first, View second) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.addView(first, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams trailing = new LinearLayout.LayoutParams(0, -2, 1f);
        trailing.setMarginStart(dp(6));
        row.addView(second, trailing);
        return row;
    }

    private static ActionBar createSampleBar(Context context, Theme.ResourcesProvider provider) {
        ActionBar bar = new ActionBar(context, provider);
        bar.setOccupyStatusBar(false);
        bar.setBackButtonDrawable(new MenuDrawable());
        bar.setItemsColor(Theme.getColor(Theme.key_actionBarDefaultIcon, provider), false);
        bar.setTitleColor(Theme.getColor(Theme.key_actionBarDefaultTitle, provider));
        return bar;
    }

    static View createOverviewSample(Context context, Theme.ResourcesProvider provider, int account) {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(Theme.createRoundRectDrawable(dp(16), Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
        content.setClipToOutline(true);
        String title = usesFolderTitle() ? getString(R.string.FilterAllChats) : "OriGram";
        for (boolean stories : new boolean[]{false, true}) {
            // Same ActionBar, order and story renderer as the full editor.
            OriGramChatListHeaderSettingsActivity sample = new OriGramChatListHeaderSettingsActivity();
            sample.setCurrentAccount(account);
            sample.setResourceProvider(provider);
            ActionBar bar = sample.preview = createSampleBar(context, provider);
            bar.setCenterTitleAndGlass(isCentered());
            bar.setOriGramRegularTitle(regularTitle());
            bar.setTitle(stories ? null : title);
            ActionBarMenu menu = bar.createMenu();
            ActionBarMenuItem lock = menu.addItem(1, R.drawable.outline_header_lock_24);
            ActionBarMenuItem downloads = menu.addItem(3, R.drawable.msg_download);
            ActionBarMenuItem options = menu.addItem(4, R.drawable.ic_ab_other);
            applyButtonOrder(menu, lock, downloads, options);
            lock.setVisibility(stories ? View.GONE : View.VISIBLE);
            downloads.setVisibility(!stories || alwaysShowDownloads() ? View.VISIBLE : View.GONE);
            FrameLayout frame = new FrameLayout(context);
            frame.addView(bar, new FrameLayout.LayoutParams(-1, -2));
            if (stories) {
                StoryHeaderSample story = sample.new StoryHeaderSample(context);
                story.title = showStoryCount() ? org.telegram.messenger.LocaleController.formatPluralString("Stories", 3) : title;
                story.count = compactStories() ? 1 : 3;
                story.centered = isCentered() && !showStoryCount();
                story.trailing = storiesOnRight();
                frame.addView(story, new FrameLayout.LayoutParams(-1, -1));
            }
            content.addView(frame, new LinearLayout.LayoutParams(-1, -2));
        }
        return content;
    }

    private TextView sampleFolder(Context context, String title, boolean personal) {
        TextView view = new TextView(context);
        view.setText(title);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setTextSize(14);
        view.setFocusable(true);
        view.setOnClickListener(v -> {
            personalSelected = personal;
            refresh();
        });
        return view;
    }

    private void refresh() {
        if (activeHeaderTouch != null) cancelHeaderInteraction();
        else if (previewStories) settleHeaderButtons();
        boolean centered = isCentered(), folderTitle = usesFolderTitle();
        preview.setCenterTitleAndGlass(centered);
        preview.setOriGramRegularTitle(regularTitle());
        String sampleTitle = folderTitle ? (personalSelected ? ogText("list_header_sample_folder") : getString(R.string.FilterAllChats)) : "OriGram";
        preview.setTitle(previewStories ? null : sampleTitle);
        storyHeaderSample.title = showStoryCount() ? org.telegram.messenger.LocaleController.formatPluralString("Stories", 3) : sampleTitle;
        storyHeaderSample.count = compactStories() ? 1 : 3;
        storyHeaderSample.centered = centered && !showStoryCount();
        storyHeaderSample.trailing = storiesOnRight();
        storyHeaderSample.setVisibility(previewStories ? View.VISIBLE : View.GONE);
        storyHeaderSample.setContentDescription(storyHeaderSample.title);
        storyHeaderSample.invalidate();
        // In the story sample, simulate idle buttons; switch back to edit all three.
        sampleButtons[OriGramListHeaderOrder.LOCK].setVisibility(previewStories ? View.GONE : View.VISIBLE);
        sampleButtons[OriGramListHeaderOrder.DOWNLOADS].setVisibility(alwaysShowDownloads() ? View.VISIBLE : View.GONE);
        if (!alwaysShowDownloads() && selected == OriGramListHeaderOrder.DOWNLOADS)
            selected = OriGramListHeaderOrder.LOCK;
        modeTabs.select(previewStories ? 1 : 0, modeTabs.isLaidOut());
        buttonsMode.setSelected(!previewStories);
        storiesMode.setSelected(previewStories);
        buttonsMode.setTextColor(OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), !previewStories));
        storiesMode.setTextColor(OriGramSettingsCapsules.selectionLabelColor(getResourceProvider(), previewStories));
        buttonGroup.setVisibility(previewStories ? View.GONE : View.VISIBLE);
        storyGroup.setVisibility(previewStories ? View.VISIBLE : View.GONE);
        allSample.setSelected(!personalSelected);
        personalSample.setSelected(personalSelected);
        int accent = getThemedColor(Theme.key_featuredStickers_addButton);
        int activeFolder = getThemedColor(Theme.key_actionBarTabActiveText);
        int inactiveFolder = getThemedColor(Theme.key_actionBarTabUnactiveText);
        allSample.setTextColor(personalSelected ? inactiveFolder : activeFolder);
        personalSample.setTextColor(personalSelected ? activeFolder : inactiveFolder);
        orderHeading.setText(sampleButtons[selected].getContentDescription());
        center.setChecked(centered);
        folder.setChecked(folderTitle);
        applyButtonOrder(preview.menu, sampleButtons[0], sampleButtons[1], sampleButtons[2]);
        for (int i = 0; i < sampleButtons.length; i++) {
            boolean highlighted = !previewStories && i == selected;
            sampleButtons[i].setSelected(highlighted);
            sampleButtons[i].setIconColor(highlighted ? accent : getThemedColor(Theme.key_actionBarDefaultIcon));
        }
        int[] order = order();
        left.setEnabled(OriGramListHeaderOrder.move(visibleButtonOrder(), selected, -1));
        right.setEnabled(OriGramListHeaderOrder.move(visibleButtonOrder(), selected, 1));
        left.setAlpha(left.isEnabled() ? 1f : .45f);
        right.setAlpha(right.isEnabled() ? 1f : .45f);
        downloads.setChecked(alwaysShowDownloads());
        storyCount.setChecked(showStoryCount());
        storiesRight.setChecked(storiesOnRight());
        additionalMenu.refresh();
        reset.setEnabled(centered || folderTitle || alwaysShowDownloads() || downloadsInMenu() || showStoryCount() || storiesInMenu() || storiesOnRight() || storyPostInMenu() || archiveInMenu() || settingsInMenu() || appearanceInMenu()
                || !java.util.Arrays.equals(order, OriGramListHeaderOrder.parse("")));
    }

    /** Use the real popup renderer, but never execute account or navigation actions. */
    private void showMenuSample() {
        BaseFragment owner = inlineOwner == null ? this : inlineOwner;
        if (owner.getParentLayout() == null || owner.getFragmentView() == null) return;
        View anchor = sampleButtons[OriGramListHeaderOrder.OPTIONS];
        ItemOptions menu = ItemOptions.makeOptions(owner, anchor, false, false);
        menu.setColors(getThemedColor(Theme.key_actionBarDefaultTitle), getThemedColor(Theme.key_actionBarDefaultTitle));
        menu.setDimAlpha(0x08);
        Runnable sampleOnly = () -> {};
        if (downloadsInMenu()) menu.add(R.drawable.msg_download, getString(R.string.DownloadsTabs), sampleOnly);
        if (storiesInMenu() && previewStories) menu.add(R.drawable.msg_stories_add, ogText("list_header_open_stories"), sampleOnly);
        if (storyPostInMenu()) menu.add(R.drawable.msg_stories_add, getString(R.string.AddStory), sampleOnly);
        // Model a non-empty archive without accessing any personal chats.
        if (archiveInMenu()) menu.add(R.drawable.msg_archive, getString(R.string.ArchivedChats), sampleOnly);
        boolean dark = getResourceProvider() != null ? getResourceProvider().isDark() : Theme.isCurrentThemeDark();
        menu.add(dark ? R.drawable.menu_day_mode_24 : R.drawable.menu_night_mode_24,
                getString(dark ? R.string.SwitchThemeToDay : R.string.SwitchThemeToNight), sampleOnly);
        menu.addGap();
        menu.add(R.drawable.msg_contacts, getString(R.string.Contacts), sampleOnly);
        menu.add(R.drawable.msg_calls, getString(R.string.Calls), sampleOnly);
        menu.addGap();
        menu.add(R.drawable.outline_groups_24, getString(R.string.NewGroup), sampleOnly);
        menu.add(R.drawable.outline_saved_24, getString(R.string.SavedMessages), sampleOnly);
        if (appearanceInMenu()) menu.add(R.drawable.msg_theme, SettingsActivity.oriGramPersonalizationTitle(), sampleOnly);
        if (settingsInMenu() || getMessagesController().callsTabShown()) {
            menu.add(R.drawable.msg_settings_old, getString(R.string.Settings), sampleOnly);
        }
        menu.show();
    }

    /** Draw offline sample portraits, without loading accounts or opening stories. */
    private final class StoryHeaderSample extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] avatarColors = {Theme.key_avatar_backgroundRed, Theme.key_avatar_backgroundBlue, Theme.key_avatar_backgroundGreen};
        private final android.graphics.BitmapShader[] avatars = new android.graphics.BitmapShader[3];
        private final android.graphics.Matrix avatarMatrix = new android.graphics.Matrix();
        private final Paint avatarPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private String title = "";
        private int count = 3;
        private boolean centered, trailing;
        private final android.text.TextPaint textPaint = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);

        StoryHeaderSample(Context context) {
            super(context);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (preview.menu == null || preview.getBackButton() == null) return;
            float left = Math.max(dp(8), preview.getBackButton().getRight() + dp(2));
            float right = preview.menu.getLeft() - dp(8);
            float cy = getHeight() / 2f;
            float radius = dp(13), step = dp(16);
            float stackWidth = radius * 2 + step * (count - 1) + dp(6);
            float trailingStart = trailing ? OriGramStoryHeaderLayout.rightStart(getWidth(), preview.menu.getMeasuredWidth(),
                    stackWidth, Math.max(left, dp(72)), dp(100), dp(22)) : -1;
            float avatarsLeft = trailingStart >= 0 ? trailingStart : left;
            int save = canvas.save();
            canvas.clipRect(left, 0, Math.max(left, right), getHeight());
            paint.setStyle(Paint.Style.FILL);
            for (int i = count - 1; i >= 0; i--) {
                float x = avatarsLeft + radius + dp(2) + step * i;
                paint.setColor(getThemedColor(Theme.key_actionBarDefault));
                canvas.drawCircle(x, cy, radius + dp(3), paint);
                paint.setColor(getThemedColor(Theme.key_windowBackgroundWhiteBlueText));
                canvas.drawCircle(x, cy, radius + dp(1), paint);
                paint.setColor(getThemedColor(Theme.key_actionBarDefault));
                canvas.drawCircle(x, cy, radius - dp(1), paint);
                float photoRadius = radius - dp(3);
                android.graphics.Bitmap photo = org.telegram.ui.Components.OriGramPreviewAvatars.bitmap(
                        getContext(), org.telegram.ui.Components.OriGramPreviewAvatars.forSample(i));
                if (photo != null) {
                    if (avatars[i] == null) avatars[i] = new android.graphics.BitmapShader(photo,
                            android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                    avatarMatrix.setScale(2f * photoRadius / photo.getWidth(), 2f * photoRadius / photo.getHeight());
                    avatarMatrix.postTranslate(x - photoRadius, cy - photoRadius);
                    avatars[i].setLocalMatrix(avatarMatrix);
                    avatarPaint.setShader(avatars[i]);
                    canvas.drawCircle(x, cy, photoRadius, avatarPaint);
                } else {
                    paint.setColor(getThemedColor(avatarColors[i]));
                    canvas.drawCircle(x, cy, photoRadius, paint);
                }
            }
            float textLeft = trailingStart >= 0 ? Math.max(left, dp(72)) : left + radius * 2 + step * (count - 1) + dp(10);
            float textRight = trailingStart >= 0 ? trailingStart - dp(8) : right;
            paint.setTypeface(regularTitle() ? Typeface.DEFAULT : org.telegram.messenger.AndroidUtilities.bold());
            paint.setTextSize(dp(18));
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setColor(getThemedColor(Theme.key_actionBarDefaultTitle));
            textPaint.set(paint);
            CharSequence fitted = TextUtils.ellipsize(title, textPaint, Math.max(0, textRight - textLeft), TextUtils.TruncateAt.END);
            float width = paint.measureText(fitted.toString());
            float x = centered ? OriGramStoryHeaderLayout.centeredTitle(getWidth(), width, textLeft, textRight) : textLeft;
            canvas.drawText(fitted.toString(), x, cy - (paint.ascent() + paint.descent()) / 2f, paint);
            canvas.restoreToCount(save);
        }
    }

    @Override public void onPause() {
        cancelHeaderInteraction();
        super.onPause();
    }

    @Override public void onResume() {
        super.onResume();
        if (preview != null) refresh();
    }
}
