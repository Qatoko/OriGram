package org.telegram.messenger;

import android.content.SharedPreferences;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Gallery-only policy shared by the real picker and its demonstration grid. */
public final class OriGramMediaPickerSettings {
    private OriGramMediaPickerSettings() {}
    public static final int MIN_COLUMNS = 1, MAX_COLUMNS = 6;
    private static SharedPreferences prefs() { return MessagesController.getGlobalMainSettings(); }
    public static final int SOFT = 0, TELEGRAM = 1, CLASSIC = 2;
    public static boolean pinchEnabled() { return true; }
    public static int transition() {
        int value = prefs().getInt("origram_media_pinch_style",
                prefs().getBoolean("origram_media_pinch_soft", true) ? SOFT : TELEGRAM);
        return value >= SOFT && value <= CLASSIC ? value : SOFT;
    }
    public static void setTransition(int value) {
        if (value >= SOFT && value <= CLASSIC)
            prefs().edit().putInt("origram_media_pinch_style", value).apply();
    }
    public static boolean softTransition() { return transition() == SOFT; }
    public static boolean classicTransition() { return transition() == CLASSIC; }
    // Preserve the user's off/on choice from all three former intensity levels.
    public static boolean hapticEnabled() { return prefs().getInt("origram_media_pinch_haptic", 2) != 0; }
    public static void setHapticEnabled(boolean value) {
        prefs().edit().putInt("origram_media_pinch_haptic", value ? 2 : 0).apply();
    }
    public static int columns(int base) {
        return Math.max(MIN_COLUMNS, Math.min(MAX_COLUMNS, base + prefs().getInt("attachGridColumnsChange", 0)));
    }
    public static void tick(View view) {
        if (view == null || !view.isAttachedToWindow() || !hapticEnabled()) return;
        // The original SlopGram media-picker tick, honoring Android touch feedback.
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    public static void reset() {
        prefs().edit().remove("origram_media_pinch").remove("origram_media_pinch_soft").remove("origram_media_pinch_style").remove("origram_media_pinch_haptic").apply();
    }
}
