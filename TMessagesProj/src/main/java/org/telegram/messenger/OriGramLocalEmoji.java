package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.Typeface;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** A process-stable font selection; rendering reuses Emoji's existing 64px bitmap cache. */
public final class OriGramLocalEmoji {
    private static final String PREFS = "origram_local_emoji";
    private static final String KEY = "font";
    private static final String NAME = "name";
    private static final int SIDE = 64;
    private static volatile String active = "";
    private static volatile File root;
    private static final Object RENDER_LOCK = new Object();
    private static boolean attempted;
    private static FontFace face;
    private OriGramLocalEmoji() {}

    public static boolean supported() { return Build.VERSION.SDK_INT >= 31; }
    public static void initialize(Context context) {
        String selected = prefs(context).getString(KEY, "");
        active = safe(selected) ? selected : "";
    }
    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    private static File directory(Context context) {
        File dir = root;
        if (dir == null) root = dir = new File(context.getFilesDir(), "origram_emoji_fonts");
        return dir;
    }
    private static boolean safe(String name) { return name != null && name.matches("[a-f0-9-]{36}\\.font"); }
    public static String requestedName(Context context) {
        return prefs(context).getString(NAME, "");
    }
    public static boolean pending(Context context) {
        return !active.equals(prefs(context).getString(KEY, ""));
    }

    /** Call on worker thread. Keep active file until restart, even if selection changes. */
    public static synchronized void install(Context context, Uri uri) throws IOException {
        if (!supported()) throw new IOException("Android 12 required");
        File dir = directory(context);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Font directory");
        String id = UUID.randomUUID().toString() + ".font";
        File file = new File(dir, id);
        boolean committed = false;
        try {
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(file)) {
                if (in == null) throw new IOException("Missing font");
                byte[] buffer = new byte[16384]; long total = 0; int n;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > OriGramEmojiFontFile.MAX_BYTES) throw new IOException("Font too large");
                    out.write(buffer, 0, n);
                }
                out.getFD().sync();
            }
            OriGramEmojiFontFile.validate(file);
            FontFace candidate = new FontFace(file);
            // Require at least one actual emoji from this font (not Android's fallback).
            boolean found = false;
            for (String sample : new String[]{"😀", "😂", "❤️", "👍", "🔥", "🐱", "🎉"}) {
                Bitmap preview = render(candidate, sample);
                if (preview != null) { preview.recycle(); found = true; break; }
            }
            if (!found) throw new IOException("No supported sample emoji");
            String name = "TTF / OTF";
            try (android.database.Cursor cursor = context.getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    String value = cursor.getString(0);
                    if (value != null && !value.isEmpty()) name = value.substring(0, Math.min(120, value.length()));
                }
            } catch (RuntimeException ignored) {}
            SharedPreferences preferences = prefs(context);
            String previous = preferences.getString(KEY, ""), previousName = preferences.getString(NAME, "");
            committed = preferences.edit().putString(KEY, id).putString(NAME, name).commit();
            if (!committed) {
                preferences.edit().putString(KEY, previous).putString(NAME, previousName).commit();
                throw new IOException("Could not save font selection");
            }
            cleanup(context, id);
        } finally {
            if (!committed) file.delete();
        }
    }
    public static synchronized boolean reset(Context context) {
        SharedPreferences preferences = prefs(context);
        String previous = preferences.getString(KEY, ""), name = preferences.getString(NAME, "");
        if (!preferences.edit().remove(KEY).remove(NAME).commit()) {
            preferences.edit().putString(KEY, previous).putString(NAME, name).commit();
            return false;
        }
        cleanup(context, "");
        return true;
    }
    private static void cleanup(Context context, String requested) {
        File[] files = directory(context).listFiles();
        if (files == null) return;
        for (File file : files) if (safe(file.getName()) && !file.getName().equals(active)
                && !file.getName().equals(requested)) file.delete();
    }

    /** Small worker-thread preview of the requested selection, independent of the active emoji cache. */
    public static synchronized Bitmap[] preview(Context context, String[] samples) {
        Bitmap[] result = new Bitmap[samples.length];
        FontFace candidate = null;
        String requested = prefs(context).getString(KEY, "");
        if (supported() && safe(requested)) {
            try {
                File file = new File(directory(context), requested);
                OriGramEmojiFontFile.validate(file);
                candidate = new FontFace(file);
            } catch (Exception e) { FileLog.e(e); }
        }
        for (int i = 0; i < samples.length; i++) {
            if (candidate != null) {
                try { result[i] = render(candidate, Emoji.fixEmoji(samples[i])); }
                catch (RuntimeException e) { FileLog.e(e); }
            }
            if (result[i] != null) continue;
            try {
                String wanted = Emoji.fixEmoji(samples[i]);
                outer: for (int page = 0; page < EmojiData.data.length; page++) {
                    for (int index = 0; index < EmojiData.data[page].length; index++) {
                        if (wanted.equals(Emoji.fixEmoji(EmojiData.data[page][index]))) {
                            result[i] = EmojiPack.getInstance().getEmoji(page, index);
                            break outer;
                        }
                    }
                }
            } catch (Exception e) { FileLog.e(e); }
        }
        return result;
    }

    /** Invoked by Emoji.loadEmoji on globalQueue. No second persistent bitmap cache. */
    public static Bitmap bitmap(String text) {
        if (!supported() || active.isEmpty()) return null;
        // The active file is immutable for this process. Importing another font
        // can block on a content provider and must not stall globalQueue.
        synchronized (RENDER_LOCK) {
            if (!attempted) {
                attempted = true;
                try {
                    File activeFile = new File(directory(ApplicationLoader.applicationContext), active);
                    OriGramEmojiFontFile.validate(activeFile);
                    face = new FontFace(activeFile);
                } catch (Exception e) { FileLog.e(e); }
            }
            if (face == null) return null;
            try { return render(face, Emoji.fixEmoji(text)); }
            catch (RuntimeException e) { return null; }
        }
    }

    @android.annotation.TargetApi(31)
    private static final class FontFace {
        final Font font;
        final Typeface typeface;
        FontFace(File file) throws IOException {
            font = new Font.Builder(file).build();
            typeface = new Typeface.CustomFallbackBuilder(new FontFamily.Builder(font).build()).build();
        }
    }

    @android.annotation.TargetApi(31)
    private static Bitmap render(FontFace face, String text) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setTypeface(face.typeface);
        paint.setTextSize(56);
        if (!paint.hasGlyph(text)) return null;
        PositionedGlyphs glyphs = TextRunShaper.shapeTextRun(text, 0, text.length(), 0, text.length(), 0, 0, false, paint);
        // EmojiData stores complete sequences. Reject decomposed or fallback glyphs.
        if (glyphs.glyphCount() != 1 || glyphs.getGlyphId(0) == 0) return null;
        Font used = glyphs.getFont(0);
        if (used.getSourceIdentifier() != face.font.getSourceIdentifier()) return null;
        int glyph = glyphs.getGlyphId(0);
        RectF bounds = new RectF();
        used.getGlyphBounds(glyph, paint, bounds);
        if (bounds.isEmpty() || !Float.isFinite(bounds.width()) || !Float.isFinite(bounds.height())) return null;
        float scale = Math.min(1f, 60f / Math.max(bounds.width(), bounds.height()));
        Bitmap result = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        canvas.translate(SIDE / 2f, SIDE / 2f);
        canvas.scale(scale, scale);
        canvas.drawGlyphs(new int[]{glyph}, 0, new float[]{-bounds.centerX(), -bounds.centerY()}, 0, 1, used, paint);
        return result;
    }
}
