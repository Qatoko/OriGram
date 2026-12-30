package org.telegram.messenger;

import android.content.SharedPreferences;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Gallery-only policy shared by the real picker and its demonstration grid. */
public final class OriGramMediaPickerSettings {
    private OriGramMediaPickerSettings() {}
    public static final int MIN_COLUMNS = 2, MAX_COLUMNS = 6;
    public static final int HAPTIC_OFF = 0, HAPTIC_SOFT = 1, HAPTIC_NORMAL = 2, HAPTIC_STRONG = 3;
    private static SharedPreferences prefs() { return MessagesController.getGlobalMainSettings(); }
    public static boolean pinchEnabled() { return prefs().getBoolean("origram_media_pinch", true); }
    public static void setPinchEnabled(boolean value) { prefs().edit().putBoolean("origram_media_pinch", value).apply(); }
    public static boolean softTransition() { return prefs().getBoolean("origram_media_pinch_soft", true); }
    public static void setSoftTransition(boolean value) { prefs().edit().putBoolean("origram_media_pinch_soft", value).apply(); }
    public static int haptic() { return Math.max(HAPTIC_OFF, Math.min(HAPTIC_STRONG, prefs().getInt("origram_media_pinch_haptic", HAPTIC_NORMAL))); }
    public static void setHaptic(int value) { prefs().edit().putInt("origram_media_pinch_haptic", Math.max(HAPTIC_OFF, Math.min(HAPTIC_STRONG, value))).apply(); }
    public static int columns(int base) {
        return Math.max(MIN_COLUMNS, Math.min(MAX_COLUMNS, base + prefs().getInt("attachGridColumnsChange", 0)));
    }
    public static void tick(View view) {
        int kind = haptic();
        if (view == null || !view.isAttachedToWindow() || kind == HAPTIC_OFF) return;
        int feedback;
        if (kind == HAPTIC_SOFT) {
            feedback = Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK;
        } else if (kind == HAPTIC_NORMAL) {
            feedback = Build.VERSION.SDK_INT >= 34 ? HapticFeedbackConstants.SEGMENT_TICK : HapticFeedbackConstants.KEYBOARD_TAP;
        } else {
            feedback = HapticFeedbackConstants.CONTEXT_CLICK;
        }
        // Do not bypass Android's touch-feedback setting or request raw vibration.
        view.performHapticFeedback(feedback);
    }
    public static void reset() {
        prefs().edit().remove("origram_media_pinch").remove("origram_media_pinch_soft").remove("origram_media_pinch_haptic").apply();
    }
}
