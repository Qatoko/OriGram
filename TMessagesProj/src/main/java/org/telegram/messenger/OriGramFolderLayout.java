package org.telegram.messenger;

/** Pixel-exact fitting for the optional compact folder bar; no Android dependencies. */
public final class OriGramFolderLayout {
    public static final int TEXT = 0, TEXT_AND_ICONS = 1, ICONS = 2;

    private OriGramFolderLayout() {}

    public static int normalize(int mode) {
        return mode == TEXT_AND_ICONS || mode == ICONS ? mode : TEXT;
    }

    /**
     * Return total horizontal padding per item when every content width fits,
     * or null to retain the regular scrollable layout. The returned widths plus
     * content exactly fill available pixels, with at most one pixel remainder
     * difference between the distributed extras.
     */
    public static int[] fit(int available, int[] content, int minPadding, int minTouchWidth) {
        if (available < 0 || content.length == 0) return null;
        long used = 0;
        int[] padding = new int[content.length];
        for (int i = 0; i < content.length; i++) {
            if (content[i] < 0) return null;
            padding[i] = Math.max(minPadding, minTouchWidth - content[i]);
            used += (long) content[i] + padding[i];
            if (used > available) return null;
        }
        int remaining = available - (int) used;
        int extra = remaining / content.length;
        int remainder = remaining % content.length;
        for (int i = 0; i < content.length; i++) {
            padding[i] += extra + (i < remainder ? 1 : 0);
        }
        return padding;
    }
}
