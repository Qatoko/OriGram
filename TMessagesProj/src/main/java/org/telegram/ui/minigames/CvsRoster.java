package org.telegram.ui.minigames;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.OriGramSettingsStrings;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.OriGramPreviewAvatars;
import org.telegram.ui.Components.OriGramAvatarShape;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.tgnet.TLObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/** Ephemeral roster. Only cached public-facing peer metadata, never messages or network requests. */
final class CvsRoster {
    static final int CANDIDATES = 12, TEAM_SIZE = 6;
    enum Role {
        WRITER(100, 0xff70bea9), BLOGGER(50, 0xffe6c46c), FLOODER(125, 0xff77aac9),
        ADMIN(75, 0xffa0acb9), VOICE(175, 0xff9d95d5), STICKER(150, 0xffdb9fbd),
        MODERATOR(125, 0xff85c4d2), REPOSTER(200, 0xffa6c38b), SILENT(150, 0xffb0a7d2),
        ARGUMENT(175, 0xffd88f87), EDITOR(100, 0xff9bb8a4), REACTOR(125, 0xffe1ae79);

        final int price, color;
        Role(int price, int color) { this.price = price; this.color = color; }
        String description() { return text("cvs_role_" + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    static final class Fighter {
        final String name;
        final Role role;
        final Bitmap avatar;
        final boolean real;
        Fighter(String name, Role role, Bitmap avatar, boolean real) {
            this.name = name;
            this.role = role;
            this.avatar = avatar;
            this.real = real;
        }
    }

    private static String text(String key) { return OriGramSettingsStrings.ogText(key); }

    static boolean accountValid(int account) {
        return account == UserConfig.selectedAccount && UserConfig.getInstance(account).isClientActivated()
                && !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }

    static boolean realAllowed(int account) {
        return accountValid(account) && TextUtils.isEmpty(SharedConfig.passcodeHash);
    }

    static ArrayList<Fighter> create(Context context, int account, Random random) {
        ArrayList<Fighter> fighters = new ArrayList<>(CANDIDATES);
        ArrayList<Role> roles = new ArrayList<>();
        Collections.addAll(roles, Role.values());
        Collections.shuffle(roles, random);
        if (realAllowed(account)) {
            MessagesController controller = MessagesController.getInstance(account);
            CvsRosterSampler<Long> sampler = new CvsRosterSampler<>(CANDIDATES, random);
            // Dialog list and controllers are accessed only on the UI thread.
            // Folder zero deliberately excludes the archive.
            for (TLRPC.Dialog dialog : controller.getDialogs(0)) {
                if (dialog == null || !eligible(controller, account, dialog.id)) continue;
                sampler.offer(dialog.id);
            }
            for (long id : sampler.items()) {
                String name;
                TLRPC.FileLocation photo;
                TLObject peer;
                if (DialogObject.isUserDialog(id)) {
                    TLRPC.User user = controller.getUser(id);
                    if (user == null) continue;
                    // Do not fall back to the phone number.
                    name = ((user.first_name == null ? "" : user.first_name) + " "
                            + (user.last_name == null ? "" : user.last_name)).trim();
                    peer = user;
                    photo = user.photo == null ? null : user.photo.photo_small;
                } else {
                    TLRPC.Chat chat = controller.getChat(-id);
                    if (chat == null) continue;
                    name = chat.title;
                    peer = chat;
                    photo = chat.photo == null ? null : chat.photo.photo_small;
                }
                if (TextUtils.isEmpty(name)) continue;
                Role role = roles.get(fighters.size());
                Bitmap original = cachedAvatar(account, photo);
                int type = OriGramAvatarShape.typeForPeer(peer);
                int nativeRadius = type == DialogCell.ORIGRAM_AVATAR_FORUM ? 10 : 28;
                Bitmap avatar = CvsFighterAvatar.prepare(original, name, role.color,
                        OriGramAvatarShape.forPeer(peer),
                        OriGramAvatarShape.radiusForPeer(peer, nativeRadius, 28));
                if (original != null) original.recycle();
                fighters.add(new Fighter(name, role, avatar, true));
            }
        }
        int cat = 0;
        while (fighters.size() < CANDIDATES) {
            int index = fighters.size();
            int number = ++cat;
            String name = text("cvs_cat_" + ((number - 1) % 5 + 1)) + (number > 5 ? " " + number : "");
            Role role = roles.get(index);
            int type = number % 5 == 3 ? DialogCell.ORIGRAM_AVATAR_BOT : DialogCell.ORIGRAM_AVATAR_PERSON;
            Bitmap avatar = CvsFighterAvatar.prepare(
                    OriGramPreviewAvatars.bitmap(context, OriGramPreviewAvatars.forSample(number - 1)),
                    name, role.color, OriGramAvatarShape.get(type), DialogCell.getOriGramTypedAvatarRadius(type));
            fighters.add(new Fighter(name, role, avatar, false));
        }
        Collections.shuffle(fighters, random);
        return fighters;
    }

    private static boolean eligible(MessagesController controller, int account, long id) {
        if (DialogObject.isUserDialog(id)) {
            if (id == UserConfig.getInstance(account).getClientUserId()) return false;
            TLRPC.User user = controller.getUser(id);
            if (user == null || UserObject.isDeleted(user) || user.min || user.restricted) return false;
            // Fail closed when the cached per-peer forwarding policy is unknown.
            return controller.getUserFull(id) != null && !controller.isUserNoForwards(id)
                    && user.linked_community_id == 0;
        }
        if (DialogObject.isChatDialog(id)) {
            TLRPC.Chat chat = controller.getChat(-id);
            return chat != null && !chat.min && !chat.restricted && chat.migrated_to == null
                    && !ChatObject.isNotInChat(chat) && !controller.isChatNoForwards(-id)
                    && chat.linked_community_id == 0;
        }
        return false;
    }

    private static Bitmap cachedAvatar(int account, TLRPC.FileLocation location) {
        if (location == null) return null;
        try {
            File file = FileLoader.getInstance(account).getPathToAttach(location, true);
            if (!file.isFile() || file.length() <= 0 || file.length() > 2 * 1024 * 1024) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (options.outWidth <= 0 || options.outHeight <= 0) return null;
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 192)
                options.inSampleSize *= 2;
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
