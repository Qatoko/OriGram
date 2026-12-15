package org.telegram.messenger;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

/** Process-scoped font choice: never invalidate existing layout or Typeface caches mid-session. */
public final class OriGramSystemFonts {
    private static final String PREFS = "origram_system_fonts";
    private static final String KEY = "enabled";
    private static volatile boolean active;
    private OriGramSystemFonts() {}

    public static void initialize(Context context) {
        active = requested(context);
    }
    public static boolean active() { return active; }
    public static boolean requested(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
    }
    public static void request(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply();
    }

    /** Called under AndroidUtilities' existing font cache lock; null means keep the asset. */
    static Typeface resolve(String path) {
        if (!active) return null;
        OriGramFontPolicy.Face face = OriGramFontPolicy.resolve(path);
        if (face == null) return null;
        try {
            Typeface normal = Typeface.create(face.family, Typeface.NORMAL);
            Typeface result;
            if (Build.VERSION.SDK_INT >= 28) {
                result = Typeface.create(normal, face.weight, face.italic);
            } else if (face.weight == 500 || face.weight >= 800) {
                result = Typeface.create(face.weight == 500 ? "sans-serif-medium" : "sans-serif-black",
                        face.italic ? Typeface.ITALIC : Typeface.NORMAL);
            } else {
                int style = face.weight >= 700 ? Typeface.BOLD : Typeface.NORMAL;
                if (face.italic) style |= Typeface.ITALIC;
                result = Typeface.create(face.family, style);
            }
            // Some OEMs resolve unsupported weights to the plain face. Keep the bundled
            // glyphs in this case rather than silently dropping emphasis or italic style.
            if (result == null || (face.italic && !result.isItalic())) return null;
            if (face.weight > 400 && result.equals(Typeface.create(face.family,
                    face.italic ? Typeface.ITALIC : Typeface.NORMAL))) return null;
            return result;
        } catch (RuntimeException e) {
            FileLog.e(e);
            return null;
        }
    }
}
