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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Local emoji fonts. A generation swap replaces the existing 64px bitmap cache. */
public final class OriGramLocalEmoji {
    private static final String PREFS = "origram_local_emoji";
    private static final String KEY = "font";
    private static final String NAME = "name";
    private static final String PREFIX = "pack.", HASH = "hash.";
    private static final int SIDE = 64;
    private static volatile RenderState renderer = new RenderState("");
    private static volatile File root;
    private static final java.util.concurrent.ExecutorService LIVE_QUEUE =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final java.util.concurrent.atomic.AtomicInteger LIVE_REVISION =
            new java.util.concurrent.atomic.AtomicInteger();
    private OriGramLocalEmoji() {}

    public static boolean supported() { return Build.VERSION.SDK_INT >= 31; }
    public static void initialize(Context context) {
        String selected = prefs(context).getString(KEY, "");
        String active = safe(selected) ? selected : "";
        renderer = new RenderState(active);
        // Migrate the previously installed single pack without touching its bytes.
        if (!active.isEmpty() && new File(directory(context), active).isFile()
                && !prefs(context).contains(PREFIX + active)) {
            prefs(context).edit().putString(PREFIX + active, prefs(context).getString(NAME, "TTF / OTF")).apply();
        }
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
        return !renderer.id.equals(requestedId(context));
    }
    public static String requestedId(Context context) {
        String id = prefs(context).getString(KEY, "");
        return safe(id) ? id : "";
    }
    public static final class Entry {
        public final String id, name;
        Entry(String id, String name) { this.id = id; this.name = name; }
    }
    public static List<Entry> entries(Context context) {
        ArrayList<Entry> entries = new ArrayList<>();
        for (Map.Entry<String, ?> pair : prefs(context).getAll().entrySet()) {
            String key = pair.getKey();
            if (!key.startsWith(PREFIX) || !(pair.getValue() instanceof String)) continue;
            String id = key.substring(PREFIX.length());
            if (safe(id) && new File(directory(context), id).isFile()) {
                entries.add(new Entry(id, (String) pair.getValue()));
            }
        }
        entries.sort(Comparator.comparing(e -> e.name.toLowerCase(Locale.ROOT)));
        return entries;
    }
    public static boolean select(Context context, String id) {
        if (!safe(id) || !new File(directory(context), id).isFile()) return false;
        String name = prefs(context).getString(PREFIX + id, "");
        if (name.isEmpty()) return false;
        return prefs(context).edit().putString(KEY, id).putString(NAME, name).commit();
    }
    public static String exportName(Context context, String id, String label) {
        return OriGramFontMetadata.exportName(safe(id) ? new File(directory(context), id) : new File(""), label);
    }
    public static synchronized void export(Context context, String id, java.io.OutputStream output) throws IOException {
        if (!safe(id) || !prefs(context).contains(PREFIX + id)) throw new IOException("Font not installed");
        OriGramFontMetadata.export(new File(directory(context), id), output);
    }

    public static synchronized boolean remove(Context context, String id) {
        if (!safe(id)) return false;
        SharedPreferences.Editor edit = prefs(context).edit().remove(PREFIX + id).remove(HASH + id);
        if (id.equals(requestedId(context))) edit.remove(KEY).remove(NAME);
        if (!edit.commit()) return false;
        if (!id.equals(renderer.id)) new File(directory(context), id).delete();
        return true;
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(64);
        for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 255));
        return out.toString();
    }
    private static String hashFile(File file) throws IOException {
        MessageDigest md = digest();
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[16384]; int n;
            while ((n = in.read(buffer)) != -1) md.update(buffer, 0, n);
        }
        return hex(md.digest());
    }

    /** Call on worker thread. Keep the active file until the live renderer is replaced. */
    public static synchronized void install(Context context, Uri uri) throws IOException {
        if (!supported()) throw new IOException("Android 12 required");
        File dir = directory(context);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Font directory");
        String id = UUID.randomUUID().toString() + ".font";
        File file = new File(dir, id);
        boolean committed = false;
        MessageDigest md = digest();
        try {
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(file)) {
                if (in == null) throw new IOException("Missing font");
                byte[] buffer = new byte[16384]; long total = 0; int n;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > OriGramEmojiFontFile.MAX_BYTES) throw new IOException("Font too large");
                    md.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
                out.getFD().sync();
            }
            String hash = hex(md.digest());
            SharedPreferences metadata = prefs(context);
            for (Entry entry : entries(context)) {
                String oldHash = metadata.getString(HASH + entry.id, "");
                if (oldHash.isEmpty()) {
                    try {
                        oldHash = hashFile(new File(dir, entry.id));
                        metadata.edit().putString(HASH + entry.id, oldHash).apply();
                    } catch (IOException ignored) {}
                }
                if (hash.equals(oldHash)) {
                    String label = OriGramFontMetadata.displayName(file, entry.name);
                    if (!metadata.edit().putString(PREFIX + entry.id, label).commit()
                            || !select(context, entry.id)) throw new IOException("Could not select font");
                    return; // the temporary copy is removed by finally
                }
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
            name = OriGramFontMetadata.displayName(file, name);
            SharedPreferences preferences = prefs(context);
            String previous = preferences.getString(KEY, ""), previousName = preferences.getString(NAME, "");
            committed = preferences.edit().putString(KEY, id).putString(NAME, name)
                    .putString(PREFIX + id, name).putString(HASH + id, hash).commit();
            if (!committed) {
                preferences.edit().putString(KEY, previous).putString(NAME, previousName)
                        .remove(PREFIX + id).remove(HASH + id).commit();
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
        for (File file : files) if (safe(file.getName()) && !file.getName().equals(renderer.id)
                && !file.getName().equals(requested) && !prefs(context).contains(PREFIX + file.getName())) file.delete();
    }

    /** Small worker-thread preview, independent of the active emoji cache. */
    public static Bitmap[] preview(Context context, String[] samples) {
        return preview(context, requestedId(context), samples);
    }
    public static synchronized Bitmap[] preview(Context context, String requested, String[] samples) {
        Bitmap[] result = new Bitmap[samples.length];
        FontFace candidate = null;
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

    /** Prepare the requested font off the UI thread, then publish it with a fresh
     * emoji cache on the UI thread. Older requests can never overwrite a newer choice. */
    public static void applyRequested(Context context, java.util.function.Consumer<Boolean> done) {
        final Context app = context.getApplicationContext();
        final String id = requestedId(app);
        final int revision = LIVE_REVISION.incrementAndGet();
        LIVE_QUEUE.execute(() -> {
            if (revision != LIVE_REVISION.get()) return;
            final RenderState next = new RenderState(id);
            final boolean ok = next.prepare(app);
            AndroidUtilities.runOnUIThread(() -> {
                if (revision != LIVE_REVISION.get() || !id.equals(requestedId(app))) return;
                if (ok && !renderer.id.equals(id)) {
                    renderer = next;
                    Emoji.reloadLocalEmoji();
                    LIVE_QUEUE.execute(() -> {
                        synchronized (OriGramLocalEmoji.class) {
                            cleanup(app, requestedId(app));
                        }
                    });
                }
                if (done != null) done.accept(ok);
            });
        });
    }

    /** Invoked by Emoji.loadEmoji on globalQueue. No second persistent bitmap cache. */
    public static Bitmap bitmap(String text) {
        return renderer.bitmap(text);
    }

    private static final class RenderState {
        final String id;
        private boolean attempted;
        private FontFace face;

        RenderState(String id) { this.id = id; }

        synchronized boolean prepare(Context context) {
            if (id.isEmpty()) return true;
            if (!supported()) return false;
            if (!attempted) {
                attempted = true;
                try {
                    File file = new File(directory(context), id);
                    OriGramEmojiFontFile.validate(file);
                    face = new FontFace(file);
                } catch (Exception e) { FileLog.e(e); }
            }
            return face != null;
        }

        synchronized Bitmap bitmap(String text) {
            if (id.isEmpty() || !prepare(ApplicationLoader.applicationContext)) return null;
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
