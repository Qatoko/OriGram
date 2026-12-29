package org.telegram.messenger;

/** Width calculations for the optional trailing stack in the collapsed stories header. */
public final class OriGramStoryHeaderLayout {
    private OriGramStoryHeaderLayout() {}

    public static float rightStart(float width, float menuWidth, float stackWidth,
                                   float titleLeft, float minTitleSpace, float edgeGap) {
        if (stackWidth <= 0) return -1;
        float start = width - Math.max(0, menuWidth) - stackWidth - edgeGap;
        return start >= titleLeft + minTitleSpace ? start : -1;
    }

    public static float centeredTitle(float width, float textWidth, float left, float right) {
        return Math.max(left, Math.min((width - textWidth) / 2f, right - textWidth));
    }
}
