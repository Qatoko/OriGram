package org.telegram.ui.Components;

import androidx.core.graphics.ColorUtils;

/** Shared fill for OriGram's capsule sliders, distinct from fully active buttons. */
public final class OriGramSliderStyle {
    private OriGramSliderStyle() {}

    public static final float FILL_ACCENT_FRACTION = .64f;

    public static int fillColor(int surface, int accent) {
        return ColorUtils.blendARGB(surface, accent, FILL_ACCENT_FRACTION);
    }
}
