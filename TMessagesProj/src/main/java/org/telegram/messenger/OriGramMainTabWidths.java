package org.telegram.messenger;

/** Width allocation for crowded main navigation, shared by the live bar and its editor. */
public final class OriGramMainTabWidths {
    private OriGramMainTabWidths() {}

    /** Compress positive preferred widths in place; zero entries are hidden slots. */
    public static void compress(float[] widths, int count, int available, int minimumSlot) {
        int visible = 0;
        float total = 0f;
        for (int i = 0; i < count; i++) {
            if (widths[i] <= 0f) continue;
            visible++;
            total += widths[i];
        }
        available = Math.max(0, available);
        if (visible == 0 || total <= available) return;
        float base = Math.min(minimumSlot, available / (float) visible);
        float extra = 0f;
        for (int i = 0; i < count; i++) {
            if (widths[i] > 0f) extra += Math.max(0f, widths[i] - base);
        }
        float budget = Math.max(0f, available - base * visible);
        for (int i = 0; i < count; i++) {
            if (widths[i] <= 0f) continue;
            widths[i] = base + (extra > 0f ? budget * Math.max(0f, widths[i] - base) / extra : 0f);
        }
    }
}
