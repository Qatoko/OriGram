package org.telegram.ui.Components;

import android.app.Dialog;
import android.animation.ValueAnimator;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.core.graphics.ColorUtils;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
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
import androidx.recyclerview.widget.GridLayoutManager;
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
    private static final String HORIZONTAL = "horizontal_rows";
    private static final int MAX_HORIZONTAL = 4, GRID_SPANS = 12;
    private static final String REACTION_HIDDEN = "reaction_hidden", REACTION_BOTTOM = "reaction_bottom";
    public static boolean reactionsVisible(boolean posts) { return !prefs(posts).getBoolean(REACTION_HIDDEN, false); }
    public static boolean reactionsBelow(boolean posts) { return prefs(posts).getBoolean(REACTION_BOTTOM, false); }

    // The marker is part of the same saved order, but is not a native message action.
    private static final String REACTION_ROW = "reaction_row";
    private static final Entry REACTION_ENTRY = new Entry(REACTION_ROW, R.string.Reactions, R.drawable.msg_reactions);

    private static int reactionSlot(SharedPreferences config, java.util.List<Entry> actions) {
        String[] order = config.getString(ORDER, "").split(",");
        int marker = java.util.Arrays.asList(order).indexOf(REACTION_ROW);
        if (marker < 0) return config.getBoolean(REACTION_BOTTOM, false) ? actions.size() : 0;
        for (int j = marker + 1; j < order.length; j++)
            for (int i = 0; i < actions.size(); i++)
                if (actions.get(i).key.equals(order[j])) return i;
        return actions.size();
    }

    /** Return the actual available action immediately following the reaction row. */
    public static View reactionInsertBefore(boolean posts, ArrayList<Integer> options,
            org.telegram.ui.ActionBar.ActionBarMenuSubItem[] cells) {
        if (cells == null) return null;
        ArrayList<Entry> actual = new ArrayList<>();
        ArrayList<View> views = new ArrayList<>();
        for (int i = 0; i < Math.min(cells.length, options.size()); i++) {
            Entry action = entry(options.get(i), posts);
            if (action != null && cells[i] != null && cells[i].getVisibility() == View.VISIBLE) {
                actual.add(action);
                views.add(cells[i]);
            }
        }
        int slot = reactionSlot(prefs(posts), actual);
        return slot > 0 && slot < views.size() ? views.get(slot) : null;
    }
    private static final String POST_PREFS = "origram_post_menu";
    public static final int GESTURE_DOUBLE_TAP = 0, GESTURE_LEFT = 1, GESTURE_RIGHT = 2;
    public static final String GESTURE_NATIVE = "native", GESTURE_NONE = "none", GESTURE_REACTION = "reaction";

    private static String gesturePreference(int slot) { return "gesture_" + slot; }

    private static int gestureSlot(boolean own, int gesture) {
        return gesture * 2 + (own ? 1 : 0);
    }

    public static String gestureAction(boolean posts, boolean own, int gesture) {
        String action = prefs(posts).getString(gesturePreference(gestureSlot(own, gesture)), GESTURE_NATIVE);
        return isGestureSideAllowed(action, own) && (GESTURE_NATIVE.equals(action) || GESTURE_NONE.equals(action)
                || GESTURE_REACTION.equals(action) || gestureEntry(action, posts) != null) ? action : GESTURE_NATIVE;
    }

    private static boolean canAssign(Entry e) {
        return e != null && !isMenuOnlyAction(e.key);
    }

    private static boolean isOptionalAction(String key) {
        return "block_peer".equals(key) || "sender_profile".equals(key) || "save_to_saved".equals(key);
    }

    private static boolean isMenuOnlyAction(String key) {
        return isOptionalAction(key) || "schedule_send".equals(key) || "schedule_edit_time".equals(key)
                || "add_contact".equals(key) || "copy_phone".equals(key) || "call_contact".equals(key)
                || "edit_todo".equals(key) || "add_tasks".equals(key)
                || "apply_file".equals(key) || "call_again".equals(key) || "rate_call".equals(key)
                || "stop_location".equals(key);
    }

    private static boolean isDangerousAction(String key) {
        return "delete".equals(key) || "report".equals(key) || "block_peer".equals(key);
    }

    private static boolean explicitlyEnabled(SharedPreferences preferences, String key) {
        if (preferences.getStringSet(HIDDEN, Collections.emptySet()).contains(key)) return false;
        for (String saved : preferences.getString(ORDER, "").split(",")) {
            if (key.equals(saved)) return true;
        }
        return false;
    }

    public static boolean isSaveToSavedEnabled(boolean posts) {
        return explicitlyEnabled(prefs(posts), "save_to_saved");
    }

    public static boolean isSenderProfileEnabled() {
        return explicitlyEnabled(prefs(false), "sender_profile");
    }

    public static boolean isBlockPeerEnabled() {
        return explicitlyEnabled(prefs(false), "block_peer");
    }

    private static boolean isGestureSideAllowed(String action, boolean own) {
        return !isMenuOnlyAction(action) && (!"edit".equals(action) || own) && (!"report".equals(action) || !own);
    }

    private boolean canAssignToSelectedSide(Entry e) {
        return canAssignCurrent(e) && (selectedGesture < 0 || chatOverflow()
                || isGestureSideAllowed(e.key, selectedGesture % 2 == 1));
    }

    // Poll actions were previously assignable only in channel-post contexts.
    // Extending their menu coverage must not activate saved gestures in ordinary chats.
    private static Entry gestureEntry(String key, boolean posts) {
        if (!posts && ("poll_stats".equals(key) || "unvote".equals(key) || "stop_poll".equals(key))) return null;
        return entry(key, posts);
    }

    public static int gestureOption(boolean posts, String action, ArrayList<Integer> available) {
        Entry e = gestureEntry(action, posts);
        if (!canAssign(e)) return -1;
        for (int id : available) {
            for (int option : e.options) if (id == option) return id;
        }
        return -1;
    }

    public static int gestureIcon(boolean posts, String action) {
        if (GESTURE_REACTION.equals(action)) return R.drawable.smiles_tab_smiles;
        Entry e = gestureEntry(action, posts);
        return canAssign(e) ? e.icon : 0;
    }

    private static void clearPreferences(boolean posts) {
        SharedPreferences.Editor editor = prefs(posts).edit().remove(ORDER).remove(HIDDEN).remove(HORIZONTAL).remove(REACTION_HIDDEN).remove(REACTION_BOTTOM);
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
        new Entry("speak", R.string.OriGramSpeakMessage, R.drawable.ori_logic_volume, ChatActivity.OPTION_ORIGRAM_SPEAK),
        new Entry("thread", R.string.ViewThread, R.drawable.msg_viewreplies, ChatActivity.OPTION_VIEW_REPLIES_OR_THREAD),
        new Entry("copy_link", R.string.CopyLink, R.drawable.msg_link, ChatActivity.OPTION_COPY_LINK),
        new Entry("topic", R.string.ViewInTopic, R.drawable.msg_viewintopic, ChatActivity.OPTION_VIEW_IN_TOPIC),
        new Entry("save_gallery", R.string.SaveToGallery, R.drawable.msg_gallery, ChatActivity.OPTION_SAVE_TO_GALLERY, ChatActivity.OPTION_SAVE_TO_GALLERY2),
        new Entry("save_file", R.string.SaveToDownloads, R.drawable.msg_download, ChatActivity.OPTION_SAVE_TO_DOWNLOADS_OR_MUSIC),
        new Entry("share", R.string.ShareFile, R.drawable.msg_shareout, ChatActivity.OPTION_SHARE),
        new Entry("apply_file", R.string.ApplyThemeFile, R.drawable.msg_theme, ChatActivity.OPTION_APPLY_LOCALIZATION_OR_THEME),
        new Entry("gif", R.string.SaveToGIFs, R.drawable.msg_gif, ChatActivity.OPTION_ADD_TO_GIFS),
        new Entry("stickers", R.string.AddToStickers, R.drawable.msg_sticker, ChatActivity.OPTION_ADD_TO_STICKERS_OR_MASKS),
        new Entry("favorite", R.string.AddToFavorites, R.drawable.msg_fave, ChatActivity.OPTION_ADD_STICKER_TO_FAVORITES, ChatActivity.OPTION_DELETE_STICKER_FROM_FAVORITES),
        new Entry("add_contact", R.string.AddContactTitle, R.drawable.msg_addcontact, ChatActivity.OPTION_ADD_CONTACT),
        new Entry("copy_phone", R.string.Copy, R.drawable.msg_copy, ChatActivity.OPTION_COPY_PHONE_NUMBER),
        new Entry("call_contact", R.string.Call, R.drawable.msg_callback, ChatActivity.OPTION_CALL),
        new Entry("call_again", R.string.CallAgain, R.drawable.msg_callback, ChatActivity.OPTION_CALL_AGAIN),
        new Entry("rate_call", R.string.CallMessageReportProblem, R.drawable.msg_fave, ChatActivity.OPTION_RATE_CALL),
        new Entry("stop_location", R.string.StopLiveLocation, R.drawable.msg_cancel, ChatActivity.OPTION_STOP_LIVE_LOCATION),
        new Entry("forward", R.string.Forward, R.drawable.msg_forward, ChatActivity.OPTION_FORWARD),
        new Entry("save_to_saved", R.string.SavedMessages, R.drawable.outline_saved_24, ChatActivity.OPTION_ORIGRAM_SAVE_TO_SAVED),
        new Entry("poll_stats", R.string.PollV2MenuViewStats, R.drawable.msg_stats, ChatActivity.OPTION_VIEW_STATISTICS),
        new Entry("unvote", R.string.Unvote, R.drawable.msg_unvote, ChatActivity.OPTION_UNVOTE),
        new Entry("stop_poll", R.string.StopPoll, R.drawable.msg_pollstop, ChatActivity.OPTION_STOP_POLL_OR_QUIZ),
        new Entry("edit_todo", R.string.EditToDo, R.drawable.msg_edit, ChatActivity.OPTION_EDIT_TODO),
        new Entry("add_tasks", R.string.AddTasks, R.drawable.msg_addbot, ChatActivity.OPTION_ADD_TO_TODO),
        new Entry("pin", R.string.PinMessage, R.drawable.msg_pin, ChatActivity.OPTION_PIN, ChatActivity.OPTION_UNPIN),
        new Entry("translate", R.string.TranslateMessage, R.drawable.msg_translate, ChatActivity.OPTION_TRANSLATE),
        new Entry("edit", R.string.Edit, R.drawable.msg_edit, ChatActivity.OPTION_EDIT),
        new Entry("schedule_send", R.string.MessageScheduleSend, R.drawable.msg_send, ChatActivity.OPTION_SEND_NOW),
        new Entry("schedule_edit_time", R.string.MessageScheduleEditTime, R.drawable.msg_calendar2, ChatActivity.OPTION_EDIT_SCHEDULE_TIME),
        new Entry("report", R.string.ReportChat, R.drawable.msg_report, ChatActivity.OPTION_REPORT_CHAT),
        new Entry("sender_profile", R.string.OpenProfile, R.drawable.msg_user_search, ChatActivity.OPTION_ORIGRAM_SENDER_PROFILE),
        new Entry("block_peer", R.string.BlockContact, R.drawable.msg_block, ChatActivity.OPTION_ORIGRAM_BLOCK_PEER),
        new Entry("delete", R.string.Delete, R.drawable.msg_delete, ChatActivity.OPTION_DELETE)
    };

    private static final Entry[] POST_ENTRIES = createPostEntries();

    private static Entry[] createPostEntries() {
        ArrayList<Entry> entries = new ArrayList<>();
        for (Entry e : ENTRIES) {
            if (!e.key.equals("thread") && !e.key.equals("topic") && (!isOptionalAction(e.key) || "save_to_saved".equals(e.key))
                    && !e.key.equals("call_again") && !e.key.equals("rate_call")) {
                if (e.key.equals("report")) {
                    entries.add(new Entry("fact_check", R.string.AddFactCheck, R.drawable.menu_factcheck, ChatActivity.OPTION_FACT_CHECK));
                }
                entries.add(e);
            }
        }
        return entries.toArray(new Entry[0]);
    }

    private static final String CHAT_PREFS = "origram_chat_overflow_menu";
    private static final int MESSAGES = 0, OVERFLOW_SECTION = 1, TEST_SECTION = 2;
    public static final int OVERFLOW_PRIVATE = 2, OVERFLOW_GROUP = 3, OVERFLOW_CHANNEL = 4;
    private static final int SECTION_COUNT = 3, PASSIVE_SECTION_COUNT = 2;

    // IDs are the ordinary ChatActivity header submenu IDs, not message OPTION_* IDs.
    // The notification swipe-back row has no native ID; its synthetic ID is -1.
    private static final Entry[] CHAT_ENTRIES = {
        new Entry("topics", R.string.TopicViewAsTopics, R.drawable.msg_topics, 59),
        new Entry("mute", R.string.Mute, R.drawable.msg_mute, -1),
        new Entry("direct", R.string.ChannelOpenDirect, R.drawable.msg_markunread, 70),
        new Entry("call", R.string.Call, R.drawable.msg_callback, 32),
        new Entry("video_call", R.string.VideoCall, R.drawable.msg_videocall, 33),
        new Entry("search", R.string.Search, R.drawable.msg_search, 40),
        new Entry("first_message", R.string.OriGramFirstMessage, R.drawable.origram_menu_arrow_up, ChatActivity.ORIGRAM_FIRST_MESSAGE),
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

    private static int overflowType(int type) {
        return type >= OVERFLOW_PRIVATE && type <= OVERFLOW_CHANNEL ? type : OVERFLOW_PRIVATE;
    }

    private static SharedPreferences legacyChatPrefs(int type) {
        type = overflowType(type);
        SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences(
                CHAT_PREFS + "_" + type, Context.MODE_PRIVATE);
        // Keep the previous single profile as the initial configuration of every type.
        if (!p.getBoolean("migrated", false)) {
            SharedPreferences legacy = ApplicationLoader.applicationContext.getSharedPreferences(CHAT_PREFS, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = p.edit();
            if (legacy.contains(ORDER)) editor.putString(ORDER, legacy.getString(ORDER, ""));
            if (legacy.contains(HIDDEN)) editor.putStringSet(HIDDEN, new HashSet<>(legacy.getStringSet(HIDDEN, Collections.emptySet())));
            for (int i = 0; i < 6; i++) {
                String key = gesturePreference(i);
                if (legacy.contains(key)) editor.putString(key, legacy.getString(key, GESTURE_NATIVE));
            }
            editor.putBoolean("migrated", true).apply();
        }
        return p;
    }

    private static Entry[] chatEntries(int type) {
        ArrayList<Entry> result = new ArrayList<>();
        type = overflowType(type);
        for (Entry e : CHAT_ENTRIES) {
            switch (e.key) {
                case "call": case "video_call": case "contact": case "timer":
                case "shortcut": case "bot_settings": case "bot_help":
                    if (type != OVERFLOW_PRIVATE) continue;
                    break;
                case "open_forum": case "close_topic": case "remove_fee": case "charge_fee":
                    if (type != OVERFLOW_GROUP) continue;
                    break;
                case "direct":
                    if (type != OVERFLOW_CHANNEL) continue;
                    break;
                case "boost":
                    if (type == OVERFLOW_PRIVATE) continue;
                    break;
                case "delete":
                    if (type != OVERFLOW_PRIVATE) {
                        result.add(new Entry(e.key, type == OVERFLOW_CHANNEL ? R.string.LeaveChannelMenu : R.string.LeaveMegaMenu,
                                R.drawable.msg_leave, e.options));
                        continue;
                    }
                    break;
            }
            result.add(e);
        }
        return result.toArray(new Entry[0]);
    }

    private static final Entry[] ALL_MESSAGE_ENTRIES = mergeMessageEntries();

    private static Entry[] mergeMessageEntries() {
        ArrayList<Entry> result = new ArrayList<>();
        HashSet<String> keys = new HashSet<>();
        for (Entry e : ENTRIES) if (keys.add(e.key)) result.add(e);
        for (Entry e : POST_ENTRIES) if (keys.add(e.key)) result.add(e);
        return result.toArray(new Entry[0]);
    }

    private static boolean containsKey(Entry[] entries, String key) {
        for (Entry entry : entries) if (entry.key.equals(key)) return true;
        return false;
    }

    private static boolean hasMenuConfig(SharedPreferences p) {
        return p.contains(ORDER) || p.contains(HIDDEN) || p.contains(HORIZONTAL);
    }

    /** Migrate each old profile once. Common actions use the first configured
     * source that represents them; secondary sources retain context-only actions.
     * The old preference files are left untouched. */
    private static synchronized SharedPreferences mergedPrefs(String name, Entry[] all,
            SharedPreferences[] sources, Entry[][] represented, boolean message) {
        SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE);
        if (p.getBoolean("merged_v1", false)) return p;
        SharedPreferences.Editor editor = p.edit();
        ArrayList<String> order = new ArrayList<>();
        HashSet<String> hidden = new HashSet<>();
        ArrayList<String> groups = new ArrayList<>();
        boolean configured = false;
        for (int i = 0; i < sources.length; i++) {
            SharedPreferences source = sources[i];
            if (!hasMenuConfig(source)) continue;
            configured = true;
            for (String key : source.getString(ORDER, "").split(",")) {
                if (containsKey(all, key) && containsKey(represented[i], key) && !order.contains(key)) order.add(key);
            }
            for (Entry e : represented[i]) {
                if (!isOptionalAction(e.key) && containsKey(all, e.key) && !order.contains(e.key)) order.add(e.key);
            }
        }
        for (Entry e : all) {
            if (!isOptionalAction(e.key) && !order.contains(e.key)) order.add(e.key);
            for (int i = 0; i < sources.length; i++) {
                SharedPreferences source = sources[i];
                if (!hasMenuConfig(source) || !containsKey(represented[i], e.key)) continue;
                if (source.getStringSet(HIDDEN, Collections.emptySet()).contains(e.key)) hidden.add(e.key);
                String group = readHorizontal(source).get(e.key);
                if (group != null) groups.add(e.key + ":m" + i + "_" + group);
                break;
            }
        }
        if (configured) {
            editor.putString(ORDER, android.text.TextUtils.join(",", order))
                    .putStringSet(HIDDEN, hidden)
                    .putString(HORIZONTAL, android.text.TextUtils.join(",", groups));
        }
        if (message) {
            for (String key : new String[]{REACTION_HIDDEN, REACTION_BOTTOM}) {
                for (SharedPreferences source : sources) if (source.contains(key)) {
                    editor.putBoolean(key, source.getBoolean(key, false));
                    break;
                }
            }
            for (int i = 0; i < 6; i++) {
                String key = gesturePreference(i);
                for (SharedPreferences source : sources) if (source.contains(key)) {
                    editor.putString(key, source.getString(key, GESTURE_NATIVE));
                    break;
                }
            }
        }
        editor.putBoolean("merged_v1", true).apply();
        return p;
    }

    private static SharedPreferences chatPrefs(int type) {
        SharedPreferences current = ApplicationLoader.applicationContext.getSharedPreferences(CHAT_PREFS + "_merged", Context.MODE_PRIVATE);
        if (current.getBoolean("merged_v1", false)) return current;
        return mergedPrefs(CHAT_PREFS + "_merged", CHAT_ENTRIES,
                new SharedPreferences[]{legacyChatPrefs(OVERFLOW_PRIVATE), legacyChatPrefs(OVERFLOW_GROUP), legacyChatPrefs(OVERFLOW_CHANNEL)},
                new Entry[][]{chatEntries(OVERFLOW_PRIVATE), chatEntries(OVERFLOW_GROUP), chatEntries(OVERFLOW_CHANNEL)}, false);
    }

    private static CharSequence displayLabel(Entry e, boolean overflow) {
        if (!overflow && "save_to_saved".equals(e.key)) return OriGramSettingsStrings.ogText("message_save_to_saved");
        if (!overflow && "apply_file".equals(e.key)) {
            return "ru".equals(OriGramSettingsStrings.language()) ? "Применить тему / язык" : "Apply theme / language";
        }
        if (!overflow && "copy_phone".equals(e.key)) {
            return "ru".equals(OriGramSettingsStrings.language()) ? "Копировать номер" : "Copy phone number";
        }
        if (overflow && "delete".equals(e.key)) {
            return "ru".equals(OriGramSettingsStrings.language()) ? "Удалить / покинуть" : "Delete / leave";
        }
        return LocaleController.getString(e.label);
    }

    public static String chatOverflowKey(int id) {
        for (Entry entry : CHAT_ENTRIES) for (int option : entry.options) if (option == id) return entry.key;
        return null;
    }

    public static String chatOverflowGestureAction(int gesture) {
        return chatOverflowGestureAction(OVERFLOW_PRIVATE, gesture);
    }

    public static String chatOverflowGestureAction(int type, int gesture) {
        // Header overflow menus retain native touch behavior in every dialog type.
        return GESTURE_NATIVE;
    }

    private static void clearChatPreferences(int type) {
        SharedPreferences.Editor editor = chatPrefs(type).edit().remove(ORDER).remove(HIDDEN).remove(HORIZONTAL);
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
        return chatOverflowOrder(OVERFLOW_PRIVATE);
    }

    public static ArrayList<String> chatOverflowOrder(int type) {
        SharedPreferences p = chatPrefs(type);
        if (!p.contains(ORDER) && !p.contains(HIDDEN)) return null;
        ArrayList<String> result = new ArrayList<>();
        // ChatActivity supplies only actions available in the actual dialog.
        for (Entry entry : visible(p, CHAT_ENTRIES)) result.add(entry.key);
        return result;
    }

    private static Entry[] entries(boolean posts) {
        return posts ? POST_ENTRIES : ENTRIES;
    }

    private static SharedPreferences prefs(boolean posts) {
        Context app = ApplicationLoader.applicationContext;
        SharedPreferences current = app.getSharedPreferences(PREFS + "_merged", Context.MODE_PRIVATE);
        if (current.getBoolean("merged_v1", false)) return current;
        return mergedPrefs(PREFS + "_merged", ALL_MESSAGE_ENTRIES,
                new SharedPreferences[]{app.getSharedPreferences(PREFS, Context.MODE_PRIVATE), app.getSharedPreferences(POST_PREFS, Context.MODE_PRIVATE)},
                new Entry[][]{ENTRIES, POST_ENTRIES}, true);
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
        Set<String> added = new HashSet<>();
        for (String key : preferences.getString(ORDER, "").split(",")) {
            for (Entry e : entries) if (e.key.equals(key) && !hidden.contains(e.key) && added.add(e.key)) result.add(e);
        }
        // New ordinary actions remain available; destructive optional additions
        // must be explicitly placed in the active order by the user.
        for (Entry e : entries) if (!isOptionalAction(e.key) && !hidden.contains(e.key) && added.add(e.key)) result.add(e);
        return result;
    }

    /** Older message-menu customizations must not silently change scheduled menus.
     * The user can opt into them by saving the expanded editor's configuration. */
    public static boolean hasScheduledMenuConfig(boolean posts) {
        SharedPreferences p = prefs(posts);
        Set<String> hidden = p.getStringSet(HIDDEN, Collections.emptySet());
        if (hidden.contains("schedule_send") || hidden.contains("schedule_edit_time")) return true;
        for (String key : p.getString(ORDER, "").split(",")) {
            if ("schedule_send".equals(key) || "schedule_edit_time".equals(key)) return true;
        }
        return false;
    }

    /** Reorder aligned native lists without changing the original availability checks or callbacks. */
    public static void apply(ArrayList<Integer> icons, ArrayList<CharSequence> labels, ArrayList<Integer> options) {
        apply(icons, labels, options, false);
    }

    public static void apply(ArrayList<Integer> icons, ArrayList<CharSequence> labels, ArrayList<Integer> options, boolean posts) {
        if (options.size() != icons.size() || options.size() != labels.size() || options.isEmpty()) return;
        SharedPreferences preferences = prefs(posts);
        if (!preferences.contains(ORDER) && !preferences.contains(HIDDEN)) return;
        ArrayList<Entry> order = visible(preferences, ALL_MESSAGE_ENTRIES);
        ArrayList<Integer> slots = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) if (entry(options.get(i), posts) != null) slots.add(i);
        ArrayList<Integer> sorted = new ArrayList<>();
        for (Entry e : order) for (int i : slots) if (e.key.equals(entry(options.get(i), posts).key)) sorted.add(i);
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

    private static java.util.HashMap<String, String> readHorizontal(SharedPreferences preferences) {
        java.util.HashMap<String, String> result = new java.util.HashMap<>();
        for (String token : preferences.getString(HORIZONTAL, "").split(",")) {
            int separator = token.indexOf(':');
            if (separator > 0 && separator < token.length() - 1)
                result.put(token.substring(0, separator), token.substring(separator + 1));
        }
        return result;
    }

    /** Group membership uses persistent action keys, never adapter or option positions. */
    public static java.util.HashMap<String, String> chatHorizontalRows(int type) {
        return readHorizontal(chatPrefs(type));
    }

    public static void applyMessageHorizontalRows(
            org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout popup,
            org.telegram.ui.ActionBar.ActionBarMenuSubItem[] cells,
            ArrayList<Integer> options, boolean posts) {
        java.util.HashMap<String, String> groups = readHorizontal(prefs(posts));
        if (groups.isEmpty() || cells == null) return;
        java.util.HashMap<View, String> members = new java.util.HashMap<>();
        for (int i = 0; i < Math.min(cells.length, options.size()); i++) {
            Entry action = entry(options.get(i), posts);
            if (action != null && cells[i] != null && groups.containsKey(action.key))
                members.put(cells[i], groups.get(action.key));
        }
        popup.applyOriGramHorizontalRows(members);
    }


    // Same preference model for live chats and the native appearance editor.
    private static String localized(String ru, String en) {
        return "ru".equals(OriGramSettingsStrings.language()) ? ru : en;
    }

    public static String headerMenuLabel() { return localized("Меню шапки", "Header menu"); }

    private static String compactGestureLabel(int gesture) {
        return gesture == GESTURE_DOUBLE_TAP ? localized("Двойное нажатие", "Double tap")
                : gesture == GESTURE_LEFT ? localized("Свайп влево", "Swipe left")
                : localized("Свайп вправо", "Swipe right");
    }

    // Display the actual native action, while retaining the native execution path.
    private static String visibleGestureAction(String action, int gesture) {
        if (!GESTURE_NATIVE.equals(action)) return action;
        return gesture == GESTURE_DOUBLE_TAP ? GESTURE_REACTION
                : gesture == GESTURE_LEFT ? "reply" : GESTURE_NATIVE;
    }

    private static String compactActionLabel(String action, int gesture) {
        action = visibleGestureAction(action, gesture);
        if (GESTURE_NATIVE.equals(action)) return localized("Выход из чата", "Back to chats");
        if (GESTURE_NONE.equals(action)) return localized("Отключено", "Disabled");
        if (GESTURE_REACTION.equals(action)) return localized("Реакция", "Reaction");
        for (Entry e : ALL_MESSAGE_ENTRIES) if (e.key.equals(action)) return displayLabel(e, false).toString();
        return compactActionLabel(GESTURE_NATIVE, gesture);
    }

    private static String configuredGesture(boolean own, int gesture) {
        String action = prefs(false).getString(gesturePreference(gestureSlot(own, gesture)), GESTURE_NATIVE);
        if (!isGestureSideAllowed(action, own)) return GESTURE_NATIVE;
        return GESTURE_NATIVE.equals(action) || GESTURE_NONE.equals(action) || GESTURE_REACTION.equals(action)
                || canAssign(gestureEntry(action, false)) || canAssign(gestureEntry(action, true))
                ? action : GESTURE_NATIVE;
    }

    public static OriGramDropdown compactGesture(Context context, Theme.ResourcesProvider provider, int gesture,
            org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay overlay) {
        ArrayList<String> labels = new ArrayList<>(), actions = new ArrayList<>();
        ArrayList<Boolean> sides = new ArrayList<>();
        ArrayList<Integer> icons = new ArrayList<>();
        int ownColumnStart = 0;
        for (boolean own : new boolean[]{false, true}) {
            if (own) ownColumnStart = labels.size();
            ArrayList<String> available = new ArrayList<>();
            if (gesture == GESTURE_RIGHT) available.add(GESTURE_NATIVE);
            Collections.addAll(available, GESTURE_NONE, GESTURE_REACTION);
            for (Entry e : ALL_MESSAGE_ENTRIES) {
                if (isGestureSideAllowed(e.key, own)
                        && (canAssign(gestureEntry(e.key, false)) || canAssign(gestureEntry(e.key, true)))) {
                    available.add(e.key);
                }
            }
            for (String action : available) {
                labels.add(compactActionLabel(action, gesture));
                actions.add(action);
                sides.add(own);
                icons.add(GESTURE_NATIVE.equals(action) ? R.drawable.ic_ab_back
                        : GESTURE_NONE.equals(action) ? R.drawable.msg_cancel
                        : GESTURE_REACTION.equals(action) ? R.drawable.smiles_tab_smiles
                        : Math.max(gestureIcon(false, action), gestureIcon(true, action)));
            }
        }
        OriGramDropdown control = new OriGramDropdown(context, provider, compactGestureLabel(gesture),
                labels.toArray(new String[0]),
                i -> actions.get(i).equals(visibleGestureAction(configuredGesture(sides.get(i), gesture), gesture)),
                i -> {
                    String action = actions.get(i);
                    boolean own = sides.get(i);
                    if (action.equals(visibleGestureAction(configuredGesture(own, gesture), gesture))) return;
                    String key = gesturePreference(gestureSlot(own, gesture));
                    SharedPreferences.Editor editor = prefs(false).edit();
                    if (action.equals(visibleGestureAction(GESTURE_NATIVE, gesture))) editor.remove(key);
                    else editor.putString(key, action);
                    editor.apply();
                },
                true, null);
        control.setStandaloneOverlay(overlay);
        control.setMenuMaxHeightDp(360);
        control.setChoiceColumns(localized("Чужие", "Others"), localized("Свои", "Own"), ownColumnStart);
        int[] resources = new int[icons.size()];
        for (int i = 0; i < resources.length; i++) resources[i] = icons.get(i);
        control.setChoiceIcons(resources);
        control.setLabelIcon(gesture == GESTURE_DOUBLE_TAP ? R.drawable.msg_reactions
                : gesture == GESTURE_LEFT ? R.drawable.msg_arrow_back : R.drawable.msg_arrowright);
        control.setMultipleSummary(count -> {
            String incoming = compactActionLabel(configuredGesture(false, gesture), gesture);
            String outgoing = compactActionLabel(configuredGesture(true, gesture), gesture);
            return incoming.equals(outgoing) ? incoming : incoming + " / " + outgoing;
        });
        return control;
    }

    public static void resetCompactGesture(int gesture) {
        prefs(false).edit().remove(gesturePreference(gestureSlot(false, gesture)))
                .remove(gesturePreference(gestureSlot(true, gesture))).apply();
    }

    public static void resetCompactMenu(boolean overflow) {
        SharedPreferences.Editor editor = (overflow ? chatPrefs(OVERFLOW_PRIVATE) : prefs(false)).edit()
                .remove(ORDER).remove(HIDDEN).remove(HORIZONTAL);
        if (!overflow) editor.remove(REACTION_HIDDEN).remove(REACTION_BOTTOM);
        editor.apply();
    }

    public static OriGramDropdown compactMenu(Context context, Theme.ResourcesProvider provider, boolean overflow,
            org.telegram.ui.ActionBar.SimpleActionBarMenuOverlay overlay) {
        SharedPreferences config = overflow ? chatPrefs(OVERFLOW_PRIVATE) : prefs(false);
        Entry[] entries = overflow ? CHAT_ENTRIES : ALL_MESSAGE_ENTRIES;
        OriGramDropdown control = new OriGramDropdown(context, provider,
                overflow ? localized("Меню шапки", "Header menu") : localized("Контекстное меню", "Context menu"),
                new String[0], i -> false, i -> {}, true, null);
        control.setStandaloneOverlay(overlay);
        control.setLabelIcon(R.drawable.msg_actions);
        control.setMenuMaxHeightDp(420);
        control.setCustomPopup(popup -> {
            // The overlay supplies the outer surface. Keep every opaque
            // control inset from its rounded edge using the shared row spacing.
            final int gap = dp(OriGramSettingsCapsules.ROW_SIDE_DP);
            LinearLayout body = new LinearLayout(context);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(gap, 0, gap, gap);
            body.setClipChildren(true);
            body.setClipToPadding(true);
            CompactMenuAdapter adapter = new CompactMenuAdapter(config, entries, provider, overflow, control::refresh);
            RecyclerView list = new RecyclerView(context) {
                @Override public boolean dispatchTouchEvent(MotionEvent event) {
                    adapter.trackTouch(this, event);
                    return super.dispatchTouchEvent(event);
                }
                @Override protected void onDetachedFromWindow() {
                    adapter.cancelDrag();
                    super.onDetachedFromWindow();
                }
            };
            GridLayoutManager grid = new GridLayoutManager(context, GRID_SPANS);
            grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override public int getSpanSize(int position) { return adapter.spanSize(position); }
            });
            list.setLayoutManager(grid);
            DefaultItemAnimator reorderAnimator = new DefaultItemAnimator();
            reorderAnimator.setSupportsChangeAnimations(false);
            reorderAnimator.setMoveDuration(240);
            list.setItemAnimator(reorderAnimator);
            list.setNestedScrollingEnabled(false);
            list.setVerticalScrollBarEnabled(false);
            list.setOverScrollMode(View.OVER_SCROLL_NEVER);
            list.setClipChildren(true);
            list.setClipToPadding(true);
            list.setVerticalFadingEdgeEnabled(true);
            list.setFadingEdgeLength(dp(OriGramSettingsCapsules.CONTROL_SIDE_PADDING_DP));
            list.setAdapter(adapter);
            adapter.attach(list);
            body.addView(list, new LinearLayout.LayoutParams(-1, dp(350)));
            popup.addView(body, new LinearLayout.LayoutParams(Math.max(dp(180), control.getWidth() - dp(10)), -2));
        }, () -> (visible(config, entries).size() + (!overflow && reactionsVisible(false) ? 1 : 0))
                + " / " + (entries.length + (overflow ? 0 : 1)));
        return control;
    }

    /** Active rows keep their saved order. Hidden actions can be enabled in
     * the same overlay. Group membership remains consecutive and bounded. */
    private static final class CompactMenuAdapter extends RecyclerView.Adapter<CompactMenuHolder> {
        private final SharedPreferences config;
        private final Theme.ResourcesProvider provider;
        private final boolean overflow;
        private final Runnable changed;
        private final ArrayList<Entry> rows = new ArrayList<>();
        private final java.util.HashMap<String, String> groups;
        private int activeCount;
        private ItemTouchHelper drag;
        private RecyclerView.ViewHolder lifted;
        private String source;
        private Drop candidate, released;
        private float touchX, touchY, startX, startY;
        private boolean cancelled, ended;
        private int dragGeneration;

        private static final class Drop {
            final String key;
            final boolean join, before;
            Drop(String key, boolean join, boolean before) {
                this.key = key;
                this.join = join;
                this.before = before;
            }
        }

        CompactMenuAdapter(SharedPreferences config, Entry[] entries, Theme.ResourcesProvider provider,
                           boolean overflow, Runnable changed) {
            this.config = config;
            this.provider = provider;
            this.overflow = overflow;
            this.changed = changed;
            rows.addAll(visible(config, entries));
            activeCount = rows.size();
            groups = readHorizontal(config);
            if (!overflow && reactionsVisible(false)) {
                rows.add(reactionSlot(config, rows), REACTION_ENTRY);
                activeCount++;
            }
            for (Entry e : entries) if (!rows.contains(e)) rows.add(e);
            if (!overflow && !reactionsVisible(false)) rows.add(REACTION_ENTRY);
            setHasStableIds(true);
        }

        int spanSize(int position) {
            if (!groupable(position)) return GRID_SPANS;
            return GRID_SPANS / Math.max(1, groupEndAt(position) - groupStartAt(position) + 1);
        }

        void trackTouch(RecyclerView list, MotionEvent event) {
            touchX = event.getX();
            touchY = event.getY();
            if (lifted == null) return;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN
                    || event.getPointerCount() != 1) {
                cancelled = ended = true;
                candidate = released = null;
                invalidateTargets(list);
            } else if (!cancelled && action == MotionEvent.ACTION_MOVE) {
                updateCandidate(list);
            } else if (!cancelled && action == MotionEvent.ACTION_UP) {
                ended = true;
                released = findDrop(list);
                candidate = null;
                invalidateTargets(list);
            }
        }

        void cancelDrag() {
            cancelled = ended = true;
            candidate = released = null;
            dragGeneration++;
            if (lifted != null) lifted.itemView.setAlpha(1f);
            lifted = null;
            source = null;
        }

        private int positionOf(String key) {
            if (key == null) return -1;
            for (int i = 0; i < activeCount; i++) if (key.equals(rows.get(i).key)) return i;
            return -1;
        }

        private Drop findDrop(RecyclerView list) {
            int from = positionOf(source);
            if (from < 0 || Math.hypot(touchX - startX, touchY - startY) < dp(14)) return null;
            for (int i = 0; i < list.getChildCount(); i++) {
                View child = list.getChildAt(i);
                int to = list.getChildAdapterPosition(child);
                if (to < 0 || to >= activeCount || child.getWidth() == 0 || child.getHeight() == 0
                        || touchX < child.getLeft() || touchX > child.getRight()
                        || touchY < child.getTop() || touchY > child.getBottom()) continue;
                String target = rows.get(to).key;
                boolean center = groupable(from) && groupable(to)
                        && OriGramReorderFollow.isMergeTarget(child, touchX, touchY);
                if (center) {
                    if (from == to) return null;
                    boolean same = groups.get(source) != null && groups.get(source).equals(groups.get(target));
                    if (!same && groupEndAt(to) - groupStartAt(to) + 1 >= MAX_HORIZONTAL) return null;
                    return new Drop(target, true, touchX < (child.getLeft() + child.getRight()) / 2f);
                }
                if (from == to && groupStartAt(from) == groupEndAt(from)) return null;
                return new Drop(target, false, touchY < (child.getTop() + child.getBottom()) / 2f);
            }
            return null;
        }

        private void invalidateTargets(RecyclerView list) {
            for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).invalidate();
        }

        private void updateCandidate(RecyclerView list) {
            if (lifted == null || cancelled || ended) return;
            Drop next = findDrop(list);
            boolean same = candidate == null ? next == null : next != null
                    && candidate.key.equals(next.key) && candidate.join == next.join && candidate.before == next.before;
            if (same) return;
            candidate = next;
            invalidateTargets(list);
        }

        private void applyDrop(String moved, Drop drop) {
            int from = positionOf(moved), to = positionOf(drop.key);
            if (from < 0 || to < 0) return;
            if (drop.join && (!groupable(from) || !groupable(to) || from == to)) return;
            int oldStart = groupStartAt(from), oldEnd = groupEndAt(from);
            Entry item = rows.remove(from);
            activeCount--;
            groups.remove(moved);
            int index;
            if (from == to) {
                index = drop.before ? oldStart : oldEnd;
            } else {
                to = positionOf(drop.key);
                if (drop.join) {
                    String group = groups.get(drop.key);
                    if (group == null) group = java.util.UUID.randomUUID().toString();
                    groups.put(drop.key, group);
                    groups.put(moved, group);
                    index = drop.before ? to : to + 1;
                } else {
                    index = drop.before ? groupStartAt(to) : groupEndAt(to) + 1;
                }
            }
            rows.add(Math.max(0, Math.min(activeCount, index)), item);
            activeCount++;
            save();
            if (from != index) notifyItemMoved(from, index);
            notifyItemRangeChanged(0, activeCount);
        }

        void attach(RecyclerView list) {
            drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                    ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {
                private final OriGramReorderFollow follow = new OriGramReorderFollow();
                @Override public boolean isLongPressDragEnabled() { return false; }
                @Override public int getMovementFlags(RecyclerView recycler, RecyclerView.ViewHolder holder) {
                    int pos = holder.getAdapterPosition();
                    return pos >= 0 && pos < activeCount ? super.getMovementFlags(recycler, holder) : 0;
                }
                @Override public boolean onMove(RecyclerView recycler, RecyclerView.ViewHolder from, RecyclerView.ViewHolder to) {
                    return false;
                }
                @Override public void onSwiped(RecyclerView.ViewHolder holder, int direction) {}
                @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int state) {
                    super.onSelectedChanged(holder, state);
                    if (state != ItemTouchHelper.ACTION_STATE_DRAG || holder == null) return;
                    int pos = holder.getAdapterPosition();
                    if (pos < 0 || pos >= activeCount) return;
                    lifted = holder;
                    source = rows.get(pos).key;
                    startX = touchX;
                    startY = touchY;
                    candidate = released = null;
                    cancelled = ended = false;
                    dragGeneration++;
                    holder.itemView.setAlpha(.86f);
                }
                @Override public void onChildDraw(Canvas canvas, RecyclerView recycler, RecyclerView.ViewHolder holder,
                        float dx, float dy, int state, boolean active) {
                    super.onChildDraw(canvas, recycler, holder, dx, dy, state, active);
                    follow.draw(recycler, holder, dx, dy, state, active);
                    if (active && lifted == holder) updateCandidate(recycler);
                }
                @Override public void clearView(RecyclerView recycler, RecyclerView.ViewHolder holder) {
                    follow.clear(holder);
                    super.clearView(recycler, holder);
                    holder.itemView.setAlpha(1f);
                    if (lifted != holder) return;
                    final String moved = source;
                    final Drop drop = cancelled ? null : released;
                    final int generation = dragGeneration;
                    candidate = released = null;
                    invalidateTargets(recycler);
                    recycler.post(() -> {
                        if (generation != dragGeneration || lifted != holder) return;
                        lifted = null;
                        source = null;
                        if (!cancelled && drop != null && recycler.isAttachedToWindow()
                                && recycler.isShown()) applyDrop(moved, drop);
                    });
                }
            });
            drag.attachToRecyclerView(list);
        }

        private void save() {
            ArrayList<String> order = new ArrayList<>(), horizontal = new ArrayList<>();
            Set<String> hidden = new HashSet<>();
            for (int i = 0; i < rows.size(); i++) {
                if (i < activeCount) order.add(rows.get(i).key);
                else hidden.add(rows.get(i).key);
            }
            java.util.HashMap<String, String> normalized = new java.util.HashMap<>();
            for (int i = 0; i < activeCount;) {
                String group = groups.get(rows.get(i).key);
                int end = i + 1;
                if (group != null) while (end < activeCount && end - i < MAX_HORIZONTAL
                        && group.equals(groups.get(rows.get(end).key))) end++;
                if (end - i > 1) {
                    String id = "compact_" + i;
                    for (int j = i; j < end; j++) {
                        String key = rows.get(j).key;
                        normalized.put(key, id);
                        horizontal.add(key + ":" + id);
                    }
                }
                i = end;
            }
            groups.clear();
            groups.putAll(normalized);
            SharedPreferences.Editor editor = config.edit().putString(ORDER, android.text.TextUtils.join(",", order))
                    .putStringSet(HIDDEN, hidden).putString(HORIZONTAL, android.text.TextUtils.join(",", horizontal));
            if (!overflow) {
                int slot = order.indexOf(REACTION_ROW);
                editor.putBoolean(REACTION_HIDDEN, slot < 0)
                        .putBoolean(REACTION_BOTTOM, slot > 0);
            }
            editor.apply();
            changed.run();
        }

        private void toggle(int pos) {
            if (lifted != null || pos < 0 || pos >= rows.size() || pos < activeCount && activeCount <= 1) return;
            Entry e = rows.remove(pos);
            if (pos < activeCount) {
                activeCount--;
                groups.remove(e.key);
                rows.add(activeCount, e);
            } else {
                rows.add(activeCount++, e);
            }
            save();
            notifyDataSetChanged();
        }

        private boolean groupable(int pos) {
            if (pos < 0 || pos >= activeCount) return false;
            Entry entry = rows.get(pos);
            return entry != REACTION_ENTRY && !"mute".equals(entry.key);
        }

        private boolean joinedToPrevious(int pos) {
            if (!groupable(pos) || !groupable(pos - 1)) return false;
            String group = groups.get(rows.get(pos).key);
            return group != null && group.equals(groups.get(rows.get(pos - 1).key));
        }

        private int groupStartAt(int pos) {
            while (joinedToPrevious(pos)) pos--;
            return pos;
        }

        private int groupEndAt(int pos) {
            while (joinedToPrevious(pos + 1)) pos++;
            return pos;
        }

        @Override public int getItemCount() { return rows.size(); }
        @Override public long getItemId(int position) { return rows.get(position).key.hashCode(); }

        @Override public CompactMenuHolder onCreateViewHolder(ViewGroup parent, int type) {
            Context context = parent.getContext();
            FrameLayout row = new FrameLayout(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    Drop drop = candidate;
                    if (drop == null || !drop.join || drop.key.equals(source) || !drop.key.equals(getTag())) return;
                    OriGramReorderFollow.drawDropOutline(canvas, paint, this,
                            Theme.getColor(Theme.key_featuredStickers_addButton, provider), dp(2), dp(14));
                }
            };
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            RecyclerView.LayoutParams rowParams = new RecyclerView.LayoutParams(-1, dp(OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP));
            rowParams.bottomMargin = dp(OriGramSettingsCapsules.ROW_SIDE_DP);
            row.setLayoutParams(rowParams);
            OriGramToggleButton action = new OriGramToggleButton(context, provider, "");
            action.setFlatMenuStyle(true);
            row.addView(action, new FrameLayout.LayoutParams(-1, -1));
            ImageView grip = new ImageView(context);
            grip.setImageResource(R.drawable.origram_menu_reorder);
            grip.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            grip.setPadding(dp(6), dp(6), dp(6), dp(6));
            grip.setColorFilter(Theme.getColor(Theme.key_dialogTextGray2, provider));
            grip.setContentDescription(localized("Изменить порядок", "Reorder"));
            row.addView(grip, new FrameLayout.LayoutParams(dp(32), -1, Gravity.LEFT));
            ImageView kind = new ImageView(context);
            kind.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            kind.setPadding(dp(7), dp(7), dp(7), dp(7));
            kind.setColorFilter(Theme.getColor(Theme.key_dialogTextGray2, provider));
            row.addView(kind, new FrameLayout.LayoutParams(dp(32), -1, Gravity.RIGHT));
            CompactMenuHolder holder = new CompactMenuHolder(row, action, grip, kind);
            grip.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() != MotionEvent.ACTION_DOWN || lifted != null || drag == null
                        || holder.getAdapterPosition() < 0 || holder.getAdapterPosition() >= activeCount) return false;
                drag.startDrag(holder);
                return lifted == holder;
            });
            action.setOnClickListener(v -> toggle(holder.getAdapterPosition()));
            View.OnLongClickListener hold = v -> {
                int pos = holder.getAdapterPosition();
                if (pos < 0 || pos >= activeCount || drag == null || lifted != null) return false;
                drag.startDrag(holder);
                return lifted == holder;
            };
            action.setOnLongClickListener(hold);
            row.setOnLongClickListener(hold);
            return holder;
        }

        @Override public void onBindViewHolder(CompactMenuHolder holder, int position) {
            Entry e = rows.get(position);
            boolean enabled = position < activeCount;
            boolean compact = spanSize(position) < GRID_SPANS;
            holder.itemView.setTag(e.key);
            CharSequence label = e == REACTION_ENTRY ? localized("Реакции", "Reactions") : displayLabel(e, overflow);
            holder.action.setText(label);
            holder.action.setLabelIcon(e.icon);
            holder.action.setChecked(enabled);
            holder.action.setTextSize(compact ? 12 : OriGramSettingsCapsules.CONTROL_TITLE_SP);
            int kindIcon = overflow ? 0 : specialMessageIcon(e.key);
            holder.grip.setVisibility(enabled ? View.VISIBLE : View.INVISIBLE);
            holder.kind.setVisibility(kindIcon != 0 ? View.VISIBLE : View.INVISIBLE);
            holder.kind.setImageResource(kindIcon);
            holder.kind.setContentDescription(kindIcon == 0 ? null : specialMessageLabel(e.key));
            holder.grip.getLayoutParams().width = dp(compact ? 22 : 32);
            holder.kind.getLayoutParams().width = dp(compact ? 22 : 32);
            holder.grip.setPadding(dp(compact ? 2 : 6), dp(6), dp(compact ? 2 : 6), dp(6));
            holder.kind.setPadding(dp(compact ? 2 : 7), dp(7), dp(compact ? 2 : 7), dp(7));
            int padding = dp(compact ? 22 : 34);
            holder.action.setPadding(padding, 0, padding, 0);
            RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) holder.itemView.getLayoutParams();
            int height = dp(compact ? 64 : OriGramSettingsCapsules.CONTROL_MIN_HEIGHT_DP);
            if (lp.height != height) {
                lp.height = height;
                holder.itemView.setLayoutParams(lp);
            }
        }
    }

    private static int specialMessageIcon(String key) {
        switch (key) {
            case "save_gallery": return R.drawable.msg_gallery;
            case "save_file": case "share": case "apply_file": return R.drawable.msg_download;
            case "gif": return R.drawable.msg_gif;
            case "stickers": case "favorite": return R.drawable.msg_sticker;
            case "add_contact": case "copy_phone": case "call_contact": return R.drawable.msg_addcontact;
            case "call_again": case "rate_call": return R.drawable.msg_callback;
            case "stop_location": return R.drawable.msg_location;
            case "poll_stats": case "unvote": case "stop_poll": return R.drawable.msg_pollstop;
            case "edit_todo": case "add_tasks": return R.drawable.msg_list;
            case "schedule_send": case "schedule_edit_time": return R.drawable.msg_calendar2;
            case "thread": case "topic": return R.drawable.msg_viewintopic;
            case "fact_check": return R.drawable.menu_factcheck;
            default: return 0;
        }
    }

    private static CharSequence specialMessageLabel(String key) {
        switch (key) {
            case "save_gallery": return localized("Фото, видео и GIF", "Photos, videos and GIFs");
            case "save_file": case "share": return localized("Медиа и файлы", "Media and files");
            case "apply_file": return localized("Файлы тем и языков", "Theme and language files");
            case "gif": return "GIF";
            case "stickers": case "favorite": return localized("Стикеры", "Stickers");
            case "add_contact": case "copy_phone": case "call_contact": return localized("Контакты", "Contacts");
            case "call_again": case "rate_call": return localized("Звонки", "Calls");
            case "stop_location": return localized("Геопозиция в реальном времени", "Live location");
            case "poll_stats": case "unvote": case "stop_poll": return localized("Опросы и викторины", "Polls and quizzes");
            case "edit_todo": case "add_tasks": return localized("Списки задач", "Checklists");
            case "schedule_send": case "schedule_edit_time": return localized("Отложенные сообщения", "Scheduled messages");
            case "thread": case "topic": return localized("Ветки и темы", "Threads and topics");
            case "fact_check": return localized("Посты каналов", "Channel posts");
            default: return "";
        }
    }

    private static final class CompactMenuHolder extends RecyclerView.ViewHolder {
        final OriGramToggleButton action;
        final ImageView grip, kind;
        CompactMenuHolder(View item, OriGramToggleButton action, ImageView grip, ImageView kind) {
            super(item);
            this.action = action;
            this.grip = grip;
            this.kind = kind;
        }
    }

    /** Open inert, theme-aware menu rows against the actual native sample cell. */
    public static org.telegram.ui.ActionBar.ActionBarPopupWindow showMessageSample(
            org.telegram.ui.Cells.ChatMessageCell cell, org.telegram.ui.ActionBar.BaseFragment fragment,
            Theme.ResourcesProvider provider, boolean post) {
        org.telegram.messenger.MessageObject message = cell.getMessageObject();
        if (message == null) return null;
        boolean own = message.isOutOwner() || message.isOut();
        ArrayList<String> keys = new ArrayList<>();
        if (!post) Collections.addAll(keys, "reply", "forward", "save_to_saved", "pin", "delete");
        else Collections.addAll(keys, "copy_link", "forward", "save_to_saved", "pin", "delete");
        if (own) keys.add("edit");
        else if (post) Collections.addAll(keys, "report", "fact_check");
        else keys.add("block_peer");
        switch (message.type) {
            case org.telegram.messenger.MessageObject.TYPE_PHOTO:
            case org.telegram.messenger.MessageObject.TYPE_VIDEO:
                Collections.addAll(keys, "save_gallery", "save_file", "share");
                break;
            case org.telegram.messenger.MessageObject.TYPE_FILE:
            case org.telegram.messenger.MessageObject.TYPE_MUSIC:
                Collections.addAll(keys, "save_file", "share");
                break;
            case org.telegram.messenger.MessageObject.TYPE_GIF: keys.add("gif"); break;
            case org.telegram.messenger.MessageObject.TYPE_STICKER:
            case org.telegram.messenger.MessageObject.TYPE_ANIMATED_STICKER:
                Collections.addAll(keys, "stickers", "favorite"); break;
            case org.telegram.messenger.MessageObject.TYPE_CONTACT:
                Collections.addAll(keys, "add_contact", "copy_phone", "call_contact"); break;
            case org.telegram.messenger.MessageObject.TYPE_POLL:
                Collections.addAll(keys, "poll_stats", "unvote", "stop_poll"); break;
            case org.telegram.messenger.MessageObject.TYPE_TEXT:
            case org.telegram.messenger.MessageObject.TYPE_EMOJIS:
                Collections.addAll(keys, "copy", "translate"); break;
        }
        return openCompactSample(cell, fragment, provider, false, OVERFLOW_PRIVATE, post, own, keys);
    }

    public static org.telegram.ui.ActionBar.ActionBarPopupWindow showHeaderSample(View anchor,
            Theme.ResourcesProvider provider, int type) {
        ArrayList<String> keys = new ArrayList<>();
        if (type == OVERFLOW_CHANNEL) Collections.addAll(keys, "mute", "direct", "search", "boost", "translate", "report", "wallpaper", "clear", "delete");
        else Collections.addAll(keys, "mute", "call", "video_call", "search", "translate", "contact", "timer", "wallpaper", "shortcut", "clear", "delete");
        return openCompactSample(anchor, null, provider, true, type, false, true, keys);
    }

    private static org.telegram.ui.ActionBar.ActionBarPopupWindow openCompactSample(View anchor,
            org.telegram.ui.ActionBar.BaseFragment fragment, Theme.ResourcesProvider provider,
            boolean overflow, int type, boolean post, boolean own, ArrayList<String> keys) {
        if (!anchor.isAttachedToWindow()) return null;
        Context context = anchor.getContext();
        SharedPreferences config = overflow ? chatPrefs(type) : prefs(post);
        ArrayList<Entry> available = new ArrayList<>();
        for (Entry entry : overflow ? chatEntries(type) : entries(post)) {
            if (keys.contains(entry.key) && (!isOptionalAction(entry.key) || explicitlyEnabled(config, entry.key))) available.add(entry);
        }
        ArrayList<Entry> rows = visible(config, available.toArray(new Entry[0]));
        if (rows.isEmpty()) rows.addAll(available);
        boolean reactions = !overflow && reactionsVisible(post);
        boolean below = reactions && reactionsBelow(post);
        org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout content =
                new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(context, R.drawable.popup_fixed_alert4, provider);
        content.setMinimumWidth(dp(200));
        content.setFitItems(true);
        org.telegram.ui.ActionBar.ActionBarPopupWindow[] holder = new org.telegram.ui.ActionBar.ActionBarPopupWindow[1];
        Runnable dismiss = () -> { if (holder[0] != null) holder[0].dismiss(); };
        int reactionSlot = reactions ? reactionSlot(config, rows) : -1;
        int rowIndex = 0;
        java.util.HashMap<String, String> groups = readHorizontal(config);
        java.util.HashMap<View, String> members = new java.util.HashMap<>();
        for (Entry entry : rows) {
            if (rowIndex++ == reactionSlot) content.addView(compactSampleReactions(context, fragment, provider, dismiss), new LinearLayout.LayoutParams(-1, dp(64)));
            org.telegram.ui.ActionBar.ActionBarMenuSubItem item =
                    new org.telegram.ui.ActionBar.ActionBarMenuSubItem(context, false, false, provider);
            item.setTextAndIcon(displayLabel(entry, overflow), entry.icon);
            item.setOriGramMessageMenuIcon();
            boolean danger = isDangerousAction(entry.key);
            item.setColorKeys(danger ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem,
                    danger ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItemIcon);
            item.setOnClickListener(v -> dismiss.run());
            content.addView(item, new LinearLayout.LayoutParams(-1, -2));
            if (groups.containsKey(entry.key)) members.put(item, groups.get(entry.key));
        }
        if (reactionSlot == rows.size()) content.addView(compactSampleReactions(context, fragment, provider, dismiss), new LinearLayout.LayoutParams(-1, dp(64)));
        content.applyOriGramHorizontalRows(members);
        if (rows.isEmpty() && !reactions) return null;
        android.graphics.Rect visible = new android.graphics.Rect();
        anchor.getWindowVisibleDisplayFrame(visible);
        int maxWidth = Math.max(dp(200), visible.width() - dp(16));
        int maxHeight = Math.max(dp(120), visible.height() - dp(24));
        content.measure(View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        int width = Math.min(maxWidth, Math.max(dp(200), content.getMeasuredWidth()));
        int height = Math.min(maxHeight, Math.max(dp(48), content.getMeasuredHeight()));
        int[] at = new int[2];
        anchor.getLocationOnScreen(at);
        int right = anchor.getWidth(), left = 0;
        if (anchor instanceof org.telegram.ui.Cells.ChatMessageCell) {
            org.telegram.ui.Cells.ChatMessageCell cell = (org.telegram.ui.Cells.ChatMessageCell) anchor;
            right = (int) cell.getBackgroundDrawableRight();
            left = (int) cell.getBackgroundDrawableLeft();
        }
        int x = Math.max(visible.left, Math.min(visible.right - width, at[0] + (overflow || own ? right - width : left)));
        int y = at[1] + anchor.getHeight();
        if (y + height > visible.bottom) y = at[1] - height;
        y = Math.max(visible.top, Math.min(visible.bottom - height, y));
        org.telegram.ui.ActionBar.ActionBarPopupWindow popup =
                new org.telegram.ui.ActionBar.ActionBarPopupWindow(content, width, height, true);
        holder[0] = popup;
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setClippingEnabled(true);
        try {
            popup.showAtLocation(anchor, Gravity.TOP | Gravity.LEFT, x, y);
            popup.startAnimation();
            return popup;
        } catch (RuntimeException e) {
            org.telegram.messenger.FileLog.e(e);
            return null;
        }
    }

    private static View compactSampleReactions(Context context, org.telegram.ui.ActionBar.BaseFragment fragment,
            Theme.ResourcesProvider provider, Runnable dismiss) {
        ReactionsContainerLayout reactions = new ReactionsContainerLayout(
                ReactionsContainerLayout.TYPE_DEFAULT, fragment, context,
                org.telegram.messenger.UserConfig.selectedAccount, provider) {
            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_UP) dismiss.run();
                return true;
            }
        };
        reactions.setPadding(dp(4), dp(4), dp(4), dp(10));
        reactions.setMessage(null, null, false);
        reactions.setTransitionProgress(1f);
        return reactions;
    }

    private final Theme.ResourcesProvider provider;
    private final ArrayList<Entry> active = new ArrayList<>();
    private final java.util.HashMap<String, String> horizontal = new java.util.HashMap<>();
    private RecyclerView.ViewHolder groupingDrag;
    private String groupCandidate, pendingGroup;
    private boolean groupReleased, groupCancelled;
    private float dragTouchX, dragTouchY, groupStartX, groupStartY;

    private final LinearLayout root, panel, additions;
    private final ScrollView additionsScroll;
    private int maxBodyHeight = Integer.MAX_VALUE;
    private int sectionViewportFrom, sectionViewportTo;
    private int sectionViewportOverride = -1;
    private boolean closingFromDrag;
    private Runnable settingsDismiss, settingsPrepareDismiss;
    private Runnable oriGramBackCleanup;
    private final RecyclerView preview;
    private final FrameLayout previewHost, additionsHost;
    private OriGramControlMorph.Motion previewMorph, transferMorph;
    private final Paint transferGlyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF transferGlyphFrom = new RectF(), transferGlyphTo = new RectF();
    private float transferProgress;
    private boolean transferToHidden, transferGlyphReady;
    private OriGramControlMorph.Motion bodyMorph;
    private boolean morphingBody;
    private ValueAnimator previewTransition;
    private RecyclerView.ItemAnimator suspendedItemAnimator;
    private final PreviewAdapter adapter;
    private final ItemTouchHelper drag;
    private final ImageView[] tabs = new ImageView[SECTION_COUNT];
    private int navigationInset;
    private final OriGramPreviewEditor.TitleMotion titleMotion = new OriGramPreviewEditor.TitleMotion();
    private ValueAnimator tabAnimator, headerAnimator, gestureSelectionAnimator;
    private float tabProgress, headerProgress;
    private int renderedGestureSlot = -1;
    private int section = MESSAGES, sectionTarget = MESSAGES;
    private int lastConfigSection = MESSAGES;
    private TestChat testChat;
    private org.telegram.ui.ActionBar.ActionBarPopupWindow testPopup;
    private boolean testing() { return section == TEST_SECTION; }
    private boolean sectionChanging, modeChanging;
    private int modeGeneration;
    private int sectionGeneration;
    private androidx.core.view.OneShotPreDrawListener transitionStart, additionsRestore;
    private android.view.ViewTreeObserver.OnPreDrawListener sectionStart;
    private android.view.ViewTreeObserver sectionStartObserver;
    private final android.util.SparseIntArray additionsPositions = new android.util.SparseIntArray();
    private int builtAdditionsPage = -1, restoreAdditionsPage = -1;
    private OriGramPreviewEditor.TabStrip tabSurface;
    private final OriGramPreviewEditor.TitleView heading;
    private final FrameLayout editorHost;
    private final OriGramPreviewEditor.ResetMenu resetMenuOverlay = new OriGramPreviewEditor.ResetMenu();
    private final ImageView gestureButton;
    private boolean gestureMode;
    private int selectedGesture = -1;
    private boolean posts;
    private boolean chatOverflow() { return section == OVERFLOW_SECTION; }
    private Entry[] currentEntries() { return chatOverflow() ? CHAT_ENTRIES : ALL_MESSAGE_ENTRIES; }
    private SharedPreferences currentPrefs() { return chatOverflow() ? chatPrefs(OVERFLOW_PRIVATE) : prefs(false); }

    private String sectionTitle(int index) {
        if (index == TEST_SECTION) return tr("Предпросмотр", "Preview");
        return index == OVERFLOW_SECTION ? tr("Три точки", "More menu") : tr("Сообщения", "Messages");
    }
    private final boolean russian = "ru".equals(OriGramSettingsStrings.language());

    private int color(int key) { return Theme.getColor(key, provider); }
    private static int dp(float value) { return AndroidUtilities.dp(value); }
    private String tr(String ru, String en) { return russian ? ru : en; }
    public static String title() {
        return "ru".equals(OriGramSettingsStrings.language()) ? "Меню и жесты" : "Menus and gestures";
    }

    /** Bitmap-backed, non-actionable carousel for the personalization screen. */
    public static final class PassivePreview extends View {
        private static final int CARD_LOGICAL_WIDTH = 220, ROW_HEIGHT = 37, REACTION_HEIGHT = 38;
        private int viewportHeightPx;
        private static final int DOT_SPACING_DP = 24;
        private static final int DOT_CENTER_OFFSET_DP = 33;
        private final Theme.ResourcesProvider provider;
        private final android.graphics.Bitmap[] cards = new android.graphics.Bitmap[PASSIVE_SECTION_COUNT];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.Rect visibleRect = new android.graphics.Rect();
        private final android.view.accessibility.AccessibilityManager accessibility;
        private java.util.function.BooleanSupplier overviewActive;
        private final android.view.ViewTreeObserver.OnGlobalLayoutListener layoutListener = this::invalidate;
        private final RectF rect = new RectF();
        private final Path cardClip = new Path();
        private final android.graphics.Rect iconBounds = new android.graphics.Rect();
        private final float[] offsets = new float[PASSIVE_SECTION_COUNT];
        private final int[] directions = new int[PASSIVE_SECTION_COUNT];
        private final long[] pauseUntil = new long[PASSIVE_SECTION_COUNT];
        private final int slop;
        private final java.util.function.IntConsumer open;
        private java.util.function.IntConsumer sectionChanged;
        private final android.view.ViewTreeObserver.OnScrollChangedListener scrollListener = this::invalidate;
        private int selected, palette;
        private int rasterWidth;
        private float slide, downX, downY, dragStartSlide;
        private final OriGramGestureFollow carouselFollow = new OriGramGestureFollow(0f, .5f, value -> {
            slide = value;
            invalidate();
        });
        private boolean dragging, vertical, touching, heldByList, interruptedSettle, ignoreTouchSequence;
        private long lastFrame;
        private float scrollVelocity;
        private ValueAnimator settle;
        private android.view.ViewTreeObserver observer;

        public PassivePreview(Context context, Theme.ResourcesProvider provider, java.util.function.IntConsumer open) {
            super(context);
            this.provider = provider;
            this.open = open;
            accessibility = (android.view.accessibility.AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            setClickable(true);
            setFocusable(true);
            java.util.Arrays.fill(directions, 1);
            updateDescription();
        }

        private int color(int key) { return Theme.getColor(key, provider); }
        private int index(int value) { return Math.max(0, Math.min(PASSIVE_SECTION_COUNT - 1, value)); }
        private float boundedSlide(float value) {
            return Math.max(selected == PASSIVE_SECTION_COUNT - 1 ? 0f : -stride(),
                    Math.min(selected == 0 ? 0f : stride(), value));
        }
        private String name(int section) {
            boolean ru = "ru".equals(OriGramSettingsStrings.language());
            return section == OVERFLOW_SECTION ? (ru ? "Три точки" : "More menu")
                    : (ru ? "Сообщения" : "Messages");
        }
        private void updateDescription() { setContentDescription(title() + " · " + name(selected)); }

        public void setOverviewActive(java.util.function.BooleanSupplier active) {
            overviewActive = active;
            lastFrame = 0;
            invalidate();
        }

        public void setSectionChangedListener(java.util.function.IntConsumer listener) {
            sectionChanged = listener;
        }

        public void setSelectedSection(int section) {
            if (section < 0 || section >= PASSIVE_SECTION_COUNT) return;
            if (selected == section && slide == 0f && settle == null && !dragging) return;
            resetCarouselMotion();
            selected = section;
            updateDescription();
            invalidate();
        }

        public void refresh() {
            // Do not recycle a bitmap potentially referenced by a pending RenderNode.
            java.util.Arrays.fill(cards, null);
            java.util.Arrays.fill(offsets, 0f);
            java.util.Arrays.fill(directions, 1);
            java.util.Arrays.fill(pauseUntil, 0L);
            lastFrame = 0;
            scrollVelocity = 0f;
            updateDescription();
            requestLayout();
            invalidate();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            observer = getViewTreeObserver();
            observer.addOnScrollChangedListener(scrollListener);
            observer.addOnGlobalLayoutListener(layoutListener);
            refresh();
        }
        private void resetCarouselMotion() {
            carouselFollow.stop();
            ValueAnimator previous = settle;
            settle = null;
            if (previous != null) previous.cancel();
            if (touching || dragging) ignoreTouchSequence = true;
            if (dragging && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            slide = 0f;
            dragging = vertical = touching = interruptedSettle = false;
            lastFrame = 0;
            scrollVelocity = 0f;
        }

        @Override protected void onDetachedFromWindow() {
            resetCarouselMotion();
            if (observer != null && observer.isAlive()) {
                observer.removeOnScrollChangedListener(scrollListener);
                observer.removeOnGlobalLayoutListener(layoutListener);
            }
            observer = null;
            ignoreTouchSequence = false;
            java.util.Arrays.fill(cards, null);
            lastFrame = 0;
            super.onDetachedFromWindow();
        }
        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            lastFrame = 0;
            if (!focused) resetCarouselMotion();
            invalidate();
        }
        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility);
            if (carouselFollow == null) return;
            lastFrame = 0;
            if (visibility != VISIBLE) resetCarouselMotion();
            else invalidate();
        }
        @Override protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            if (carouselFollow == null) return;
            if (visibility != VISIBLE) resetCarouselMotion();
            else invalidate();
        }
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            float cardWidth = Math.min(dp(236), width * .70f);
            int cap = OriGramPreviewLayout.overviewHeightLimit(this);
            if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED)
                cap = Math.min(cap, Math.max(0, MeasureSpec.getSize(h) - dp(42)));
            // A stable common height avoids moving settings underneath a carousel swipe.
            int natural = 0;
            for (int section = 0; section < PASSIVE_SECTION_COUNT; section++) {
                boolean overflow = section == OVERFLOW_SECTION;
                int logicalHeight = menuBands(section).size() * ROW_HEIGHT
                        + (!overflow && reactionsVisible(false) ? REACTION_HEIGHT + 6 : 0);
                natural = Math.max(natural, (int) Math.ceil(logicalHeight * cardWidth / CARD_LOGICAL_WIDTH));
            }
            int nextHeight = Math.min(cap, natural);
            if (viewportHeightPx != nextHeight) {
                viewportHeightPx = nextHeight;
                lastFrame = 0;
                scrollVelocity = 0f;
            }
            setMeasuredDimension(width, viewportHeightPx + dp(42));
        }

        private void icon(Canvas canvas, int resource, int tint, float x, float y, int size) {
            android.graphics.drawable.Drawable drawable = getContext().getDrawable(resource);
            if (drawable == null) return;
            drawable = drawable.mutate();
            drawable.setTint(tint);
            iconBounds.set(Math.round(x), Math.round(y), Math.round(x) + size, Math.round(y) + size);
            drawable.setBounds(iconBounds);
            drawable.draw(canvas);
        }

        private int targetRasterWidth() {
            // The central card must never magnify a low-resolution thumbnail.
            // Cap only unusually large tablet displays, not ordinary phone densities.
            return Math.max(220, Math.min(1024, (int) Math.ceil(cardWidth())));
        }

        private void trimCardCache() {
            for (int i = 0; i < cards.length; i++) {
                if (i != selected && i != index(selected - 1) && i != index(selected + 1)) {
                    cards[i] = null;
                }
            }
        }

        private ArrayList<ArrayList<Entry>> menuBands(int section) {
            final boolean overflow = section == OVERFLOW_SECTION;
            SharedPreferences p = overflow ? chatPrefs(OVERFLOW_PRIVATE) : prefs(false);
            Entry[] entries = overflow ? CHAT_ENTRIES : ALL_MESSAGE_ENTRIES;
            ArrayList<Entry> rows = visible(p, entries);
            if (rows.isEmpty()) for (Entry entry : entries) if (!isOptionalAction(entry.key)) rows.add(entry);
            java.util.HashMap<String, String> groups = readHorizontal(p);
            ArrayList<ArrayList<Entry>> bands = new ArrayList<>();
            for (int i = 0; i < rows.size();) {
                int end = i + 1;
                String group = groups.get(rows.get(i).key);
                while (group != null && end < rows.size() && group.equals(groups.get(rows.get(end).key))) end++;
                if (end - i > MAX_HORIZONTAL) end = i + 1;
                bands.add(new ArrayList<>(rows.subList(i, end)));
                i = end;
            }
            return bands;
        }

        private android.graphics.Bitmap card(int section) {
            if (cards[section] != null) return cards[section];
            final boolean overflow = section == OVERFLOW_SECTION;
            final boolean post = false;
            ArrayList<ArrayList<Entry>> bands = menuBands(section);
            boolean reaction = !overflow && reactionsVisible(post);
            boolean below = reaction && reactionsBelow(post);
            final int width = CARD_LOGICAL_WIDTH, rowHeight = ROW_HEIGHT, reactionHeight = REACTION_HEIGHT;
            final int body = bands.size() * rowHeight;
            final int height = body + (reaction ? reactionHeight + 6 : 0);
            // Preserve the logical geometry, but rasterize text and drawables
            // at the actual on-screen pixel width instead of stretching 220 px.
            final int pixelWidth = targetRasterWidth();
            final float scale = pixelWidth / (float) width;
            final int pixelHeight = Math.max(1, Math.round(height * scale));
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(pixelWidth, pixelHeight, android.graphics.Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.scale(scale, pixelHeight / (float) Math.max(1, height));
            int background = OriGramSettingsCapsules.controlSurfaceColor(provider);
            int textColor = color(Theme.key_actionBarDefaultSubmenuItem);
            int iconColor = color(Theme.key_actionBarDefaultSubmenuItemIcon);
            float top = reaction && !below ? reactionHeight + 6 : 0;
            paint.setColor(background);
            canvas.drawRoundRect(0, top, width, top + body, 12, 12, paint);
            android.text.TextPaint text = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
            text.setTextSize(13);
            for (ArrayList<Entry> band : bands) {
                float cell = width / (float) band.size();
                for (int j = 0; j < band.size(); j++) {
                    Entry e = band.get(j);
                    boolean danger = isDangerousAction(e.key);
                    int tint = danger ? color(Theme.key_text_RedRegular) : iconColor;
                    float left = j * cell;
                    if (band.size() > 1) {
                        icon(canvas, e.icon, tint, left + (cell - 18) / 2f, top + (rowHeight - 18) / 2f, 18);
                    } else {
                        String label = android.text.TextUtils.ellipsize(displayLabel(e, overflow), text, width - 48, android.text.TextUtils.TruncateAt.END).toString();
                        float start = (width - 18 - 8 - text.measureText(label)) / 2f;
                        icon(canvas, e.icon, tint, start, top + (rowHeight - 18) / 2f, 18);
                        text.setColor(danger ? tint : textColor);
                        canvas.drawText(label, start + 26, top + rowHeight / 2f - (text.ascent() + text.descent()) / 2f, text);
                    }
                }
                top += rowHeight;
            }
            if (reaction) {
                float y = below ? body + 6 : 0;
                paint.setColor(background);
                canvas.drawRoundRect(0, y, width, y + reactionHeight, 19, 19, paint);
                String[] emojis = {"❤️", "👍", "😂", "🎉", "🔥", "🥰"};
                text.setTextSize(19);
                text.setColor(textColor);
                for (int j = 0; j < emojis.length; j++) {
                    float x = (j + .5f) * width / emojis.length;
                    canvas.drawText(emojis[j], x - text.measureText(emojis[j]) / 2, y + reactionHeight / 2f - (text.ascent() + text.descent()) / 2f, text);
                }
            }
            cards[section] = bitmap;
            return bitmap;
        }

        private float cardWidth() { return Math.min(dp(236), getWidth() * .70f); }
        private float stride() { return cardWidth() + dp(9); }
        private float viewportHeight() { return viewportHeightPx; }

        private void drawCard(Canvas canvas, int section, float center, float emphasis) {
            android.graphics.Bitmap bitmap = card(section);
            float width = cardWidth() * (.88f + .12f * emphasis);
            float viewHeight = viewportHeight() * (.92f + .08f * emphasis);
            float y = dp(8) + (viewportHeight() - viewHeight) / 2f;
            float h = bitmap.getHeight() * width / bitmap.getWidth();
            float left = center - width / 2f;
            float max = Math.max(0, h - viewHeight);
            float offset = Math.min(max, offsets[section]);
            canvas.save();
            cardClip.rewind();
            float clipHeight = Math.min(viewHeight, h);
            float clipTop = y + (viewHeight - clipHeight) / 2f;
            float radius = Math.min(dp(12), Math.min(width, clipHeight) / 2f);
            cardClip.addRoundRect(left, clipTop, left + width, clipTop + clipHeight, radius, radius, Path.Direction.CW);
            canvas.clipPath(cardClip);
            float top = y + Math.max(0, (viewHeight - h) / 2f) - offset;
            rect.set(left, top, left + width, top + h);
            paint.setColor(Color.WHITE);
            paint.setAlpha(Math.round(100 + 155 * emphasis));
            canvas.drawBitmap(bitmap, null, rect, paint);
            canvas.restore();
            paint.setAlpha(255);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (getWidth() <= 0) return;
            int currentPalette = java.util.Objects.hash(OriGramSettingsCapsules.controlSurfaceColor(provider),
                    color(Theme.key_actionBarDefaultSubmenuItem), color(Theme.key_actionBarDefaultSubmenuItemIcon),
                    color(Theme.key_text_RedRegular), org.telegram.messenger.OriGramIconPacks.getSelectedPack());
            int currentRasterWidth = targetRasterWidth();
            if (palette != currentPalette || rasterWidth != currentRasterWidth) {
                palette = currentPalette;
                rasterWidth = currentRasterWidth;
                java.util.Arrays.fill(cards, null);
            }
            if (!dragging && settle == null) trimCardCache();
            float center = getWidth() / 2f;
            long now = android.os.SystemClock.uptimeMillis();
            boolean running = OriGramPreviewLayout.overviewMotionAllowed(this, overviewActive, accessibility, visibleRect);
            float max = Math.max(0, card(selected).getHeight() * cardWidth() / card(selected).getWidth() - viewportHeight());
            offsets[selected] = Math.max(0f, Math.min(max, offsets[selected]));
            if (running && !touching && !heldByList && !dragging && settle == null && max > 0 && viewportHeightPx > 0) {
                if (pauseUntil[selected] == 0) pauseUntil[selected] = now + OriGramPreviewLayout.OVERVIEW_EDGE_PAUSE_MS;
                if (now >= pauseUntil[selected] && lastFrame != 0) {
                    // Accelerate gently from rest, cruise, then brake according
                    // to the remaining distance. Short lists naturally use a
                    // lower peak speed rather than abruptly hitting an edge.
                    float dt = Math.min(50L, Math.max(0L, now - Math.max(lastFrame, pauseUntil[selected]))) / 1000f;
                    float speed = dp(18);
                    float acceleration = speed / .85f;
                    float remaining = directions[selected] > 0 ? max - offsets[selected] : offsets[selected];
                    float targetSpeed = Math.min(speed, (float) Math.sqrt(2f * acceleration * remaining));
                    float previousVelocity = scrollVelocity;
                    scrollVelocity += Math.max(-acceleration * dt, Math.min(acceleration * dt, targetSpeed - scrollVelocity));
                    float step = (previousVelocity + scrollVelocity) * .5f * dt;
                    if (remaining <= Math.max(step, .1f)) {
                        offsets[selected] = directions[selected] > 0 ? max : 0f;
                        directions[selected] = -directions[selected];
                        scrollVelocity = 0f;
                        pauseUntil[selected] = now + OriGramPreviewLayout.OVERVIEW_EDGE_PAUSE_MS;
                    } else {
                        offsets[selected] += directions[selected] * step;
                    }
                } else {
                    scrollVelocity = 0f;
                }
                if (now < pauseUntil[selected]) {
                    postInvalidateDelayed(Math.min(OriGramPreviewLayout.OVERVIEW_EDGE_PAUSE_MS, pauseUntil[selected] - now));
                } else {
                    postInvalidateOnAnimation();
                }
                lastFrame = now;
            } else {
                lastFrame = 0;
                scrollVelocity = 0f;
            }
            paint.setTextAlign(Paint.Align.CENTER);
            for (int delta = -selected; delta < PASSIVE_SECTION_COUNT - selected; delta++) {
                float x = center + delta * stride() + slide;
                if (x + cardWidth() / 2f < 0 || x - cardWidth() / 2f > getWidth()) continue;
                float emphasis = 1f - Math.min(1f, Math.abs(x - center) / stride());
                drawCard(canvas, index(selected + delta), x, emphasis);
            }
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextSize(dp(12));
            int captionColor = color(Theme.key_windowBackgroundWhiteGrayText);
            float progress = Math.min(1f, Math.abs(slide) / Math.max(1f, stride()));
            int next = index(selected + (slide < 0f ? 1 : -1));
            // Follow the same gesture (including its cancellation) as the carousel.
            // Keep the text centered, sliding and crossfading through a short distance.
            float direction = slide < 0f ? -1f : 1f;
            float travel = dp(24);
            paint.setColor(ColorUtils.setAlphaComponent(captionColor,
                    Math.round(Color.alpha(captionColor) * (1f - progress))));
            canvas.drawText(name(selected), center + direction * travel * progress, (viewportHeightPx + dp(20)), paint);
            if (progress > 0f) {
                paint.setColor(ColorUtils.setAlphaComponent(captionColor,
                        Math.round(Color.alpha(captionColor) * progress)));
                canvas.drawText(name(next), center - direction * travel * (1f - progress), (viewportHeightPx + dp(20)), paint);
            }
            // Interpolate the active dot from the same slide progress as the cards.
            // Cyclic transitions (last <-> first) crossfade between the endpoints.
            int inactive = ColorUtils.setAlphaComponent(color(Theme.key_windowBackgroundWhiteGrayText), 90);
            int active = color(Theme.key_windowBackgroundWhiteBlueText);
            for (int i = 0; i < PASSIVE_SECTION_COUNT; i++) {
                float x = center + (i - (PASSIVE_SECTION_COUNT - 1) / 2f) * dp(DOT_SPACING_DP);
                float weight = i == selected ? 1f - progress : i == next ? progress : 0f;
                paint.setColor(ColorUtils.blendARGB(inactive, active, weight));
                canvas.drawCircle(x, (viewportHeightPx + dp(DOT_CENTER_OFFSET_DP)), dp(2) + (dp(3) - dp(2)) * weight, paint);
            }
            paint.setAlpha(255);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        private int dotAt(float x, float y) {
            if (y < (viewportHeightPx + dp(25)) || y >= getHeight()) return -1;
            float position = (x - getWidth() / 2f) / dp(DOT_SPACING_DP) + (PASSIVE_SECTION_COUNT - 1) / 2f;
            int dot = Math.round(position);
            return dot >= 0 && dot < PASSIVE_SECTION_COUNT ? dot : -1;
        }

        private void settleToSection(int target) {
            int delta = target - selected;
            settleTo(Integer.signum(delta), target);
        }

        private void settleTo(int delta) {
            int target = index(selected + delta);
            settleTo(target - selected, target);
        }

        private void commitCarouselSection(int target) {
            int previous = selected;
            selected = index(target);
            slide = 0f;
            if (previous != selected && sectionChanged != null) sectionChanged.accept(selected);
            pauseUntil[selected] = android.os.SystemClock.uptimeMillis() + OriGramPreviewLayout.OVERVIEW_EDGE_PAUSE_MS;
            lastFrame = 0;
            scrollVelocity = 0f;
            updateDescription();
            invalidate();
        }

        private void settleTo(int delta, int targetSection) {
            carouselFollow.stop();
            ValueAnimator previous = settle;
            settle = null;
            if (previous != null) previous.cancel();
            if (!OriGramPressMotion.canAnimate(this)) {
                commitCarouselSection(targetSection);
                return;
            }
            ValueAnimator animation = ValueAnimator.ofFloat(slide, -delta * stride());
            settle = animation;
            animation.setDuration(240);
            animation.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            animation.addUpdateListener(a -> { slide = (Float) a.getAnimatedValue(); invalidate(); });
            animation.addListener(new android.animation.AnimatorListenerAdapter() {
                boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator a) { cancelled = true; }
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (settle != animation) return;
                    settle = null;
                    if (!cancelled) {
                        commitCarouselSection(selected + delta);
                        if (selected != targetSection) settleToSection(targetSection);
                    }
                }
            });
            animation.start();
        }

        public void setOverviewHeld(boolean held) {
            if (heldByList == held) return;
            heldByList = held;
            lastFrame = 0;
            scrollVelocity = 0f;
            if (!held) pauseUntil[selected] = android.os.SystemClock.uptimeMillis();
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) ignoreTouchSequence = false;
            else if (ignoreTouchSequence) return true;
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    interruptedSettle = settle != null;
                    if (interruptedSettle) {
                        settle.cancel();
                        // Keep the visible position. Rebase around the nearest page
                        // so another swipe can continue past the old target.
                        float step = stride();
                        if (Math.abs(slide) > step * .5f) {
                            int delta = slide < 0f ? 1 : -1;
                            selected = index(selected + delta);
                            slide += delta * step;
                            updateDescription();
                        }
                    }
                    dragStartSlide = slide;
                    carouselFollow.snap(slide);
                    downX = event.getX(); downY = event.getY();
                    touching = true;
                    dragging = vertical = false;
                    lastFrame = 0;
                    scrollVelocity = 0f;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getX() - downX, dy = event.getY() - downY;
                    if (!dragging && !vertical && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
                        if (Math.abs(dx) > Math.abs(dy)) {
                            dragging = true;
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        } else vertical = true;
                    }
                    if (dragging) {
                        float target = boundedSlide(dragStartSlide + dx);
                        if (OriGramPressMotion.canAnimate(this)) carouselFollow.setTarget(target);
                        else carouselFollow.snap(target);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (dragging) {
                        float raw = boundedSlide(dragStartSlide + event.getX() - downX);
                        float moved = raw - dragStartSlide;
                        float threshold = interruptedSettle && (moved * raw <= 0f || Math.abs(moved) < stride() * .22f) ? .5f : .22f;
                        settleTo(Math.abs(raw) > stride() * threshold ? (raw < 0 ? 1 : -1) : 0);
                    } else if (!vertical && dotAt(downX, downY) >= 0 && dotAt(event.getX(), event.getY()) >= 0) {
                        settleToSection(dotAt(event.getX(), event.getY()));
                    } else if (interruptedSettle) {
                        settleTo(0);
                    } else if (!vertical && event.getEventTime() - event.getDownTime() < android.view.ViewConfiguration.getLongPressTimeout()) {
                        if (event.getY() < (viewportHeightPx + dp(9)) && Math.abs(event.getX() - getWidth() / 2f) > cardWidth() / 2f) {
                            int target = index(selected + (event.getX() > getWidth() / 2f ? 1 : -1));
                            if (target != selected) settleToSection(target);
                        } else performClick();
                    }
                    dragging = vertical = touching = false;
                    pauseUntil[selected] = android.os.SystemClock.uptimeMillis() + OriGramPreviewLayout.OVERVIEW_TOUCH_PAUSE_MS;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    // Ignore the remaining fingers until the next fresh DOWN; otherwise
                    // the final UP could accidentally open the editor.
                    ignoreTouchSequence = true;
                    if (dragging || interruptedSettle) settleTo(0);
                    dragging = vertical = touching = false;
                    pauseUntil[selected] = android.os.SystemClock.uptimeMillis() + OriGramPreviewLayout.OVERVIEW_TOUCH_PAUSE_MS;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    invalidate();
                    return true;
            }
            return true;
        }

        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setScrollable(PASSIVE_SECTION_COUNT > 1);
            if (selected < PASSIVE_SECTION_COUNT - 1) info.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
            if (selected > 0) info.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        }

        @Override public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
            int direction = action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1
                    : action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? -1 : 0;
            if (direction != 0) {
                int target = index(selected + direction);
                if (target == selected) return false;
                resetCarouselMotion();
                commitCarouselSection(target);
                sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SELECTED);
                return true;
            }
            return super.performAccessibilityAction(action, arguments);
        }

        @Override public boolean performClick() {
            super.performClick();
            if (open != null) open.accept(selected);
            return true;
        }
    }

    /** The last requested editor tab, including an in-flight transition. */
    public int getSelectedSection() {
        return sectionTarget == TEST_SECTION ? lastConfigSection : sectionTarget;
    }

    /** Set the carousel's selected section before the editor first becomes visible. */
    public void setInitialSection(int target) {
        if (target < 0 || target >= SECTION_COUNT || section == target) return;
        if (target == TEST_SECTION || testing()) {
            sectionTarget = target;
            switchTestSection(target);
            return;
        }
        section = sectionTarget = lastConfigSection = target;
        posts = false;
        loadActive();
        adapter.notifyDataSetChanged();
        updateTabs();
        updateHeader();
        rebuildAdditions();
    }

    public OriGramMessageMenuEditor(Context context, Theme.ResourcesProvider provider) {
        this(context, provider, false);
    }

    public OriGramMessageMenuEditor(Context context, Theme.ResourcesProvider provider, boolean embedded) {
        super(context, android.R.style.Theme_Material_NoActionBar);
        this.provider = provider;
        if (!embedded) requestWindowFeature(Window.FEATURE_NO_TITLE);
        loadActive();

        root = new OriGramPreviewLayout.Host(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int available = OriGramPreviewLayout.availableHeight(heightSpec, this);
                if (testing()) {
                    super.onMeasure(widthSpec, heightSpec);
                    return;
                }
                int chrome = OriGramPreviewLayout.panelChrome(0);
                int bottomPadding = OriGramPreviewLayout.contentBottom(navigationInset);
                // Keep the editable menu's five-row body cap, but use the same
                // space budget as the other fullscreen preview editors.
                int reserve = OriGramPreviewLayout.fitPreview(available, dp(128), chrome, bottomPadding + dp(48));
                int legacyBody = Math.min(OriGramPreviewLayout.bodyHeight(available, reserve, chrome),
                        dp(288) + Math.max(0, navigationInset));
                int limit = Math.max(0, available - chrome - legacyBody - OriGramPreviewLayout.previewGap());
                int desired = adapter == null ? limit : Math.min(limit, desiredMenuViewportHeight());
                int viewport = sectionViewportOverride < 0 ? desired
                        : Math.max(0, Math.min(limit, sectionViewportOverride));
                // No unused space below a short menu. The lower panel owns the
                // remainder; long menus retain their scrollable viewport limit.
                int fullLimit = OriGramPreviewLayout.fitPreview(available, available, chrome, bottomPadding + dp(48));
                int minimum = OriGramPreviewLayout.adaptiveMinimum(
                        adapter == null ? viewport : desiredMenuViewportHeight(), 96);
                int resizedViewport = resolvePreviewHeight(fullLimit, viewport, minimum);
                if (previewHost != null) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) previewHost.getLayoutParams();
                    int sampleHeight = hasManualPreviewHeight() ? Math.min(resizedViewport, adapter == null
                            ? resizedViewport : desiredMenuViewportHeight()) : 0;
                    float weight = hasManualPreviewHeight() ? 0f : 1f;
                    if (lp.height != sampleHeight || lp.weight != weight) {
                        lp.height = sampleHeight;
                        lp.weight = weight;
                        previewHost.forceLayout();
                    }
                }
                maxBodyHeight = OriGramPreviewLayout.bodyHeight(available, resizedViewport, chrome);
                super.onMeasure(widthSpec, heightSpec);
            }

        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(OriGramPreviewLayout.previewBackdropColor(provider));
        root.setFitsSystemWindows(android.os.Build.VERSION.SDK_INT < 30);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                navigationInset = bars.bottom;
                view.setPadding(bars.left, bars.top, bars.right, 0);
                applyNavigationInsetToContent();
                view.requestLayout();
                return WindowInsets.CONSUMED;
            });
        }

        LinearLayout upper = new LinearLayout(context);
        upper.setOrientation(LinearLayout.VERTICAL);
        upper.setGravity(Gravity.BOTTOM);
        upper.setPadding(dp(4), dp(OriGramPreviewLayout.PREVIEW_TOP_DP), dp(4), dp(OriGramPreviewLayout.PREVIEW_BOTTOM_DP));
        root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 1));

        preview = new RecyclerView(context) {
            private final int quickSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            private final int doubleSlop = ViewConfiguration.get(context).getScaledDoubleTapSlop();
            private String quickKey, lastTapKey;
            private int quickSection, lastTapSection = -1;
            private float quickX, quickY, lastTapX, lastTapY;
            private long lastTapTime;
            private boolean quickHorizontal;
            private PreviewRow quickRow;

            private void finishQuickMotion(boolean animate) {
                PreviewRow row = quickRow;
                quickRow = null;
                if (row != null) row.finishQuickSwipe(animate);
            }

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
                if ((sectionChanging || modeChanging) && event.getActionMasked() != MotionEvent.ACTION_CANCEL) {
                    finishQuickMotion(false);
                    quickKey = lastTapKey = null;
                    if (quickHorizontal && getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                    quickHorizontal = false;
                    return true;
                }
                int type = event.getActionMasked();
                float x = event.getX(), y = event.getY();
                dragTouchX = x;
                dragTouchY = y;
                if (groupingDrag != null) {
                    // Once the hold has lifted a row, ItemTouchHelper owns the rest
                    // of this touch sequence. Never turn its movement into a quick gesture.
                    quickKey = lastTapKey = null;
                    quickHorizontal = false;
                    finishQuickMotion(false);
                    if (type == MotionEvent.ACTION_CANCEL || type == MotionEvent.ACTION_POINTER_DOWN
                            || event.getPointerCount() != 1) {
                        groupCancelled = true;
                        pendingGroup = null;
                        groupReleased = false;
                        clearGroupHint();
                    } else if (!groupCancelled && type == MotionEvent.ACTION_MOVE) {
                        updateGroupCandidate(groupingDrag);
                    } else if (!groupCancelled && type == MotionEvent.ACTION_UP) {
                        pendingGroup = findGroupCandidate(groupingDrag);
                        groupReleased = true;
                        clearGroupHint();
                    }
                    return super.dispatchTouchEvent(event);
                }
                if (type == MotionEvent.ACTION_DOWN) {
                    finishQuickMotion(false);
                    quickHorizontal = false;
                    quickSection = section;
                    quickKey = !chatOverflow() && !sectionChanging && !modeChanging && selectedGesture < 0
                            && getScrollState() == RecyclerView.SCROLL_STATE_IDLE ? actionUnder(event) : null;
                    View row = quickKey == null ? null : findViewWithTag("morph:action:" + quickKey);
                    quickRow = row instanceof PreviewRow ? (PreviewRow) row : null;
                    quickX = x;
                    quickY = y;
                    if (quickKey == null || !quickKey.equals(lastTapKey) || lastTapSection != section) lastTapKey = null;
                } else if (type == MotionEvent.ACTION_CANCEL || type == MotionEvent.ACTION_POINTER_DOWN) {
                    finishQuickMotion(true);
                    quickKey = lastTapKey = null;
                    if (quickHorizontal) {
                        quickHorizontal = false;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    }
                } else if (quickKey != null) {
                    float dx = x - quickX, dy = y - quickY;
                    long elapsed = event.getEventTime() - event.getDownTime();
                    if (quickSection != section || sectionChanging || modeChanging || selectedGesture >= 0) {
                        finishQuickMotion(true);
                        quickKey = lastTapKey = null;
                        if (quickHorizontal) {
                            quickHorizontal = false;
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                            return true;
                        }
                    } else if (type == MotionEvent.ACTION_MOVE && !quickHorizontal) {
                        if (Math.abs(dy) > quickSlop && Math.abs(dy) >= Math.abs(dx)) {
                            // Vertical scrolling takes priority; a slow horizontal
                            // gesture still belongs to the action, not reorder.
                            finishQuickMotion(false);
                            quickKey = lastTapKey = null;
                        } else if (Math.abs(dx) > quickSlop && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                            quickHorizontal = true;
                            lastTapKey = null;
                            cancelQuickNative(event);
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                            if (quickRow != null) quickRow.updateQuickSwipe(dx, dy);
                            return true;
                        }
                    } else if (type == MotionEvent.ACTION_MOVE && quickHorizontal) {
                        if (quickRow != null) quickRow.updateQuickSwipe(dx, dy);
                        return true;
                    } else if (type == MotionEvent.ACTION_UP) {
                        String key = quickKey;
                        quickKey = null;
                        finishQuickMotion(true);
                        if (quickHorizontal) {
                            quickHorizontal = false;
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                            if (Math.abs(dx) >= dp(24) && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                                showQuickGestureChooser(key, dx < 0 ? GESTURE_LEFT : GESTURE_RIGHT);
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
                                showQuickGestureChooser(key, GESTURE_DOUBLE_TAP);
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

        };
        GridLayoutManager grid = new GridLayoutManager(context, GRID_SPANS);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                String key = keyAt(position);
                return key == null ? GRID_SPANS : GRID_SPANS / groupSize(key);
            }
        });
        preview.setLayoutManager(grid);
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
        previewHost = new FrameLayout(context) {
            private final Path previewClip = new Path();
            private final RectF previewBounds = new RectF();

            @Override protected void dispatchDraw(Canvas canvas) {
                if (transferMorph != null) return;
                // Both the live RecyclerView and its morph snapshots must use
                // the same rounded viewport, including while its height changes.
                int save = canvas.save();
                previewBounds.set(0, 0, getWidth(), getHeight());
                previewClip.rewind();
                float radius = Math.min(dp(12), Math.min(getWidth(), getHeight()) / 2f);
                previewClip.addRoundRect(previewBounds, radius, radius, Path.Direction.CW);
                canvas.clipPath(previewClip);
                if (previewMorph == null) {
                    super.dispatchDraw(canvas);
                } else {
                    previewMorph.draw(canvas);
                }
                canvas.restoreToCount(save);
            }
        };
        previewHost.setClipChildren(true);
        previewHost.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        upper.addView(previewHost, previewParams);
        adapter = new PreviewAdapter();
        adapter.setHasStableIds(true);
        preview.setAdapter(adapter);
        drag = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {
            private final OriGramReorderFollow reorderFollow = new OriGramReorderFollow();

            @Override public void onChildDraw(Canvas canvas, RecyclerView recycler, RecyclerView.ViewHolder holder,
                    float dx, float dy, int state, boolean active) {
                super.onChildDraw(canvas, recycler, holder, dx, dy, state, active);
                reorderFollow.draw(recycler, holder, dx, dy, state, active);
            }

            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder, int state) {
                super.onSelectedChanged(holder, state);
                if (state == ItemTouchHelper.ACTION_STATE_DRAG && holder != null) {
                    groupingDrag = holder;
                    groupStartX = dragTouchX;
                    groupStartY = dragTouchY;
                    groupCancelled = false;
                    pendingGroup = null;
                    groupReleased = false;
                    clearGroupHint();
                    ((PreviewRow) holder.itemView).setLifted(true, true);
                }
            }

            @Override public RecyclerView.ViewHolder chooseDropTarget(RecyclerView.ViewHolder selected,
                    java.util.List<RecyclerView.ViewHolder> targets, int x, int y) {
                if (findGroupCandidate(selected) != null) return null;
                return super.chooseDropTarget(selected, targets, x, y);
            }

            @Override public void clearView(RecyclerView recycler, RecyclerView.ViewHolder holder) {
                reorderFollow.clear(holder);
                super.clearView(recycler, holder);
                ((PreviewRow) holder.itemView).setLifted(false, true);
                if (groupingDrag != holder) return;
                String source = keyAt(holder.getAdapterPosition()), target = pendingGroup;
                boolean released = groupReleased;
                boolean movedAbove = dragTouchY < groupStartY;
                boolean detach = released && target == null && groupSize(source) > 1
                        && Math.abs(dragTouchY - groupStartY) > dp(28);
                boolean before = false;
                if (target != null) {
                    for (int i = 0; i < preview.getChildCount(); i++) {
                        View child = preview.getChildAt(i);
                        if (target.equals(keyAt(preview.getChildAdapterPosition(child)))) {
                            before = dragTouchX < (child.getLeft() + child.getRight()) / 2f;
                            break;
                        }
                    }
                }
                final boolean insertBefore = before;
                final int selectedSection = section;
                final int dragGeneration = modeGeneration;
                groupingDrag = null;
                pendingGroup = null;
                groupReleased = false;
                clearGroupHint();
                recycler.post(() -> {
                    if (dragGeneration != modeGeneration || !recycler.isAttachedToWindow()
                            || section != selectedSection || sectionChanging || modeChanging || groupingDrag != null) return;
                    if (released && canGroup(source, target)) groupActions(source, target, insertBefore);
                    else if (detach) ungroupAction(source, movedAbove);
                    else adapter.notifyDataSetChanged();
                });
            }
            @Override public boolean isLongPressDragEnabled() {
                // The explicit body long-click starts drag in every section.
                // Do not also start automatically on the remove or position control.
                return false;
            }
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
                if (groupCancelled || findGroupCandidate(from) != null) return false;
                String source = active.get(fromIndex).key, target = active.get(toIndex).key;
                String oldGroup = horizontal.get(source), newGroup = horizontal.get(target);
                if (oldGroup == null || !oldGroup.equals(newGroup)) {
                    // Inserting vertically before/after a horizontal row moves
                    // outside that row, never through its middle.
                    toIndex = fromIndex < toIndex ? groupEnd(toIndex) : groupStart(toIndex);
                    horizontal.remove(source);
                }
                active.add(toIndex, active.remove(fromIndex));
                int destination = toIndex + (reactionInPreview() && !reactionsBelow(posts) ? 1 : 0);
                adapter.notifyItemMoved(a, destination);
                adapter.notifyItemChanged(a);
                adapter.notifyItemChanged(destination);
                save();
                return true;
            }
            @Override public void onSwiped(RecyclerView.ViewHolder holder, int direction) {}
        });
        drag.attachToRecyclerView(preview);

        panel = new OriGramPreviewEditor.Panel(context, this::dismissPanelFromDrag, () -> closingFromDrag);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setClickable(true);
        panel.setPadding(dp(12), 0, dp(12), 0);
        panel.setBackground(OriGramPreviewLayout.panelSurface(provider));
        root.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        View handle = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                OriGramSheetMotion.drawPanelHandle(canvas, paint, (View) getParent(), getWidth() / 2f, dp(5),
                        color(Theme.key_dialogTextGray2), color(Theme.key_featuredStickers_addButton));
            }
        };
        handle.setContentDescription(LocaleController.getString(R.string.Close));
        handle.setClickable(true);
        handle.setOnClickListener(v -> {});
        panel.addView(handle, new LinearLayout.LayoutParams(-1, dp(12)));

        FrameLayout header = new FrameLayout(context);
        panel.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
        heading = new OriGramPreviewEditor.TitleView(context);
        heading.setText(tr("Добавить пункты", "Add actions"));
        heading.setTextSize(20);
        heading.setTextColor(color(Theme.key_dialogTextBlack));
        heading.setTypeface(AndroidUtilities.bold());
        heading.setGravity(Gravity.CENTER);
        heading.setOnLongClickListener(anchor -> {
            if (!canOpenReset() || testing()) return false;
            showSettingReset(anchor, () -> resetMenu(false));
            return true;
        });
        header.addView(heading, LayoutHelper.createFrame(-1, -1, Gravity.CENTER, 48, 0, 48, 0));
        gestureButton = new ImageView(context);
        gestureButton.setImageResource(R.drawable.msg_settings_old);
        gestureButton.setScaleType(ImageView.ScaleType.CENTER);
        gestureButton.setContentDescription(tr("Жесты", "Gestures"));
        gestureButton.setColorFilter(color(Theme.key_dialogTextBlack));
        gestureButton.setOnClickListener(v -> toggleGestures());
        header.addView(gestureButton, LayoutHelper.createFrame(48, 48, Gravity.RIGHT));

        OriGramPreviewEditor.TabStrip tabStrip = new OriGramPreviewEditor.TabStrip(context,
                () -> OriGramSettingsCapsules.controlSurfaceColor(provider));
        tabStrip.setBackground(OriGramPreviewEditor.tabSurface(OriGramSettingsCapsules.sectionSurfaceColor(provider)));
        tabStrip.setClipToOutline(true);
        tabSurface = tabStrip;
        tabStrip.setTabGestures(this::selectSection);
        tabStrip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setPadding(dp(3), dp(3), dp(3), dp(3));
        int[] tabIcons = {R.drawable.msg_discussion, R.drawable.msg_actions, R.drawable.msg_search};
        for (int i = 0; i < tabs.length; i++) {
            final int target = i;
            ImageView tab = new ImageView(context);
            OriGramInlineLabelIcon.setImage(tab, tabIcons[i]);
            tab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            tab.setContentDescription(sectionTitle(i));
            tab.setFocusable(true);
            tab.setOnClickListener(v -> selectSection(target));
            tabs[i] = tab;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            tabStrip.addView(tab, lp);
        }
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(-1,
                dp(OriGramPreviewEditor.TAB_HEIGHT));
        tabParams.bottomMargin = dp(6);
        panel.addView(tabStrip, tabParams);
        updateTabs();
        updateHeader();

        additionsScroll = new OriGramSheetMotion.AnimatedScrollView(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                if (transferMorph != null) return;
                if (bodyMorph == null) {
                    super.dispatchDraw(canvas);
                    return;
                }
                OriGramControlMorph.drawScroll(canvas, this, bodyMorph);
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
        additionsScroll.setClipToPadding(false);
        OriGramPreviewLayout.setBottomPadding(additionsScroll, OriGramPreviewLayout.contentBottom(navigationInset));
        additionsScroll.setFillViewport(false);
        additions = new LinearLayout(context);
        additions.setOrientation(LinearLayout.VERTICAL);
        additionsScroll.addView(additions, new ScrollView.LayoutParams(-1, -2));
        additionsHost = new FrameLayout(context);
        additionsHost.setClipChildren(true);
        additionsHost.addView(additionsScroll, new FrameLayout.LayoutParams(-1, -2));
        panel.addView(additionsHost, new LinearLayout.LayoutParams(-1, -2));
        ((OriGramPreviewEditor.Panel) panel).setBodyTabGestures(additionsHost, tabSurface,
                () -> section, this::selectSection,
                () -> !closingFromDrag && !sectionChanging && !modeChanging && transferMorph == null
                        && groupingDrag == null && !gestureMode && !resetMenuOverlay.isOpen(),
                view -> view instanceof InlineGesture);
        rebuildAdditions();
        editorHost = new FrameLayout(context) {
            @Override protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                if (transferMorph != null) {
                    int save = canvas.save();
                    canvas.clipRect(root.getPaddingLeft(), root.getPaddingTop(),
                            getWidth() - root.getPaddingRight(), getHeight() - root.getPaddingBottom());
                    transferMorph.draw(canvas);
                    drawTransferGlyph(canvas);
                    canvas.restoreToCount(save);
                }
            }

            @Override public boolean dispatchTouchEvent(MotionEvent event) {
                if (transferMorph != null && event.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                return super.dispatchTouchEvent(event);
            }
        };
        editorHost.addView(root, new FrameLayout.LayoutParams(-1, -1));
        if (!embedded) setContentView(editorHost);
    }

    /** Reuse the full editor surface inside the Activity's predictive Back host.
     * Keep the Dialog implementation as a compatibility fallback for other callers. */
    public View attachToSettings(Runnable prepareDismiss, Runnable dismiss) {
        settingsPrepareDismiss = prepareDismiss;
        settingsDismiss = dismiss;
        if (editorHost.getParent() instanceof ViewGroup)
            ((ViewGroup) editorHost.getParent()).removeView(editorHost);
        root.setFitsSystemWindows(false);
        if (android.os.Build.VERSION.SDK_INT >= 30) root.setOnApplyWindowInsetsListener(null);
        editorHost.setClickable(true);
        return editorHost;
    }

    public View getSettingsView() { return editorHost; }

    public void animateSettingsOpen(int sourceY, OriGramPreviewBackground background,
                                    java.util.function.BooleanSupplier valid, Runnable finish) {
        root.getBackground().setAlpha(0);
        OriGramPreviewTransition.open(editorHost, panel, previewHost, root.getBackground(),
                sourceY, background, valid, finish);
    }

    public void animateSettingsClose(int targetY, OriGramPreviewBackground background, Runnable finish) {
        OriGramPreviewTransition.close(editorHost, panel, previewHost, root.getBackground(),
                targetY, background, finish);
    }

    public void updateSettingsInsets(int left, int top, int right, int bottom) {
        navigationInset = bottom;
        root.setPadding(left, top, right, 0);
        applyNavigationInsetToContent();
        root.requestLayout();
    }

    public OriGramSheetMotion.BackMotion createSettingsBackMotion(OriGramPreviewBackground background) {
        if (closingFromDrag || modeChanging || sectionChanging || gestureMode || resetMenuOverlay.isOpen()
                || testPopup != null && testPopup.isShowing()) return null;
        return OriGramPreviewTransition.beginBack(panel, background, () -> {
            dismissPanelFromDrag();
            return true;
        });
    }

    public void disposeSettingsView() {
        settingsDismiss = null;
        settingsPrepareDismiss = null;
        panel.animate().cancel();
        cleanupEditor();
    }

    @Override public void dismiss() {
        if (settingsDismiss != null) {
            settingsDismiss.run();
            return;
        }
        super.dismiss();
    }

    private int desiredMenuViewportHeight() {
        int height = reactionInPreview() ? dp(48) + dp(6) : 0;
        for (int first = 0; first < active.size();) {
            int last = groupEnd(first);
            height += dp(adapter.needsTwoLines(first, last) ? 64 : 48);
            first = last + 1;
        }
        return height;
    }

    private void setSectionViewportHeight(int height) {
        if (sectionViewportOverride == height) return;
        sectionViewportOverride = height;
        root.requestLayout();
    }

    private void applyNavigationInsetToContent() {
        OriGramPreviewLayout.setBottomPadding(additionsScroll, OriGramPreviewLayout.contentBottom(navigationInset));
        panel.setPadding(dp(12), 0, dp(12), testing() ? OriGramPreviewLayout.contentBottom(navigationInset) : 0);
    }

    private void dismissPanelFromDrag() {
        if (closingFromDrag) return;
        closingFromDrag = true;
        if (settingsPrepareDismiss != null) settingsPrepareDismiss.run();
        if (settingsDismiss != null) {
            settingsDismiss.run();
            return;
        }
        panel.animate().cancel();
        panel.animate().translationY(panel.getHeight())
                .setDuration(OriGramSheetMotion.backCloseDuration(panel, panel.getHeight()))
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .withEndAction(this::dismiss).start();
    }

    private void cleanupEditor() {
        dismissTestPopup();
        if (oriGramBackCleanup != null) {
            oriGramBackCleanup.run();
            oriGramBackCleanup = null;
        }
        resetMenuOverlay.dispose();
        // Cancel a pending drag before detaching its helper, so clearView
        // cannot commit a group operation after this editor is stopped.
        groupingDrag = null;
        pendingGroup = null;
        groupReleased = false;
        clearGroupHint();
        drag.attachToRecyclerView(null);
        modeGeneration++;
        modeChanging = false;
        sectionGeneration++;
        sectionChanging = false;
        sectionTarget = section;
        if (tabAnimator != null) tabAnimator.cancel();
        if (headerAnimator != null) headerAnimator.cancel();
        if (gestureSelectionAnimator != null) gestureSelectionAnimator.cancel();
        titleMotion.cancel(heading);
        clearPreviewTransition();
        rememberAdditionsPosition();
        cancelAdditionsRestore();
        OriGramPreviewEditor.resetPage(preview);
        OriGramPreviewEditor.resetPage(additionsScroll);
        updateTabs();
    }

    @Override protected void onStop() {
        cleanupEditor();
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        if (!testing() && !gestureMode) drag.attachToRecyclerView(preview);
        if (oriGramBackCleanup != null) oriGramBackCleanup.run();
        oriGramBackCleanup = OriGramSheetMotion.registerPredictiveBack(getWindow(), () -> {
            if (closingFromDrag || modeChanging || gestureMode || resetMenuOverlay.isOpen()) return null;
            return OriGramSheetMotion.BackMotion.begin(panel, panel.getHeight(), null, null, () -> {
                dismissPanelFromDrag();
                return true;
            });
        }, this::onBackPressed);
        Window window = getWindow();
        if (window != null) {
            int statusColor = OriGramPreviewLayout.previewBackdropColor(provider);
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
        if (active.isEmpty()) for (Entry entry : currentEntries()) if (!isOptionalAction(entry.key)) active.add(entry);
        horizontal.clear();
        horizontal.putAll(readHorizontal(currentPrefs()));
        normalizeHorizontal();
    }

    private String keyAt(int position) {
        if (position == RecyclerView.NO_POSITION || isReactionPosition(position)) return null;
        int index = activeIndex(position);
        return index >= 0 && index < active.size() ? active.get(index).key : null;
    }

    private int indexOfAction(String key) {
        if (key == null) return -1;
        for (int i = 0; i < active.size(); i++) if (key.equals(active.get(i).key)) return i;
        return -1;
    }

    private int groupSize(String key) {
        String group = horizontal.get(key);
        if (group == null) return 1;
        int count = 0;
        for (Entry entry : active) if (group.equals(horizontal.get(entry.key))) count++;
        return Math.max(1, count);
    }

    private int groupStart(int index) {
        String group = horizontal.get(active.get(index).key);
        while (group != null && index > 0 && group.equals(horizontal.get(active.get(index - 1).key))) index--;
        return index;
    }

    private int groupEnd(int index) {
        String group = horizontal.get(active.get(index).key);
        while (group != null && index + 1 < active.size() && group.equals(horizontal.get(active.get(index + 1).key))) index++;
        return index;
    }

    private void normalizeHorizontal() {
        java.util.HashMap<String, String> valid = new java.util.HashMap<>();
        int start = 0;
        while (start < active.size()) {
            String id = horizontal.get(active.get(start).key);
            int end = start + 1;
            while (id != null && end < active.size() && id.equals(horizontal.get(active.get(end).key))) end++;
            if (id != null && end - start >= 2 && end - start <= MAX_HORIZONTAL) {
                // A disjoint run must not share an identity with an earlier run.
                String runId = valid.containsValue(id) ? java.util.UUID.randomUUID().toString() : id;
                for (int i = start; i < end; i++) valid.put(active.get(i).key, runId);
            }
            start = end;
        }
        horizontal.clear();
        horizontal.putAll(valid);
    }

    private boolean canGroup(String source, String target) {
        if (source == null || target == null || source.equals(target)
                || "mute".equals(source) || "mute".equals(target)
                || indexOfAction(source) < 0 || indexOfAction(target) < 0) return false;
        String old = horizontal.get(source), next = horizontal.get(target);
        return (old == null || !old.equals(next)) && groupSize(target) < MAX_HORIZONTAL;
    }

    private void groupActions(String source, String target, boolean before) {
        if (!canGroup(source, target)) return;
        animateBodyMode(() -> {
            int index = indexOfAction(source);
            Entry moved = active.remove(index);
            horizontal.remove(source);
            normalizeHorizontal();
            int targetIndex = indexOfAction(target);
            String group = horizontal.get(target);
            if (group == null) group = java.util.UUID.randomUUID().toString();
            horizontal.put(target, group);
            active.add(before ? targetIndex : targetIndex + 1, moved);
            horizontal.put(source, group);
            save();
            adapter.notifyDataSetChanged();
        });
    }

    private void ungroupAction(String key, boolean above) {
        int index = indexOfAction(key);
        if (index < 0 || groupSize(key) < 2) return;
        animateBodyMode(() -> {
            int first = groupStart(index), last = groupEnd(index);
            Entry moved = active.remove(index);
            horizontal.remove(key);
            active.add(above ? first : last, moved);
            save();
            adapter.notifyDataSetChanged();
        });
    }

    private String findGroupCandidate(RecyclerView.ViewHolder source) {
        if (groupCancelled || Math.hypot(dragTouchX - groupStartX, dragTouchY - groupStartY) < dp(14)) return null;
        String key = keyAt(source.getAdapterPosition());
        for (int i = 0; i < preview.getChildCount(); i++) {
            View child = preview.getChildAt(i);
            if (child == source.itemView) continue;
            if (!OriGramReorderFollow.isMergeTarget(child, dragTouchX, dragTouchY)) continue;
            String candidate = keyAt(preview.getChildAdapterPosition(child));
            if (canGroup(key, candidate)) return candidate;
        }
        return null;
    }

    private void updateGroupCandidate(RecyclerView.ViewHolder holder) {
        String next = findGroupCandidate(holder);
        if (java.util.Objects.equals(groupCandidate, next)) return;
        groupCandidate = next;
        if (next != null) holder.itemView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
        preview.invalidate();
        previewHost.invalidate();
        for (int i = 0; i < preview.getChildCount(); i++) preview.getChildAt(i).invalidate();
    }

    private void clearGroupHint() {
        groupCandidate = null;
        previewHost.invalidate();
        for (int i = 0; i < preview.getChildCount(); i++) preview.getChildAt(i).invalidate();
    }

    private void updateTabs() {
        final int visualTarget = sectionTarget;
        tabSurface.select(visualTarget, true);
        for (int i = 0; i < tabs.length; i++) tabs[i].setSelected(i == visualTarget);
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
            int tint = ColorUtils.blendARGB(normal, accent, Math.max(0f, 1f - Math.abs(tabProgress - i)));
            tabs[i].setColorFilter(tint);
        }
        tabSurface.invalidate();
    }

    private void beginBodyMorph() {
        beginBodyMorph(null);
    }

    private void beginBodyMorph(ArrayList<OriGramControlMorph.Tile> from) {
        morphingBody = true;
        if (from == null) from = captureTiles();
        bodyMorph = from == null ? null : new OriGramControlMorph.Motion(from);
        additionsScroll.invalidate();
    }

    private void prepareBodyMorph() {
        if (bodyMorph == null) return;
        ArrayList<OriGramControlMorph.Tile> to = captureTiles();
        if (to == null) bodyMorph = null;
        else bodyMorph.setTarget(to);
    }

    private void bodyFrame(float progress) {
        if (bodyMorph != null) {
            bodyMorph.setProgress(progress);
            additionsScroll.invalidate();
        }
    }

    private void finishBodyMorph() {
        bodyMorph = null;
        morphingBody = false;
        additionsScroll.invalidate();
    }

    private void scheduleTransitionStart(Runnable action) {
        if (transitionStart != null) transitionStart.removeListener();
        transitionStart = androidx.core.view.OneShotPreDrawListener.add(root, () -> {
            transitionStart = null;
            action.run();
        });
    }

    private void animateBodyMode(Runnable change) {
        modeChanging = true;
        int generation = ++modeGeneration;
        beginPreviewMorph();
        beginBodyMorph();
        suspendPreviewAnimator();
        change.run();
        scheduleTransitionStart(() -> {
            if (generation != modeGeneration || !root.isAttachedToWindow()) return;
            restoreAdditionsNow();
            preparePreviewMorph();
            prepareBodyMorph();
            if (bodyMorph == null && previewMorph == null) {
                clearPreviewTransition();
                modeChanging = false;
                if (!gestureMode) drag.attachToRecyclerView(preview);
                return;
            }
            ValueAnimator motion = OriGramControlMorph.animator();
            previewTransition = motion;
            motion.addUpdateListener(a -> {
                if (previewTransition != motion || generation != modeGeneration) return;
                float t = (Float) a.getAnimatedValue();
                previewFrame(t);
                bodyFrame(t);
            });
            motion.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewTransition != motion) return;
                    clearPreviewTransition();
                    modeChanging = false;
                    if (!gestureMode) drag.attachToRecyclerView(preview);
                }
            });
            motion.start();
        });
    }

    private void clearSectionStart() {
        android.view.ViewTreeObserver.OnPreDrawListener listener = sectionStart;
        android.view.ViewTreeObserver observer = sectionStartObserver;
        sectionStart = null;
        sectionStartObserver = null;
        if (listener == null) return;
        if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(listener);
        else if (root.getViewTreeObserver().isAlive()) root.getViewTreeObserver().removeOnPreDrawListener(listener);
    }

    private void clearPreviewTransition() {
        clearSectionStart();
        if (transitionStart != null) {
            transitionStart.removeListener();
            transitionStart = null;
        }
        ValueAnimator motion = previewTransition;
        previewTransition = null;
        if (motion != null) motion.cancel();
        setSectionViewportHeight(-1);
        previewMorph = null;
        transferMorph = null;
        transferGlyphReady = false;
        previewHost.invalidate();
        editorHost.invalidate();
        finishBodyMorph();
        if (suspendedItemAnimator != null) {
            preview.setItemAnimator(suspendedItemAnimator);
            suspendedItemAnimator = null;
        }
        OriGramPreviewEditor.resetPage(preview);
        OriGramPreviewEditor.resetPage(additionsScroll);
    }

    private static final String TRANSFER_GLYPH = "morph:transfer-glyph";

    private RectF positionInEditor(View view) {
        int[] point = new int[2], host = new int[2];
        view.getLocationInWindow(point);
        editorHost.getLocationInWindow(host);
        int x = point[0] - host[0], y = point[1] - host[1];
        return new RectF(x, y, x + view.getWidth(), y + view.getHeight());
    }

    private View findTransferRow(String action, boolean hidden) {
        return (hidden ? additions : preview).findViewWithTag("morph:action:" + action);
    }

    private ArrayList<OriGramControlMorph.Tile> captureTransfer(String action, boolean hidden, RectF glyphPosition) {
        View row = findTransferRow(action, hidden);
        if (row == null) return null;
        View glyph = row.findViewWithTag(TRANSFER_GLYPH);
        if (glyph == null || glyph.getWidth() == 0 || glyph.getHeight() == 0
                || glyph.getVisibility() != View.VISIBLE) return null;
        glyphPosition.set(positionInEditor(glyph));
        ArrayList<OriGramControlMorph.Tile> upper, lower;
        // The travelling right-hand symbol is rendered once, by the overlay.
        // Leave the actual control in the layout so the centered title doesn't jump.
        glyph.setVisibility(View.INVISIBLE);
        try {
            upper = capturePreviewTiles();
            lower = captureTiles();
        } finally {
            glyph.setVisibility(View.VISIBLE);
        }
        if (upper == null || lower == null) return null;
        ArrayList<OriGramControlMorph.Tile> tiles = new ArrayList<>();
        RectF up = positionInEditor(previewHost), down = positionInEditor(additionsScroll);
        OriGramControlMorph.appendOffset(tiles, upper, (int) up.left, (int) up.top,
                previewHost.getWidth(), previewHost.getHeight());
        OriGramControlMorph.appendOffset(tiles, lower, (int) down.left, (int) down.top,
                additionsScroll.getWidth(), additionsScroll.getHeight());
        return tiles;
    }

    private void drawTransferGlyph(Canvas canvas) {
        float t = Math.max(0f, Math.min(1f, transferProgress));
        t = t * t * (3f - 2f * t);
        RectF end = transferGlyphReady ? transferGlyphTo : transferGlyphFrom;
        float x = transferGlyphFrom.centerX() + (end.centerX() - transferGlyphFrom.centerX()) * t;
        float y = transferGlyphFrom.centerY() + (end.centerY() - transferGlyphFrom.centerY()) * t;
        float plus = transferToHidden ? t : 1f - t;
        int red = color(Theme.key_text_RedRegular), blue = color(Theme.key_windowBackgroundWhiteBlueText);
        transferGlyphPaint.setColor(ColorUtils.blendARGB(red, blue, plus));
        transferGlyphPaint.setStrokeWidth(dp(2));
        transferGlyphPaint.setStrokeCap(Paint.Cap.ROUND);
        float arm = dp(6) + dp(1) * plus;
        int save = canvas.save();
        canvas.translate(x, y);
        canvas.rotate(45f * (1f - plus));
        canvas.drawLine(-arm, 0, arm, 0, transferGlyphPaint);
        canvas.drawLine(0, -arm, 0, arm, transferGlyphPaint);
        canvas.restoreToCount(save);
    }

    private void animateActionTransfer(String action, boolean toHidden, int targetPosition, Runnable change) {
        if (sectionChanging || modeChanging) return;
        clearPreviewTransition();
        preview.stopScroll();
        additionsScroll.fling(0);
        restoreAdditionsNow();
        ArrayList<OriGramControlMorph.Tile> from = captureTransfer(action, !toHidden, transferGlyphFrom);
        if (from == null) {
            change.run();
            return;
        }

        modeChanging = true;
        int generation = ++modeGeneration;
        drag.attachToRecyclerView(null);
        suspendedItemAnimator = preview.getItemAnimator();
        if (suspendedItemAnimator != null) suspendedItemAnimator.endAnimations();
        preview.setItemAnimator(null);
        transferToHidden = toHidden;
        transferGlyphReady = false;
        transferProgress = 0f;
        transferMorph = new OriGramControlMorph.Motion(from);
        transferMorph.setFlyingKey("morph:action:" + action);
        previewHost.invalidate();
        additionsScroll.invalidate();
        editorHost.invalidate();
        change.run();

        // Reveal an offscreen destination behind the captured frame before the flight.
        scheduleTransitionStart(() -> {
            if (generation != modeGeneration || transferMorph == null || !root.isAttachedToWindow()) return;
            restoreAdditionsNow();
            View target = findTransferRow(action, toHidden);
            if (toHidden && target != null) {
                RectF row = positionInEditor(target), visible = positionInEditor(additionsScroll);
                int delta = row.top < visible.top ? (int) (row.top - visible.top)
                        : row.bottom > visible.bottom ? (int) (row.bottom - visible.bottom) : 0;
                if (delta != 0) additionsScroll.scrollBy(0, delta);
            } else if (!toHidden) {
                if (target == null) {
                    ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(targetPosition, 0);
                    scheduleTransitionStart(() -> startActionFlight(action, toHidden, generation));
                    return;
                }
                RectF row = positionInEditor(target), visible = positionInEditor(previewHost);
                int delta = row.top < visible.top ? (int) (row.top - visible.top)
                        : row.bottom > visible.bottom ? (int) (row.bottom - visible.bottom) : 0;
                if (delta != 0) preview.scrollBy(0, delta);
            }
            startActionFlight(action, toHidden, generation);
        });
    }

    private void startActionFlight(String action, boolean toHidden, int generation) {
        if (generation != modeGeneration || transferMorph == null || !root.isAttachedToWindow()) return;
        ArrayList<OriGramControlMorph.Tile> to = captureTransfer(action, toHidden, transferGlyphTo);
        if (to == null) {
            finishActionTransfer();
            return;
        }
        transferGlyphReady = true;
        transferMorph.setTarget(to);
        ValueAnimator motion = OriGramControlMorph.animator();
        previewTransition = motion;
        motion.addUpdateListener(a -> {
            if (previewTransition != motion || generation != modeGeneration) return;
            transferProgress = (Float) a.getAnimatedValue();
            if (transferMorph != null) transferMorph.setProgress(transferProgress);
            editorHost.invalidate();
        });
        motion.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (previewTransition != motion) return;
                finishActionTransfer();
            }
        });
        motion.start();
    }

    private void finishActionTransfer() {
        clearPreviewTransition();
        modeChanging = false;
        if (!gestureMode) drag.attachToRecyclerView(preview);
    }

    private ArrayList<OriGramControlMorph.Tile> capturePreviewTiles() {
        return OriGramControlMorph.capture(preview, previewHost, preview.getLeft(), preview.getTop(),
                OriGramSettingsCapsules.controlSurfaceColor(provider), view ->
                        view == preview ? OriGramControlMorph.GROUP
                                 : sectionChanging && view.getTag() instanceof String
                                 && ((String) view.getTag()).startsWith("morph:action:")
                                 ? OriGramControlMorph.MENU_ROW : OriGramControlMorph.ARTWORK);
    }

    private void beginPreviewMorph() {
        beginPreviewMorph(null);
    }

    private void beginPreviewMorph(ArrayList<OriGramControlMorph.Tile> from) {
        drag.attachToRecyclerView(null);
        preview.stopScroll();
        if (from == null) {
            RecyclerView.ItemAnimator animator = preview.getItemAnimator();
            if (animator != null) animator.endAnimations();
            from = capturePreviewTiles();
        }
        previewMorph = from == null ? null : new OriGramControlMorph.Motion(from);
        previewHost.invalidate();
    }

    private void suspendPreviewAnimator() {
        suspendedItemAnimator = preview.getItemAnimator();
        if (suspendedItemAnimator != null) suspendedItemAnimator.endAnimations();
        preview.setItemAnimator(null);
    }

    private void preparePreviewMorph() {
        if (previewMorph == null) return;
        ArrayList<OriGramControlMorph.Tile> to = capturePreviewTiles();
        if (to == null) previewMorph = null;
        else previewMorph.setTarget(to);
    }

    private void previewFrame(float progress) {
        if (previewMorph != null) {
            previewMorph.setProgress(progress);
            previewHost.invalidate();
        }
    }

    private void animateSection(int generation) {
        // Capture the real target layout, then restore the starting geometry
        // before any frame is drawn. Both lists and the header use one clock.
        clearSectionStart();
        sectionStartObserver = root.getViewTreeObserver();
        sectionStart = new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (sectionStart != this) return true;
                clearSectionStart();
                if (generation != sectionGeneration || !root.isAttachedToWindow()) return true;
                restoreAdditionsNow();
                preparePreviewMorph();
                prepareBodyMorph();
                sectionViewportTo = previewHost.getHeight();
                boolean resize = sectionViewportFrom != sectionViewportTo;
                if (resize) setSectionViewportHeight(sectionViewportFrom);
                runSectionMotion(generation);
                return !resize;
            }
        };
        sectionStartObserver.addOnPreDrawListener(sectionStart);
    }

    private void runSectionMotion(int generation) {
            ValueAnimator motion = OriGramControlMorph.animator();
            previewTransition = motion;
            motion.addUpdateListener(animation -> {
                if (generation != sectionGeneration || previewTransition != motion) return;
                float t = (Float) animation.getAnimatedValue();
                if (sectionViewportFrom != sectionViewportTo) {
                    float eased = t * t * (3f - 2f * t);
                    setSectionViewportHeight(Math.round(sectionViewportFrom
                            + (sectionViewportTo - sectionViewportFrom) * eased));
                }
                previewFrame(t);
                bodyFrame(t);
                titleMotion.advance(t);
            });
            motion.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (previewTransition != motion) return;
                    titleMotion.advance(1f);
                    clearPreviewTransition();
                    sectionChanging = false;
                    if (!gestureMode) drag.attachToRecyclerView(preview);
                    if (sectionTarget != section && root.isAttachedToWindow()) {
                        scheduleTransitionStart(() -> {
                            if (!sectionChanging && !modeChanging && sectionTarget != section
                                    && root.isAttachedToWindow()) startSectionTransition(sectionTarget);
                        });
                    }
                }
            });
            motion.start();
    }

    private void selectSection(int target) {
        if (target < 0 || target >= tabs.length) return;
        if (modeChanging || sectionTarget == target) return;
        sectionTarget = target;
        // Acknowledge the tap immediately, even while the menu and its title
        // finish the current transition. Only the latest request is retained.
        updateTabs();
        // Keep only the latest requested section, as in the chat list editor.
        // The current morph (including its pre-draw phase) must finish first.
        if (sectionChanging || section == target) return;
        startSectionTransition(target);
    }

    private void startSectionTransition(int target) {
        if (target == TEST_SECTION || testing()) {
            switchTestSection(target);
            return;
        }
        lastConfigSection = target;
        int generation = ++sectionGeneration;
        clearPreviewTransition();
        sectionChanging = true;
        sectionViewportFrom = previewHost.getHeight();
        beginPreviewMorph();
        beginBodyMorph();
        if (previewMorph != null) {
            previewMorph.setMenuRows(true);
            previewMorph.setJoinedMenuSurface("morph:action:" + GESTURE_REACTION);
        }
        if (bodyMorph != null) bodyMorph.setMenuRows(true);
        section = target;
        posts = false;
        if (chatOverflow()) gestureMode = false;
        selectedGesture = -1;
        renderedGestureSlot = -1;
        loadActive();
        suspendPreviewAnimator();
        adapter.notifyDataSetChanged();
        ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(0, 0);
        updateHeader(true);
        rebuildAdditions();
        animateSection(generation);
    }

    /** The test page is a real scrollable view, not an editable menu snapshot. */
    private void switchTestSection(int target) {
        dismissTestPopup();
        if (resetMenuOverlay.isOpen()) resetMenuOverlay.close(false);
        rememberAdditionsPosition();
        cancelAdditionsRestore();
        builtAdditionsPage = -1;
        ++sectionGeneration;
        clearPreviewTransition();
        sectionChanging = false;
        gestureMode = false;
        selectedGesture = -1;
        renderedGestureSlot = -1;
        section = sectionTarget = target;
        posts = false;
        boolean test = testing();
        preview.setVisibility(test ? View.GONE : View.VISIBLE);
        if (test && testChat == null) {
            testChat = new TestChat(getContext());
            previewHost.addView(testChat, new FrameLayout.LayoutParams(-1, -1));
        }
        if (testChat != null) testChat.setVisibility(test ? View.VISIBLE : View.GONE);
        additionsHost.setVisibility(test ? View.GONE : View.VISIBLE);
        drag.attachToRecyclerView(test ? null : preview);
        if (!test) {
            lastConfigSection = target;
            loadActive();
            adapter.notifyDataSetChanged();
            ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(0, 0);
            rebuildAdditions();
        }
        updateTabs();
        updateHeader();
        applyNavigationInsetToContent();
        root.requestLayout();
        View page = test ? testChat : preview;
        page.animate().cancel();
        page.setAlpha(.65f);
        page.animate().alpha(1f).setDuration(180).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
    }

    private void dismissTestPopup() {
        org.telegram.ui.ActionBar.ActionBarPopupWindow window = testPopup;
        testPopup = null;
        if (window != null && window.isShowing()) window.dismiss(false);
    }

    private void testAction(CharSequence label) {
        dismissTestPopup();
        if (!testing()) return;
        testChat.status.setText(tr("Выбрано: ", "Selected: ") + label);
    }

    private ArrayList<Entry> sampleRows(Entry[] available, SharedPreferences config) {
        ArrayList<Entry> rows = visible(config, available);
        // Same empty-menu fallback as the real message menu.
        if (rows.isEmpty()) Collections.addAll(rows, available);
        return rows;
    }

    private void showTestMenu(View anchor, boolean overflow, int type, boolean own, boolean post, String[] keys) {
        if (!testing() || closingFromDrag || !anchor.isAttachedToWindow()) return;
        dismissTestPopup();
        Context context = anchor.getContext();
        SharedPreferences config = overflow ? chatPrefs(type) : prefs(post);
        Entry[] source = overflow ? chatEntries(type) : entries(post);
        HashSet<String> allowed = new HashSet<>();
        Collections.addAll(allowed, keys);
        ArrayList<Entry> available = new ArrayList<>();
        // Optional actions are absent from the real menu unless explicitly enabled.
        // Filter before the native-style empty-menu fallback, not after it.
        boolean scheduled = allowed.remove("sample_scheduled");
        boolean languageFile = allowed.remove("sample_language_file");
        if (languageFile) allowed.add("apply_file");
        boolean missedCall = allowed.remove("sample_missed_call");
        if (missedCall) allowed.add("call_again");
        for (Entry entry : source) {
            if (allowed.contains(entry.key) && (!isOptionalAction(entry.key) || explicitlyEnabled(config, entry.key))) {
                available.add(entry);
            }
        }
        ArrayList<Entry> rows;
        if (scheduled && !hasScheduledMenuConfig(post)) {
            rows = new ArrayList<>();
            for (String key : keys) for (Entry entry : available) {
                if (entry.key.equals(key)) rows.add(entry);
            }
        } else {
            rows = sampleRows(available.toArray(new Entry[0]), config);
        }
        boolean reactions = !overflow && !scheduled && reactionsVisible(post);
        boolean below = reactions && reactionsBelow(post);
        org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout content =
                new org.telegram.ui.ActionBar.ActionBarPopupWindow.ActionBarPopupWindowLayout(context, provider);
        content.setFitItems(true);
        content.setAnimationEnabled(false);
        java.util.HashMap<String, String> groups = readHorizontal(config);
        java.util.HashMap<View, String> members = new java.util.HashMap<>();
        if (reactions && !below) content.addView(testReactions(context), new LinearLayout.LayoutParams(-1, dp(44)));
        for (Entry entry : rows) {
            org.telegram.ui.ActionBar.ActionBarMenuSubItem item =
                    new org.telegram.ui.ActionBar.ActionBarMenuSubItem(context, false, false, provider);
            CharSequence label = displayLabel(entry, overflow);
            int icon = entry.icon;
            if ("copy_phone".equals(entry.key)) {
                label = LocaleController.getString(entry.label);
            } else if ("apply_file".equals(entry.key)) {
                label = LocaleController.getString(languageFile ? R.string.ApplyLocalizationFile : R.string.ApplyThemeFile);
                if (languageFile) icon = R.drawable.msg_language;
            } else if ("call_again".equals(entry.key) && missedCall) {
                label = LocaleController.getString(R.string.CallBack);
            }
            final CharSequence actionLabel = label;
            item.setTextAndIcon(actionLabel, icon);
            item.setOriGramMessageMenuIcon();
            boolean danger = isDangerousAction(entry.key);
            item.setColorKeys(danger ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem,
                    danger ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItemIcon);
            item.setOnClickListener(v -> testAction(actionLabel));
            content.addView(item, new LinearLayout.LayoutParams(-1, -2));
            if (groups.containsKey(entry.key)) members.put(item, groups.get(entry.key));
        }
        if (reactions && below) content.addView(testReactions(context), new LinearLayout.LayoutParams(-1, dp(44)));
        content.applyOriGramHorizontalRows(members);
        if (rows.isEmpty() && !reactions) return;
        android.graphics.Rect visible = new android.graphics.Rect();
        anchor.getWindowVisibleDisplayFrame(visible);
        int width = Math.min(dp(280), Math.max(dp(160), visible.width() - dp(16)));
        int maxHeight = Math.max(dp(120), visible.height() - dp(24));
        content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
        int height = Math.min(maxHeight, Math.max(dp(48), content.getMeasuredHeight()));
        int[] at = new int[2];
        anchor.getLocationOnScreen(at);
        int x = Math.max(visible.left, Math.min(visible.right - width, at[0] + anchor.getWidth() - width));
        int y = at[1] + anchor.getHeight();
        if (y + height > visible.bottom) y = at[1] - height;
        y = Math.max(visible.top, Math.min(visible.bottom - height, y));
        org.telegram.ui.ActionBar.ActionBarPopupWindow popup =
                new org.telegram.ui.ActionBar.ActionBarPopupWindow(content, width, height, true);
        popup.setAnimationEnabled(false);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setClippingEnabled(true);
        popup.setOnDismissListener(() -> { if (testPopup == popup) testPopup = null; });
        testPopup = popup;
        try {
            popup.showAtLocation(editorHost, Gravity.TOP | Gravity.LEFT, x, y);
        } catch (RuntimeException e) {
            testPopup = null;
            org.telegram.messenger.FileLog.e(e);
        }
    }

    private LinearLayout testReactions(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        for (String emoji : new String[]{"👍", "❤️", "🔥", "😂", "😮", "😢"}) {
            TextView label = text(emoji, 23, color(Theme.key_actionBarDefaultSubmenuItem));
            label.setGravity(Gravity.CENTER);
            label.setText(org.telegram.messenger.Emoji.replaceEmoji(emoji, label.getPaint().getFontMetricsInt(), false));
            row.addView(label, new LinearLayout.LayoutParams(0, -1, 1));
            label.setOnClickListener(v -> testAction(emoji));
        }
        return row;
    }

    private final class TestChat extends LinearLayout {
        final TextView status;
        final LinearLayout items;

        TestChat(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setBackground(rounded(color(Theme.key_chat_wallpaper), 12));
            status = text(tr("Нажмите или удерживайте сообщение, либо откройте три точки.",
                    "Tap or hold a message, or open the three-dot menu."), 13, color(Theme.key_windowBackgroundWhiteGrayText));
            status.setGravity(Gravity.CENTER);
            status.setPadding(dp(10), dp(8), dp(10), dp(8));
            status.setBackground(rounded(color(Theme.key_windowBackgroundWhite), 12));
            addView(status, new LinearLayout.LayoutParams(-1, -2));

            ScrollView scroll = new ScrollView(context);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setFillViewport(false);
            items = new LinearLayout(context);
            items.setOrientation(VERTICAL);
            items.setPadding(dp(8), dp(6), dp(8), dp(12));
            scroll.addView(items, new ScrollView.LayoutParams(-1, -2));
            addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

            header(tr("Личная переписка", "Private chat"), OVERFLOW_PRIVATE,
                    "mute", "call", "video_call", "search", "translate", "contact", "timer", "wallpaper", "shortcut", "clear", "delete");
            bubble(tr("Привет! Проверим новое меню?", "Hi! Shall we test the new menu?"), false, false,
                    "reply", "copy", "forward", "save_to_saved", "pin", "translate", "block_peer", "delete");
            bubble(tr("Да! Попробуй нажать на сообщение.", "Yes! Try tapping a message."), true, false,
                    "reply", "copy", "forward", "save_to_saved", "pin", "translate", "edit", "delete");
            bubble(tr("📎  Пример файла.pdf", "📎  Sample file.pdf"), false, false,
                    "reply", "save_file", "share", "forward", "save_to_saved", "pin", "block_peer", "delete");
            bubble(tr("GIF · Анимация", "GIF · Animation"), false, false,
                    "reply", "gif", "forward", "pin", "block_peer", "delete");
            bubble(tr("Запланировано на завтра", "Scheduled for tomorrow"), true, false,
                    "sample_scheduled", "schedule_send", "copy", "edit", "schedule_edit_time", "delete");
            bubble(tr("Контакт · Алексей", "Contact · Alex"), false, false,
                    "reply", "add_contact", "copy_phone", "call_contact", "forward", "pin", "block_peer", "delete");
            bubble(tr("Пропущенный звонок", "Missed call"), false, false,
                    "sample_missed_call", "delete");
            bubble(tr("Исходящий звонок", "Outgoing call"), true, false,
                    "call_again", "rate_call", "delete");
            bubble(tr("Геопозиция в реальном времени", "Live location"), true, false,
                    "reply", "forward", "stop_location", "pin", "delete");
            header(tr("Групповой чат", "Group chat"), OVERFLOW_GROUP,
                    "topics", "mute", "search", "boost", "translate", "report", "wallpaper", "clear", "open_forum", "close_topic", "delete");
            bubble(tr("Миша · Обсуждение проекта", "Misha · Project discussion"), false, false,
                    "reply", "copy", "thread", "topic", "forward", "save_to_saved", "sender_profile", "pin", "translate", "report", "delete");
            bubble(tr("📷  Пример фотографии", "📷  Sample photo"), true, false,
                    "reply", "save_gallery", "save_file", "share", "forward", "save_to_saved", "pin", "edit", "delete");
            bubble(tr("А здесь обычный текст в группе.", "And here is regular group text."), false, false,
                    "reply", "copy", "forward", "save_to_saved", "sender_profile", "pin", "translate", "report", "delete");
            bubble(tr("Опрос\nКакой вариант выбрать?\n○ Первый     ○ Второй", "Poll\nWhich option to choose?\n○ First     ○ Second"), true, false,
                    "reply", "forward", "poll_stats", "unvote", "stop_poll", "pin", "delete");
            bubble(tr("Список задач\n☑ Проверить меню\n☐ Проверить сборку", "Checklist\n☑ Check menu\n☐ Check build"), true, false,
                    "reply", "edit_todo", "add_tasks", "forward", "pin", "delete");
            header(tr("Канал", "Channel"), OVERFLOW_CHANNEL,
                    "mute", "direct", "search", "boost", "translate", "report", "wallpaper", "clear", "delete");
            bubble(tr("Новый пост\nСегодня тестируем оформление OriGram.", "New post\nToday we are testing OriGram's appearance."), false, true,
                    "copy", "copy_link", "forward", "save_to_saved", "pin", "translate", "report", "fact_check", "delete");
            bubble(tr("Опрос\nКакой вариант вам нравится?\n○ Первый     ○ Второй", "Poll\nWhich option do you like?\n○ First     ○ Second"), false, true,
                    "copy_link", "forward", "poll_stats", "unvote", "report", "delete");
            bubble(tr("📷  Пост с фотографией", "📷  Photo post"), false, true,
                    "copy_link", "save_gallery", "save_file", "share", "forward", "save_to_saved", "report", "delete");
            bubble(tr("GIF · Анимация в канале", "GIF · Channel animation"), false, true,
                    "copy_link", "gif", "forward", "report", "delete");
            bubble(tr("Тема · example.attheme", "Theme · example.attheme"), false, true,
                    "copy_link", "apply_file", "save_file", "share", "forward", "report", "delete");
            bubble(tr("Язык · example.xml", "Language · example.xml"), false, true,
                    "copy_link", "sample_language_file", "save_file", "share", "forward", "report", "delete");
            bubble(tr("Собственный пост", "Your own post"), true, true,
                    "copy", "copy_link", "forward", "save_to_saved", "pin", "translate", "edit", "delete");
        }

        private void header(CharSequence title, int type, String... keys) {
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), 0, dp(4), 0);
            row.setBackground(rounded(color(Theme.key_windowBackgroundWhite), 12));
            TextView label = text(title, 16, color(Theme.key_windowBackgroundWhiteBlackText));
            label.setTypeface(AndroidUtilities.bold());
            row.addView(label, new LinearLayout.LayoutParams(0, -1, 1));
            ImageView more = new ImageView(getContext());
            more.setImageResource(R.drawable.msg_actions);
            more.setColorFilter(color(Theme.key_windowBackgroundWhiteBlackText));
            more.setScaleType(ImageView.ScaleType.CENTER);
            more.setContentDescription(tr("Три точки", "More menu"));
            row.addView(more, new LinearLayout.LayoutParams(dp(42), -1));
            more.setOnClickListener(v -> showTestMenu(more, true, type, false, false, keys));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
            params.topMargin = dp(8);
            params.bottomMargin = dp(5);
            items.addView(row, params);
        }

        private void bubble(String value, boolean own, boolean post, String... keys) {
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(VERTICAL);
            card.setPadding(dp(11), dp(8), dp(11), dp(6));
            card.setBackground(rounded(color(own ? Theme.key_chat_outBubble : Theme.key_chat_inBubble), 14));
            int tint = color(own ? Theme.key_chat_messageTextOut : Theme.key_chat_messageTextIn);
            TextView label = text(value, 15, tint);
            label.setMaxWidth(dp(246));
            label.setText(org.telegram.messenger.Emoji.replaceEmoji(value, label.getPaint().getFontMetricsInt(), false));
            card.addView(label, new LinearLayout.LayoutParams(-2, -2));
            TextView time = text(post ? "12:34  ·  128" : "12:34", 11,
                    color(own ? Theme.key_chat_outTimeText : Theme.key_chat_inTimeText));
            time.setGravity(Gravity.RIGHT);
            card.addView(time, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.gravity = own ? Gravity.RIGHT : Gravity.LEFT;
            params.topMargin = dp(5);
            if (own) params.leftMargin = dp(26); else params.rightMargin = dp(26);
            items.addView(card, params);
            card.setClickable(true);
            card.setOnClickListener(v -> showTestMenu(card, false, OVERFLOW_PRIVATE, own, post, keys));
            card.setOnLongClickListener(v -> {
                showTestMenu(card, false, OVERFLOW_PRIVATE, own, post, keys);
                return true;
            });
        }
    }

    private ArrayList<OriGramControlMorph.Tile> captureTiles() {
        return OriGramControlMorph.captureScroll(additionsScroll, OriGramSettingsCapsules.controlSurfaceColor(provider), view -> {
            if (view instanceof OriGramSettingsCapsules.Group) return OriGramControlMorph.SECTION_SURFACE;
            if (sectionChanging && view instanceof CenteredRow && view.getTag() instanceof String
                    && ((String) view.getTag()).startsWith("morph:action:")) {
                return view.getBackground() != null ? OriGramControlMorph.MENU_CAPSULE : OriGramControlMorph.MENU_ROW;
            }
            if (view.getBackground() != null && (view instanceof FrameLayout || view instanceof CenteredRow))
                return OriGramControlMorph.CAPSULE;
            return view instanceof ViewGroup && !(view instanceof CenteredRow)
                    ? OriGramControlMorph.GROUP : OriGramControlMorph.ARTWORK;
        });
    }

    private boolean canOpenReset() {
        return !testing() && !closingFromDrag && !sectionChanging && !modeChanging
                && transferMorph == null && groupingDrag == null && !resetMenuOverlay.isOpen();
    }

    private void showSettingReset(View anchor, Runnable resetAction) {
        if (!canOpenReset()) return;
        final int openedSection = section;
        resetMenuOverlay.showControl(editorHost,
                new OriGramPreviewEditor.ResetTarget(anchor, () -> {
                    if (section == openedSection && !sectionChanging && !modeChanging) resetAction.run();
                }), provider,
                () -> { if (section == openedSection) resetMenu(false); },
                () -> resetMenu(true));
    }

    private void resetGestureSlot(int slot) {
        if (chatOverflow() || testing() || sectionChanging || modeChanging) return;
        animateBodyMode(() -> {
            currentPrefs().edit().remove(gesturePreference(slot)).apply();
            if (selectedGesture == slot) selectedGesture = -1;
            updateHeader();
            adapter.notifyItemRangeChanged(0, adapter.getItemCount());
            rebuildAdditions();
        });
    }

    /** Restore one menu action without resetting the other actions or gesture slots. */
    private void resetAction(String key) {
        if (testing() || sectionChanging || modeChanging) return;
        final Entry target = currentEntry(key);
        if (!GESTURE_REACTION.equals(key) && target == null) return;
        animateBodyMode(() -> {
            if (GESTURE_REACTION.equals(key)) {
                if (chatOverflow()) return;
                prefs(posts).edit().remove(REACTION_HIDDEN).remove(REACTION_BOTTOM).apply();
            } else {
                int old = indexOfAction(key);
                if (old >= 0 && active.size() == 1 && isOptionalAction(key)) {
                    // The native menu must never become empty.
                    for (Entry entry : currentEntries())
                        if (!isOptionalAction(entry.key)) { active.add(entry); break; }
                }
                if (old >= 0) active.remove(old);
                horizontal.remove(key);
                normalizeHorizontal();
                if (!isOptionalAction(key)) {
                    int insertion = active.size();
                    boolean passed = false;
                    for (Entry entry : currentEntries()) {
                        if (entry.key.equals(key)) { passed = true; continue; }
                        if (!passed) continue;
                        int index = indexOfAction(entry.key);
                        if (index >= 0) { insertion = groupStart(index); break; }
                    }
                    active.add(insertion, target);
                }
                save();
            }
            adapter.notifyDataSetChanged();
            rebuildAdditions();
        });
    }

    private void resetMenu(boolean all) {
        if (testing() || sectionChanging || modeChanging) return;
        animateBodyMode(() -> {
            if (all) {
                clearPreferences(false);
                clearChatPreferences(OVERFLOW_PRIVATE);
            } else if (chatOverflow()) {
                clearChatPreferences(OVERFLOW_PRIVATE);
            } else {
                clearPreferences(posts);
            }
            selectedGesture = -1;
            loadActive();
            updateHeader();
            adapter.notifyDataSetChanged();
            ((LinearLayoutManager) preview.getLayoutManager()).scrollToPositionWithOffset(0, 0);
            rebuildAdditions();
        });
    }

    private void save() {
        ArrayList<String> order = new ArrayList<>();
        Set<String> hidden = new HashSet<>();
        for (Entry e : active) order.add(e.key);
        if (!chatOverflow() && currentPrefs().getString(ORDER, "").contains(REACTION_ROW) && reactionsVisible(posts))
            order.add(reactionSlot(currentPrefs(), active), REACTION_ROW);
        for (Entry e : currentEntries()) if (indexOfAction(e.key) < 0) hidden.add(e.key);
        normalizeHorizontal();
        ArrayList<String> groups = new ArrayList<>();
        for (Entry e : active) if (horizontal.containsKey(e.key)) groups.add(e.key + ":" + horizontal.get(e.key));
        currentPrefs().edit().putString(ORDER, android.text.TextUtils.join(",", order))
                .putStringSet(HIDDEN, hidden).putString(HORIZONTAL, android.text.TextUtils.join(",", groups)).apply();
    }

    private void toggleGestures() {
        if (testing() || chatOverflow() || sectionChanging || modeChanging) return;
        animateBodyMode(() -> {
            gestureMode = !gestureMode;
            selectedGesture = -1;
            updateHeader();
            adapter.notifyItemRangeChanged(0, adapter.getItemCount());
            renderedGestureSlot = -1;
            rebuildAdditions();
        });
    }

    @Override public void onBackPressed() {
        if (testPopup != null && testPopup.isShowing()) { dismissTestPopup(); return; }
        if (resetMenuOverlay.isOpen()) { resetMenuOverlay.close(true); return; }
        if (modeChanging) return;
        if (gestureMode && selectedGesture >= 0) {
            selectGestureSlot(-1);
        } else if (gestureMode) toggleGestures();
        else if (settingsDismiss != null) {
            if (!closingFromDrag) dismissPanelFromDrag();
        } else super.onBackPressed();
    }

    private void updateHeader() {
        updateHeader(false);
    }

    private void updateHeader(boolean sectionDriven) {
        titleMotion.show(heading, gestureMode ? selectedGesture >= 0 ? tr("Выберите пункт", "Choose action")
                : tr("Жесты", "Gestures") + " · " + sectionTitle(section) : sectionTitle(section), gestureMode ? 17 : 20, section,
                new View[]{gestureButton}, new boolean[]{!chatOverflow() && !testing()}, sectionDriven);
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
        return e == null ? tr("По умолчанию", "Default") : displayLabel(e, chatOverflow()).toString();
    }

    private String slotAction(int slot) { return chatOverflow() ? GESTURE_NATIVE : currentPrefs().getString(gesturePreference(slot), GESTURE_NATIVE); }

    private int gestureMarkers(String key, boolean own) {
        if (chatOverflow()) return 0;
        int mask = 0;
        for (int gesture = 0; gesture < 3; gesture++) {
            String action = slotAction(gestureSlot(own, gesture));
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
        if (sectionChanging || modeChanging) return;
        animateBodyMode(() -> {
            if (previewMorph != null) previewMorph.setFlyingBehind("morph:action:" + GESTURE_REACTION);
            prefs(posts).edit().putBoolean(REACTION_BOTTOM, !reactionsBelow(posts)).apply();
            int to = reactionsBelow(posts) ? active.size() : 0;
            adapter.notifyDataSetChanged();
            preview.getLayoutManager().scrollToPosition(to);
        });
    }

    /** Direct preview gestures share exactly the same slots as the settings panel. */
    private void showQuickGestureChooser(String key, int gesture) {
        if (chatOverflow() || sectionChanging || modeChanging || selectedGesture >= 0) return;
        if (!(GESTURE_REACTION.equals(key) && !chatOverflow()) && !canAssignCurrent(currentEntry(key))) return;
        final View anchor = preview.findViewWithTag("morph:action:" + key);
        if (anchor == null || !anchor.isAttachedToWindow()) return;
        final int openedSection = section;
        final int bit = 1 << gesture;
        final boolean own = (gestureMarkers(key, true) & bit) != 0;
        final boolean other = (gestureMarkers(key, false) & bit) != 0;
        final int currentMask = (own ? 1 : 0) | (other ? 2 : 0);
        final LinearLayout choices = new LinearLayout(getContext());
        choices.setOrientation(LinearLayout.VERTICAL);
        choices.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable bg = new GradientDrawable();
        final int popupSurface = color(Theme.key_actionBarDefaultSubmenuBackground);
        bg.setColor(popupSurface);
        bg.setCornerRadius(dp(14));
        // The chooser floats over a preview of the same menu surface. Give it a
        // subtle theme-aware outline so the underlying rows cannot look like its contents.
        bg.setStroke(dp(1), ColorUtils.blendARGB(popupSurface,
                color(Theme.key_actionBarDefaultSubmenuItem), .24f));
        choices.setBackground(bg);
        final int popupWidth = Math.min(dp(208), Math.max(1, preview.getWidth()));
        final android.widget.PopupWindow popup = new android.widget.PopupWindow(choices,
                popupWidth, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(8));
        final int[] masks = {1, 2, 3};
        final String[] labels = {tr("Свои", "Own"), tr("Чужие", "Others"), tr("Оба", "Both")};
        for (int i = 0; i < masks.length; i++) {
            final int mask = masks[i];
            if ((mask & 1) != 0 && !isGestureSideAllowed(key, true)
                    || (mask & 2) != 0 && !isGestureSideAllowed(key, false)) continue;
            final boolean selected = currentMask == mask;
            FrameLayout choice = new FrameLayout(getContext());
            choice.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            choice.setContentDescription(labels[i]);
            choice.setSelected(selected);
            TextView label = text(labels[i], 14,
                    color(selected ? Theme.key_featuredStickers_addButton : Theme.key_actionBarDefaultSubmenuItem));
            label.setGravity(Gravity.CENTER);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            choice.addView(label, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

            // Preview the exact same ownership markers, colors and direction as the action row.
            boolean left = gesture == GESTURE_LEFT;
            InlineGesture markers = new InlineGesture(getContext(), gesture);
            FrameLayout.LayoutParams markerParams = new FrameLayout.LayoutParams(
                    dp(17 * Integer.bitCount(mask)), -1,
                    Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
            markerParams.leftMargin = markerParams.rightMargin = dp(12);
            choice.addView(markers, markerParams);
            markers.bind((mask & 2) != 0 ? bit : 0, (mask & 1) != 0 ? bit : 0, false);
            if (selected) {
                TextView check = text("✓", 14, color(Theme.key_featuredStickers_addButton));
                check.setGravity(Gravity.CENTER);
                check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(dp(17), -1,
                        Gravity.CENTER_VERTICAL | (left ? Gravity.RIGHT : Gravity.LEFT));
                checkParams.leftMargin = checkParams.rightMargin = dp(12);
                choice.addView(check, checkParams);
            }
            choice.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(10),
                    color(Theme.key_actionBarDefaultSubmenuBackground), color(Theme.key_listSelector), 0xff000000));
            choices.addView(choice, new LinearLayout.LayoutParams(-1, dp(42)));
            choice.setOnClickListener(v -> {
                popup.dismiss();
                if (section != openedSection || sectionChanging || modeChanging) return;
                int target = selected ? 0 : mask;
                SharedPreferences.Editor editor = currentPrefs().edit();
                for (int side = 0; side < 2; side++) {
                    int flag = 1 << side;
                    int slot = gestureSlot(side == 0, gesture);
                    if ((target & flag) != 0) editor.putString(gesturePreference(slot), key);
                    else if ((currentMask & flag) != 0) editor.putString(gesturePreference(slot), GESTURE_NONE);
                }
                editor.apply();
                adapter.notifyItemRangeChanged(0, adapter.getItemCount());
                rebuildAdditions();
            });
        }
        // Horizontal quick gestures keep the chooser on their physical side of
        // the preview, even for narrow grouped cells or after the row returns.
        // Double tap retains the previous centered anchor.
        int offset = (anchor.getWidth() - popupWidth) / 2;
        float pivot = popupWidth / 2f;
        if (gesture == GESTURE_LEFT || gesture == GESTURE_RIGHT) {
            int[] previewLocation = new int[2];
            int[] anchorLocation = new int[2];
            preview.getLocationOnScreen(previewLocation);
            anchor.getLocationOnScreen(anchorLocation);
            int left = previewLocation[0] - anchorLocation[0];
            offset = gesture == GESTURE_LEFT ? left : left + preview.getWidth() - popupWidth;
            pivot = gesture == GESTURE_LEFT ? 0f : popupWidth;
        }
        popup.showAsDropDown(anchor, offset, -dp(4), Gravity.LEFT);
        choices.setPivotX(pivot);
        choices.setPivotY(0);
        choices.setScaleX(.92f);
        choices.setScaleY(.88f);
        choices.setAlpha(0f);
        choices.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180)
                .setInterpolator(CubicBezierInterpolator.DEFAULT).start();
    }

    private void assignGesture(String key) {
        if (chatOverflow() || sectionChanging || modeChanging || !gestureMode || selectedGesture < 0) return;
        if (!GESTURE_NATIVE.equals(key) && !GESTURE_NONE.equals(key) && !GESTURE_REACTION.equals(key) && !canAssignToSelectedSide(currentEntry(key))) return;
        SharedPreferences.Editor editor = currentPrefs().edit();
        if (key.equals(visibleGestureAction(GESTURE_NATIVE, selectedGesture / 2))) editor.remove(gesturePreference(selectedGesture));
        else editor.putString(gesturePreference(selectedGesture), key);
        editor.apply();
        selectGestureSlot(-1);
    }

    private void addGestureAction(String key, String label, int icon, boolean selected, Runnable click) {
        CenteredRow row = new CenteredRow(getContext());
        CenteredMenuItem item = row.item;
        item.setTextAndIcon(label, icon);
        int tint = selected ? Theme.key_featuredStickers_addButton :
                (isDangerousAction(key) ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem);
        item.setColorKeys(tint, selected || tint == Theme.key_text_RedRegular ? tint : Theme.key_actionBarDefaultSubmenuItemIcon);
        row.bindGestures(key, false);
        row.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(12),
                OriGramSettingsCapsules.controlSurfaceColor(provider), color(Theme.key_listSelector), 0xff000000));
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
                button.setBackground(OriGramPreviewEditor.tabSurface(OriGramSettingsCapsules.controlSurfaceColor(provider)));
                button.setSelected(selected);
                button.setTag("morph:gesture:" + slot);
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
                button.setOnLongClickListener(anchor -> {
                    if (!canOpenReset()) return false;
                    showSettingReset(anchor, () -> resetGestureSlot(slot));
                    return true;
                });
            }
        }
        additions.addView(columns, new LinearLayout.LayoutParams(-1, -2));
        OriGramSettingsCapsules.wrap(additions, provider, null, columns);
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
            String current = visibleGestureAction(slotAction(slot), slot / 2);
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
                if (indexOfAction(entry.key) >= 0 || !canAssignToSelectedSide(entry)) continue;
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
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) child.getLayoutParams();
                additions.removeViewAt(1);
                choices.addView(child, params);
            }
            additions.addView(choices, new LinearLayout.LayoutParams(-1, -2));
            OriGramSettingsCapsules.Group group = OriGramSettingsCapsules.wrap(additions, provider, null, choices);
            if (!morphingBody && oldSlot != selectedGesture) {
                group.setAlpha(0f);
                group.setTranslationY(dp(8));
                group.animate().alpha(1f).translationY(0f).setDuration(220)
                        .setInterpolator(CubicBezierInterpolator.DEFAULT).start();
            }
        }
    }

    private void addHiddenHeading() {
        TextView heading = text(tr("Скрытые", "Hidden"), 13, color(Theme.key_dialogTextGray2));
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(12), 0, dp(12), 0);
        heading.setTag("morph:hidden-heading");
        additions.addView(heading, new LinearLayout.LayoutParams(-1, dp(28)));
    }

    private int additionsPage() {
        // Per section: available actions, gesture overview, six assignment slots.
        return section * 16 + (gestureMode ? selectedGesture + 2 : 0);
    }

    private void rememberAdditionsPosition() {
        if (builtAdditionsPage >= 0 && restoreAdditionsPage != builtAdditionsPage)
            additionsPositions.put(builtAdditionsPage, additionsScroll.getScrollY());
    }

    private void cancelAdditionsRestore() {
        if (additionsRestore != null) {
            additionsRestore.removeListener();
            additionsRestore = null;
        }
        restoreAdditionsPage = -1;
    }

    private void restoreAdditionsNow() {
        int page = restoreAdditionsPage;
        cancelAdditionsRestore();
        if (!testing() && page >= 0 && page == builtAdditionsPage && page == additionsPage())
            additionsScroll.scrollTo(0, additionsPositions.get(page, 0));
    }

    private void scheduleAdditionsRestore() {
        restoreAdditionsPage = builtAdditionsPage;
        additionsRestore = androidx.core.view.OneShotPreDrawListener.add(additionsScroll, this::restoreAdditionsNow);
    }

    private void rebuildAdditions() {
        if (testing()) return;
        rememberAdditionsPosition();
        cancelAdditionsRestore();
        builtAdditionsPage = additionsPage();
        if (gestureSelectionAnimator != null) gestureSelectionAnimator.cancel();
        additions.removeAllViews();
        if (gestureMode) {
            rebuildGestures();
            scheduleAdditionsRestore();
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
            plus.setTag(TRANSFER_GLYPH);
            row.addRight(plus, 28);
            View.OnClickListener restore = v -> {
                if (sectionChanging || modeChanging) return;
                int position = reactionsBelow(posts) ? active.size() : 0;
                animateActionTransfer(GESTURE_REACTION, false, position, () -> {
                    prefs(posts).edit().putBoolean(REACTION_HIDDEN, false).apply();
                    adapter.notifyItemInserted(position);
                    rebuildAdditions();
                });
            };
            row.setOnClickListener(restore);
            item.setOnClickListener(restore);
            plus.setOnClickListener(restore);
            View.OnLongClickListener resetReaction = anchor -> {
                if (!canOpenReset()) return false;
                showSettingReset(anchor, () -> resetAction(GESTURE_REACTION));
                return true;
            };
            row.setOnLongClickListener(resetReaction);
            item.setOnLongClickListener(resetReaction);
            plus.setOnLongClickListener(resetReaction);
            additions.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        for (Entry e : currentEntries()) {
            if (indexOfAction(e.key) >= 0) continue;
            CenteredRow row = new CenteredRow(getContext());
            CenteredMenuItem item = row.item;
            item.setTextAndIcon(displayLabel(e, chatOverflow()), e.icon);
            int key = isDangerousAction(e.key)
                    ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem;
            item.setColorKeys(key, key == Theme.key_text_RedRegular ? key : Theme.key_actionBarDefaultSubmenuItemIcon);
            row.bindGestures(e.key, false);
            TextView plus = text("+", 26, color(Theme.key_windowBackgroundWhiteBlueText));
            plus.setGravity(Gravity.CENTER);
            plus.setTag(TRANSFER_GLYPH);
            row.addRight(plus, 28);
            View.OnClickListener add = v -> {
                if (sectionChanging || modeChanging || indexOfAction(e.key) >= 0) return;
                int position = active.size() + (reactionInPreview() && !reactionsBelow(posts) ? 1 : 0);
                animateActionTransfer(e.key, false, position, () -> {
                    active.add(e);
                    save();
                    adapter.notifyItemInserted(position);
                    if (position > 0) adapter.notifyItemChanged(position - 1);
                    rebuildAdditions();
                });
            };
            row.setOnClickListener(add);
            item.setOnClickListener(add);
            plus.setOnClickListener(add);
            View.OnLongClickListener resetEntry = anchor -> {
                if (!canOpenReset()) return false;
                showSettingReset(anchor, () -> resetAction(e.key));
                return true;
            };
            row.setOnLongClickListener(resetEntry);
            item.setOnLongClickListener(resetEntry);
            plus.setOnLongClickListener(resetEntry);
            additions.addView(row, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        if (additions.getChildCount() == 0) {
            TextView empty = text(tr("Все пункты добавлены", "All actions added"), 14, color(Theme.key_dialogTextGray2));
            empty.setGravity(Gravity.CENTER);
            empty.setTag("morph:empty");
            additions.addView(empty, new LinearLayout.LayoutParams(-1, dp(48)));
        }
        groupAvailableActions();
        scheduleAdditionsRestore();
        root.requestLayout();
    }

    private void groupAvailableActions() {
        int count = additions.getChildCount();
        if (count == 0) return;
        View[] rows = new View[count];
        int[] heights = new int[count];
        for (int i = 0; i < count; i++) {
            rows[i] = additions.getChildAt(i);
            heights[i] = rows[i].getLayoutParams().height;
        }
        // Keep the native action-row geometry and tags used by transferMorph.
        // Only the shared group surface and standard spacing are added.
        OriGramSettingsCapsules.wrap(additions, provider, null, rows);
        for (int i = 0; i < count; i++) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) rows[i].getLayoutParams();
            params.height = heights[i];
            rows[i].setLayoutParams(params);
        }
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
            iconView.setTag("morph:menu-icon");
            iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(iconView, new LinearLayout.LayoutParams(dp(24), dp(24)));
            labelView = text("", 15, color(Theme.key_actionBarDefaultSubmenuItem));
            labelView.setTag("morph:menu-title");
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
            android.graphics.drawable.Drawable glyph = OriGramMenuGlyphs.create(icon);
            if (glyph != null) {
                iconView.setImageDrawable(glyph);
            } else {
                OriGramInlineLabelIcon.setImage(iconView, icon);
            }
            iconView.setVisibility(icon == 0 ? GONE : VISIBLE);
            setContentDescription(title);
        }

        void setCompact(boolean compact) {
            labelView.setVisibility(compact ? GONE : VISIBLE);
            iconView.setContentDescription(compact ? labelView.getText() : null);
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
        boolean compact, twoLine;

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
            setTag("morph:action:" + key);
            int others = gestureMarkers(key, false), own = gestureMarkers(key, true);
            leftGesture.bind(others, own, animate);
            doubleGesture.bind(others, own, animate);
            rightGesture.bind(others, own, animate);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, heightSpec);
            int side = Math.max(leftSide.getMeasuredWidth(), rightSide.getMeasuredWidth());
            int available = getMeasuredWidth() - getPaddingLeft() - getPaddingRight();
            int center = compact ? twoLine ? Math.max(0, available)
                    : Math.max(0, available - leftSide.getMeasuredWidth() - rightSide.getMeasuredWidth() - dp(4))
                    : Math.max(0, available - side * 2 - dp(4));
            item.measure(MeasureSpec.makeMeasureSpec(center, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(dp(twoLine ? 30 : 48), MeasureSpec.EXACTLY));
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            if (!twoLine) {
                leftSide.setScaleX(1f); leftSide.setScaleY(1f);
                rightSide.setScaleX(1f); rightSide.setScaleY(1f);
                if (compact) {
                    // Center the action icon whenever possible; only move it
                    // away from the center if the side controls require space.
                    int l = leftSide.getRight() + dp(2);
                    int r = rightSide.getLeft() - dp(2);
                    int w = Math.min(item.getMeasuredWidth(), Math.max(0, r - l));
                    int x = Math.max(l, Math.min(r - w, (getWidth() - w) / 2));
                    item.layout(x, 0, x + w, getHeight());
                }
                return;
            }
            int width = getWidth(), height = getHeight(), w = item.getMeasuredWidth();
            item.layout((width - w) / 2, dp(3), (width + w) / 2, dp(33));
            int lw = leftSide.getMeasuredWidth(), rw = rightSide.getMeasuredWidth();
            int y = height - dp(40);
            float scale = Math.min(.82f, (width - dp(8)) / (float) Math.max(1, lw + rw));
            leftSide.layout(dp(3), y, dp(3) + lw, y + dp(48));
            rightSide.layout(width - dp(3) - rw, y, width - dp(3), y + dp(48));
            leftSide.setPivotX(0); rightSide.setPivotX(rw);
            leftSide.setPivotY(dp(24)); rightSide.setPivotY(dp(24));
            leftSide.setScaleX(scale); leftSide.setScaleY(scale);
            rightSide.setScaleX(scale); rightSide.setScaleY(scale);
        }
    }

    private final class PreviewRow extends CenteredRow implements OriGramControlMorph.ShapedRow {
        private final GradientDrawable surface = rounded(OriGramSettingsCapsules.controlSurfaceColor(provider), 0);
        private float topRadius, bottomRadius;
        private boolean artworkOnly, firstCell = true, lastCell = true;
        private float liftProgress;
        private ValueAnimator liftAnimator;
        private final Paint rowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint swipePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float quickOffset, quickReady;
        private ValueAnimator quickReturn;
        PreviewRow(Context context) { super(context); }

        void updateQuickSwipe(float dx, float dy) {
            if (quickReturn != null) {
                quickReturn.cancel();
                quickReturn = null;
            }
            // Keep the logical row and popup anchor stationary. Only the artwork moves,
            // clipped to the cell, so grouped actions cannot cover their neighbours.
            float limit = Math.min(dp(64), getWidth() * .45f);
            quickOffset = Math.max(-limit, Math.min(limit, dx));
            quickReady = Math.abs(dx) >= dp(24) && Math.abs(dx) > Math.abs(dy) * 1.3f ? 1f : 0f;
            invalidate();
        }

        void finishQuickSwipe(boolean animate) {
            if (quickReturn != null) {
                quickReturn.cancel();
                quickReturn = null;
            }
            if (!animate || quickOffset == 0f || !OriGramPressMotion.canAnimate(this)) {
                quickOffset = quickReady = 0f;
                invalidate();
                return;
            }
            final float from = quickOffset, ready = quickReady;
            ValueAnimator motion = ValueAnimator.ofFloat(1f, 0f);
            quickReturn = motion;
            motion.setDuration(200L);
            motion.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            motion.addUpdateListener(a -> {
                if (quickReturn != motion) return;
                float p = (Float) a.getAnimatedValue();
                quickOffset = from * p;
                quickReady = ready * p;
                invalidate();
            });
            motion.start();
        }

        void setLifted(boolean lifted, boolean animate) {
            ValueAnimator previous = liftAnimator;
            liftAnimator = null;
            if (previous != null) previous.cancel();
            float target = lifted ? 1f : 0f;
            if (!animate || !OriGramPressMotion.canAnimate(this) || liftProgress == target) {
                applyLift(target);
                return;
            }
            ValueAnimator motion = ValueAnimator.ofFloat(liftProgress, target);
            liftAnimator = motion;
            motion.setDuration(lifted ? 140L : 180L);
            motion.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
            motion.addUpdateListener(a -> {
                if (liftAnimator == motion) applyLift((Float) a.getAnimatedValue());
            });
            motion.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (liftAnimator != motion) return;
                    liftAnimator = null;
                    applyLift(target);
                }
            });
            motion.start();
        }

        private void applyLift(float progress) {
            liftProgress = progress;
            float scale = 1f - .18f * progress;
            setScaleX(scale);
            setScaleY(scale);
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            finishQuickSwipe(false);
            setLifted(false, false);
            super.onDetachedFromWindow();
        }
        void setHorizontalCell(boolean grouped, boolean first, boolean last, boolean stacked) {
            compact = grouped;
            twoLine = grouped && stacked;
            firstCell = first;
            lastCell = last;
            item.setCompact(grouped);
            setPadding(dp(grouped ? 2 : 6), 0, dp(grouped ? 2 : 6), 0);
        }
        void setCorners(float top, float bottom) {
            topRadius = top;
            bottomRadius = bottom;
            float tl = firstCell ? top : 0, tr = lastCell ? top : 0;
            float bl = firstCell ? bottom : 0, br = lastCell ? bottom : 0;
            surface.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
            invalidate();
        }
        @Override public float morphTopRadius() { return topRadius; }
        @Override public float morphBottomRadius() { return bottomRadius; }
        @Override public int morphSurface() { return OriGramSettingsCapsules.controlSurfaceColor(provider); }
        @Override public void setMorphArtworkOnly(boolean value) { artworkOnly = value; }
        @Override protected void dispatchDraw(Canvas canvas) {
            int swipeSave = -1;
            if (!artworkOnly && quickOffset != 0f) {
                swipeSave = canvas.save();
                canvas.clipRect(0, 0, getWidth(), getHeight());
                float reveal = Math.abs(quickOffset);
                float edge = quickOffset > 0 ? 0f : getWidth() - reveal;
                int accent = color(Theme.key_featuredStickers_addButton);
                swipePaint.setStyle(Paint.Style.FILL);
                swipePaint.setColor(ColorUtils.blendARGB(morphSurface(), accent, .10f + .12f * quickReady));
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), dp(12), dp(12), swipePaint);
                float size = Math.min(dp(24), reveal);
                int tint = ColorUtils.blendARGB(color(Theme.key_dialogTextGray2), accent, quickReady);
                drawGesture(canvas, swipePaint, quickOffset > 0 ? GESTURE_RIGHT : GESTURE_LEFT,
                        edge + (reveal - size) / 2f, (getHeight() - size) / 2f, size,
                        ColorUtils.setAlphaComponent(tint, Math.round(255f * Math.min(1f, reveal / dp(16)))));
                canvas.translate(quickOffset, 0);
            }
            if (!artworkOnly) {
                float radius = dp(20);
                float tl = (firstCell ? topRadius : 0) * (1f - liftProgress) + radius * liftProgress;
                float tr = (lastCell ? topRadius : 0) * (1f - liftProgress) + radius * liftProgress;
                float bl = (firstCell ? bottomRadius : 0) * (1f - liftProgress) + radius * liftProgress;
                float br = (lastCell ? bottomRadius : 0) * (1f - liftProgress) + radius * liftProgress;
                surface.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
                surface.setColor(morphSurface());
                surface.setBounds(0, 0, getWidth(), getHeight());
                surface.draw(canvas);
            }
            super.dispatchDraw(canvas);
            if (compact && !lastCell) {
                rowPaint.setColor(ColorUtils.setAlphaComponent(color(Theme.key_dialogTextGray2), 85));
                rowPaint.setStrokeWidth(dp(1));
                canvas.drawLine(getWidth() - dp(1), dp(10), getWidth() - dp(1), getHeight() - dp(10), rowPaint);
            }
            if (!artworkOnly && groupCandidate != null && ("morph:action:" + groupCandidate).equals(getTag())) {
                OriGramReorderFollow.drawDropOutline(canvas, rowPaint, this,
                        color(Theme.key_featuredStickers_addButton), dp(2), dp(14));
            }
            if (swipeSave != -1) canvas.restoreToCount(swipeSave);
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
            ((PreviewRow) holder.itemView).finishQuickSwipe(false);
            ((PreviewRow) holder.itemView).setLifted(false, false);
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
            remove.setTag(TRANSFER_GLYPH);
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
            View.OnLongClickListener holdToDrag = v -> {
                int pos = holder.getAdapterPosition();
                if (sectionChanging || modeChanging || gestureMode || groupingDrag != null
                        || pos == RecyclerView.NO_POSITION || isReactionPosition(pos)) return false;
                drag.startDrag(holder);
                return groupingDrag == holder;
            };
            // Both the central label/icon and unused space in the row are valid
            // hold targets. The grip and remove button keep their own listeners.
            item.setOnLongClickListener(holdToDrag);
            row.setOnLongClickListener(holdToDrag);
            item.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (gestureMode && selectedGesture >= 0 && pos != RecyclerView.NO_POSITION) {
                    if (isReactionPosition(pos)) assignGesture(GESTURE_REACTION);
                    else if (activeIndex(pos) >= 0 && activeIndex(pos) < active.size()) assignGesture(active.get(activeIndex(pos)).key);
                }
            });
            // The row's long press remains reorder; the separate remove control
            // owns reset without stealing the drag gesture.
            remove.setOnLongClickListener(anchor -> {
                int pos = holder.getAdapterPosition();
                if (!canOpenReset() || gestureMode || pos == RecyclerView.NO_POSITION) return false;
                String key = isReactionPosition(pos) ? GESTURE_REACTION : keyAt(pos);
                if (key == null) return false;
                showSettingReset(anchor, () -> resetAction(key));
                return true;
            });
            remove.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (sectionChanging || modeChanging || gestureMode || pos == RecyclerView.NO_POSITION) return;
                boolean reaction = isReactionPosition(pos);
                int index = activeIndex(pos);
                if (!reaction && (index < 0 || index >= active.size() || active.size() <= 1)) return;
                String action = reaction ? GESTURE_REACTION : active.get(index).key;
                animateActionTransfer(action, true, -1, () -> {
                    if (reaction) {
                        prefs(posts).edit().putBoolean(REACTION_HIDDEN, true).apply();
                    } else {
                        active.remove(index);
                        save();
                    }
                    notifyItemRemoved(pos);
                    if (pos > 0) notifyItemChanged(pos - 1);
                    if (pos < getItemCount()) notifyItemChanged(pos);
                    rebuildAdditions();
                });
            });
            return holder;
        }
        private boolean needsTwoLines(int first, int last) {
            int count = last - first + 1;
            if (count < 2) return false;
            int width = preview.getWidth();
            if (width <= 0) width = Math.max(dp(180), Math.min(dp(432),
                    getContext().getResources().getDisplayMetrics().widthPixels - dp(8)));
            int cellWidth = width / count;
            // All cells in a band share one height. Reserve the full-size
            // primary icon, both functional controls, and active gesture slots.
            for (int i = first; i <= last; i++) {
                String action = active.get(i).key;
                int markers = Integer.bitCount(gestureMarkers(action, false))
                        + Integer.bitCount(gestureMarkers(action, true));
                int controls = gestureMode ? 0 : dp(26) + dp(28);
                if (cellWidth < dp(24) + controls + markers * dp(17) + dp(12)) return true;
            }
            return false;
        }

        @Override public void onBindViewHolder(Holder holder, int position) {
            boolean reaction = isReactionPosition(position);
            int index = activeIndex(position);
            Entry e = reaction ? null : active.get(index);
            holder.item.setTextAndIcon(reaction ? tr("Реакция", "Reaction") : displayLabel(e, chatOverflow()),
                    reaction ? R.drawable.smiles_tab_smiles : e.icon);
            int key = !reaction && (isDangerousAction(e.key)) ? Theme.key_text_RedRegular : Theme.key_actionBarDefaultSubmenuItem;
            holder.item.setColorKeys(key, key == Theme.key_text_RedRegular ? key : Theme.key_actionBarDefaultSubmenuItemIcon);
            int first = reaction ? index : groupStart(index), last = reaction ? index : groupEnd(index);
            boolean compact = !reaction && first != last;
            PreviewRow row = (PreviewRow) holder.itemView;
            if (holder.boundSection != section || !(reaction ? GESTURE_REACTION : e.key).equals(holder.boundAction)) {
                row.finishQuickSwipe(false);
            }
            boolean stacked = compact && needsTwoLines(first, last);
            row.setHorizontalCell(compact, !compact || index == first, !compact || index == last, stacked);
            float corner = dp(12);
            float top = reaction || first == 0 ? corner : 0;
            float bottom = reaction || last == active.size() - 1 ? corner : 0;
            row.setCorners(top, bottom);
            RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) holder.itemView.getLayoutParams();
            int height = dp(stacked ? 64 : 48);
            if (lp.height != height) { lp.height = height; holder.itemView.setLayoutParams(lp); }
            int topMargin = reaction && reactionsBelow(posts) ? dp(6) : 0;
            int bottomMargin = reaction && !reactionsBelow(posts) ? dp(6) : 0;
            if (lp.topMargin != topMargin || lp.bottomMargin != bottomMargin) {
                lp.topMargin = topMargin; lp.bottomMargin = bottomMargin;
                holder.itemView.setLayoutParams(lp);
            }
            holder.grip.bind(reaction, reaction && reactionsBelow(posts));
            boolean sameAction = !sectionChanging && !modeChanging && holder.boundSection == section
                    && (reaction ? GESTURE_REACTION : e.key).equals(holder.boundAction) && holder.itemView.isAttachedToWindow();
            animateRowControls(holder, sameAction, reaction || active.size() > 1);
            holder.remove.setEnabled(!gestureMode && (reaction || active.size() > 1));
            holder.item.setAlpha(gestureMode && selectedGesture >= 0 && !reaction && !canAssignToSelectedSide(e) ? .35f : 1f);
            String action = reaction ? GESTURE_REACTION : e.key;
            int others = gestureMarkers(action, false), own = gestureMarkers(action, true);
            boolean animate = sameAction;
            holder.itemView.setTag("morph:action:" + action);
            holder.boundAction = action;
            holder.boundSection = section;
            holder.leftGesture.bind(others, own, animate);
            holder.doubleGesture.bind(others, own, animate);
            holder.rightGesture.bind(others, own, animate);
        }
    }
}
