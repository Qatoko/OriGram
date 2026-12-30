package org.telegram.ui.Components;

import androidx.core.graphics.ColorUtils;

/** Shared slider value mapping and compatibility for older accent fills. */
public final class OriGramSliderStyle {
    private OriGramSliderStyle() {}

    public static final float FILL_ACCENT_FRACTION = .32f;

    /** Normalize the actual setting range, not the formatted display value. */
    public static float fraction(int min, int max, int value) {
        if (max <= min) return 0f;
        int clamped = Math.max(min, Math.min(max, value));
        return (float) (((double) clamped - min) / ((double) max - min));
    }

    /** Map the visible rail back to the same discrete values, including both endpoints. */
    public static int valueAt(int min, int max, float fraction) {
        if (max <= min || Float.isNaN(fraction)) return min;
        double clamped = Math.max(0d, Math.min(1d, fraction));
        return (int) Math.round(min + clamped * ((double) max - min));
    }

    /** Fade the indicator only while travelling between zero and the first step. */
    public static float indicatorProgress(int min, int max, float displayed) {
        if (max <= min || !Float.isFinite(displayed)) return 0f;
        return (float) Math.max(0d, Math.min(1d, displayed * ((double) max - min)));
    }

    public static int fillColor(int surface, int accent) {
        return ColorUtils.blendARGB(surface, accent, FILL_ACCENT_FRACTION);
    }
}
