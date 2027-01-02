package org.telegram.messenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/** Bounded, shared samples for both appearances of the same editor. */
public final class OriGramAppearanceSamples {
    private static final int ICON_SIDE = 96;
    private static final int[] ICONS = {
            R.drawable.ic_ab_back, R.drawable.msg_search, R.drawable.msg_copy,
            R.drawable.msg_forward, R.drawable.msg_edit, R.drawable.msg_delete,
            R.drawable.input_smile, R.drawable.msg_camera, R.drawable.msg_settings_old
    };
    private static final String[] EMOJI = {"😀", "😂", "😍", "👍", "🔥", "🐱"};
    private static final LruCache<String, Bitmap[]> ICON_CACHE = new LruCache<>(3);
    private static final LruCache<String, Bitmap[]> EMOJI_CACHE = new LruCache<>(3);
    private static final LruCache<String, Typeface[]> FONT_CACHE = new LruCache<>(4);
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor();

    private OriGramAppearanceSamples() {}

    public static int iconCount() { return ICONS.length; }
    public static int iconId(int index) { return ICONS[index]; }
    public static int emojiCount() { return EMOJI.length; }
    public static String emoji(int index) { return EMOJI[index]; }

    public static String iconKey() {
        StringBuilder key = new StringBuilder().append(OriGramIconPacks.getRequestedPack());
        for (OriGramIconStack.Layer layer : OriGramCustomIconPack.getRequestedLayers()) {
            key.append(':').append(layer.generation).append(':').append(layer.enabled);
        }
        return key.toString();
    }

    private static <T> void load(LruCache<String, T> cache, String key, Callable<T> work, BooleanSupplier wanted, Consumer<T> done) {
        if (!wanted.getAsBoolean()) return;
        T cached = cache.get(key);
        if (cached != null) {
            done.accept(cached);
            return;
        }
        QUEUE.execute(() -> {
            // Obsolete previews should not delay the current selection.
            if (!wanted.getAsBoolean()) return;
            T value = cache.get(key);
            if (value == null) {
                try { value = work.call(); }
                catch (Exception e) { FileLog.e(e); }
                if (value != null) cache.put(key, value);
            }
            final T result = value;
            AndroidUtilities.runOnUIThread(() -> {
                if (wanted.getAsBoolean()) done.accept(result);
            });
        });
    }

    public static void icons(Context context, String key, Consumer<Bitmap[]> done) {
        icons(context, key, () -> true, done);
    }

    public static void icons(Context context, String key, BooleanSupplier wanted, Consumer<Bitmap[]> done) {
        Context app = context.getApplicationContext();
        load(ICON_CACHE, key, () -> {
            if (!key.equals(iconKey())) return null;
            Drawable[] drawables = OriGramCustomIconPack.preview(app, ICONS);
            if (!key.equals(iconKey())) return null;
            Bitmap[] result = new Bitmap[ICONS.length];
            for (int i = 0; i < result.length; i++) {
                Drawable drawable = drawables[i];
                if (drawable == null) continue;
                Bitmap bitmap = Bitmap.createBitmap(ICON_SIDE, ICON_SIDE, Bitmap.Config.ARGB_8888);
                int w = Math.max(1, drawable.getIntrinsicWidth());
                int h = Math.max(1, drawable.getIntrinsicHeight());
                float scale = (float) ICON_SIDE / Math.max(w, h);
                int width = Math.max(1, Math.round(w * scale));
                int height = Math.max(1, Math.round(h * scale));
                int left = (ICON_SIDE - width) / 2, top = (ICON_SIDE - height) / 2;
                drawable.setBounds(left, top, left + width, top + height);
                drawable.draw(new Canvas(bitmap));
                result[i] = bitmap;
            }
            return result;
        }, wanted, done);
    }

    public static void emojis(Context context, String id, Consumer<Bitmap[]> done) {
        emojis(context, id, () -> true, done);
    }

    public static void emojis(Context context, String id, BooleanSupplier wanted, Consumer<Bitmap[]> done) {
        Context app = context.getApplicationContext();
        load(EMOJI_CACHE, id, () -> OriGramLocalEmoji.preview(app, id, EMOJI), wanted, done);
    }

    public static String fontKey(String id, boolean system, OriGramSystemFonts.Variation variation) {
        return id.isEmpty() ? (system ? "system" : "native") : id + ":" + variation.key;
    }

    public static void fonts(Context context, String id, boolean system, OriGramSystemFonts.Variation variation,
                             Consumer<Typeface[]> done) {
        fonts(context, id, system, variation, () -> true, done);
    }

    public static void fonts(Context context, String id, boolean system, OriGramSystemFonts.Variation variation,
                             BooleanSupplier wanted, Consumer<Typeface[]> done) {
        Context app = context.getApplicationContext();
        String key = fontKey(id, system, variation);
        load(FONT_CACHE, key, () -> {
            if (!id.isEmpty()) {
                return OriGramSystemFonts.previewFaces(app, id, variation);
            }
            Typeface regular = system ? Typeface.create("sans-serif", Typeface.NORMAL) : OriGramSystemFonts.telegramRegular(app);
            if (regular == null) regular = Typeface.DEFAULT;
            Typeface medium = system ? OriGramSystemFonts.weighted(regular, 500, false)
                    : asset(app, AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM, Typeface.DEFAULT_BOLD);
            Typeface bold = system ? OriGramSystemFonts.weighted(regular, 700, false) : medium;
            Typeface italic = system ? OriGramSystemFonts.weighted(regular, 400, true)
                    : asset(app, "fonts/ritalic.ttf", Typeface.create(regular, Typeface.ITALIC));
            return new Typeface[]{regular, medium, bold, italic};
        }, wanted, done);
    }

    private static Typeface asset(Context context, String path, Typeface fallback) {
        try { return Typeface.createFromAsset(context.getAssets(), path); }
        catch (RuntimeException e) { return fallback; }
    }
}
