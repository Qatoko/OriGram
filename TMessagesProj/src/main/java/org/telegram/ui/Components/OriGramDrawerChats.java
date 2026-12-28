package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;

/** Opt-in, bounded local history. Keys use the actual account owner, not a reusable account slot. */
public final class OriGramDrawerChats {
    private OriGramDrawerChats() {}
    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_drawer_recent", 0);
    }
    private static String owner(int account) {
        long id = UserConfig.getInstance(account).getClientUserId();
        return id == 0 ? null : "user_" + id;
    }
    private static int dp(float v) { return AndroidUtilities.dp(v); }

    public static int limit(int account) {
        String owner = owner(account);
        if (owner == null) return 0;
        int n = prefs().getInt(owner + "_limit", 0);
        return n == 3 || n == 5 || n == 10 ? n : 0;
    }

    public static void setLimit(int account, int value) {
        String owner = owner(account);
        if (owner == null) return;
        int n = value == 3 || value == 5 || value == 10 ? value : 0;
        SharedPreferences.Editor edit = prefs().edit().putInt(owner + "_limit", n);
        if (n == 0) edit.remove(owner + "_history");
        else edit.putString(owner + "_history", encode(read(owner), n));
        edit.apply();
    }

    public static int unreadLimit(int account) {
        String owner = owner(account);
        if (owner == null) return 0;
        int n = prefs().getInt(owner + "_unread_limit", 0);
        return n == 3 || n == 5 || n == 10 ? n : 0;
    }

    public static void setUnreadLimit(int account, int value) {
        String owner = owner(account);
        if (owner == null) return;
        int n = value == 3 || value == 5 || value == 10 ? value : 0;
        prefs().edit().putInt(owner + "_unread_limit", n).apply();
    }

    public static int draftLimit(int account) {
        String owner = owner(account);
        if (owner == null) return 0;
        int n = prefs().getInt(owner + "_draft_limit", 0);
        return n == 3 || n == 5 || n == 10 ? n : 0;
    }

    public static void setDraftLimit(int account, int value) {
        String owner = owner(account);
        if (owner == null) return;
        int n = value == 3 || value == 5 || value == 10 ? value : 0;
        prefs().edit().putInt(owner + "_draft_limit", n).apply();
    }

    /** One ephemeral projection for the block and the indicators on other shortcuts. */
    static java.util.Map<Long, Integer> draftDates(int account, java.util.Collection<Long> localDrafts) {
        MediaDataController media = MediaDataController.getInstance(account);
        androidx.collection.LongSparseArray<androidx.collection.LongSparseArray<TLRPC.DraftMessage>> drafts = media.getDrafts();
        java.util.HashMap<Long, Integer> dates = new java.util.HashMap<>();
        for (int i = 0; i < drafts.size(); i++) {
            long did = drafts.keyAt(i);
            TLRPC.DraftMessage draft = media.getDraft(did, 0);
            if (!OriGramNativeDraftInventory.visibleText(draft)
                    || chatArguments(account, did) == null) continue;
            dates.put(did, draft.date);
        }
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user != 0) {
            for (MediaDataController.DraftVoice voice : media.getOriGramDraftVoices().values()) {
                if (voice == null || voice.oriGramOwner != user || voice.oriGramTopic != 0
                        || dates.containsKey(voice.oriGramDialog)
                        || chatArguments(account, voice.oriGramDialog) == null) continue;
                // Native voice records have no reliable modification date.
                // Keep them after dated text drafts; never guess from audio paths or IDs.
                dates.put(voice.oriGramDialog, Integer.MIN_VALUE);
            }
        }
        for (long did : localDrafts) {
            if (dates.containsKey(did) || chatArguments(account, did) == null) continue;
            dates.put(did, Integer.MIN_VALUE);
        }
        return dates;
    }

    /** Read lightweight draft headers for the existing editor, without exposing content. */
    public static void loadPreviewDraftDialogs(int account, java.util.function.Consumer<java.util.Set<Long>> callback) {
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user == 0) {
            callback.accept(java.util.Collections.emptySet());
            return;
        }
        MediaDataController.getInstance(account).loadDraftsIfNeed();
        OriGramDraftInventory.loadShortcutDialogs(account, local -> {
            if (UserConfig.getInstance(account).getClientUserId() != user) {
                callback.accept(java.util.Collections.emptySet());
                return;
            }
            callback.accept(new java.util.HashSet<>(draftDates(account,
                    local == null ? java.util.Collections.emptySet() : local).keySet()));
        });
    }

    /** Apply the same status artwork to an existing editor cell. */
    public static void applyPreviewDraftState(View view, java.util.Set<Long> ids) {
        if (view instanceof ChatCell) ((ChatCell) view).refreshState(ids);
    }

    static ArrayList<Long> drafts(int account, java.util.Map<Long, Integer> dates) {
        ArrayList<Long> ids = new ArrayList<>();
        int max = draftLimit(account);
        if (max == 0) return ids;
        java.util.HashSet<Long> pinned = new java.util.HashSet<>(pinned(account));
        for (long did : dates.keySet()) if (!pinned.contains(did)) ids.add(did);
        ids.sort((a, b) -> {
            int byDate = Integer.compare(dates.get(b), dates.get(a));
            return byDate != 0 ? byDate : Long.compare(a, b);
        });
        if (ids.size() > max) ids.subList(max, ids.size()).clear();
        return ids;
    }

    public static ArrayList<Long> unread(int account) {
        return unread(account, java.util.Collections.emptySet());
    }

    static ArrayList<Long> unread(int account, java.util.Collection<Long> excluded) {
        ArrayList<Long> result = new ArrayList<>();
        int max = unreadLimit(account);
        if (max == 0) return result;
        MessagesController controller = MessagesController.getInstance(account);
        java.util.HashSet<Long> seen = new java.util.HashSet<>(pinned(account));
        seen.addAll(excluded);
        // Keep the native dialog order and avoid repeating pinned shortcuts.
        for (int folder : new int[]{0, 1}) {
            ArrayList<TLRPC.Dialog> dialogs = controller.getDialogs(folder);
            if (dialogs == null) continue;
            for (TLRPC.Dialog dialog : dialogs) {
                if (dialog == null || dialog.unread_count <= 0 && !dialog.unread_mark
                        || !seen.add(dialog.id) || chatArguments(account, dialog.id) == null) continue;
                result.add(dialog.id);
                if (result.size() >= max) return result;
            }
        }
        return result;
    }

    public static final int MAX_PINNED = 20;

    private static ArrayList<Long> read(String owner) {
        return readIds(owner, "_history", 10);
    }

    private static ArrayList<Long> readIds(String owner, String suffix, int max) {
        ArrayList<Long> ids = new ArrayList<>();
        if (owner == null) return ids;
        for (String token : prefs().getString(owner + suffix, "").split(",")) {
            try {
                long id = Long.parseLong(token);
                if (id != 0 && !ids.contains(id)) ids.add(id);
            } catch (NumberFormatException ignored) {}
            if (ids.size() >= max) break;
        }
        return ids;
    }

    private static String encode(ArrayList<Long> ids, int max) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(ids.size(), max); i++) {
            if (i > 0) text.append(',');
            text.append(ids.get(i));
        }
        return text.toString();
    }

    public static ArrayList<Long> pinned(int account) {
        return readIds(owner(account), "_pinned", MAX_PINNED);
    }

    public static boolean canPin(int account, long did) {
        ArrayList<Long> ids = pinned(account);
        return owner(account) != null && ids.size() < MAX_PINNED && !ids.contains(did)
                && chatArguments(account, did) != null;
    }

    public static boolean pin(int account, long did) {
        if (!canPin(account, did)) return false;
        String owner = owner(account);
        if (owner == null) return false;
        ArrayList<Long> ids = pinned(account);
        ids.add(did);
        prefs().edit().putString(owner + "_pinned", encode(ids, MAX_PINNED)).apply();
        return true;
    }

    public static void unpin(int account, long did) {
        String owner = owner(account);
        if (owner == null) return;
        ArrayList<Long> ids = pinned(account);
        if (ids.remove(Long.valueOf(did)))
            prefs().edit().putString(owner + "_pinned", encode(ids, MAX_PINNED)).apply();
    }

    public static void resetPinned(int account) {
        String owner = owner(account);
        if (owner != null) prefs().edit().remove(owner + "_pinned").apply();
    }

    public static Bundle chatArguments(int account, long did) {
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.Dialog dialog = controller.dialogs_dict.get(did);
        if (dialog == null || dialog instanceof TLRPC.TL_dialogFolder || DialogObject.isEncryptedDialog(did)
                || controller.isPromoDialog(did, false) || controller.isNewsOnlyDialog(did)) return null;
        Bundle args = new Bundle();
        if (DialogObject.isUserDialog(did)) {
            TLRPC.User user = controller.getUser(did);
            if (user == null || UserObject.isDeleted(user)
                    || !TextUtils.isEmpty(controller.getRestrictionReason(user.restriction_reason))) return null;
            args.putLong("user_id", did);
        } else if (DialogObject.isChatDialog(did)) {
            TLRPC.Chat chat = controller.getChat(-did);
            if (chat == null || ChatObject.isNotInChat(chat) || ChatObject.isForum(chat)
                    || ChatObject.isMonoForum(chat) || ChatObject.isCommunity(chat) || chat.migrated_to != null
                    || !TextUtils.isEmpty(controller.getRestrictionReason(chat.restriction_reason))) return null;
            args.putLong("chat_id", -did);
        } else return null;
        return args;
    }

    public static void recordVisit(int account, long did) {
        int max = limit(account);
        if (max == 0 || chatArguments(account, did) == null) return;
        String owner = owner(account);
        if (owner == null) return;
        ArrayList<Long> ids = read(owner);
        if (!ids.isEmpty() && ids.get(0) == did) return;
        ids.remove(Long.valueOf(did));
        ids.add(0, did);
        prefs().edit().putString(owner + "_history", encode(ids, max)).apply();
    }

    public static boolean hasHistory(int account) {
        return !read(owner(account)).isEmpty();
    }

    public static boolean forgetRecent(int account, long did) {
        String owner = owner(account);
        if (owner == null) return false;
        ArrayList<Long> ids = read(owner);
        if (!ids.remove(Long.valueOf(did))) return false;
        prefs().edit().putString(owner + "_history", encode(ids, limit(account))).apply();
        return true;
    }

    public static void clearHistory(int account) {
        String owner = owner(account);
        if (owner != null) prefs().edit().remove(owner + "_history").apply();
    }

    public static boolean hasRecentVisit(int account, long did) {
        return read(owner(account)).contains(did);
    }

    public static ArrayList<Long> recent(int account) {
        return recent(account, java.util.Collections.emptySet());
    }

    static ArrayList<Long> recent(int account, java.util.Collection<Long> excluded) {
        ArrayList<Long> ids = new ArrayList<>();
        int max = limit(account);
        if (max == 0) return ids;
        ArrayList<Long> pinned = pinned(account);
        for (long did : read(owner(account))) {
            if (!pinned.contains(did) && !excluded.contains(did) && chatArguments(account, did) != null)
                ids.add(did);
            if (ids.size() >= max) break;
        }
        return ids;
    }

    private static View unreadBadge(Context context, Theme.ResourcesProvider provider,
                                    MessagesController controller, long did, TLRPC.Dialog dialog,
                                    boolean compact) {
        if (dialog == null || dialog.unread_count <= 0 && !dialog.unread_mark) return null;
        int color = Theme.getColor(controller.isDialogMuted(did, 0)
                ? Theme.key_chats_unreadCounterMuted : Theme.key_chats_unreadCounter, provider);
        if (dialog.unread_count <= 0) {
            View dot = new View(context);
            dot.setBackground(Theme.createRoundRectDrawable(dp(5), color));
            dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            return dot;
        }
        TextView badge = new TextView(context);
        badge.setText(dialog.unread_count > 99 ? "99+" : String.valueOf(dialog.unread_count));
        badge.setTextColor(Theme.getColor(Theme.key_chats_unreadCounterText, provider));
        badge.setTypeface(AndroidUtilities.bold());
        badge.setTextSize(compact ? 10 : 12);
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true);
        badge.setIncludeFontPadding(false);
        badge.setMinWidth(dp(compact ? 17 : 22));
        badge.setPadding(dp(4), 0, dp(4), 0);
        badge.setBackground(Theme.createRoundRectDrawable(dp(11), color));
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return badge;
    }

    /** Existing cells keep their avatar, click listener and position when unread state changes. */
    static final class ChatCell extends LinearLayout {
        private final Theme.ResourcesProvider provider;
        private final int account;
        private final long did;
        private final boolean compact;
        private FrameLayout avatarGroup;
        private View badge;
        private ImageView muteIcon, draftIcon;
        private String name;
        private int lastCount = -1;
        private TextView title;
        private boolean lastDraft, lastShowDraft, lastShowUnread, lastShowMute;
        private boolean lastMark, lastMuted;

        ChatCell(Context context, Theme.ResourcesProvider provider, int account, long did, boolean compact) {
            super(context);
            this.provider = provider;
            this.account = account;
            this.did = did;
            this.compact = compact;
        }

        void refreshUnread() {
            refreshState(false);
        }

        void refreshState(java.util.Set<Long> drafts) {
            refreshState(drafts.contains(did));
        }

        void refreshState(boolean draft) {
            MessagesController controller = MessagesController.getInstance(account);
            TLRPC.Dialog dialog = controller.dialogs_dict.get(did);
            int count = dialog == null ? 0 : Math.max(0, dialog.unread_count);
            boolean marked = dialog != null && dialog.unread_mark;
            boolean muted = dialog != null && did != UserConfig.getInstance(account).getClientUserId()
                    && controller.isDialogMuted(did, 0);
            boolean showDraft = draft && OriGramDrawerItems.draftIndicator();
            boolean showMute = muted && OriGramDrawerItems.muteIndicator();
            boolean showUnread = OriGramDrawerItems.unreadBadges();
            // The accessibility description still reflects actual dialog state.
            if (lastCount == count && lastMark == marked && lastMuted == muted && lastDraft == draft
                    && lastShowDraft == showDraft && lastShowUnread == showUnread && lastShowMute == showMute) return;
            if (lastCount < 0 || lastShowDraft != showDraft) updateDraftStyle(showDraft);
            lastDraft = draft;
            lastShowDraft = showDraft;
            boolean badgeChanged = lastCount != count || lastMark != marked
                    || lastShowUnread != showUnread || (count > 0 || marked) && lastMuted != muted;
            lastShowUnread = showUnread;
            lastShowMute = showMute;
            lastCount = count;
            lastMark = marked;
            lastMuted = muted;
            updateMuteIcon(showMute);
            if (badgeChanged) {
                if (badge != null) {
                    if (compact) avatarGroup.removeView(badge);
                    else removeView(badge);
                }
                badge = showUnread ? unreadBadge(getContext(), provider, controller, did, dialog, compact) : null;
                if (badge != null) {
                    boolean dot = count == 0;
                    if (compact) {
                        avatarGroup.addView(badge, new FrameLayout.LayoutParams(
                                dot ? dp(10) : -2, dp(dot ? 10 : 17), Gravity.TOP | Gravity.RIGHT));
                    } else {
                        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                                dot ? dp(10) : -2, dp(dot ? 10 : 22));
                        params.setMarginStart(dp(8));
                        addView(badge, params);
                    }
                }
            }
            String description = count == 0 && !marked ? name : name + ", " + (count > 0
                    ? LocaleController.formatPluralString("NewMessages", count)
                    : LocaleController.getString(R.string.OriGramDrawerMarkedUnread));
            if (muted) description += ", " + LocaleController.getString(R.string.OriGramDrawerMutedStatus);
            if (draft) description += ", " + LocaleController.getString(R.string.OriGramDrawerHasDraft);
            setContentDescription(description);
        }

        /** A neutral compose glyph indicates pending content without exposing draft text. */
        private void updateDraftStyle(boolean draft) {
            if (compact) {
                if (!draft) {
                    if (draftIcon != null) {
                        avatarGroup.removeView(draftIcon);
                        draftIcon = null;
                    }
                    return;
                }
                if (draftIcon == null) {
                    draftIcon = new ImageView(getContext());
                    draftIcon.setImageResource(R.drawable.filled_fab_compose_32);
                    draftIcon.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
                    draftIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                    draftIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    draftIcon.setBackground(Theme.createRoundRectDrawable(dp(8),
                            Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
                    draftIcon.setPadding(dp(2), dp(2), dp(2), dp(2));
                    avatarGroup.addView(draftIcon, new FrameLayout.LayoutParams(
                            dp(16), dp(16), Gravity.BOTTOM | Gravity.RIGHT));
                }
                return;
            }
            if (title == null) return;
            android.graphics.drawable.Drawable glyph = null;
            if (draft) {
                glyph = getContext().getDrawable(R.drawable.filled_fab_compose_32);
                if (glyph != null) {
                    glyph = glyph.mutate();
                    glyph.setTint(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
                    glyph.setBounds(0, 0, dp(14), dp(14));
                }
            }
            title.setCompoundDrawablePadding(dp(5));
            title.setCompoundDrawablesRelative(null, null, glyph, null);
        }

        /** Keep the notification state visible even when there are no unread messages. */
        private void updateMuteIcon(boolean muted) {
            if (!muted) {
                if (muteIcon != null) {
                    if (compact) avatarGroup.removeView(muteIcon);
                    else removeView(muteIcon);
                    muteIcon = null;
                }
                return;
            }
            if (muteIcon != null) return;
            muteIcon = new ImageView(getContext());
            muteIcon.setImageResource(R.drawable.msg_mute);
            muteIcon.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider));
            muteIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            muteIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (compact) {
                muteIcon.setBackground(Theme.createRoundRectDrawable(dp(8),
                        Theme.getColor(Theme.key_windowBackgroundWhite, provider)));
                muteIcon.setPadding(dp(2), dp(2), dp(2), dp(2));
                avatarGroup.addView(muteIcon, new FrameLayout.LayoutParams(
                        dp(16), dp(16), Gravity.BOTTOM | Gravity.LEFT));
            } else {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(18), dp(18));
                params.setMarginStart(dp(6));
                // After the name, before the unread counter if it exists.
                addView(muteIcon, badge == null ? getChildCount() : indexOfChild(badge), params);
            }
        }
    }

    public static View createRow(Context context, Theme.ResourcesProvider provider, int account,
                                 long did, Runnable action) {
        return createCell(context, provider, account, did, false, action);
    }

    public static View createCell(Context context, Theme.ResourcesProvider provider, int account,
                                 long did, boolean compact, Runnable action) {
        if (chatArguments(account, did) == null) return null;
        MessagesController controller = MessagesController.getInstance(account);
        ChatCell row = new ChatCell(context, provider, account, did, compact);
        boolean captions = compact && OriGramDrawerItems.horizontalCaptions();
        row.setOrientation(captions ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(compact ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        row.setPadding(dp(compact ? 4 : 12), dp(6), dp(compact ? 4 : 12), dp(6));
        row.setMinimumHeight(dp(OriGramDrawerContent.cellHeightDp(compact)));
        row.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(18), 0,
                Theme.getColor(Theme.key_listSelector, provider), 0xFF000000));
        BackupImageView avatar = new BackupImageView(context);
        avatar.setRoundRadius(dp(18));
        avatar.getImageReceiver().setCurrentAccount(account);
        AvatarDrawable placeholder = new AvatarDrawable();
        String name;
        if (DialogObject.isUserDialog(did)) {
            TLRPC.User user = controller.getUser(did);
            if (user == null) return null;
            placeholder.setInfo(account, user);
            avatar.setForUserOrChat(user, placeholder);
            name = UserObject.isUserSelf(user) ? LocaleController.getString(R.string.SavedMessages)
                    : UserObject.getUserName(user);
        } else {
            TLRPC.Chat chat = controller.getChat(-did);
            if (chat == null) return null;
            placeholder.setInfo(account, chat);
            avatar.setForUserOrChat(chat, placeholder);
            name = chat.title;
        }
        avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (compact) {
            // Fixed geometry avoids moving avatars when the count appears or disappears.
            row.avatarGroup = new FrameLayout(context);
            row.avatarGroup.addView(avatar, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
            row.addView(row.avatarGroup, new LinearLayout.LayoutParams(dp(48), dp(36)));
        } else {
            row.addView(avatar, new LinearLayout.LayoutParams(dp(36), dp(36)));
        }
        if (!compact || captions) {
            TextView title = new TextView(context);
            row.title = title;
            title.setText(name);
            title.setTextSize(captions ? 11 : 15);
            title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
            title.setGravity(captions ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            title.setMaxLines(captions ? 2 : 1);
            title.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = captions ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f);
            if (captions) lp.topMargin = dp(3);
            else lp.leftMargin = dp(12);
            title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(title, lp);
        }
        row.name = name;
        row.refreshUnread();
        if (action != null) {
            if (compact && android.os.Build.VERSION.SDK_INT >= 26) row.setTooltipText(name);
            row.setFocusable(true);
            row.setOnClickListener(v -> action.run());
        }
        return row;
    }
}
