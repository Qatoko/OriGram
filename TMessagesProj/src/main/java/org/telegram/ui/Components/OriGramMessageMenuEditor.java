package org.telegram.ui.Components;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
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

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static Entry entry(String key) {
        for (Entry e : ENTRIES) if (e.key.equals(key)) return e;
        return null;
    }

    private static Entry entry(int option) {
        for (Entry e : ENTRIES) for (int id : e.options) if (id == option) return e;
        return null;
    }

    private static ArrayList<Entry> visible(SharedPreferences preferences) {
        Set<String> hidden = preferences.getStringSet(HIDDEN, Collections.emptySet());
        ArrayList<Entry> result = new ArrayList<>();
        for (String key : preferences.getString(ORDER, "").split(",")) {
            Entry e = entry(key);
            if (e != null && !hidden.contains(e.key) && !result.contains(e)) result.add(e);
        }
        // Unknown/new actions remain available after an update.
        for (Entry e : ENTRIES) if (!hidden.contains(e.key) && !result.contains(e)) result.add(e);
        return result;
    }

    /** Reorder aligned native lists without changing the original availability checks or callbacks. */
    public static void apply(ArrayList<Integer> icons, ArrayList<CharSequence> labels, ArrayList<Integer> options) {
        if (options.size() != icons.size() || options.size() != labels.size() || options.isEmpty()) return;
        SharedPreferences preferences = prefs();
        if (!preferences.contains(ORDER) && !preferences.contains(HIDDEN)) return;
        ArrayList<Entry> order = visible(preferences);
        ArrayList<Integer> slots = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) if (entry(options.get(i)) != null) slots.add(i);
        ArrayList<Integer> sorted = new ArrayList<>();
        for (Entry e : order) for (int i : slots) if (entry(options.get(i)) == e) sorted.add(i);
        ArrayList<Integer> newIcons = new ArrayList<>(), newOptions = new ArrayList<>();
        ArrayList<CharSequence> newLabels = new ArrayList<>();
        int next = 0;
        for (int i = 0; i < options.size(); i++) {
            int source = i;
            if (entry(options.get(i)) != null) {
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
        active.addAll(visible(prefs()));
        if (active.isEmpty()) Collections.addAll(active, ENTRIES);

        root = new LinearLayout(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                if (additionsScroll != null && panel != null) {
                    int h = MeasureSpec.getSize(heightSpec);
                    additions.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthSpec), MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    additionsScroll.getLayoutParams().height = Math.min(additions.getMeasuredHeight(), Math.max(dp(48), h / 3 - dp(80)));
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(Theme.key_windowBackgroundGray));
        root.setFitsSystemWindows(true);

        LinearLayout upper = new LinearLayout(context);
        upper.setOrientation(LinearLayout.VERTICAL);
        upper.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView bubble = text(tr("С чистого листа!", "A clean sheet!"), 16, color(Theme.key_chat_messageTextOut));
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        bubble.setBackground(rounded(color(Theme.key_chat_outBubble), 14));
        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(-2, -2);
        bubbleParams.gravity = Gravity.RIGHT;
        bubbleParams.bottomMargin = dp(8);
        upper.addView(bubble, bubbleParams);

        preview = new RecyclerView(context);
        preview.setLayoutManager(new LinearLayoutManager(context));
        preview.setVerticalScrollBarEnabled(false);
        preview.setOverScrollMode(View.OVER_SCROLL_NEVER);
        preview.setBackground(rounded(color(Theme.key_actionBarDefaultSubmenuBackground), 12));
        preview.setClipToOutline(true);
        int menuWidth = Math.max(dp(180), Math.min(dp(360), context.getResources().getDisplayMetrics().widthPixels - dp(32)));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(menuWidth, -2);
        previewParams.gravity = Gravity.CENTER_HORIZONTAL;
        upper.addView(preview, previewParams);
        adapter = new PreviewAdapter();
        preview.setAdapter(adapter);
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean isLongPressDragEnabled() { return true; }
            @Override public boolean onMove(RecyclerView recycler, RecyclerView.ViewHolder from, RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (a == RecyclerView.NO_POSITION || b == RecyclerView.NO_POSITION) return false;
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
        TextView heading = text(tr("Добавить пункты", "Add actions"), 17, color(Theme.key_dialogTextBlack));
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
        TextView done = text("✓", 24, color(Theme.key_windowBackgroundWhiteBlueText));
        done.setGravity(Gravity.CENTER);
        done.setContentDescription(LocaleController.getString(R.string.Done));
        done.setOnClickListener(v -> dismiss());
        header.addView(done, LayoutHelper.createFrame(48, 48, Gravity.RIGHT));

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

    private void showResetOptions() {
        // There is only one supported menu at the moment; do not offer duplicate reset scopes.
        new AlertDialog.Builder(getContext(), provider)
                .setTitle(LocaleController.getString(R.string.Reset))
                .setMessage(tr("Вернуть стандартный порядок и все пункты меню сообщений?", "Restore the default message menu order and all actions?"))
                .setPositiveButton(LocaleController.getString(R.string.Reset), (dialog, which) -> resetMenu())
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    private void resetMenu() {
        prefs().edit().remove(ORDER).remove(HIDDEN).apply();
        active.clear();
        Collections.addAll(active, ENTRIES);
        adapter.notifyDataSetChanged();
        rebuildAdditions();
    }

    private void save() {
        ArrayList<String> order = new ArrayList<>();
        Set<String> hidden = new HashSet<>();
        for (Entry e : active) order.add(e.key);
        for (Entry e : ENTRIES) if (!active.contains(e)) hidden.add(e.key);
        prefs().edit().putString(ORDER, android.text.TextUtils.join(",", order)).putStringSet(HIDDEN, hidden).apply();
    }

    private void rebuildAdditions() {
        additions.removeAllViews();
        for (Entry e : ENTRIES) {
            if (active.contains(e)) continue;
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            ActionBarMenuSubItem item = new ActionBarMenuSubItem(getContext(), false, false, provider);
            item.setTextAndIcon(LocaleController.getString(e.label), e.icon);
            row.addView(item, new LinearLayout.LayoutParams(0, dp(48), 1));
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
        final TextView grip, remove;
        Holder(LinearLayout row, ActionBarMenuSubItem item, TextView grip, TextView remove) {
            super(row); this.item = item; this.grip = grip; this.remove = remove;
        }
    }

    private final class PreviewAdapter extends RecyclerView.Adapter<Holder> {
        @Override public int getItemCount() { return active.size(); }
        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(48)));
            ActionBarMenuSubItem item = new ActionBarMenuSubItem(parent.getContext(), false, false, provider);
            row.addView(item, new LinearLayout.LayoutParams(0, dp(48), 1));
            TextView grip = text("⋮⋮", 20, color(Theme.key_dialogTextGray2));
            grip.setGravity(Gravity.CENTER);
            grip.setContentDescription(tr("Переместить", "Reorder"));
            row.addView(grip, new LinearLayout.LayoutParams(dp(40), dp(48)));
            TextView remove = text("−", 26, color(Theme.key_text_RedRegular));
            remove.setGravity(Gravity.CENTER);
            remove.setContentDescription(tr("Убрать из меню", "Hide action"));
            row.addView(remove, new LinearLayout.LayoutParams(dp(48), dp(48)));
            Holder holder = new Holder(row, item, grip, remove);
            grip.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) drag.startDrag(holder);
                return true;
            });
            item.setOnLongClickListener(v -> { drag.startDrag(holder); return true; });
            remove.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || active.size() <= 1) return;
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
            holder.remove.setAlpha(active.size() <= 1 ? .35f : 1f);
            holder.remove.setEnabled(active.size() > 1);
        }
    }
}
