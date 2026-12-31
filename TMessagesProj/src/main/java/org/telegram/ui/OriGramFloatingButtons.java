package org.telegram.ui;

import android.content.SharedPreferences;
import android.view.Gravity;
import android.widget.FrameLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.Components.FragmentFloatingButton;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared physical slots for the native chat-list floating buttons and their live editor. */
final class OriGramFloatingButtons {
    static final int COMPOSE = 0, STORY = 1;
    static final int MIN_SIZE = 40, DEFAULT_SIZE = 48, MAX_SIZE = 64;
    static final int[] SIZES = {40, 48, 56, 64};
    static final int CENTER_INSET = 44, BOTTOM = 14, GAP = 4;
    private static final String PREFIX = "origram_chat_fab_";
    private static final String STORY_BELOW = PREFIX + "story_below";

    private static SharedPreferences prefs() {
        return MessagesController.getGlobalMainSettings();
    }

    private static String sizeKey(int id) { return PREFIX + id + "_size"; }
    private static String sideKey(int id) { return PREFIX + id + "_left"; }
    private static String visibleKey(int id) { return PREFIX + id + "_visible"; }

    static boolean visible(int id) {
        return prefs().getBoolean(visibleKey(id), true)
                && (id != STORY || !OriGramChatListHeaderSettingsActivity.storyPostInMenu());
    }

    static void setVisible(int id, boolean visible) {
        prefs().edit().putBoolean(visibleKey(id), visible).apply();
        if (id == STORY && visible) OriGramChatListHeaderSettingsActivity.setStoryPostInMenu(false);
    }

    static void resetVisibility() {
        prefs().edit().remove(visibleKey(COMPOSE)).remove(visibleKey(STORY)).apply();
    }

    static int size(int id) {
        int value = prefs().getInt(sizeKey(id), DEFAULT_SIZE);
        return clampSize(value);
    }

    private static int clampSize(int value) {
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, value));
    }

    static void setSize(int id, int value) {
        int clamped = clampSize(value);
        if (size(id) != clamped) prefs().edit().putInt(sizeKey(id), clamped).apply();
    }

    static void resetSize(int id) {
        prefs().edit().remove(sizeKey(id)).apply();
    }

    static boolean left(int id) {
        return prefs().getBoolean(sideKey(id), LocaleController.isRTL);
    }

    static boolean storyBelow() { return prefs().getBoolean(STORY_BELOW, false); }

    static int offset(int id) {
        if (!visible(COMPOSE) || !visible(STORY) || left(COMPOSE) != left(STORY)) return 0;
        boolean below = id == STORY ? storyBelow() : !storyBelow();
        return below ? 0 : size(1 - id) + GAP;
    }

    /** Commit only a completed preview drag. Dropping on another side does not disturb
     * the existing vertical order unless both buttons now occupy that side. */
    static void move(int id, boolean toLeft, boolean belowOther) {
        SharedPreferences.Editor edit = prefs().edit().putBoolean(sideKey(id), toLeft);
        if (toLeft == left(1 - id))
            edit.putBoolean(STORY_BELOW, id == STORY ? belowOther : !belowOther);
        edit.apply();
    }

    static boolean customized() {
        return size(COMPOSE) != DEFAULT_SIZE || size(STORY) != DEFAULT_SIZE
                || left(COMPOSE) != LocaleController.isRTL || left(STORY) != LocaleController.isRTL
                || storyBelow() || !prefs().getBoolean(visibleKey(COMPOSE), true)
                || !prefs().getBoolean(visibleKey(STORY), true);
    }

    static void reset() {
        prefs().edit().remove(sizeKey(COMPOSE)).remove(sizeKey(STORY))
                .remove(sideKey(COMPOSE)).remove(sideKey(STORY)).remove(STORY_BELOW)
                .remove(visibleKey(COMPOSE)).remove(visibleKey(STORY)).apply();
    }

    /** Offset is applied by the native translation path in DialogsActivity; the editor
     * instead includes it in its bottom margin to keep the same geometry. */
    static void apply(FragmentFloatingButton button, int id, int extraBottomDp) {
        if (button == null) return;
        int size = size(id);
        int diameter = dp(size);
        int gravity = Gravity.BOTTOM | (left(id) ? Gravity.LEFT : Gravity.RIGHT);
        int bottom = dp(BOTTOM + extraBottomDp);
        int side = dp(CENTER_INSET) - diameter / 2;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) button.getLayoutParams();
        if (lp.width != diameter || lp.height != diameter || lp.gravity != gravity
                || lp.leftMargin != side || lp.rightMargin != side || lp.bottomMargin != bottom) {
            lp.width = lp.height = diameter;
            lp.gravity = gravity;
            lp.leftMargin = lp.rightMargin = side;
            lp.bottomMargin = bottom;
            button.setLayoutParams(lp);
        }
        button.setOriGramButtonSize(size);
    }
}
