package org.telegram.ui.Components;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBarMenuSubItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Local-only preview and preference model. Never invokes a real message action. */
public final class OriGramMessageMenuEditor extends Dialog {
    private static final String PREFS = "origram_message_menu";
    private static final String ORDER = "order";
    private static final String HIDDEN = "hidden";
    private static final String POST_PREFS = "origram_post_menu";
    public static final int GESTURE_DOUBLE_TAP = 0, GESTURE_LEFT = 1, GESTURE_RIGHT = 2;
    public static final String GESTURE_NATIVE = "native", GESTURE_NONE = "none", GESTURE_REACTION = "reaction";

    private static String gesturePreference(int slot) { return "gesture_" + slot; }

    private static int gestureSlot(boolean own, int gesture) {
        return gesture * 2 + (own ? 1 : 0);
    }

    public static String gestureAction(boolean posts, boolean own, int gesture) {
        return prefs(posts).getString(gesturePreference(gestureSlot(own, gesture)), GESTURE_NATIVE);
    }

    // Translation has its own asynchronous popup handler, not a processSelectedOption case.
    private static boolean canAssign(Entry e) {
        return e != null && !e.key.equals("translate");
    }

    public static int gestureOption(boolean posts, String action, ArrayList<Integer> available) {
        Entry e = entry(action, posts);
        if (!canAssign(e)) return -1;
        for (int id : available) {
            for (int option : e.options) if (id == option) return id;
        }
        return -1;
    }

    public static int gestureIcon(boolean posts, String action) {
        if (GESTURE_REACTION.equals(action)) return R.drawable.smiles_tab_smiles;
        Entry e = entry(action, posts);
        return canAssign(e) ? e.icon : 0;
    }

    private static void clearPreferences(boolean posts) {
        SharedPreferences.Editor editor = prefs(posts).edit().remove(ORDER).remove(HIDDEN);
        for (int i = 0; i < 6; i++) editor.remove(gesturePreference(i));
        editor.apply();
    }

    private static final class Entry {
        final String key;
        final int label, icon;
        final int[] options;
        Entry(String key, int label, int icon, int... options) {
            this.key = key; this.label = label; this.icon = icon; this.options = options;
        }
    }

    private static final Entry[] ENTRIES = {
        new Entry("reply", R.string.Reply, R.drawable.menu_reply, ChatActivity.OPTION_REPLY),
        new Entry("copy", R.string.Copy, R.drawable.msg_copy, ChatActivity.OPTION_COPY),
        new Entry("thread", R.string.ViewThread, R.drawable.msg_viewreplies, ChatActivity.OPTION_VIEW_REPLIES_OR_THREAD),
        new Entry("copy_link", R.string.CopyLink, R.drawable.msg_link, ChatActivity.OPTION_COPY_LINK),
        new Entry("topic", R.string.ViewInTopic, R.drawable.msg_viewintopic, ChatActivity.OPTION_VIEW_IN_TOPIC),
        new Entry("save_gallery", R.string.SaveToGallery, R.drawable.msg_gallery, ChatActivity.OPTION_SAVE_TO_GALLERY, ChatActivity.OPTION_SAVE_TO_GALLERY2),
        new Entry("save_file", R.string.SaveToDownloads, R.drawable.msg_download, ChatActivity.OPTION_SAVE_TO_DOWNLOADS_OR_MUSIC),
        new Entry("share", R.string.ShareFile, R.drawable.msg_shareout, ChatActivity.OPTION_SHARE),
        new Entry("gif", R.string.SaveToGIFs, R.drawable.msg_gif, ChatActivity.OPTION_ADD_TO_GIFS),
        new Entry("stickers", R.string.AddToStickers, R.drawable.msg_sticker, ChatActivity.OPTION_ADD_TO_STICKERS_OR_MASKS),
        new Entry("favorite", R.string.AddToFavorites, R.drawable.msg_fave, ChatActivity.OPTION_ADD_STICKER_TO_FAVORITES, ChatActivity.OPTION_DELETE_STICKER_FROM_FAVORITES),
        new Entry("forward", R.string.Forward, R.drawable.msg_forward, ChatActivity.OPTION_FORWARD),
        new Entry("pin", R.string.PinMessage, R.drawable.msg_pin, ChatActivity.OPTION_PIN, ChatActivity.OPTION_UNPIN),
        new Entry("translate", R.string.TranslateMessage, R.drawable.msg_translate, ChatActivity.OPTION_TRANSLATE),
        new Entry("edit", R.string.Edit, R.drawable.msg_edit, ChatActivity.OPTION_EDIT),
        new Entry("report", R.string.ReportChat, R.drawable.msg_report, ChatActivity.OPTION_REPORT_CHAT),
        new Entry("delete", R.string.Delete, R.drawable.msg_delete, ChatActivity.OPTION_DELETE)
    };

    private static final Entry[] POST_ENTRIES = createPostEntries();

    private static Entry[] createPostEntries() {
        ArrayList<Entry> entries = new ArrayList<>();
        for (Entry e : ENTRIES) {
            if (!e.key.equals("thread") && !e.key.equals("topic")) {
                if (e.key.equals("pin")) {
                    entries.add(new Entry("poll_stats", R.string.PollV2MenuViewStats, R.drawable.msg_stats, ChatActivity.OPTION_VIEW_STATISTICS));
                    entries.add(new Entry("unvote", R.string.Unvote, R.drawable.msg_unvote, ChatActivity.OPTION_UNVOTE));
                    entries.add(new Entry("stop_poll", R.string.StopPoll, R.drawable.msg_pollstop, ChatActivity.OPTION_STOP_POLL_OR_QUIZ));
                }
                if (e.key.equals("report")) {
                    entries.add(new Entry("fact_check", R.string.AddFactCheck, R.drawable.menu_factcheck, ChatActivity.OPTION_FACT_CHECK));
                }
                entries.add(e);
            }
        }
        return entries.toArray(new Entry[0]);
    }

    private static Entry[] entries(boolean posts) {
        return posts ? POST_ENTRIES : ENTRIES;
    }

    private static SharedPreferences prefs(boolean posts) {
        return ApplicationLoader.applicationContext.getSharedPreferences(posts ? POST_PREFS : PREFS, Context.MODE_PRIVATE);
    }

    private static Entry entry(String key, boolean posts) {
        for (Entry e : entries(posts)) if (e.key.equals(key)) return e;
        return null;
    }

    private static Entry entry(int option, boolean posts) {
        for (Entry e : entries(posts)) for (int id : e.options) if (id == option) return e;
        return null;
    }

    private static ArrayList<Entry> visible(SharedPreferences preferences, boolean posts) {
        Set<String> hidden = preferences.getStringSet(HIDDEN, Collections.emptySet());
        ArrayList<Entry> result = new ArrayList<>();
        for (String key : preferences.getString(ORDER, "").split(",")) {
            Entry e = entry(key, posts);
            if (e != null && !hidden.contains(e.key) && !result.contains(e)) result.add(e);
        }
        // Unknown/new actions remain available after an update.
        for (Entry e : entries(posts)) if (!hidden.contains(e.key) && !result.contains(e)) result.add(e);
        return result;
    }

    /** Reorder aligned native lists without changing the original availability checks or callbacks. */
    public static void apply(ArrayList<Integer> icons, ArrayList<CharSequence> labels, ArrayList<Integer> options) {
        apply(icons, labels, options, false);
    }

    public static void apply(ArrayList<Integer> icons, ArrayList<CharSequence> labels, ArrayList<Integer> options, boolean posts) {
        if (options.size() != icons.size() || options.size() != labels.size() || options.isEmpty()) return;
        SharedPreferences preferences = prefs(posts);
        if (!preferences.contains(ORDER) && !preferences.contains(HIDDEN)) return;
        ArrayList<Entry> order = visible(preferences, posts);
        ArrayList<Integer> slots = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) if (entry(options.get(i), posts) != null) slots.add(i);
        ArrayList<Integer> sorted = new ArrayList<>();
        for (Entry e : order) for (int i : slots) if (entry(options.get(i), posts) == e) sorted.add(i);
        ArrayList<Integer> newIcons = new ArrayList<>(), newOptions = new ArrayList<>();
        ArrayList<CharSequence> newLabels = new ArrayList<>();
        int next = 0;
        for (int i = 0; i < options.size(); i++) {
            int source = i;
            if (entry(options.get(i), posts) != null) {
                if (next >= sorted.size()) continue;
                source = sorted.get(next++);
            }
            newOptions.add(options.get(source));
            newIcons.add(icons.get(source));
            newLabels.add(labels.get(source));
        }
        // Keep a usable native menu in unusual contexts where every available action was hidden.
        if (newOptions.isEmpty()) return;
        options.clear(); options.addAll(newOptions);
        icons.clear(); icons.addAll(newIcons);
        labels.clear(); labels.addAll(newLabels);
    }

    private final Theme.ResourcesProvider provider;
    private final ArrayList<Entry> active = new ArrayList<>();
    private final LinearLayout root, panel, additions;
    private final ScrollView additionsScroll;
    private final RecyclerView preview;
    private final PreviewAdapter adapter;
    private final ItemTouchHelper drag;
    private final TextView[] tabs = new TextView[2];
    private final TextView heading;
    private final ImageView gestureButton;
    private final LinearLayout reactionRow;
    private final TextView reactionOthers, reactionOwn;
    private final ActionBarMenuSubItem reactionItem;
    private boolean gestureMode;
    private int selectedGesture = -1;
    private boolean posts;
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());

    private int color(int key) { return Theme.getColor(key, provider); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private String tr(String ru, String en) { return russian ? ru : en; }
    public static String title() {
        return "ru".equals(OriGramSettingsStrings.language()) ? "Меню сообщений" : "Message menu";
    }

    public OriGramMessageMenuEditor(Context context, Theme.ResourcesProvider provider) {
        super(context);
        this.provider = provider;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        loadActive();

        root = new LinearLayout(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                if (additionsScroll != null && panel != null) {
                    int h = MeasureSpec.getSize(heightSpec);
                    additions.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    additionsScroll.getLayoutParams().height = Math.min(additions.getMeasuredHeight(), Math.max(dp(48), (gestureMode ? h / 2 : h / 3) - dp(128)));
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(Theme.key_windowBackgroundGray));
        root.setFitsSystemWindows(true);

        LinearLayout upper = new LinearLayout(context);
        upper.setOrientation(LinearLayout.VERTICAL);
        upper.setPadding(dp(4), dp(12), dp(4), dp(12));
        root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 1));

        preview = new RecyclerView(context);
        preview.setLayoutManager(new LinearLayoutManager(context));
        preview.setVerticalScrollBarEnabled(false);
        preview.setOverScrollMode(View.OVER_SCROLL_NEVER);
        preview.setBackground(new InsetDrawable(rounded(color(Theme.key_actionBarDefaultSubmenuBackground), 12), dp(36), 0, dp(36), 0));
        preview.setPadding(0, 0, 0, 0);
        int menuWidth = Math.max(dp(180), Math.min(dp(432), context.getResources().getDisplayMetrics().widthPixels - dp(8)));
        LinearLayout legend = new LinearLayout(context);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView otherLabel = text(tr("Чужие", "Others"), 10, color(Theme.key_dialogTextGray2));
        otherLabel.setGravity(Gravity.CENTER);
        legend.addView(otherLabel, new LinearLayout.LayoutParams(dp(40), dp(18)));
        legend.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1));
        TextView ownLabel = text(tr("Свои", "Own"), 10, color(Theme.key_dialogTextGray2));
        ownLabel.setGravity(Gravity.CENTER);
        legend.addView(ownLabel, new LinearLayout.LayoutParams(dp(40), dp(18)));
        LinearLayout.LayoutParams legendParams = new LinearLayout.LayoutParams(menuWidth, -2);
        legendParams.gravity = Gravity.CENTER_HORIZONTAL;
        upper.addView(legend, legendParams);
        // Reactions live above Telegram's context menu, not in its reorderable action list.
        reactionRow = new LinearLayout(context);
        reactionRow.setOrientation(LinearLayout.HORIZONTAL);
        reactionRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        reactionRow.setGravity(Gravity.CENTER_VERTICAL);
        reactionOthers = text("", 12, color(Theme.key_featuredStickers_addButton));
        reactionOthers.setGravity(Gravity.CENTER);
        reactionRow.addView(reactionOthers, new LinearLayout.LayoutParams(dp(36), dp(44)));
        reactionItem = new ActionBarMenuSubItem(context, true, true, provider);
        reactionItem.setTextAndIcon(tr("Реакция", "Reaction"), R.drawable.smiles_tab_smiles);
        reactionItem.setBackground(rounded(color(Theme.key_actionBarDefaultSubmenuBackground), 12));
        reactionItem.setOnClickListener(v -> assignGesture(GESTURE_REACTION));
        reactionRow.addView(reactionItem, new LinearLayout.LayoutParams(0, dp(44), 1));
        reactionOwn = text("", 12, color(Theme.key_featuredStickers_addButton));
        reactionOwn.setGravity(Gravity.CENTER);
        reactionRow.addView(reactionOwn, new LinearLayout.LayoutParams(dp(36), dp(44)));
        LinearLayout.LayoutParams reactionParams = new LinearLayout.LayoutParams(menuWidth, -2);
        reactionParams.gravity = Gravity.CENTER_HORIZONTAL;
        reactionParams.bottomMargin = dp(6);
        upper.addView(reactionRow, reactionParams);
        updateReactionRow();
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(menuWidth, -2);
        previewParams.gravity = Gravity.CENTER_HORIZONTAL;
        upper.addView(preview, previewParams);
        adapter = new PreviewAdapter();
        preview.setAdapter(adapter);
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean isLongPressDragEnabled() { return !gestureMode; }
            @Override public boolean onMove(RecyclerView recycler, RecyclerView.ViewHolder from, RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (a == RecyclerView.NO_POSITION || b == RecyclerView.NO_POSITION || a >= active.size() || b >= active.size()) return false;
                active.add(b, active.remove(a));
                adapter.notifyItemMoved(a, b);
                save();
                return true;
            }
            @Override public void onSwiped(RecyclerView.ViewHolder holder, int direction) {}
        });
        drag.attachToRecyclerView(preview);

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(4), dp(12), dp(8));
        GradientDrawable surface = rounded(color(Theme.key_dialogBackground), 20);
        float radius = dp(20);
        surface.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        panel.setBackground(surface);
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        View handle = new View(context);
        FrameLayout handleArea = new FrameLayout(context);
        handle.setBackground(rounded(color(Theme.key_dialogTextGray2), 3));
        handleArea.addView(handle, LayoutHelper.createFrame(32, 4, Gravity.CENTER));
        panel.addView(handleArea, new LinearLayout.LayoutParams(-1, dp(20)));
        handleArea.setContentDescription(LocaleController.getString(R.string.Close));
        handleArea.setOnTouchListener(new View.OnTouchListener() {
            float downY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = e.getRawY();
                        panel.animate().cancel();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panel.setTranslationY(Math.max(0, e.getRawY() - downY));
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (panel.getTranslationY() > dp(54)) dismiss();
                        else panel.animate().translationY(0).setDuration(220).start();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        panel.animate().translationY(0).setDuration(220).start();
                        return true;
                }
                return true;
            }
        });

        FrameLayout header = new FrameLayout(context);
        panel.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
        heading = text(tr("Добавить пункты", "Add actions"), 17, color(Theme.key_dialogTextBlack));
        heading.setTypeface(AndroidUtilities.bold());
        heading.setGravity(Gravity.CENTER);
        header.addView(heading, LayoutHelper.createFrame(-1, -1, Gravity.CENTER, 48, 0, 48, 0));
        ImageView reset = new ImageView(context);
        reset.setImageResource(R.drawable.msg_reset);
        reset.setColorFilter(color(Theme.key_dialogTextBlack));
        reset.setScaleType(ImageView.ScaleType.CENTER);
        reset.setContentDescription(LocaleController.getString(R.string.Reset));
        reset.setOnClickListener(v -> showResetOptions());
        header.addView(reset, LayoutHelper.createFrame(48, 48, Gravity.LEFT));
        gestureButton = new ImageView(context);
        gestureButton.setImageResource(R.drawable.msg_settings_old);
        gestureButton.setScaleType(ImageView.ScaleType.CENTER);
        gestureButton.setContentDescription(tr("Жесты", "Gestures"));
        gestureButton.setColorFilter(color(Theme.key_dialogTextBlack));
        gestureButton.setOnClickListener(v -> toggleGestures());
        header.addView(gestureButton, LayoutHelper.createFrame(48, 48, Gravity.RIGHT));

        LinearLayout tabStrip = new LinearLayout(context);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabStrip.setBackground(OriGramPreviewEditor.tabSurface(color(Theme.key_windowBackgroundWhite)));
        for (int i = 0; i < tabs.length; i++) {
            final boolean postTab = i == 1;
            TextView tab = text(postTab ? tr("Посты", "Posts") : tr("Сообщения", "Messages"), 15, color(Theme.key_dialogTextBlack));
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setTypeface(AndroidUtilities.bold());
            tab.setOnClickListener(v -> selectSection(postTab));
            tabs[i] = tab;
            tabStrip.addView(tab, new LinearLayout.LayoutParams(0, -1, 1));
        }
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
        tabParams.bottomMargin = dp(6);
        panel.addView(tabStrip, tabParams);
        updateTabs();

        additionsScroll = new ScrollView(context);
        additionsScroll.setVerticalScrollBarEnabled(false);
        additions = new LinearLayout(context);
        additions.setOrientation(LinearLayout.VERTICAL);
        additionsScroll.addView(additions, new ScrollView.LayoutParams(-1, -2));
        panel.addView(additionsScroll, new LinearLayout.LayoutParams(-1, -2));
        rebuildAdditions();
        setContentView(root);
    }

    @Override protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.setStatusBarColor(color(Theme.key_windowBackgroundGray));
            window.setNavigationBarColor(color(Theme.key_dialogBackground));
        }
    }

    private GradientDrawable rounded(int fill, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(radius));
        return background;
    }

    private TextView text(CharSequence text, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(text); view.setTextSize(size); view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private void loadActive() {
        active.clear();
        active.addAll(visible(prefs(posts), posts));
        if (active.isEmpty()) Collections.addAll(active, entries(posts));
    }

    private void updateTabs() {
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = (i == 1) == posts;
            tabs[i].setSelected(selected);
            tabs[i].setTextColor(color(selected ? Theme.key_featuredStickers_addButton : Theme.key_windowBackgroundWhiteGrayText));
            tabs[i].setBackground(selected ? rounded(color(Theme.key_windowBackgroundGray), 18) : null);
        }
    }

    private void selectSection(boolean postTab) {
        if (posts == postTab) return;
        drag.attachToRecyclerView(null);
        posts = postTab;
        selectedGesture = -1;
        loadActive();
        adapter.notifyDataSetChanged();
        preview.scrollToPosition(0);
        if (!gestureMode) drag.attachToRecyclerView(preview);
        updateTabs();
        updateHeader();
        rebuildAdditions();
        additionsScroll.scrollTo(0, 0);
        OriGramPreviewEditor.enter(preview);
    }

    private void showResetOptions() {
        new AlertDialog.Builder(getContext(), provider)
                .setTitle(LocaleController.getString(R.string.Reset))
                .setItems(new CharSequence[]{
                        OriGramSettingsStrings.ogText("effects_reset_tab"),
                        OriGramSettingsStrings.ogText("effects_reset_all")
                }, (dialog, which) -> resetMenu(which == 1))
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    private void resetMenu(boolean all) {
        if (all) {
            clearPreferences(false);
            clearPreferences(true);
        } else {
            clearPreferences(posts);
        }
        selectedGesture = -1;
        loadActive();
        updateHeader();
        adapter.notifyDataSetChanged();
        rebuildAdditions();
    }

    private void save() {
        ArrayList<String> order = new ArrayList<>();
        Set<String> hidden = new HashSet<>();
        for (Entry e : active) order.add(e.key);
        for (Entry e : entries(posts)) if (!active.contains(e)) hidden.add(e.key);
        prefs(posts).edit().putString(ORDER, android.text.TextUtils.join(",", order)).putStringSet(HIDDEN, hidden).apply();
    }

    private void toggleGestures() {
        gestureMode = !gestureMode;
        selectedGesture = -1;
        drag.attachToRecyclerView(gestureMode ? null : preview);
        updateHeader();
        adapter.notifyDataSetChanged();
        rebuildAdditions();
        additionsScroll.scrollTo(0, 0);
    }

    @Override public void onBackPressed() {
        if (gestureMode && selectedGesture >= 0) {
            selectedGesture = -1;
            updateHeader();
            adapter.notifyDataSetChanged();
            rebuildAdditions();
        } else if (gestureMode) toggleGestures();
        else super.onBackPressed();
    }

    private void updateHeader() {
        heading.setText(gestureMode ? selectedGesture >= 0 ? tr("Выберите пункт", "Choose action") : tr("Жесты", "Gestures") : tr("Добавить пункты", "Add actions"));
        gestureButton.setColorFilter(color(gestureMode ? Theme.key_featuredStickers_addButton : Theme.key_dialogTextBlack));
        gestureButton.setContentDescription(gestureMode ? tr("Добавить пункты", "Add actions") : tr("Жесты", "Gestures"));
    }

    private String slotLabel(int slot) {
        String gesture = slot / 2 == GESTURE_DOUBLE_TAP ? tr("Двойной тап", "Double tap") :
                slot / 2 == GESTURE_LEFT ? tr("Свайп влево", "Swipe left") : tr("Свайп вправо", "Swipe right");
        return gesture + " · " + (slot % 2 == 1 ? tr("свои", "own") : tr("чужие", "others"));
    }

    private String actionLabel(int slot, String action) {
        if (GESTURE_REACTION.equals(action)) return tr("Реакция", "Reaction");
        if (GESTURE_NONE.equals(action)) return tr("Отключено", "Disabled");
        if (GESTURE_NATIVE.equals(action)) {
            if (slot / 2 == GESTURE_DOUBLE_TAP) return tr("Реакция", "Reaction");
            if (slot / 2 == GESTURE_LEFT) return LocaleController.getString(R.string.Reply);
            return tr("Выход из чата", "Back to chats");
        }
        Entry e = entry(action, posts);
        return e == null ? tr("По умолчанию", "Default") : LocaleController.getString(e.label);
    }

    private String slotAction(int slot) { return gestureAction(posts, slot % 2 == 1, slot / 2); }

    private String marker(Entry e, boolean own) { return gestureMarkers(e.key, own); }

    private String gestureMarkers(String key, boolean own) {
        StringBuilder symbols = new StringBuilder();
        for (int gesture = 0; gesture < 3; gesture++) {
            String action = gestureAction(posts, own, gesture);
            if (key.equals(action) || GESTURE_NATIVE.equals(action) &&
                    (gesture == GESTURE_LEFT && key.equals("reply") ||
                     gesture == GESTURE_DOUBLE_TAP && GESTURE_REACTION.equals(key))) {
                if (symbols.length() > 0) symbols.append(" ");
                symbols.append(gesture == GESTURE_DOUBLE_TAP ? "2×" : gesture == GESTURE_LEFT ? "←" : "→");
            }
        }
        return symbols.toString();
    }

    private void updateReactionRow() {
        String others = gestureMarkers(GESTURE_REACTION, false);
        String own = gestureMarkers(GESTURE_REACTION, true);
        reactionOthers.setText(others);
        reactionOwn.setText(own);
        reactionOthers.setContentDescription(tr("Чужие: ", "Others: ") + others);
        reactionOwn.setContentDescription(tr("Свои: ", "Own: ") + own);
        reactionItem.setEnabled(gestureMode && selectedGesture >= 0);
        reactionRow.setVisibility(gestureMode || !others.isEmpty() || !own.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void assignGesture(String key) {
        if (!gestureMode || selectedGesture < 0) return;
        if (!GESTURE_NATIVE.equals(key) && !GESTURE_NONE.equals(key) && !GESTURE_REACTION.equals(key) && !canAssign(entry(key, posts))) return;
        prefs(posts).edit().putString(gesturePreference(selectedGesture), key).apply();
        selectedGesture = -1;
        updateHeader();
        adapter.notifyDataSetChanged();
        rebuildAdditions();
        additionsScroll.scrollTo(0, 0);
    }

    private void gestureRow(String label, String value, boolean selected, Runnable click) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.setMinimumHeight(dp(48));
        TextView name = text(label, 15, color(selected ? Theme.key_featuredStickers_addButton : Theme.key_dialogTextBlack));
        row.addView(name);
        if (value != null) {
            TextView detail = text(value, 12, color(Theme.key_dialogTextGray2));
            row.addView(detail);
        }
        row.setBackground(Theme.createSelectorDrawable(color(Theme.key_listSelector), Theme.RIPPLE_MASK_ALL));
        row.setOnClickListener(v -> click.run());
        additions.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void rebuildGestures() {
        if (selectedGesture < 0) {
            for (int i = 0; i < 6; i++) {
                final int slot = i;
                gestureRow(slotLabel(slot), actionLabel(slot, slotAction(slot)), false, () -> {
                    selectedGesture = slot;
                    updateHeader();
                    adapter.notifyDataSetChanged();
                    rebuildAdditions();
                    additionsScroll.scrollTo(0, 0);
                });
            }
        } else {
            int slot = selectedGesture;
            gestureRow(slotLabel(slot), tr("Нажмите пункт в предпросмотре", "Tap an action in the preview"), true, () -> {
                selectedGesture = -1;
                updateHeader();
                adapter.notifyDataSetChanged();
                rebuildAdditions();
            });
            gestureRow(tr("По умолчанию", "Default"), actionLabel(slot, GESTURE_NATIVE), GESTURE_NATIVE.equals(slotAction(slot)), () -> assignGesture(GESTURE_NATIVE));
            gestureRow(tr("Отключить", "Disable"), null, GESTURE_NONE.equals(slotAction(slot)), () -> assignGesture(GESTURE_NONE));
            for (Entry e : entries(posts)) {
                if (active.contains(e) || !canAssign(e)) continue;
                gestureRow(LocaleController.getString(e.label), tr("Скрытый пункт", "Hidden action"), e.key.equals(slotAction(slot)), () -> assignGesture(e.key));
            }
        }
    }

    private void rebuildAdditions() {
        updateReactionRow();
        additions.removeAllViews();
        if (gestureMode) {
            rebuildGestures();
            root.requestLayout();
            return;
        }
        for (Entry e : entries(posts)) {
            if (active.contains(e)) continue;
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            ActionBarMenuSubItem item = new ActionBarMenuSubItem(getContext(), false, false, provider);
            item.setTextAndIcon(LocaleController.getString(e.label), e.icon);
            row.addView(item, new LinearLayout.LayoutParams(0, dp(48), 1));
            String other = marker(e, false), own = marker(e, true);
            if (!other.isEmpty() || !own.isEmpty()) {
                TextView assigned = text((other.isEmpty() ? "" : tr("Чужие ", "Others ") + other)
                        + (!other.isEmpty() && !own.isEmpty() ? "\n" : "")
                        + (own.isEmpty() ? "" : tr("Свои ", "Own ") + own), 11, color(Theme.key_featuredStickers_addButton));
                assigned.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
                row.addView(assigned, new LinearLayout.LayoutParams(-2, dp(48)));
            }
            TextView plus = text("+", 26, color(Theme.key_windowBackgroundWhiteBlueText));
            plus.setGravity(Gravity.CENTER);
            row.addView(plus, new LinearLayout.LayoutParams(dp(48), dp(48)));
            View.OnClickListener add = v -> {
                if (active.contains(e)) return;
                active.add(e);
                save();
                adapter.notifyItemInserted(active.size() - 1);
                if (active.size() == 2) adapter.notifyItemChanged(0);
                rebuildAdditions();
            };
            row.setOnClickListener(add);
            item.setOnClickListener(add);
            plus.setOnClickListener(add);
            additions.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        if (additions.getChildCount() == 0) {
            TextView empty = text(tr("Все пункты добавлены", "All actions added"), 14, color(Theme.key_dialogTextGray2));
            empty.setGravity(Gravity.CENTER);
            additions.addView(empty, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        root.requestLayout();
    }

    private final class Holder extends RecyclerView.ViewHolder {
        final ActionBarMenuSubItem item;
        final TextView grip, remove, otherGestures, ownGestures;
        Holder(LinearLayout row, ActionBarMenuSubItem item, TextView grip, TextView remove, TextView otherGestures, TextView ownGestures) {
            super(row); this.item = item; this.grip = grip; this.remove = remove;
            this.otherGestures = otherGestures; this.ownGestures = ownGestures;
        }
    }

    private final class PreviewAdapter extends RecyclerView.Adapter<Holder> {
        @Override public int getItemCount() { return active.size(); }
        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(48)));
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            TextView otherGestures = text("", 12, color(Theme.key_featuredStickers_addButton));
            otherGestures.setGravity(Gravity.CENTER);
            row.addView(otherGestures, new LinearLayout.LayoutParams(dp(36), dp(48)));
            ActionBarMenuSubItem item = new ActionBarMenuSubItem(parent.getContext(), false, false, provider);
            row.addView(item, new LinearLayout.LayoutParams(0, dp(48), 1));
            TextView grip = text("⋮⋮", 20, color(Theme.key_dialogTextGray2));
            grip.setGravity(Gravity.CENTER);
            grip.setContentDescription(tr("Переместить", "Reorder"));
            row.addView(grip, new LinearLayout.LayoutParams(dp(30), dp(48)));
            TextView remove = text("−", 26, color(Theme.key_text_RedRegular));
            remove.setGravity(Gravity.CENTER);
            remove.setContentDescription(tr("Убрать из меню", "Hide action"));
            row.addView(remove, new LinearLayout.LayoutParams(dp(36), dp(48)));
            TextView ownGestures = text("", 12, color(Theme.key_featuredStickers_addButton));
            ownGestures.setGravity(Gravity.CENTER);
            row.addView(ownGestures, new LinearLayout.LayoutParams(dp(36), dp(48)));
            Holder holder = new Holder(row, item, grip, remove, otherGestures, ownGestures);
            grip.setOnTouchListener((v, event) -> {
                if (!gestureMode && event.getActionMasked() == MotionEvent.ACTION_DOWN) drag.startDrag(holder);
                return true;
            });
            item.setOnLongClickListener(v -> { if (!gestureMode) drag.startDrag(holder); return true; });
            item.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (gestureMode && selectedGesture >= 0 && pos >= 0 && pos < active.size()) assignGesture(active.get(pos).key);
            });
            remove.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (gestureMode || pos == RecyclerView.NO_POSITION || pos >= active.size() || active.size() <= 1) return;
                active.remove(pos);
                save();
                notifyItemRemoved(pos);
                if (active.size() == 1) notifyItemChanged(0);
                rebuildAdditions();
            });
            return holder;
        }
        @Override public void onBindViewHolder(Holder holder, int position) {
            Entry e = active.get(position);
            holder.item.setTextAndIcon(LocaleController.getString(e.label), e.icon);
            int key = e.key.equals("delete") || e.key.equals("report") ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem;
            holder.item.setColorKeys(key, e.key.equals("delete") || e.key.equals("report") ? key : Theme.key_actionBarDefaultSubmenuItemIcon);
            holder.grip.setVisibility(gestureMode ? View.GONE : View.VISIBLE);
            holder.remove.setVisibility(gestureMode ? View.GONE : View.VISIBLE);
            holder.remove.setAlpha(active.size() <= 1 ? .35f : 1f);
            holder.remove.setEnabled(!gestureMode && active.size() > 1);
            holder.item.setAlpha(gestureMode && selectedGesture >= 0 && !canAssign(e) ? .35f : 1f);
            holder.otherGestures.setText(marker(e, false));
            holder.ownGestures.setText(marker(e, true));
            holder.otherGestures.setContentDescription(tr("Чужие: ", "Others: ") + marker(e, false));
            holder.ownGestures.setContentDescription(tr("Свои: ", "Own: ") + marker(e, true));
        }
    }
}
