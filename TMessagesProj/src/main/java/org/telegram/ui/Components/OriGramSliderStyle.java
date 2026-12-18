package org.telegram.ui.Components;

import androidx.core.graphics.ColorUtils;

/** Shared muted theme-accent fill for OriGram settings controls. */
public final class OriGramSliderStyle {
    private OriGramSliderStyle() {}

    public static final float FILL_ACCENT_FRACTION = .32f;

    public static int fillColor(int surface, int accent) {
        return ColorUtils.blendARGB(surface, accent, FILL_ACCENT_FRACTION);
    }
}
