package org.telegram.messenger;

import java.util.ArrayList;

/** Stable button IDs, independent of pager positions and app-config availability. */
public final class OriGramMainTabOrder {
    private OriGramMainTabOrder() {}
    public static final int CHATS = 0, NEWS = 1, CONTACTS = 2, SETTINGS = 3, CALLS = 4, PROFILE = 5, SAVED = 6, DRAFTS = 7;
    public static final int COUNT = 8;
    private static final String[] KEYS = {"chats", "news", "contacts", "settings", "calls", "profile", "saved", "drafts"};
    private static final int[] DEFAULT = {NEWS, CHATS, CONTACTS, SETTINGS, CALLS, PROFILE, SAVED, DRAFTS};

    public static int[] parse(String stored) {
        ArrayList<Integer> ids = new ArrayList<>();
        if (stored != null) for (String key : stored.split(",")) {
            for (int id : DEFAULT) if (KEYS[id].equals(key) && !ids.contains(id)) ids.add(id);
        }
        for (int id : DEFAULT) if (!ids.contains(id)) ids.add(id);
        int[] result = new int[DEFAULT.length];
        for (int i = 0; i < result.length; i++) result[i] = ids.get(i);
        return result;
    }

    public static String encode(int[] order) {
        StringBuilder text = new StringBuilder();
        if (order != null) for (int id : order) {
            if (id < 0 || id >= KEYS.length) continue;
            if (text.length() > 0) text.append(',');
            text.append(KEYS[id]);
        }
        return text.toString();
    }

    public static boolean available(int id, boolean news, boolean calls) {
        // Keep the retired ID in stored order for compatibility, but never expose its shortcut.
        if (id == DRAFTS) return false;
        return id == CHATS || id == PROFILE || isAction(id) || id == NEWS && news
                || id == CONTACTS && !news || id == CALLS && calls;
    }

    /** Shortcuts open a normal fragment; they do not have a pager position. */
    public static boolean isAction(int id) { return id == SETTINGS || id == SAVED || id == DRAFTS; }

    // Visibility is independent of page availability; recovery routes are
    // checked by the UI before persisting a change.
    public static boolean canHide(int id) { return id >= 0 && id < COUNT && id != DRAFTS; }

    public static int normalizeHidden(int mask) {
        return mask & ((1 << CHATS) | (1 << NEWS) | (1 << CONTACTS) | (1 << CALLS) | (1 << PROFILE));
    }

    public static int allHidden() {
        return normalizeHidden(-1);
    }

    public static boolean anyVisible(boolean news, boolean calls, int overrides) {
        for (int id = 0; id < COUNT; id++) if (visible(id, news, calls, overrides)) return true;
        return false;
    }

    public static boolean settingsRouteVisible(boolean news, boolean calls, int overrides) {
        return visible(SETTINGS, news, calls, overrides) || visible(PROFILE, news, calls, overrides);
    }

    /** Empty capsule has its own guaranteed header navigation. For a partially
     * visible capsule, never remove the last existing settings route. */
    public static boolean canChangeVisibility(boolean news, boolean calls, int before, int after,
                                              boolean externalSettingsRoute) {
        return !anyVisible(news, calls, after) || settingsRouteVisible(news, calls, after)
                || externalSettingsRoute || !settingsRouteVisible(news, calls, before);
    }

    public static int normalizeActions(int mask) {
        return mask & ((1 << SETTINGS) | (1 << SAVED));
    }

    /** Overrides hide stock optional pages, but enable opt-in action buttons.
     * Each subset is persisted separately, preserving all legacy hidden preferences. */
    public static int normalizeOverrides(int mask) {
        return normalizeHidden(mask) | normalizeActions(mask);
    }

    public static boolean visible(int id, boolean news, boolean calls, int overrides) {
        if (!available(id, news, calls)) return false;
        if (isAction(id)) return (overrides & (1 << id)) != 0;
        return !canHide(id) || (overrides & (1 << id)) == 0;
    }

    public static int setVisible(int overrides, int id, boolean visible) {
        overrides = normalizeOverrides(overrides);
        if (!canHide(id)) return overrides;
        boolean setBit = isAction(id) ? visible : !visible;
        return setBit ? overrides | (1 << id) : overrides & ~(1 << id);
    }

    /** Insert at the target's visible slot, shifting intervening visible buttons only. */
    public static boolean moveTo(int[] order, int selected, int target, boolean news, boolean calls) {
        return moveTo(order, selected, target, news, calls, 0);
    }

    public static boolean moveTo(int[] order, int selected, int target, boolean news, boolean calls, int overrides) {
        if (order == null || selected == target || !visible(selected, news, calls, overrides)
                || !visible(target, news, calls, overrides)) return false;
        int from = -1, to = -1;
        for (int i = 0; i < order.length; i++) {
            if (order[i] == selected) from = i;
            if (order[i] == target) to = i;
        }
        if (from < 0 || to < 0) return false;
        final int direction = from < to ? 1 : -1;
        int slot = from;
        for (int i = from + direction; direction > 0 ? i <= to : i >= to; i += direction) {
            if (!visible(order[i], news, calls, overrides)) continue;
            order[slot] = order[i];
            slot = i;
        }
        order[to] = selected;
        return true;
    }

    /** Move relative to a visible neighbor, leaving unavailable slots in place. */
    public static boolean move(int[] order, int selected, int direction, boolean news, boolean calls) {
        return move(order, selected, direction, news, calls, 0);
    }

    public static boolean move(int[] order, int selected, int direction, boolean news, boolean calls, int overrides) {
        if (order == null || !visible(selected, news, calls, overrides) || direction != -1 && direction != 1) return false;
        for (int i = 0; i < order.length; i++) {
            if (order[i] != selected) continue;
            for (int j = i + direction; j >= 0 && j < order.length; j += direction) {
                if (!visible(order[j], news, calls, overrides)) continue;
                order[i] = order[j];
                order[j] = selected;
                return true;
            }
            return false;
        }
        return false;
    }
}
