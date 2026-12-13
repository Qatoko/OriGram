package org.telegram.ui.Components;

import android.app.Dialog;
import android.animation.ValueAnimator;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.core.graphics.ColorUtils;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsets;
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
    private static final String REACTION_HIDDEN = "reaction_hidden", REACTION_BOTTOM = "reaction_bottom";
    public static boolean reactionsVisible(boolean posts) { return !prefs(posts).getBoolean(REACTION_HIDDEN, false); }
    public static boolean reactionsBelow(boolean posts) { return prefs(posts).getBoolean(REACTION_BOTTOM, false); }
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
        SharedPreferences.Editor editor = prefs(posts).edit().remove(ORDER).remove(HIDDEN).remove(REACTION_HIDDEN).remove(REACTION_BOTTOM);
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

    private static final String CHAT_PREFS = "origram_chat_overflow_menu";
    private static final int MESSAGES = 0, POSTS = 1, CHAT_OVERFLOW = 2;

    // IDs are the ordinary ChatActivity header submenu IDs, not message OPTION_* IDs.
    // The notification swipe-back row has no native ID; its synthetic ID is -1.
    private static final Entry[] CHAT_ENTRIES = {
        new Entry("topics", R.string.TopicViewAsTopics, R.drawable.msg_topics, 59),
        new Entry("mute", R.string.Mute, R.drawable.msg_mute, -1),
        new Entry("direct", R.string.ChannelOpenDirect, R.drawable.msg_markunread, 70),
        new Entry("call", R.string.Call, R.drawable.msg_callback, 32),
        new Entry("video_call", R.string.VideoCall, R.drawable.msg_videocall, 33),
        new Entry("search", R.string.Search, R.drawable.msg_search, 40),
        new Entry("boost", R.string.BoostingBoostChannelMenu, R.drawable.filled_limit_boost, 29),
        new Entry("translate", R.string.TranslateMessage, R.drawable.msg_translate, 62),
        new Entry("report", R.string.ReportChat, R.drawable.msg_report, 21),
        new Entry("contact", R.string.AddToContacts, R.drawable.msg_addcontact, 17),
        new Entry("timer", R.string.SetTimer, R.drawable.msg_autodelete, 13),
        new Entry("wallpaper", R.string.SetWallpapers, R.drawable.msg_background, 27),
        new Entry("shortcut", R.string.AddShortcut, R.drawable.msg_home, 24),
        new Entry("clear", R.string.ClearHistory, R.drawable.msg_clear, 15),
        new Entry("bot_settings", R.string.BotSettings, R.drawable.msg_settings_old, 31),
        new Entry("bot_help", R.string.BotHelp, R.drawable.msg_help, 30),
        new Entry("delete", R.string.DeleteChatUser, R.drawable.msg_delete, 16),
        new Entry("remove_fee", R.string.DirectRemoveFee, R.drawable.menu_paid_off, 71),
        new Entry("charge_fee", R.string.DirectChargeFee, R.drawable.menu_feature_paid, 72),
        new Entry("open_forum", R.string.OpenAllTopics, R.drawable.msg_discussion, 61),
        new Entry("close_topic", R.string.CloseTopic, R.drawable.msg_topic_close, 60)
    };

    private static SharedPreferences chatPrefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(CHAT_PREFS, Context.MODE_PRIVATE);
    }

    public static String chatOverflowKey(int id) {
        for (Entry entry : CHAT_ENTRIES) for (int option : entry.options) if (option == id) return entry.key;
        return null;
    }

    public static String chatOverflowGestureAction(int gesture) {
        return chatPrefs().getString(gesturePreference(gesture * 2), GESTURE_NATIVE);
    }

    private static void clearChatPreferences() {
        SharedPreferences.Editor editor = chatPrefs().edit().remove(ORDER).remove(HIDDEN);
        for (int i = 0; i < 6; i++) editor.remove(gesturePreference(i));
        editor.apply();
    }

    private Entry currentEntry(String key) {
        for (Entry e : currentEntries()) if (e.key.equals(key)) return e;
        return null;
    }

    private boolean canAssignCurrent(Entry e) {
        // The mute row opens a nested popup, rather than a standalone chat action.
        return chatOverflow() ? e != null && !"mute".equals(e.key) : canAssign(e);
    }

    /** Null means native order and visibility; a non-null list is the user's visible order. */
    public static ArrayList<String> chatOverflowOrder() {
        SharedPreferences p = chatPrefs();
        if (!p.contains(ORDER) && !p.contains(HIDDEN)) return null;
        ArrayList<String> result = new ArrayList<>();
        for (Entry entry : visible(p, CHAT_ENTRIES)) result.add(entry.key);
        return result;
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
        return visible(preferences, entries(posts));
    }

    private static ArrayList<Entry> visible(SharedPreferences preferences, Entry[] entries) {
        Set<String> hidden = preferences.getStringSet(HIDDEN, Collections.emptySet());
        ArrayList<Entry> result = new ArrayList<>();
        for (String key : preferences.getString(ORDER, "").split(",")) {
            for (Entry e : entries) if (e.key.equals(key) && !hidden.contains(e.key) && !result.contains(e)) result.add(e);
        }
        // Unknown/new actions remain available after an update.
        for (Entry e : entries) if (!hidden.contains(e.key) && !result.contains(e)) result.add(e);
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
    private int maxBodyHeight = Integer.MAX_VALUE;
    private boolean closingFromDrag;
    private final RecyclerView preview;
    private final FrameLayout previewHost, additionsHost;
    private ImageView outgoingPreview;
    private ControlMorph bodyMorph;
    private boolean morphingBody;
    private ValueAnimator previewTransition;
    private RecyclerView.ItemAnimator suspendedItemAnimator;
    private final PreviewAdapter adapter;
    private final ItemTouchHelper drag;
    private final TextView[] tabs = new TextView[3];
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private ValueAnimator tabAnimator, headerAnimator, gestureSelectionAnimator;
    private float tabProgress, headerProgress;
    private int renderedGestureSlot = -1;
    private int section = MESSAGES, sectionTarget = MESSAGES, previewTab = -1;
    private boolean sectionChanging, modeChanging;
    private int modeGeneration;
    private int sectionGeneration;
    private OriGramPreviewEditor.TabStrip tabSurface;
    private final TextView heading;
    private final FrameLayout editorHost;
    private final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
    private final OriGramPreviewEditor.ResetButton reset;
    private final ImageView gestureButton;
    private boolean gestureMode;
    private int selectedGesture = -1;
    private boolean posts;
    private boolean chatOverflow() { return section == CHAT_OVERFLOW; }
    private Entry[] currentEntries() { return chatOverflow() ? CHAT_ENTRIES : entries(posts); }
    private SharedPreferences currentPrefs() { return chatOverflow() ? chatPrefs() : prefs(posts); }
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());

    private int color(int key) { return Theme.getColor(key, provider); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private String tr(String ru, String en) { return russian ? ru : en; }
    public static String title() {
        return "ru".equals(OriGramSettingsStrings.language()) ? "Меню" : "Menus";
    }

    public OriGramMessageMenuEditor(Context context, Theme.ResourcesProvider provider) {
        super(context, android.R.style.Theme_Material_NoActionBar);
        this.provider = provider;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        loadActive();

        root = new LinearLayout(context) {
            private final Paint systemBarPaint = new Paint();

            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                if (getPaddingBottom() > 0) {
                    systemBarPaint.setColor(color(Theme.key_dialogBackground));
                    canvas.drawRect(0, getHeight() - getPaddingBottom(), getWidth(), getHeight(), systemBarPaint);
                }
            }

            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int available = MeasureSpec.getSize(heightSpec) - getPaddingTop() - getPaddingBottom();
                int chrome = dp(12 + 48 + OriGramPreviewEditor.TAB_HEIGHT + 6 + 8);
                // Five complete action rows on ordinary portrait screens; keep the preview usable
                // on smaller windows rather than deriving the cap from a third of the screen.
                int reserve = Math.min(dp(128), Math.max(0, available - chrome - dp(48)));
                int limit = Math.max(0, available - chrome - reserve);
                maxBodyHeight = Math.min(limit, dp(288));
                super.onMeasure(widthSpec, heightSpec);
            }

        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(Theme.key_windowBackgroundGray));
        root.setFitsSystemWindows(android.os.Build.VERSION.SDK_INT < 30);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        LinearLayout upper = new LinearLayout(context);
        upper.setOrientation(LinearLayout.VERTICAL);
        upper.setPadding(dp(4), dp(6), dp(4), dp(8));
        root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 1));

        preview = new RecyclerView(context) {
            private final int quickSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            private final int doubleSlop = ViewConfiguration.get(context).getScaledDoubleTapSlop();
            private String quickKey, lastTapKey;
            private int quickSection, lastTapSection = -1;
            private float quickX, quickY, lastTapX, lastTapY;
            private long lastTapTime;
            private boolean quickHorizontal;

            private String actionUnder(MotionEvent event) {
                View child = findChildViewUnder(event.getX(), event.getY());
                if (child == null) return null;
                RecyclerView.ViewHolder vh = getChildViewHolder(child);
                if (!(vh instanceof Holder)) return null;
                Holder holder = (Holder) vh;
                int position = holder.getAdapterPosition();
                if (position == RecyclerView.NO_POSITION) return null;
                int[] location = new int[2];
                // The cross and reaction position toggle retain their separate touch targets.
                for (View control : new View[]{holder.remove, holder.grip}) {
                    if (control.getVisibility() != View.VISIBLE || control.getWidth() == 0) continue;
                    control.getLocationOnScreen(location);
                    if (event.getRawX() >= location[0] && event.getRawX() < location[0] + control.getWidth()
                            && event.getRawY() >= location[1] && event.getRawY() < location[1] + control.getHeight()) return null;
                }
                if (isReactionPosition(position)) return GESTURE_REACTION;
                int index = activeIndex(position);
                if (index < 0 || index >= active.size() || !canAssignCurrent(active.get(index))) return null;
                return active.get(index).key;
            }

            private void cancelQuickNative(MotionEvent event) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                int type = event.getActionMasked();
                float x = event.getX(), y = event.getY();
                if (type == MotionEvent.ACTION_DOWN) {
                    quickHorizontal = false;
                    quickSection = section;
                    quickKey = !sectionChanging && !modeChanging && selectedGesture < 0
                            && getScrollState() == RecyclerView.SCROLL_STATE_IDLE ? actionUnder(event) : null;
                    quickX = x;
                    quickY = y;
                    if (quickKey == null || !quickKey.equals(lastTapKey) || lastTapSection != section) lastTapKey = null;
                } else if (type == MotionEvent.ACTION_CANCEL || type == MotionEvent.ACTION_POINTER_DOWN) {
                    quickKey = lastTapKey = null;
                    if (quickHorizontal) {
                        quickHorizontal = false;
                        return true;
                    }
                } else if (quickKey != null) {
                    float dx = x - quickX, dy = y - quickY;
                    long elapsed = event.getEventTime() - event.getDownTime();
                    if (quickSection != section || sectionChanging || modeChanging || selectedGesture >= 0) {
                        quickKey = lastTapKey = null;
                    } else if (type == MotionEvent.ACTION_MOVE && !quickHorizontal) {
                        if (elapsed >= ViewConfiguration.getLongPressTimeout()
                                || (Math.abs(dy) > quickSlop && Math.abs(dy) >= Math.abs(dx))) {
                            // Native vertical scrolling and long-press reorder take priority.
                            quickKey = lastTapKey = null;
                        } else if (Math.abs(dx) > quickSlop && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                            quickHorizontal = true;
                            lastTapKey = null;
                            cancelQuickNative(event);
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                            return true;
                        }
                    } else if (type == MotionEvent.ACTION_UP) {
                        String key = quickKey;
                        quickKey = null;
                        if (quickHorizontal) {
                            quickHorizontal = false;
                            if (Math.abs(dx) >= dp(24) && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                                cycleQuickGesture(key, dx < 0 ? GESTURE_LEFT : GESTURE_RIGHT);
                            }
                            return true;
                        }
                        if (elapsed < ViewConfiguration.getLongPressTimeout()
                                && Math.abs(dx) <= quickSlop && Math.abs(dy) <= quickSlop) {
                            if (key.equals(lastTapKey) && lastTapSection == section
                                    && event.getEventTime() - lastTapTime <= ViewConfiguration.getDoubleTapTimeout()
                                    && Math.hypot(x - lastTapX, y - lastTapY) <= doubleSlop) {
                                lastTapKey = null;
                                cancelQuickNative(event);
                                cycleQuickGesture(key, GESTURE_DOUBLE_TAP);
                                return true;
                            }
                            lastTapKey = key;
                            lastTapSection = section;
                            lastTapTime = event.getEventTime();
                            lastTapX = x;
                            lastTapY = y;
                        } else {
                            lastTapKey = null;
                        }
                    }
                }
                if (quickHorizontal && type == MotionEvent.ACTION_MOVE) return true;
                return super.dispatchTouchEvent(event);
            }

            private final Path clip = new Path();
            private final RectF bounds = new RectF();
            @Override protected void dispatchDraw(Canvas canvas) {
                int save = canvas.save();
                bounds.set(0, 0, getWidth(), getHeight());
                clip.rewind();
                clip.addRoundRect(bounds, dp(12), dp(12), Path.Direction.CW);
                canvas.clipPath(clip);
                super.dispatchDraw(canvas);
                canvas.restoreToCount(save);
            }
        };
        preview.setLayoutManager(new LinearLayoutManager(context));
        preview.setVerticalScrollBarEnabled(false);
        preview.setOverScrollMode(View.OVER_SCROLL_NEVER);
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setSupportsChangeAnimations(false);
        itemAnimator.setAddDuration(180);
        itemAnimator.setRemoveDuration(160);
        itemAnimator.setMoveDuration(240);
        preview.setItemAnimator(itemAnimator);
        preview.setBackgroundColor(Color.TRANSPARENT);
        preview.setPadding(0, 0, 0, 0);
        int menuWidth = Math.max(dp(180), Math.min(dp(432), context.getResources().getDisplayMetrics().widthPixels - dp(8)));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(menuWidth, 0, 1);
        previewParams.gravity = Gravity.CENTER_HORIZONTAL;
        previewHost = new FrameLayout(context);
        previewHost.setClipChildren(true);
        previewHost.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        upper.addView(previewHost, previewParams);
        adapter = new PreviewAdapter();
        adapter.setHasStableIds(true);
        preview.setAdapter(adapter);
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean isLongPressDragEnabled() { return !gestureMode; }
            @Override public int getMovementFlags(RecyclerView recycler, RecyclerView.ViewHolder holder) {
                int position = holder.getAdapterPosition();
                return position == RecyclerView.NO_POSITION || isReactionPosition(position) ? 0 : super.getMovementFlags(recycler, holder);
            }
            @Override public boolean canDropOver(RecyclerView recycler, RecyclerView.ViewHolder current, RecyclerView.ViewHolder target) {
                return target.getAdapterPosition() != RecyclerView.NO_POSITION && !isReactionPosition(target.getAdapterPosition());
            }
            @Override public boolean onMove(RecyclerView recycler, RecyclerView.ViewHolder from, RecyclerView.ViewHolder to) {
                int a = from.getAdapterPosition(), b = to.getAdapterPosition();
                if (a == RecyclerView.NO_POSITION || b == RecyclerView.NO_POSITION || isReactionPosition(a) || isReactionPosition(b)) return false;
                int fromIndex = activeIndex(a), toIndex = activeIndex(b);
                if (fromIndex < 0 || toIndex < 0 || fromIndex >= active.size() || toIndex >= active.size()) return false;
                active.add(toIndex, active.remove(fromIndex));
                adapter.notifyItemMoved(a, b);
                adapter.notifyItemChanged(a);
                adapter.notifyItemChanged(b);
                save();
                return true;
            }
            @Override public void onSwiped(RecyclerView.ViewHolder holder, int direction) {}
        });
        drag.attachToRecyclerView(preview);

        panel = new OriGramPreviewEditor.Panel(context, this::dismissPanelFromDrag, () -> closingFromDrag);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClickable(true);
        panel.setPadding(dp(12), 0, dp(12), dp(8));
        GradientDrawable surface = rounded(color(Theme.key_dialogBackground), OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
        float radius = dp(OriGramSheetMotion.NATIVE_SHEET_CORNER_DP);
        surface.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        panel.setBackground(surface);
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        View handle = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                OriGramSheetMotion.drawHandle(canvas, paint, getWidth() / 2f, dp(5),
                        color(Theme.key_dialogTextGray2), 96);
            }
        };
        handle.setContentDescription(LocaleController.getString(R.string.Close));
        handle.setClickable(true);
        handle.setOnClickListener(v -> {});
        panel.addView(handle, new LinearLayout.LayoutParams(-1, dp(12)));

        FrameLayout header = new FrameLayout(context);
        panel.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
        heading = text(tr("Добавить пункты", "Add actions"), 17, color(Theme.key_dialogTextBlack));
        heading.setTypeface(AndroidUtilities.bold());
        heading.setGravity(Gravity.CENTER);
        header.addView(heading, LayoutHelper.createFrame(-1, -1, Gravity.CENTER, 48, 0, 48, 0));
        reset = new OriGramPreviewEditor.ResetButton(context, provider);
        reset.setOnClickListener(v -> showResetOptions());
        header.addView(reset, LayoutHelper.createFrame(48, 48, Gravity.LEFT));
        gestureButton = new ImageView(context);
        gestureButton.setImageResource(R.drawable.msg_settings_old);
        gestureButton.setScaleType(ImageView.ScaleType.CENTER);
        gestureButton.setContentDescription(tr("Жесты", "Gestures"));
        gestureButton.setColorFilter(color(Theme.key_dialogTextBlack));
        gestureButton.setOnClickListener(v -> toggleGestures());
        header.addView(gestureButton, LayoutHelper.createFrame(48, 48, Gravity.RIGHT));

        OriGramPreviewEditor.TabStrip tabStrip = new OriGramPreviewEditor.TabStrip(context,
                () -> color(Theme.key_windowBackgroundGray));
        tabSurface = tabStrip;
        tabStrip.setTabGestures(this::setPreviewTab, this::selectSection);
        tabStrip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setPadding(dp(3), dp(3), dp(3), dp(3));
        tabStrip.setBackground(OriGramPreviewEditor.tabSurface(color(Theme.key_windowBackgroundWhite)));
        for (int i = 0; i < tabs.length; i++) {
            final int target = i;
            TextView tab = text(i == POSTS ? tr("Посты", "Posts") : i == CHAT_OVERFLOW ? tr("Три точки", "More") : tr("Сообщения", "Messages"), 14, color(Theme.key_dialogTextBlack));
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setTypeface(AndroidUtilities.bold());
            tab.setOnClickListener(v -> selectSection(target));
            tabs[i] = tab;
            tabStrip.addView(tab, new LinearLayout.LayoutParams(0, -1, 1));
        }
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1, dp(OriGramPreviewEditor.TAB_HEIGHT));
        tabParams.bottomMargin = dp(6);
        panel.addView(tabStrip, tabParams);
        updateTabs();
        updateHeader();

        additionsScroll = new OriGramSheetMotion.AnimatedScrollView(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                if (bodyMorph == null) {
                    super.dispatchDraw(canvas);
                    return;
                }
                int save = canvas.save();
                canvas.translate(getScrollX(), getScrollY());
                canvas.clipRect(0, 0, getWidth(), getHeight());
                bodyMorph.draw(canvas);
                canvas.restoreToCount(save);
            }
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if ((sectionChanging || modeChanging) && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                return super.dispatchTouchEvent(event);
            }
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = maxBodyHeight;
                if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED) {
                    limit = Math.min(limit, MeasureSpec.getSize(heightSpec));
                }
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(Math.max(0, limit), MeasureSpec.EXACTLY));
            }
        };
        additionsScroll.setVerticalScrollBarEnabled(false);
        additionsScroll.setFillViewport(false);
        additions = new LinearLayout(context);
        additions.setOrientation(LinearLayout.VERTICAL);
        additionsScroll.addView(additions, new ScrollView.LayoutParams(-1, -2));
        additionsHost = new FrameLayout(context);
        additionsHost.setClipChildren(true);
        additionsHost.addView(additionsScroll, new FrameLayout.LayoutParams(-1, -2));
        panel.addView(additionsHost, new LinearLayout.LayoutParams(-1, -2));
        rebuildAdditions();
        editorHost = new FrameLayout(context);
        editorHost.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(editorHost);
    }

    private void dismissPanelFromDrag() {
        closingFromDrag = true;
        panel.animate().cancel();
        panel.animate().translationY(panel.getHeight())
                .setDuration(OriGramSheetMotion.settleDuration(panel.getHeight() - panel.getTranslationY(), 0f))
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .withEndAction(this::dismiss).start();
    }

    @Override protected void onStop() {
        resetMenuOverlay.dispose();
        modeGeneration++;
        modeChanging = false;
        sectionGeneration++;
        sectionChanging = false;
        sectionTarget = section;
        previewTab = -1;
        if (tabAnimator != null) tabAnimator.cancel();
        if (headerAnimator != null) headerAnimator.cancel();
        if (gestureSelectionAnimator != null) gestureSelectionAnimator.cancel();
        titleMotion.cancel(heading);
        clearPreviewTransition();
        OriGramPreviewEditor.resetPage(preview);
        OriGramPreviewEditor.resetPage(additionsScroll);
        updateTabs();
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window != null) {
            int statusColor = color(Theme.key_windowBackgroundGray);
            // The decor remains opaque even when Android enforces a transparent status bar.
            window.setBackgroundDrawable(new ColorDrawable(statusColor));
            window.getDecorView().setBackgroundColor(statusColor);
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                    | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_FULLSCREEN);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false);
            }
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                window.setStatusBarContrastEnforced(false);
                window.setNavigationBarContrastEnforced(false);
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                int flags = window.getDecorView().getSystemUiVisibility();
                boolean light = Color.red(statusColor) * .299f + Color.green(statusColor) * .587f + Color.blue(statusColor) * .114f > 160;
                window.getDecorView().setSystemUiVisibility(light
                        ? flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        : flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.setStatusBarColor(android.os.Build.VERSION.SDK_INT >= 30 ? Color.TRANSPARENT : statusColor);
            window.setNavigationBarColor(android.os.Build.VERSION.SDK_INT >= 30 ? Color.TRANSPARENT : color(Theme.key_dialogBackground));
            root.requestApplyInsets();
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
        active.addAll(visible(currentPrefs(), currentEntries()));
        if (active.isEmpty()) Collections.addAll(active, currentEntries());
    }

    private void setPreviewTab(int index) {
        int next = modeChanging || index == sectionTarget ? -1 : index;
        if (previewTab == next) return;
        previewTab = next;
        updateTabs();
    }

    private void updateTabs() {
        final int visualTarget = previewTab >= 0 ? previewTab : sectionTarget;
        tabSurface.select(visualTarget, true);
        for (int i = 0; i < tabs.length; i++) tabs[i].setSelected(i == sectionTarget);
        if (tabAnimator != null) tabAnimator.cancel();
        float from = tabProgress, to = visualTarget;
        if (!tabSurface.isLaidOut() || from == to) {
            tabProgress = to;
            drawTabSelection();
            return;
        }
        tabAnimator = OriGramPreviewEditor.selectionAnimator(tabAnimator, animator -> {
            tabProgress = from + (to - from) * (Float) animator.getAnimatedValue();
            drawTabSelection();
        });
        tabAnimator.start();
    }

    private void drawTabSelection() {
        int normal = color(Theme.key_windowBackgroundWhiteGrayText);
        int accent = color(Theme.key_featuredStickers_addButton);
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setTextColor(ColorUtils.blendARGB(normal, accent, Math.max(0f, 1f - Math.abs(tabProgress - i))));
        }
        tabSurface.invalidate();
    }

    private void beginBodyMorph() {
        morphingBody = true;
        ArrayList<ControlTile> from = captureTiles();
        bodyMorph = from == null ? null : new ControlMorph(from);
        additionsScroll.invalidate();
    }

    private void prepareBodyMorph() {
        if (bodyMorph == null) return;
        ArrayList<ControlTile> to = captureTiles();
        if (to == null) bodyMorph = null;
        else bodyMorph.setTarget(to);
    }

    private void bodyFrame(float progress) {
        if (bodyMorph != null) {
            bodyMorph.progress = progress;
            additionsScroll.invalidate();
        }
    }

    private void finishBodyMorph() {
        bodyMorph = null;
        morphingBody = false;
        additionsScroll.invalidate();
    }

    private void animateBodyMode(Runnable change) {
        modeChanging = true;
        int generation = ++modeGeneration;
        beginBodyMorph();
        change.run();
        androidx.core.view.OneShotPreDrawListener.add(root, () -> {
            if (generation != modeGeneration || !root.isAttachedToWindow()) return;
            prepareBodyMorph();
            if (bodyMorph == null) {
                finishBodyMorph();
                modeChanging = false;
                return;
            }
            ValueAnimator motion = ValueAnimator.ofFloat(0f, 1f);
            previewTransition = motion;
            motion.setDuration(300L);
            motion.setInterpolator(new android.view.animation.LinearInterpolator());
            motion.addUpdateListener(a -> bodyFrame((Float) a.getAnimatedValue()));
            motion.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewTransition != motion) return;
                    previewTransition = null;
                    finishBodyMorph();
                    modeChanging = false;
                }
            });
            motion.start();
        });
    }

    private void clearPreviewTransition() {
        ValueAnimator motion = previewTransition;
        previewTransition = null;
        if (motion != null) motion.cancel();
        if (outgoingPreview != null) {
            previewHost.removeView(outgoingPreview);
            outgoingPreview.setImageDrawable(null);
            outgoingPreview = null;
        }
        finishBodyMorph();
        if (suspendedItemAnimator != null) {
            preview.setItemAnimator(suspendedItemAnimator);
            suspendedItemAnimator = null;
        }
        OriGramPreviewEditor.resetPage(preview);
        OriGramPreviewEditor.resetPage(additionsScroll);
    }

    private ImageView captureOutgoing(View source, FrameLayout host) {
        if (source.getWidth() <= 0 || source.getHeight() <= 0) return null;
        try {
            Bitmap bitmap = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
            source.draw(new Canvas(bitmap));
            ImageView image = new ImageView(getContext());
            image.setImageBitmap(bitmap);
            image.setScaleType(ImageView.ScaleType.FIT_XY);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            host.addView(image, 0, new FrameLayout.LayoutParams(source.getWidth(), source.getHeight()));
            return image;
        } catch (OutOfMemoryError | IllegalArgumentException ignored) {
            return null;
        }
    }

    private static float smoothPart(float t, float start, float end) {
        float p = Math.max(0f, Math.min(1f, (t - start) / (end - start)));
        return p * p * (3f - 2f * p);
    }

    private void animateSection(int direction, int generation) {
        final ImageView old = outgoingPreview;
        final float incomingTravel = Math.min(dp(16), preview.getWidth() * .045f);
        final float outgoingTravel = Math.min(dp(12), preview.getWidth() * .035f);
        preview.setAlpha(old == null ? 1f : 0f);
        preview.setTranslationX(old == null ? 0f : direction * incomingTravel);
        androidx.core.view.OneShotPreDrawListener.add(root, () -> {
            if (generation != sectionGeneration || !root.isAttachedToWindow()) return;
            prepareBodyMorph();
            ValueAnimator motion = ValueAnimator.ofFloat(0f, 1f);
            previewTransition = motion;
            motion.setDuration(300);
            motion.setInterpolator(new android.view.animation.LinearInterpolator());
            motion.addUpdateListener(animation -> {
                float t = (Float) animation.getAnimatedValue();
                float movement = smoothPart(t, 0f, 1f);
                // The old text is mostly gone before the new text becomes prominent.
                float leave = smoothPart(t, 0f, .62f);
                float enter = smoothPart(t, .18f, .94f);
                if (old != null) {
                    old.setTranslationX(-direction * outgoingTravel * movement);
                    old.setScaleX(1f - .025f * movement);
                    old.setScaleY(1f - .025f * movement);
                    old.setAlpha(1f - leave);
                    preview.setAlpha(enter);
                    preview.setTranslationX(direction * incomingTravel * (1f - movement));
                }
                bodyFrame(t);
            });
            motion.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewTransition != motion) return;
                    clearPreviewTransition();
                    sectionChanging = false;
                    if (!gestureMode) drag.attachToRecyclerView(preview);
                    // Coalesce rapid taps; never snap a partially animated page to full opacity.
                    if (sectionTarget != section && root.isAttachedToWindow()) {
                        startSectionTransition(sectionTarget);
                    }
                }
            });
            motion.start();
        });
    }

    private void selectSection(int target) {
        if (target < 0 || target >= tabs.length) return;
        previewTab = -1;
        if (modeChanging || sectionTarget == target) {
            updateTabs();
            return;
        }
        sectionTarget = target;
        updateTabs();
        if (sectionChanging || section == target) return;
        startSectionTransition(target);
    }

    private void startSectionTransition(int target) {
        int generation = ++sectionGeneration;
        clearPreviewTransition();
        sectionChanging = true;
        drag.attachToRecyclerView(null);
        preview.stopScroll();
        final int direction = target > section ? 1 : -1;
        outgoingPreview = captureOutgoing(preview, previewHost);
        beginBodyMorph();
        section = target;
        posts = section == POSTS;
        selectedGesture = -1;
        renderedGestureSlot = -1;
        loadActive();
        suspendedItemAnimator = preview.getItemAnimator();
        if (suspendedItemAnimator != null) suspendedItemAnimator.endAnimations();
        preview.setItemAnimator(null);
        adapter.notifyDataSetChanged();
        ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(0, 0);
        updateHeader();
        rebuildAdditions();
        additionsScroll.scrollTo(0, 0);
        animateSection(direction, generation);
    }

    private ArrayList<ControlTile> captureTiles() {
        if (additionsScroll.getChildCount() == 0 || additionsScroll.getWidth() == 0 || additionsScroll.getHeight() == 0) return null;
        ArrayList<ControlTile> tiles = new ArrayList<>();
        View root = additionsScroll.getChildAt(0);
        try {
            collectTiles(root, root.getLeft() - additionsScroll.getScrollX(),
                    root.getTop() - additionsScroll.getScrollY(), tiles);
        } catch (OutOfMemoryError | RuntimeException ignored) {
            return null;
        }
        tiles.sort((a, b) -> {
            int row = Float.compare(a.bounds.top, b.bounds.top);
            return row != 0 ? row : Float.compare(a.bounds.left, b.bounds.left);
        });
        return tiles;
    }

    private void collectTiles(View view, int x, int y, ArrayList<ControlTile> result) {
        int w = view.getWidth(), h = view.getHeight();
        if (view.getVisibility() != View.VISIBLE || w <= 0 || h <= 0
                || x >= additionsScroll.getWidth() || x + w <= 0
                || y >= additionsScroll.getHeight() || y + h <= 0) return;
        boolean capsule = view.getBackground() != null && (view instanceof FrameLayout || view instanceof CenteredRow);
        // Flatten layout rows and columns, but keep compound sliders intact.
        if (!capsule && view instanceof ViewGroup && !(view instanceof CenteredRow)) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                collectTiles(child, x + child.getLeft() - group.getScrollX(),
                        y + child.getTop() - group.getScrollY(), result);
            }
            return;
        }
        if ((long) w * h > 2_000_000L) throw new IllegalStateException("Weather control too large");
        Bitmap image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image));
        int surface = image.getPixel(w / 2, Math.min(dp(2), h - 1));
        if (Color.alpha(surface) != 255) surface = color(Theme.key_dialogBackground);
        result.add(new ControlTile(image, new RectF(x, y, x + w, y + h),
                capsule, surface, view.getAlpha()));
    }

    private final class ControlTile {
        final Bitmap image;
        final RectF bounds;
        final boolean capsule;
        final int surface;
        final float alpha;

        ControlTile(Bitmap image, RectF bounds, boolean capsule, int surface, float alpha) {
            this.image = image;
            this.bounds = bounds;
            this.capsule = capsule;
            this.surface = surface;
            this.alpha = alpha;
        }
    }

    private final class ControlMorph {
        final ArrayList<ControlTile> from;
        ArrayList<ControlTile> to;
        final ArrayList<ControlTile[]> pairs = new ArrayList<>();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final PorterDuffXfermode additive = new PorterDuffXfermode(PorterDuff.Mode.ADD);
        final RectF rect = new RectF();
        final Path clip = new Path();
        float progress;

        ControlMorph(ArrayList<ControlTile> from) { this.from = from; }

        void setTarget(ArrayList<ControlTile> target) {
            to = target;
            boolean[] used = new boolean[to.size()];
            // Match nearby visual positions. Section labels never morph into buttons.
            for (ControlTile old : from) {
                int best = -1;
                float score = Float.MAX_VALUE;
                for (int i = 0; i < to.size(); i++) {
                    ControlTile next = to.get(i);
                    if (used[i] || old.capsule != next.capsule) continue;
                    float dy = Math.abs(old.bounds.centerY() - next.bounds.centerY());
                    float dx = Math.abs(old.bounds.centerX() - next.bounds.centerX());
                    float cost = dy + dx * .55f + Math.abs(old.bounds.width() - next.bounds.width()) * .10f;
                    if (dy <= dp(100) && cost < score) { best = i; score = cost; }
                }
                ControlTile next = best < 0 ? null : to.get(best);
                if (best >= 0) used[best] = true;
                pairs.add(new ControlTile[]{old, next});
            }
            for (int i = 0; i < to.size(); i++) {
                if (!used[i]) pairs.add(new ControlTile[]{null, to.get(i)});
            }
        }

        private float ease(float t) {
            t = Math.max(0f, Math.min(1f, t));
            return t * t * (3f - 2f * t);
        }

        private float mix(float a, float b, float t) { return a + (b - a) * t; }

        private void image(Canvas canvas, ControlTile tile, RectF bounds, float opacity) {
            paint.setAlpha(Math.round(255f * tile.alpha * opacity));
            // Keep text/icons at natural size while the capsule changes shape.
            canvas.drawBitmap(tile.image, bounds.centerX() - tile.image.getWidth() / 2f,
                    bounds.centerY() - tile.image.getHeight() / 2f, paint);
        }

        void draw(Canvas canvas) {
            if (to == null || progress <= 0f || progress >= 1f) {
                for (ControlTile tile : progress >= 1f && to != null ? to : from) {
                    image(canvas, tile, tile.bounds, 1f);
                }
                return;
            }
            float t = ease(progress);
            for (ControlTile[] pair : pairs) if (pair[1] == null) drawPair(canvas, pair[0], null, t);
            for (ControlTile[] pair : pairs) if (pair[0] != null && pair[1] != null) drawPair(canvas, pair[0], pair[1], t);
            for (ControlTile[] pair : pairs) if (pair[0] == null) drawPair(canvas, null, pair[1], t);
        }

        private void drawPair(Canvas canvas, ControlTile old, ControlTile next, float t) {
            ControlTile tile = old != null ? old : next;
            float opacity = 1f;
            if (old != null && next != null) {
                rect.set(mix(old.bounds.left, next.bounds.left, t),
                        mix(old.bounds.top, next.bounds.top, t),
                        mix(old.bounds.right, next.bounds.right, t),
                        mix(old.bounds.bottom, next.bounds.bottom, t));
            } else {
                opacity = old != null ? 1f - t : t;
                rect.set(tile.bounds);
                if (tile.capsule) rect.inset(0, tile.bounds.height() * .30f * (1f - opacity));
            }
            int save = canvas.save();
            if (tile.capsule) {
                float radius = Math.min(dp(16), Math.min(rect.width(), rect.height()) / 2f);
                clip.rewind();
                clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
                canvas.clipPath(clip);
                if (old != null && next != null) {
                    paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(old.surface, next.surface, t));
                    paint.setAlpha(Math.round(255f * mix(old.alpha, next.alpha, t)));
                    canvas.drawRoundRect(rect, radius, radius, paint);
                }
            }
            if (old != null && next != null) {
                // Crossfade the artwork over the entire motion, without the near-empty
                // midpoint of a sequential fade. Add premultiplied samples on an
                // isolated layer so the incoming opaque capsule cannot erase the old text.
                int artwork = canvas.saveLayer(rect, null);
                image(canvas, old, rect, 1f - t);
                paint.setXfermode(additive);
                image(canvas, next, rect, t);
                paint.setXfermode(null);
                canvas.restoreToCount(artwork);
            } else {
                image(canvas, tile, rect, opacity);
            }
            canvas.restoreToCount(save);
        }
    }

    private void showResetOptions() {
        if (sectionChanging || modeChanging) return;
        resetMenuOverlay.show(editorHost, reset, provider,
                new String[]{"effects_reset_tab", "effects_reset_all"}, action -> resetMenu(action == 1));
    }

    private void resetMenu(boolean all) {
        if (sectionChanging) return;
        if (all) {
            clearPreferences(false);
            clearPreferences(true);
            clearChatPreferences();
        } else if (chatOverflow()) {
            clearChatPreferences();
        } else {
            clearPreferences(posts);
        }
        selectedGesture = -1;
        loadActive();
        updateHeader();
        adapter.notifyDataSetChanged();
        ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(0, 0);
        rebuildAdditions();
    }

    private void save() {
        ArrayList<String> order = new ArrayList<>();
        Set<String> hidden = new HashSet<>();
        for (Entry e : active) order.add(e.key);
        for (Entry e : currentEntries()) if (!active.contains(e)) hidden.add(e.key);
        currentPrefs().edit().putString(ORDER, android.text.TextUtils.join(",", order)).putStringSet(HIDDEN, hidden).apply();
    }

    private void toggleGestures() {
        if (sectionChanging || modeChanging) return;
        animateBodyMode(() -> {
            gestureMode = !gestureMode;
            selectedGesture = -1;
            drag.attachToRecyclerView(gestureMode ? null : preview);
            updateHeader();
            adapter.notifyItemRangeChanged(0, adapter.getItemCount());
            renderedGestureSlot = -1;
            rebuildAdditions();
            additionsScroll.scrollTo(0, 0);
        });
    }

    @Override public void onBackPressed() {
        if (resetMenuOverlay.isOpen()) { resetMenuOverlay.close(true); return; }
        if (modeChanging) return;
        if (gestureMode && selectedGesture >= 0) {
            selectGestureSlot(-1);
        } else if (gestureMode) toggleGestures();
        else super.onBackPressed();
    }

    private void updateHeader() {
        gestureButton.setVisibility(View.VISIBLE);
        titleMotion.show(heading, gestureMode ? selectedGesture >= 0 ? tr("Выберите пункт", "Choose action") : tr("Жесты", "Gestures") : tr("Добавить пункты", "Add actions"), 17, section);
        float from = headerProgress, to = gestureMode ? 1f : 0f;
        if (from != to) {
            headerAnimator = OriGramPreviewEditor.selectionAnimator(headerAnimator, animator -> {
                headerProgress = from + (to - from) * (Float) animator.getAnimatedValue();
                gestureButton.setColorFilter(ColorUtils.blendARGB(color(Theme.key_dialogTextBlack),
                        color(Theme.key_featuredStickers_addButton), headerProgress));
            });
            headerAnimator.start();
        }
        gestureButton.setContentDescription(gestureMode ? tr("Добавить пункты", "Add actions") : tr("Жесты", "Gestures"));
    }

    private String gestureLabel(int gesture) {
        return gesture == GESTURE_DOUBLE_TAP ? tr("Двойной тап", "Double tap") :
                gesture == GESTURE_LEFT ? tr("Свайп влево", "Swipe left") : tr("Свайп вправо", "Swipe right");
    }

    private String slotLabel(int slot) {
        if (chatOverflow()) return gestureLabel(slot / 2);
        return gestureLabel(slot / 2) + " · " + (slot % 2 == 1 ? tr("свои", "own") : tr("чужие", "others"));
    }

    private String actionLabel(int slot, String action) {
        if (GESTURE_REACTION.equals(action)) return tr("Реакция", "Reaction");
        if (GESTURE_NONE.equals(action)) return tr("Отключено", "Disabled");
        if (GESTURE_NATIVE.equals(action)) {
            if (chatOverflow()) return tr("Обычное поведение", "Native behavior");
            if (slot / 2 == GESTURE_DOUBLE_TAP) return tr("Реакция", "Reaction");
            if (slot / 2 == GESTURE_LEFT) return LocaleController.getString(R.string.Reply);
            return tr("Выход из чата", "Back to chats");
        }
        Entry e = currentEntry(action);
        return e == null ? tr("По умолчанию", "Default") : LocaleController.getString(e.label);
    }

    private String slotAction(int slot) { return chatOverflow() ? chatOverflowGestureAction(slot / 2) : gestureAction(posts, slot % 2 == 1, slot / 2); }

    private int gestureMarkers(String key, boolean own) {
        if (chatOverflow()) {
            if (own) return 0;
            int mask = 0;
            for (int gesture = 0; gesture < 3; gesture++) if (key.equals(chatOverflowGestureAction(gesture))) mask |= 1 << gesture;
            return mask;
        }
        int mask = 0;
        for (int gesture = 0; gesture < 3; gesture++) {
            String action = gestureAction(posts, own, gesture);
            if (key.equals(action) || GESTURE_NATIVE.equals(action) &&
                    (gesture == GESTURE_LEFT && key.equals("reply") ||
                     gesture == GESTURE_DOUBLE_TAP && GESTURE_REACTION.equals(key))) {
                mask |= 1 << gesture;
            }
        }
        return mask;
    }

    // Shared vector artwork for the selector buttons and the three compact side markers.
    private void drawGesture(Canvas canvas, Paint paint, int gesture, float x, float y, float size, int tint) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 24f, size / 24f);
        paint.setColor(tint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();
        if (gesture == GESTURE_DOUBLE_TAP) {
            canvas.drawCircle(8, 7, 3, paint);
            canvas.drawCircle(16, 7, 3, paint);
            path.moveTo(12, 21); path.lineTo(9, 17); path.lineTo(9, 12);
            path.quadTo(9, 10, 11, 10); path.quadTo(13, 10, 13, 12);
            path.lineTo(13, 15); path.lineTo(16, 15); path.quadTo(19, 15, 18, 19);
            path.lineTo(17, 21);
        } else {
            if (gesture == GESTURE_RIGHT) {
                canvas.translate(24, 0);
                canvas.scale(-1, 1);
            }
            path.moveTo(9, 5); path.lineTo(3, 11); path.lineTo(9, 17);
            path.moveTo(3, 11); path.lineTo(21, 11);
            path.moveTo(15, 16); path.lineTo(21, 16);
        }
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private final class GestureMarkers extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int mask;
        private int tint = color(Theme.key_featuredStickers_addButton);
        GestureMarkers(Context context) { super(context); }
        void bind(int value, boolean own) {
            mask = value;
            StringBuilder description = new StringBuilder(own ? tr("Свои: ", "Own: ") : tr("Чужие: ", "Others: "));
            for (int i = 0; i < 3; i++) {
                if ((mask & (1 << i)) != 0) description.append(gestureLabel(i)).append(". ");
            }
            setContentDescription(mask == 0 ? null : description.toString());
            setImportantForAccessibility(mask == 0 ? View.IMPORTANT_FOR_ACCESSIBILITY_NO : View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            invalidate();
        }
        void setTint(int value) { tint = value; invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int count = Integer.bitCount(mask);
            if (count == 0) return;
            float size = Math.min(dp(count == 1 ? 20 : 16), (float) getWidth() / count);
            float gap = Math.min(dp(2), (getWidth() - size * count) / Math.max(1, count - 1));
            float x = (getWidth() - count * size - (count - 1) * gap) / 2f;
            for (int i = 0; i < 3; i++) {
                if ((mask & (1 << i)) == 0) continue;
                drawGesture(canvas, paint, i, x, (getHeight() - size) / 2f, size, tint);
                x += size + gap;
            }
        }
    }

    private boolean reactionInPreview() { return !chatOverflow() && reactionsVisible(posts); }
    private int activeIndex(int position) { return position - (reactionInPreview() && !reactionsBelow(posts) ? 1 : 0); }
    private boolean isReactionPosition(int position) {
        return reactionInPreview() && position == (reactionsBelow(posts) ? active.size() : 0);
    }
    private void moveReaction() {
        if (sectionChanging) return;
        int from = reactionsBelow(posts) ? active.size() : 0;
        prefs(posts).edit().putBoolean(REACTION_BOTTOM, !reactionsBelow(posts)).apply();
        int to = reactionsBelow(posts) ? active.size() : 0;
        adapter.notifyItemMoved(from, to);
        adapter.notifyItemChanged(to);
        preview.smoothScrollToPosition(to);
    }

    /** Direct preview gestures share exactly the same slots as the settings panel. */
    private void cycleQuickGesture(String key, int gesture) {
        if (sectionChanging || modeChanging || selectedGesture >= 0) return;
        if (!(GESTURE_REACTION.equals(key) && !chatOverflow()) && !canAssignCurrent(currentEntry(key))) return;
        SharedPreferences.Editor editor = currentPrefs().edit();
        int bit = 1 << gesture;
        boolean other = (gestureMarkers(key, false) & bit) != 0;
        boolean own = (gestureMarkers(key, true) & bit) != 0;
        if (chatOverflow()) {
            editor.putString(gesturePreference(gesture * 2), other ? GESTURE_NONE : key);
        } else {
            int ownSlot = gestureSlot(true, gesture), otherSlot = gestureSlot(false, gesture);
            // None -> own -> others -> none. If both were set in the detailed editor,
            // collapse to own first. Leave unrelated actions on the opposite slot intact.
            if (own && !other) {
                editor.putString(gesturePreference(ownSlot), GESTURE_NONE);
                editor.putString(gesturePreference(otherSlot), key);
            } else if (other && !own) {
                editor.putString(gesturePreference(otherSlot), GESTURE_NONE);
            } else {
                editor.putString(gesturePreference(ownSlot), key);
                if (other) editor.putString(gesturePreference(otherSlot), GESTURE_NONE);
            }
        }
        editor.apply();
        adapter.notifyItemRangeChanged(0, adapter.getItemCount());
        int scrollY = additionsScroll.getScrollY();
        rebuildAdditions();
        additionsScroll.post(() -> additionsScroll.scrollTo(0, scrollY));
    }

    private void assignGesture(String key) {
        if (sectionChanging || modeChanging || !gestureMode || selectedGesture < 0) return;
        if (!GESTURE_NATIVE.equals(key) && !GESTURE_NONE.equals(key) && !GESTURE_REACTION.equals(key) && !canAssignCurrent(currentEntry(key))) return;
        currentPrefs().edit().putString(gesturePreference(selectedGesture), key).apply();
        selectGestureSlot(-1);
        additionsScroll.smoothScrollTo(0, 0);
    }

    private void addGestureAction(String key, String label, int icon, boolean selected, Runnable click) {
        CenteredRow row = new CenteredRow(getContext());
        CenteredMenuItem item = row.item;
        item.setTextAndIcon(label, icon);
        int tint = selected ? Theme.key_featuredStickers_addButton :
                ("delete".equals(key) || "report".equals(key) ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem);
        item.setColorKeys(tint, selected || tint == Theme.key_text_RedRegular ? tint : Theme.key_actionBarDefaultSubmenuItemIcon);
        row.bindGestures(key, false);
        row.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12),
                color(Theme.key_actionBarDefaultSubmenuBackground), color(Theme.key_listSelector), 0xff000000));
        row.setOnClickListener(v -> click.run());
        item.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.bottomMargin = dp(4);
        additions.addView(row, lp);
    }

    private void selectGestureSlot(int target) {
        if (sectionChanging || modeChanging || selectedGesture == target) return;
        animateBodyMode(() -> {
            selectedGesture = target;
            updateHeader();
            adapter.notifyItemRangeChanged(0, adapter.getItemCount());
            rebuildAdditions();
        });
    }

    private void rebuildGestures() {
        int oldSlot = renderedGestureSlot;
        renderedGestureSlot = selectedGesture;
        final TextView[] names = new TextView[6], values = new TextView[6];
        final GestureMarkers[] glyphs = new GestureMarkers[6];
        LinearLayout columns = new LinearLayout(getContext());
        columns.setOrientation(LinearLayout.HORIZONTAL);
        columns.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        for (int side = 0; side < (chatOverflow() ? 1 : 2); side++) {
            final boolean own = side == 1;
            LinearLayout column = new LinearLayout(getContext());
            column.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams columnParams = new LinearLayout.LayoutParams(0, -2, 1);
            if (own) columnParams.leftMargin = dp(6);
            columns.addView(column, columnParams);
            TextView title = text(own ? tr("Свои", "Own") : tr("Чужие", "Others"), 13,
                    color(Theme.key_windowBackgroundWhiteGrayText));
            title.setGravity(Gravity.CENTER);
            if (!chatOverflow()) column.addView(title, new LinearLayout.LayoutParams(-1, dp(24)));
            for (int gesture = 0; gesture < 3; gesture++) {
                final int slot = gestureSlot(own, gesture);
                boolean selected = selectedGesture == slot;
                int tint = color(selected ? Theme.key_featuredStickers_addButton : Theme.key_dialogTextBlack);
                FrameLayout button = new FrameLayout(getContext());
                button.setPadding(dp(8), 0, dp(8), 0);
                button.setBackground(OriGramPreviewEditor.tabSurface(color(Theme.key_windowBackgroundGray)));
                button.setSelected(selected);
                GestureMarkers icon = new GestureMarkers(getContext());
                icon.bind(1 << gesture, own);
                icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                icon.setTint(tint);
                button.addView(icon, new FrameLayout.LayoutParams(dp(24), -1, Gravity.LEFT | Gravity.CENTER_VERTICAL));
                LinearLayout labels = new LinearLayout(getContext());
                labels.setOrientation(LinearLayout.VERTICAL);
                labels.setGravity(Gravity.CENTER);
                TextView name = text(gestureLabel(gesture), 13, tint);
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                name.setGravity(Gravity.CENTER);
                labels.addView(name, new LinearLayout.LayoutParams(-1, -2));
                TextView value = text(actionLabel(slot, slotAction(slot)), 11,
                        selected ? tint : color(Theme.key_dialogTextGray2));
                value.setSingleLine(true);
                value.setEllipsize(android.text.TextUtils.TruncateAt.END);
                value.setGravity(Gravity.CENTER);
                labels.addView(value, new LinearLayout.LayoutParams(-1, -2));
                FrameLayout.LayoutParams labelParams = new FrameLayout.LayoutParams(-1, -1);
                labelParams.leftMargin = labelParams.rightMargin = dp(22);
                button.addView(labels, labelParams);
                names[slot] = name;
                values[slot] = value;
                glyphs[slot] = icon;
                button.setContentDescription(slotLabel(slot) + ": " + actionLabel(slot, slotAction(slot)));
                LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, dp(42));
                buttonParams.bottomMargin = dp(4);
                column.addView(button, buttonParams);
                button.setOnClickListener(v -> {
                    if (sectionChanging || modeChanging) return;
                    selectGestureSlot(selectedGesture == slot ? -1 : slot);
                });
            }
        }
        additions.addView(columns, new LinearLayout.LayoutParams(-1, -2));
        if (!morphingBody && oldSlot != selectedGesture) {
            final int newSlot = selectedGesture;
            gestureSelectionAnimator = OriGramPreviewEditor.selectionAnimator(gestureSelectionAnimator, animator -> {
                float t = (Float) animator.getAnimatedValue();
                for (int i = 0; i < 6; i++) {
                    if (names[i] == null) continue;
                    float p = (i == oldSlot ? 1f - t : 0f) + (i == newSlot ? t : 0f);
                    int tint = ColorUtils.blendARGB(color(Theme.key_dialogTextBlack), color(Theme.key_featuredStickers_addButton), p);
                    names[i].setTextColor(tint);
                    glyphs[i].setTint(tint);
                    values[i].setTextColor(ColorUtils.blendARGB(color(Theme.key_dialogTextGray2), color(Theme.key_featuredStickers_addButton), p));
                }
            });
            gestureSelectionAnimator.start();
        }
        if (selectedGesture >= 0) {
            int slot = selectedGesture;
            String current = slotAction(slot);
            if (chatOverflow() || slot / 2 == GESTURE_RIGHT) {
                addGestureAction(GESTURE_NATIVE, actionLabel(slot, GESTURE_NATIVE), R.drawable.ic_ab_back,
                        GESTURE_NATIVE.equals(current), () -> assignGesture(GESTURE_NATIVE));
            }
            addGestureAction(GESTURE_NONE, tr("Отключить", "Disable"), R.drawable.msg_delete,
                    GESTURE_NONE.equals(current), () -> assignGesture(GESTURE_NONE));
            if (!chatOverflow() && !reactionsVisible(posts)) {
                addGestureAction(GESTURE_REACTION, tr("Реакция", "Reaction"), R.drawable.smiles_tab_smiles,
                        GESTURE_REACTION.equals(current), () -> assignGesture(GESTURE_REACTION));
            }
            boolean hiddenHeading = false;
            for (Entry entry : currentEntries()) {
                if (active.contains(entry) || !canAssignCurrent(entry)) continue;
                if (!hiddenHeading) {
                    addHiddenHeading();
                    hiddenHeading = true;
                }
                addGestureAction(entry.key, LocaleController.getString(entry.label), entry.icon,
                        entry.key.equals(current), () -> assignGesture(entry.key));
            }
            // Keep the six selectors still; animate only the new action group.
            LinearLayout choices = new LinearLayout(getContext());
            choices.setOrientation(LinearLayout.VERTICAL);
            while (additions.getChildCount() > 1) {
                View child = additions.getChildAt(1);
                additions.removeViewAt(1);
                choices.addView(child);
            }
            additions.addView(choices, new LinearLayout.LayoutParams(-1, -2));
            if (!morphingBody && oldSlot != selectedGesture) {
                choices.setAlpha(0f);
                choices.setTranslationY(dp(8));
                choices.animate().alpha(1f).translationY(0f).setDuration(220)
                        .setInterpolator(CubicBezierInterpolator.DEFAULT).start();
            }
        }
    }

    private void addHiddenHeading() {
        TextView heading = text(tr("Скрытые", "Hidden"), 13, color(Theme.key_dialogTextGray2));
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(12), 0, dp(12), 0);
        additions.addView(heading, new LinearLayout.LayoutParams(-1, dp(28)));
    }

    private void rebuildAdditions() {
        if (gestureSelectionAnimator != null) gestureSelectionAnimator.cancel();
        additions.removeAllViews();
        if (gestureMode) {
            rebuildGestures();
            root.requestLayout();
            return;
        }
        if (!chatOverflow() && !reactionsVisible(posts)) {
            CenteredRow row = new CenteredRow(getContext());
            CenteredMenuItem item = row.item;
            item.setTextAndIcon(tr("Реакция", "Reaction"), R.drawable.smiles_tab_smiles);
            row.bindGestures(GESTURE_REACTION, false);
            TextView plus = text("+", 26, color(Theme.key_windowBackgroundWhiteBlueText));
            plus.setGravity(Gravity.CENTER);
            row.addRight(plus, 28);
            View.OnClickListener restore = v -> {
                if (sectionChanging) return;
                prefs(posts).edit().putBoolean(REACTION_HIDDEN, false).apply();
                adapter.notifyItemInserted(reactionsBelow(posts) ? active.size() : 0);
                rebuildAdditions();
            };
            row.setOnClickListener(restore);
            item.setOnClickListener(restore);
            plus.setOnClickListener(restore);
            additions.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        for (Entry e : currentEntries()) {
            if (active.contains(e)) continue;
            CenteredRow row = new CenteredRow(getContext());
            CenteredMenuItem item = row.item;
            item.setTextAndIcon(LocaleController.getString(e.label), e.icon);
            row.bindGestures(e.key, false);
            TextView plus = text("+", 26, color(Theme.key_windowBackgroundWhiteBlueText));
            plus.setGravity(Gravity.CENTER);
            row.addRight(plus, 28);
            View.OnClickListener add = v -> {
                if (sectionChanging || active.contains(e)) return;
                int position = active.size() + (reactionInPreview() && !reactionsBelow(posts) ? 1 : 0);
                active.add(e);
                save();
                adapter.notifyItemInserted(position);
                if (position > 0) adapter.notifyItemChanged(position - 1);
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

    // Paint the card without a Drawable background: InsetDrawable also supplies
    // layout padding, which previously consumed the marker columns a second time.
    private final class CenteredMenuItem extends LinearLayout {
        private final ImageView iconView;
        private final TextView labelView;

        CenteredMenuItem(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setGravity(Gravity.CENTER);
            iconView = new ImageView(context);
            iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(iconView, new LinearLayout.LayoutParams(dp(24), dp(24)));
            labelView = text("", 15, color(Theme.key_actionBarDefaultSubmenuItem));
            labelView.setSingleLine(true);
            labelView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labelView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = dp(6);
            addView(labelView, lp);
            setColorKeys(Theme.key_actionBarDefaultSubmenuItem, Theme.key_actionBarDefaultSubmenuItemIcon);
        }

        void setTextAndIcon(CharSequence title, int icon) {
            labelView.setText(title);
            iconView.setImageResource(icon);
            iconView.setVisibility(icon == 0 ? GONE : VISIBLE);
            setContentDescription(title);
        }

        void setColorKeys(int textKey, int iconKey) {
            labelView.setTextColor(color(textKey));
            iconView.setColorFilter(color(iconKey));
        }
    }

    /** Symmetric space around the centered icon + title, even when markers animate. */
    private class CenteredRow extends FrameLayout {
        final CenteredMenuItem item;
        final LinearLayout leftSide, rightSide;
        final InlineGesture leftGesture, doubleGesture, rightGesture;

        CenteredRow(Context context) {
            super(context);
            setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            setPadding(dp(6), 0, dp(6), 0);
            item = new CenteredMenuItem(context);
            addView(item, new FrameLayout.LayoutParams(-1, dp(48), Gravity.CENTER));
            leftSide = new LinearLayout(context);
            leftSide.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            rightSide = new LinearLayout(context);
            rightSide.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            addView(leftSide, new FrameLayout.LayoutParams(-2, dp(48), Gravity.LEFT | Gravity.CENTER_VERTICAL));
            addView(rightSide, new FrameLayout.LayoutParams(-2, dp(48), Gravity.RIGHT | Gravity.CENTER_VERTICAL));
            leftGesture = new InlineGesture(context, GESTURE_LEFT);
            doubleGesture = new InlineGesture(context, GESTURE_DOUBLE_TAP);
            rightGesture = new InlineGesture(context, GESTURE_RIGHT);
            leftSide.addView(leftGesture, new LinearLayout.LayoutParams(0, dp(48)));
            addRight(doubleGesture, 0);
            addRight(rightGesture, 0);
        }

        void addRight(View child, int width) {
            rightSide.addView(child, new LinearLayout.LayoutParams(dp(width), dp(48)));
        }

        void bindGestures(String key, boolean animate) {
            int others = gestureMarkers(key, false), own = gestureMarkers(key, true);
            leftGesture.bind(others, own, animate);
            doubleGesture.bind(others, own, animate);
            rightGesture.bind(others, own, animate);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            int side = Math.max(leftSide.getMeasuredWidth(), rightSide.getMeasuredWidth());
            int available = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
            int center = Math.max(0, available - side * 2 - dp(4));
            item.measure(MeasureSpec.makeMeasureSpec(center, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(dp(48), MeasureSpec.EXACTLY));
        }
    }

    private final class PreviewRow extends CenteredRow {
        private final GradientDrawable surface = rounded(color(Theme.key_actionBarDefaultSubmenuBackground), 0);
        PreviewRow(Context context) { super(context); }
        void setCorners(float top, float bottom) {
            surface.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            invalidate();
        }
        @Override protected void dispatchDraw(Canvas canvas) {
            surface.setBounds(0, 0, getWidth(), getHeight());
            surface.draw(canvas);
            super.dispatchDraw(canvas);
        }
    }

    /** A direction-specific, zero-width-when-empty slot. Both ownership variants
     * can coexist; own messages use the accent, other messages use neutral ink. */
    private final class InlineGesture extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int gesture;
        private ValueAnimator animator;
        private float otherProgress, ownProgress;
        private boolean boundOther, boundOwn;
        InlineGesture(Context context, int gesture) {
            super(context);
            this.gesture = gesture;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void bind(int others, int own, boolean animate) {
            boolean nextOther = (others & (1 << gesture)) != 0;
            boolean nextOwn = (own & (1 << gesture)) != 0;
            if (animate && nextOther == boundOther && nextOwn == boundOwn) return;
            boundOther = nextOther;
            boundOwn = nextOwn;
            if (animator != null) animator.cancel();
            float fromOther = otherProgress, fromOwn = ownProgress;
            float toOther = nextOther ? 1f : 0f, toOwn = nextOwn ? 1f : 0f;
            if (!animate || (fromOther == toOther && fromOwn == toOwn)) {
                otherProgress = toOther;
                ownProgress = toOwn;
                updateWidth();
                return;
            }
            animator = OriGramPreviewEditor.selectionAnimator(animator, value -> {
                float t = (Float) value.getAnimatedValue();
                otherProgress = fromOther + (toOther - fromOther) * t;
                ownProgress = fromOwn + (toOwn - fromOwn) * t;
                updateWidth();
            });
            animator.start();
        }
        private void updateWidth() {
            int width = Math.round(dp(17) * (otherProgress + ownProgress));
            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp != null && lp.width != width) {
                lp.width = width;
                setLayoutParams(lp);
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            float size = dp(15), y = (getHeight() - size) / 2f, x = 0;
            if (otherProgress > 0) {
                int tint = color(Theme.key_actionBarDefaultSubmenuItemIcon);
                int save = canvas.save();
                canvas.clipRect(x, 0, x + dp(17) * otherProgress, getHeight());
                drawGesture(canvas, paint, gesture, x + dp(1), y, size,
                        ColorUtils.setAlphaComponent(tint, Math.round(Color.alpha(tint) * otherProgress)));
                canvas.restoreToCount(save);
                x += dp(17) * otherProgress;
            }
            if (ownProgress > 0) {
                int tint = color(Theme.key_featuredStickers_addButton);
                int save = canvas.save();
                canvas.clipRect(x, 0, x + dp(17) * ownProgress, getHeight());
                drawGesture(canvas, paint, gesture, x + dp(1), y, size,
                        ColorUtils.setAlphaComponent(tint, Math.round(Color.alpha(tint) * ownProgress)));
                canvas.restoreToCount(save);
            }
        }
        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            otherProgress = boundOther ? 1f : 0f;
            ownProgress = boundOwn ? 1f : 0f;
            updateWidth();
            super.onDetachedFromWindow();
        }
    }

    /** Dedicated reorder control; reactions use a directional arrow instead. */
    private final class ReorderIcon extends ImageView {
        ReorderIcon(Context context) {
            super(context);
            setFocusable(true);
            setScaleType(ScaleType.CENTER);
            setColorFilter(color(Theme.key_dialogTextGray2));
        }

        void bind(boolean reaction, boolean moveUp) {
            setImageResource(reaction ? (moveUp ? R.drawable.origram_menu_arrow_up : R.drawable.origram_menu_arrow_down)
                    : R.drawable.origram_menu_reorder);
            setContentDescription(reaction
                    ? (moveUp ? tr("Переместить вверх", "Move to top") : tr("Переместить вниз", "Move to bottom"))
                    : tr("Изменить порядок", "Reorder"));
        }
    }

    private final class Holder extends RecyclerView.ViewHolder {
        final CenteredMenuItem item;
        final ReorderIcon grip;
        final ImageView remove;
        final InlineGesture leftGesture, doubleGesture, rightGesture;
        String boundAction;
        ValueAnimator controlsAnimator;
        int boundSection = -1;
        float controlsProgress = 1f;
        Holder(CenteredRow row, CenteredMenuItem item, ReorderIcon grip, ImageView remove, InlineGesture leftGesture, InlineGesture doubleGesture, InlineGesture rightGesture) {
            super(row); this.item = item; this.grip = grip; this.remove = remove;
            this.leftGesture = leftGesture; this.doubleGesture = doubleGesture; this.rightGesture = rightGesture;
        }
    }

    private void animateRowControls(Holder holder, boolean animate, boolean removable) {
        float target = gestureMode ? 0f : 1f;
        if (holder.controlsAnimator != null) holder.controlsAnimator.cancel();
        float from = holder.controlsProgress;
        if (!animate || from == target) {
            applyRowControls(holder, target, removable);
            return;
        }
        holder.controlsAnimator = OriGramPreviewEditor.selectionAnimator(holder.controlsAnimator, value -> {
            float t = (Float) value.getAnimatedValue();
            applyRowControls(holder, from + (target - from) * t, removable);
        });
        holder.controlsAnimator.start();
    }

    private void applyRowControls(Holder holder, float p, boolean removable) {
        holder.controlsProgress = p;
        View[] views = {holder.grip, holder.remove};
        int[] widths = {26, 28};
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            boolean visible = p > 0;
            v.setVisibility(visible ? View.VISIBLE : View.GONE);
            int width = visible ? Math.round(dp(widths[i]) * p) : 0;
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp.width != width) { lp.width = width; v.setLayoutParams(lp); }
            v.setAlpha(p * (i == 1 && !removable ? .35f : 1f));
            v.setScaleX(.75f + .25f * p);
            v.setScaleY(.75f + .25f * p);
        }
    }

    private final class PreviewAdapter extends RecyclerView.Adapter<Holder> {
        @Override public void onViewRecycled(Holder holder) {
            if (holder.controlsAnimator != null) holder.controlsAnimator.cancel();
            holder.boundAction = null;
            super.onViewRecycled(holder);
        }
        @Override public int getItemCount() { return active.size() + (reactionInPreview() ? 1 : 0); }
        @Override public long getItemId(int position) {
            // Different sections must not reuse stable identities for rows with different controls.
            return ((long) section << 32) | (isReactionPosition(position) ? 0xfffffffeL : active.get(activeIndex(position)).key.hashCode() & 0xffffffffL);
        }
        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            PreviewRow row = new PreviewRow(parent.getContext());
            row.setLayoutParams(new RecyclerView.LayoutParams(-1, dp(48)));
            CenteredMenuItem item = row.item;
            ReorderIcon grip = new ReorderIcon(parent.getContext());
            grip.setVisibility(View.GONE);
            // The reorder/position control sits at the outer left edge, before swipe markers.
            row.leftSide.addView(grip, 0, new LinearLayout.LayoutParams(0, dp(48)));
            ImageView remove = new ImageView(parent.getContext());
            remove.setImageResource(R.drawable.origram_menu_close);
            remove.setScaleType(ImageView.ScaleType.CENTER);
            remove.setColorFilter(color(Theme.key_text_RedRegular));
            remove.setContentDescription(tr("Убрать из меню", "Hide action"));
            row.addRight(remove, 28);
            Holder holder = new Holder(row, item, grip, remove, row.leftGesture, row.doubleGesture, row.rightGesture);
            grip.setOnClickListener(v -> {
                int position = holder.getAdapterPosition();
                if (!sectionChanging && !modeChanging && !gestureMode && position != RecyclerView.NO_POSITION && isReactionPosition(position)) moveReaction();
            });
            grip.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() != MotionEvent.ACTION_DOWN || sectionChanging || modeChanging || gestureMode) return false;
                int position = holder.getAdapterPosition();
                if (position == RecyclerView.NO_POSITION || isReactionPosition(position)) return false;
                drag.startDrag(holder);
                return true;
            });
            item.setOnLongClickListener(v -> { int pos = holder.getAdapterPosition(); if (!gestureMode && pos != RecyclerView.NO_POSITION && !isReactionPosition(pos)) drag.startDrag(holder); return true; });
            item.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (gestureMode && selectedGesture >= 0 && pos != RecyclerView.NO_POSITION) {
                    if (isReactionPosition(pos)) assignGesture(GESTURE_REACTION);
                    else if (activeIndex(pos) >= 0 && activeIndex(pos) < active.size()) assignGesture(active.get(activeIndex(pos)).key);
                }
            });
            remove.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (sectionChanging || modeChanging || gestureMode || pos == RecyclerView.NO_POSITION) return;
                if (isReactionPosition(pos)) {
                    prefs(posts).edit().putBoolean(REACTION_HIDDEN, true).apply();
                } else {
                    int index = activeIndex(pos);
                    if (index < 0 || index >= active.size() || active.size() <= 1) return;
                    active.remove(index);
                    save();
                }
                notifyItemRemoved(pos);
                if (pos > 0) notifyItemChanged(pos - 1);
                if (pos < getItemCount()) notifyItemChanged(pos);
                rebuildAdditions();
            });
            return holder;
        }
        @Override public void onBindViewHolder(Holder holder, int position) {
            boolean reaction = isReactionPosition(position);
            int index = activeIndex(position);
            Entry e = reaction ? null : active.get(index);
            holder.item.setTextAndIcon(reaction ? tr("Реакция", "Reaction") : LocaleController.getString(e.label),
                    reaction ? R.drawable.smiles_tab_smiles : e.icon);
            int key = !reaction && (e.key.equals("delete") || e.key.equals("report")) ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem;
            holder.item.setColorKeys(key, key == Theme.key_text_RedRegular ? key : Theme.key_actionBarDefaultSubmenuItemIcon);
            float corner = dp(12);
            float top = reaction || index == 0 ? corner : 0;
            float bottom = reaction || index == active.size() - 1 ? corner : 0;
            ((PreviewRow) holder.itemView).setCorners(top, bottom);
            RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) holder.itemView.getLayoutParams();
            int topMargin = reaction && reactionsBelow(posts) ? dp(6) : 0;
            int bottomMargin = reaction && !reactionsBelow(posts) ? dp(6) : 0;
            if (lp.topMargin != topMargin || lp.bottomMargin != bottomMargin) {
                lp.topMargin = topMargin; lp.bottomMargin = bottomMargin;
                holder.itemView.setLayoutParams(lp);
            }
            holder.grip.bind(reaction, reaction && reactionsBelow(posts));
            boolean sameAction = !sectionChanging && holder.boundSection == section
                    && (reaction ? GESTURE_REACTION : e.key).equals(holder.boundAction) && holder.itemView.isAttachedToWindow();
            animateRowControls(holder, sameAction, reaction || active.size() > 1);
            holder.remove.setEnabled(!gestureMode && (reaction || active.size() > 1));
            holder.item.setAlpha(gestureMode && selectedGesture >= 0 && !reaction && !canAssignCurrent(e) ? .35f : 1f);
            String action = reaction ? GESTURE_REACTION : e.key;
            int others = gestureMarkers(action, false), own = gestureMarkers(action, true);
            boolean animate = sameAction;
            holder.boundAction = action;
            holder.boundSection = section;
            holder.leftGesture.bind(others, own, animate);
            holder.doubleGesture.bind(others, own, animate);
            holder.rightGesture.bind(others, own, animate);
        }
    }
}
