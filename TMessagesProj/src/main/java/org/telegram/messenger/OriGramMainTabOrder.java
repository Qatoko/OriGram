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

    /** Move relative to a visible neighbor, leaving unavailable slots in place. */
    public static boolean move(int[] order, int selected, int direction, boolean news, boolean calls) {
        if (order == null || !available(selected, news, calls) || direction != -1 && direction != 1) return false;
        for (int i = 0; i < order.length; i++) {
            if (order[i] != selected) continue;
            for (int j = i + direction; j >= 0 && j < order.length; j += direction) {
                if (!available(order[j], news, calls)) continue;
                order[i] = order[j];
                order[j] = selected;
                return true;
            }
            return false;
        }
        return false;
    }
}
