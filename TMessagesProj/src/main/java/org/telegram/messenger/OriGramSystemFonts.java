package org.telegram.messenger;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** Process-scoped font choice: never invalidate existing layout or Typeface caches mid-session. */
public final class OriGramSystemFonts {
    private static final String PREFS = "origram_system_fonts";
    private static final String KEY = "enabled";
    private static volatile boolean active;
    private static volatile Typeface custom;
    private static String activeId = "";
    private static final String CUSTOM = "custom_font", PREFIX = "font.";
    private OriGramSystemFonts() {}

    public static void initialize(Context context) {
        active = requested(context);
        activeId = requestedId(context);
        if (!activeId.isEmpty()) custom = load(context, activeId);
    }
    public static boolean active() { return active || custom != null; }
    public static boolean requested(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
    }
    public static void request(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).remove(CUSTOM).apply();
    }

    /** Called under AndroidUtilities' existing font cache lock; null means keep the asset. */
    static Typeface resolve(String path) {
        if (!active && custom == null) return null;
        OriGramFontPolicy.Face face = OriGramFontPolicy.resolve(path);
        if (face == null) return null;
        if (custom != null && "sans-serif".equals(face.family)) return weighted(custom, face.weight, face.italic);
        if (!active) return null;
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

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    private static boolean safe(String id) { return id != null && id.matches("[0-9a-f]{64}"); }
    private static File dir(Context context) { return new File(context.getFilesDir(), "origram_text_fonts"); }
    private static File file(Context context, String id) { return new File(dir(context), id + ".font"); }
    public static String requestedId(Context context) {
        String id = prefs(context).getString(CUSTOM, "");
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
            if (safe(id) && file(context, id).isFile()) entries.add(new Entry(id, (String) pair.getValue()));
        }
        entries.sort(Comparator.comparing(e -> e.name.toLowerCase(Locale.ROOT)));
        return entries;
    }
    public static boolean supported() { return Build.VERSION.SDK_INT >= 26; }
    private static Typeface load(Context context, String id) {
        if (!supported() || !safe(id) || !file(context, id).isFile()) return null;
        try {
            return new Typeface.Builder(file(context, id)).build();
        } catch (RuntimeException e) { FileLog.e(e); return null; }
    }
    public static Typeface preview(Context context) { return load(context, requestedId(context)); }
    public static Typeface preview(Context context, String id) { return load(context, id); }
    public static Typeface weighted(Typeface base, int weight, boolean italic) {
        if (base == null) return null;
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(base, weight, italic);
        return Typeface.create(base, (weight >= 500 ? Typeface.BOLD : Typeface.NORMAL) | (italic ? Typeface.ITALIC : 0));
    }
    /** Regular text in shared chat and interface paints. Null preserves platform defaults. */
    public static Typeface regular() { return custom; }
    public static boolean pending(Context context) {
        return !activeId.equals(requestedId(context)) || active != requested(context);
    }
    public static boolean select(Context context, String id) {
        if (!safe(id) || !file(context, id).isFile()) return false;
        return prefs(context).edit().putString(CUSTOM, id).putBoolean(KEY, false).commit();
    }
    public static String exportName(Context context, String id, String label) {
        return OriGramFontMetadata.exportName(safe(id) ? file(context, id) : new File(""), label);
    }
    public static synchronized void export(Context context, String id, java.io.OutputStream output) throws IOException {
        if (!safe(id) || !prefs(context).contains(PREFIX + id)) throw new IOException("Font not installed");
        OriGramFontMetadata.export(file(context, id), output);
    }

    public static synchronized boolean remove(Context context, String id) {
        if (!safe(id)) return false;
        SharedPreferences.Editor edit = prefs(context).edit().remove(PREFIX + id);
        if (id.equals(requestedId(context))) edit.remove(CUSTOM).putBoolean(KEY, false);
        if (!edit.commit()) return false;
        // Never unlink the font still mapped by this process. Removed active files
        // are reclaimed on a later import, after the next process start.
        if (!id.equals(activeId)) file(context, id).delete();
        return true;
    }
    /** Worker thread only. Content-addressed, bounded, and selected only after validation. */
    public static synchronized void install(Context context, Uri uri) throws Exception {
        if (!supported()) throw new IOException("Android 8 required");
        File root = dir(context);
        if (!root.isDirectory() && !root.mkdirs()) throw new IOException("Font directory");
        File tmp = File.createTempFile("import-", ".tmp", root);
        File dest = null;
        boolean created = false, committed = false;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(tmp)) {
                if (in == null) throw new IOException("Missing font");
                byte[] buffer = new byte[16384];
                long total = 0; int n;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > 32L * 1024 * 1024) throw new IOException("Font too large");
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
                out.getFD().sync();
            }
            OriGramEmojiFontFile.validateText(tmp);
            Typeface candidate = new Typeface.Builder(tmp).build();
            if (candidate == null) throw new IOException("Invalid font");
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setTypeface(candidate);
            if (!paint.hasGlyph("A") || !paint.hasGlyph("a")) throw new IOException("Missing text glyphs");
            StringBuilder idBuilder = new StringBuilder(64);
            for (byte b : digest.digest()) idBuilder.append(String.format(Locale.ROOT, "%02x", b & 255));
            String id = idBuilder.toString();
            dest = file(context, id);
            String name = prefs(context).getString(PREFIX + id, "");
            if (name.isEmpty()) {
                name = "TTF / OTF";
                try (android.database.Cursor cursor = context.getContentResolver().query(uri,
                        new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        String value = cursor.getString(0);
                        if (value != null && !value.isEmpty()) name = value.substring(0, Math.min(120, value.length()));
                    }
                } catch (RuntimeException ignored) {}
            }
            name = OriGramFontMetadata.displayName(tmp, name);
            if (!dest.isFile()) {
                if (!tmp.renameTo(dest)) throw new IOException("Could not save font");
                created = true;
            }
            committed = prefs(context).edit().putString(PREFIX + id, name).putString(CUSTOM, id)
                    .putBoolean(KEY, false).commit();
            if (!committed) throw new IOException("Could not save font selection");
            File[] files = root.listFiles();
            if (files != null) for (File old : files) {
                String filename = old.getName();
                if (!filename.endsWith(".font")) continue;
                String key = filename.substring(0, filename.length() - 5);
                if (safe(key) && !key.equals(activeId) && !prefs(context).contains(PREFIX + key)) old.delete();
            }
        } finally {
            tmp.delete();
            if (created && !committed && dest != null) dest.delete();
        }
    }
}
