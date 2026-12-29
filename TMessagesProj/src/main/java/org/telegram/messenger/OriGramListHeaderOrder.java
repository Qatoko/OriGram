package org.telegram.messenger;

/** Stable logical order of the three right-hand chat list header controls. */
public final class OriGramListHeaderOrder {
    public static final int LOCK = 0, DOWNLOADS = 1, OPTIONS = 2;

    private OriGramListHeaderOrder() {}

    public static int[] parse(String stored) {
        int[] result = new int[3];
        int size = 0;
        boolean[] seen = new boolean[3];
        if (stored != null) {
            for (String token : stored.split(",")) {
                if (token.length() != 1) continue;
                int id = token.charAt(0) - '0';
                if (id < 0 || id >= seen.length || seen[id]) continue;
                seen[id] = true;
                result[size++] = id;
            }
        }
        for (int id = 0; id < seen.length; id++) {
            if (!seen[id]) result[size++] = id;
        }
        return result;
    }

    public static String encode(int[] order) {
        return order[0] + "," + order[1] + "," + order[2];
    }

    public static boolean move(int[] order, int id, int direction) {
        if (direction != -1 && direction != 1) return false;
        for (int i = 0; i < order.length; i++) {
            if (order[i] != id) continue;
            int to = i + direction;
            if (to < 0 || to >= order.length) return false;
            order[i] = order[to];
            order[to] = id;
            return true;
        }
        return false;
    }
}
