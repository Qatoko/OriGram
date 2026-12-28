package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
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

    public static ArrayList<Long> recent(int account) {
        ArrayList<Long> ids = new ArrayList<>();
        int max = limit(account);
        if (max == 0) return ids;
        ArrayList<Long> pinned = pinned(account);
        for (long did : read(owner(account))) {
            if (!pinned.contains(did) && chatArguments(account, did) != null) ids.add(did);
            if (ids.size() >= max) break;
        }
        return ids;
    }

    public static View createRow(Context context, Theme.ResourcesProvider provider, int account,
                                 long did, Runnable action) {
        if (chatArguments(account, did) == null) return null;
        MessagesController controller = MessagesController.getInstance(account);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.setMinimumHeight(dp(50));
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
        row.addView(avatar, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView title = new TextView(context);
        title.setText(name);
        title.setTextSize(15);
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = dp(12);
        row.addView(title, lp);
        if (action != null) {
            row.setFocusable(true);
            row.setOnClickListener(v -> action.run());
        }
        return row;
    }
}
