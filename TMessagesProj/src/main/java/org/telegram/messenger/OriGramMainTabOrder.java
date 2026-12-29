package org.telegram.messenger;

import java.util.ArrayList;

/** Stable button IDs, independent of pager positions and app-config availability. */
public final class OriGramMainTabOrder {
    private OriGramMainTabOrder() {}
    public static final int CHATS = 0, NEWS = 1, CONTACTS = 2, SETTINGS = 3, CALLS = 4, PROFILE = 5;
    private static final String[] KEYS = {"chats", "news", "contacts", "settings", "calls", "profile"};
    private static final int[] DEFAULT = {NEWS, CHATS, CONTACTS, SETTINGS, CALLS, PROFILE};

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
        return id == CHATS || id == PROFILE || id == NEWS && news
                || id == CONTACTS && !news || id == CALLS && calls;
    }

    // Chats and Profile remain recovery anchors. Settings is not a native pager destination.
    public static boolean canHide(int id) { return id == NEWS || id == CONTACTS || id == CALLS; }

    public static int normalizeHidden(int mask) {
        return mask & ((1 << NEWS) | (1 << CONTACTS) | (1 << CALLS));
    }

    public static boolean visible(int id, boolean news, boolean calls, int hidden) {
        return available(id, news, calls) && (!canHide(id) || (hidden & (1 << id)) == 0);
    }

    public static int setVisible(int hidden, int id, boolean visible) {
        hidden = normalizeHidden(hidden);
        if (!canHide(id)) return hidden;
        return visible ? hidden & ~(1 << id) : hidden | (1 << id);
    }

    /** Insert at the target's visible slot, shifting intervening visible buttons only. */
    public static boolean moveTo(int[] order, int selected, int target, boolean news, boolean calls) {
        return moveTo(order, selected, target, news, calls, 0);
    }

    public static boolean moveTo(int[] order, int selected, int target, boolean news, boolean calls, int hidden) {
        if (order == null || selected == target || !visible(selected, news, calls, hidden)
                || !visible(target, news, calls, hidden)) return false;
        int from = -1, to = -1;
        for (int i = 0; i < order.length; i++) {
            if (order[i] == selected) from = i;
            if (order[i] == target) to = i;
        }
        if (from < 0 || to < 0) return false;
        final int direction = from < to ? 1 : -1;
        int slot = from;
        for (int i = from + direction; direction > 0 ? i <= to : i >= to; i += direction) {
            if (!visible(order[i], news, calls, hidden)) continue;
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

    public static boolean move(int[] order, int selected, int direction, boolean news, boolean calls, int hidden) {
        if (order == null || !visible(selected, news, calls, hidden) || direction != -1 && direction != 1) return false;
        for (int i = 0; i < order.length; i++) {
            if (order[i] != selected) continue;
            for (int j = i + direction; j >= 0 && j < order.length; j += direction) {
                if (!visible(order[j], news, calls, hidden)) continue;
                order[i] = order[j];
                order[j] = selected;
                return true;
            }
            return false;
        }
        return false;
    }
}
