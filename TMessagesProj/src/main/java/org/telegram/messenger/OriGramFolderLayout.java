package org.telegram.messenger;

/** Pixel-exact fitting for the optional compact folder bar; no Android dependencies. */
public final class OriGramFolderLayout {
    public static final int TEXT = 0, TEXT_AND_ICONS = 1, ICONS = 2;

    public static final int LEFT = 0, RIGHT = 1, TOP = 2, BOTTOM = 3;
    public static final int TOP_LEFT = 4, TOP_RIGHT = 5, BOTTOM_LEFT = 6, BOTTOM_RIGHT = 7;

    private OriGramFolderLayout() {}

    public static int normalizeNamePosition(int position) {
        return position >= LEFT && position <= BOTTOM ? position : RIGHT;
    }

    public static int normalizeCounterPosition(int position) {
        return position >= LEFT && position <= BOTTOM_RIGHT && position != TOP && position != BOTTOM
                ? position : RIGHT;
    }

    public static boolean hasName(int mode) { return mode != ICONS; }
    public static boolean hasIcon(int mode) { return mode != TEXT; }

    public static int toggleName(int mode) {
        if (mode == ICONS) return TEXT_AND_ICONS;
        return mode == TEXT_AND_ICONS ? ICONS : TEXT;
    }

    public static int toggleIcon(int mode) {
        if (mode == TEXT) return TEXT_AND_ICONS;
        return mode == TEXT_AND_ICONS ? TEXT : ICONS;
    }

    public static final class Element {
        public float x, y, width, height;
        Element(float w, float h) { width = w; height = h; }
        public boolean visible() { return width > 0 && height > 0; }
        public float centerX() { return x + width / 2f; }
        public float centerY() { return y + height / 2f; }
    }

    public static final class Geometry {
        public final Element icon, name, counter;
        public float width, height;
        Geometry(Element icon, Element name, Element counter) {
            this.icon = icon; this.name = name; this.counter = counter;
        }
    }

    /** Single geometry model for both the real strip and the enlarged editor.
     * Dimensions are in caller-supplied pixels. All positions are physical, not RTL-dependent. */
    public static Geometry arrange(float iconWidth, float iconHeight, float nameWidth, float nameHeight,
                                   float counterWidth, float counterHeight, float gap, int namePosition, int counterPosition) {
        Element icon = new Element(iconWidth, iconHeight);
        Element name = new Element(nameWidth, nameHeight);
        Element badge = new Element(counterWidth, counterHeight);
        Geometry result = new Geometry(icon, name, badge);
        if (!icon.visible() && counterPosition >= TOP_LEFT) {
            counterPosition = counterPosition == TOP_LEFT || counterPosition == BOTTOM_LEFT ? LEFT : RIGHT;
        }
        boolean corner = badge.visible() && counterPosition >= TOP_LEFT && icon.visible();
        if (corner) {
            boolean left = counterPosition == TOP_LEFT || counterPosition == BOTTOM_LEFT;
            boolean top = counterPosition == TOP_LEFT || counterPosition == TOP_RIGHT;
            // Anchor the counter inside the icon vertically: a corner badge
            // must not change row height or reduce the artwork size.
            // If a wide number exceeds the icon, share the excess on both sides.
            float spare = icon.width - badge.width;
            badge.x = spare < 0f ? spare / 2f : left ? 0f : spare;
            badge.y = top ? 0f : Math.max(0f, icon.height - badge.height);
        }
        if (name.visible() && icon.visible()) {
            float verticalGap = gap / 2f;
            switch (namePosition) {
                case LEFT:
                    name.x = Math.min(0, corner ? badge.x : 0) - gap - name.width;
                    name.y = (icon.height - name.height) / 2f; break;
                case TOP:
                    name.x = (icon.width - name.width) / 2f;
                    name.y = Math.min(0, corner ? badge.y : 0) - verticalGap - name.height; break;
                case BOTTOM:
                    name.x = (icon.width - name.width) / 2f;
                    name.y = Math.max(icon.height, corner ? badge.y + badge.height : 0) + verticalGap; break;
                default:
                    name.x = Math.max(icon.width, corner ? badge.x + badge.width : 0) + gap;
                    name.y = (icon.height - name.height) / 2f; break;
            }
        }
        Element[] elements = {icon, name, badge};
        float minX = 0, minY = 0, maxX = 0, maxY = 0;
        for (int i = 0; i < (corner ? 3 : 2); i++) {
            Element item = elements[i];
            if (!item.visible()) continue;
            minX = Math.min(minX, item.x); minY = Math.min(minY, item.y);
            maxX = Math.max(maxX, item.x + item.width); maxY = Math.max(maxY, item.y + item.height);
        }
        if (badge.visible() && !corner) {
            badge.x = counterPosition == LEFT ? minX - gap - badge.width : maxX + gap;
            badge.y = (minY + maxY - badge.height) / 2f;
            minX = Math.min(minX, badge.x); minY = Math.min(minY, badge.y);
            maxX = Math.max(maxX, badge.x + badge.width); maxY = Math.max(maxY, badge.y + badge.height);
        }
        for (Element item : elements) {
            item.x -= minX; item.y -= minY;
        }
        result.width = maxX - minX; result.height = maxY - minY;
        return result;
    }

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
