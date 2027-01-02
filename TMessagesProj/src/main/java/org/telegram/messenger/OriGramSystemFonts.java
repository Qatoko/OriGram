package org.telegram.messenger;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** Prepared font generations; apply explicitly after the preview, never during slider movement. */
public final class OriGramSystemFonts {
    private static final String PREFS = "origram_system_fonts";
    private static final String KEY = "enabled";
    private static volatile Selection selection = new Selection(false, "", new Variation(Collections.emptyMap()), null, Collections.emptyMap());
    private static volatile int generation;
    private static final Set<String> usedFiles = Collections.synchronizedSet(new HashSet<>());

    public static final class Selection {
        final boolean system;
        final String id;
        final Variation variation;
        final Typeface regular;
        final Map<String, Typeface> faces;

        Selection(boolean system, String id, Variation variation, Typeface regular, Map<String, Typeface> faces) {
            this.system = system;
            this.id = id;
            this.variation = variation;
            this.regular = regular;
            this.faces = Collections.unmodifiableMap(new HashMap<>(faces));
        }
    }

    private static String faceKey(int weight, boolean italic) { return weight + ":" + italic; }

    /** Worker-thread preparation. No live caches or views are changed here. */
    public static Selection prepare(Context context) {
        String id = requestedId(context);
        boolean system = requested(context);
        Variation variation = variation(context, id);
        if (id.isEmpty()) {
            return new Selection(system, id, variation, system ? null : telegramRegular(context), Collections.emptyMap());
        }
        File file = file(context, id);
        List<OriGramFontAxes.Axis> axes = axes(context, id);
        Typeface normal = styled(file, axes, variation, 400, false);
        if (normal == null) return null;
        Map<String, Typeface> faces = new HashMap<>();
        for (int weight : new int[]{400, 500, 800}) for (boolean italic : new boolean[]{false, true}) {
            if (weight == 400 && !italic) continue;
            Typeface face = styled(file, axes, variation, weight, italic);
            if (face != null) faces.put(faceKey(weight, italic), face);
        }
        return new Selection(false, id, variation, normal, faces);
    }

    public static boolean matches(Context context, Selection prepared) {
        return prepared != null && prepared.id.equals(requestedId(context))
                && prepared.system == requested(context)
                && prepared.variation.key.equals(variation(context, prepared.id).key);
    }

    /** Called with AndroidUtilities' font cache lock held, before the views are rebuilt. */
    static void publish(Selection prepared) {
        if (!prepared.id.isEmpty()) usedFiles.add(prepared.id);
        selection = prepared;
        generation++;
    }

    public static int generation() { return generation; }
    private static final android.util.LruCache<String, List<OriGramFontAxes.Axis>> AXES = new android.util.LruCache<>(12);
    private static final String CUSTOM = "custom_font", PREFIX = "font.";
    private OriGramSystemFonts() {}

    public static void initialize(Context context) {
        Selection prepared = prepare(context);
        if (prepared != null) publish(prepared);
    }
    // Active means an override of the Telegram font.
    public static boolean active() { Selection current = selection; return current.system || !current.id.isEmpty(); }
    public static boolean telegramSelected() {
        Selection current = selection;
        return !current.system && current.id.isEmpty() && current.regular != null;
    }

    private static volatile Typeface telegramRegular;

    public static Typeface telegramRegular(Context context) {
        Typeface face = telegramRegular;
        if (face == null) {
            synchronized (OriGramSystemFonts.class) {
                face = telegramRegular;
                if (face == null) {
                    try {
                        face = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.origram_roboto_regular);
                        telegramRegular = face;
                    } catch (RuntimeException e) {
                        FileLog.e(e);
                    }
                }
            }
        }
        return face;
    }
    public static boolean requested(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
    }
    public static void request(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).remove(CUSTOM).apply();
    }

    /** Called under AndroidUtilities' existing font cache lock; null means keep the asset. */
    static Typeface resolve(String path) {
        Selection current = selection;
        if (!current.system && current.id.isEmpty()) return null;
        OriGramFontPolicy.Face face = OriGramFontPolicy.resolve(path);
        if (face == null) return null;
        if (current.regular != null && "sans-serif".equals(face.family)) {
            if (face.weight == 400 && !face.italic) return current.regular;
            Typeface styled = current.faces.get(faceKey(face.weight, face.italic));
            return styled != null ? styled : weighted(current.regular, face.weight, face.italic);
        }
        if (!current.system) return null;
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

    /** Immutable variation snapshot shared by preview keys and background rendering. */
    public static final class Variation {
        private final Map<String, Float> values;
        public final String key;
        Variation(Map<String, Float> values) {
            this.values = Collections.unmodifiableMap(new TreeMap<>(values));
            StringBuilder out = new StringBuilder();
            for (Map.Entry<String, Float> e : this.values.entrySet()) {
                out.append(e.getKey()).append('=').append(Float.toHexString(e.getValue())).append(';');
            }
            key = out.toString();
        }
        public float value(OriGramFontAxes.Axis axis) {
            Float value = values.get(axis.tag);
            return value == null ? axis.normal : axis.clamp(value);
        }
    }

    private static String axisPrefix(String id) { return "axis." + id + "."; }
    public static Variation variation(Context context, String id) {
        Map<String, Float> values = new TreeMap<>();
        if (safe(id)) {
            String prefix = axisPrefix(id);
            for (Map.Entry<String, ?> pair : prefs(context).getAll().entrySet()) {
                if (!pair.getKey().startsWith(prefix) || !(pair.getValue() instanceof Float)) continue;
                String tag = pair.getKey().substring(prefix.length());
                float value = (Float) pair.getValue();
                if (tag.matches("[A-Za-z0-9 ]{4}") && Float.isFinite(value)) values.put(tag, value);
            }
        }
        return new Variation(values);
    }

    /** File inspection should run off the UI thread; imported files are immutable. */
    public static List<OriGramFontAxes.Axis> axes(Context context, String id) {
        if (!supported() || !safe(id) || !file(context, id).isFile()) return Collections.emptyList();
        List<OriGramFontAxes.Axis> cached = AXES.get(id);
        if (cached != null) return cached;
        List<OriGramFontAxes.Axis> result = OriGramFontAxes.read(file(context, id));
        AXES.put(id, result);
        return result;
    }

    public static void setAxis(Context context, String id, OriGramFontAxes.Axis axis, float value) {
        if (!safe(id) || !prefs(context).contains(PREFIX + id)) return;
        SharedPreferences.Editor edit = prefs(context).edit();
        float clamped = axis.clamp(value);
        String key = axisPrefix(id) + axis.tag;
        if (Float.compare(clamped, axis.normal) == 0) edit.remove(key);
        else edit.putFloat(key, clamped);
        edit.apply();
    }

    public static void resetAxes(Context context, String id) {
        if (!safe(id)) return;
        SharedPreferences.Editor edit = prefs(context).edit();
        clearAxes(context, id, edit);
        edit.apply();
    }

    private static void clearAxes(Context context, String id, SharedPreferences.Editor edit) {
        String prefix = axisPrefix(id);
        for (String key : prefs(context).getAll().keySet()) if (key.startsWith(prefix)) edit.remove(key);
    }

    public static Typeface[] previewFaces(Context context, String id, Variation variation) {
        if (!supported() || !safe(id) || !file(context, id).isFile()) return null;
        List<OriGramFontAxes.Axis> axes = axes(context, id);
        File file = file(context, id);
        Typeface normal = styled(file, axes, variation, 400, false);
        if (normal == null) return null;
        Typeface[] result = {normal, styled(file, axes, variation, 500, false),
                styled(file, axes, variation, 700, false), styled(file, axes, variation, 400, true)};
        for (int i = 1; i < result.length; i++) {
            if (result[i] == null) result[i] = weighted(normal, i == 1 ? 500 : i == 2 ? 700 : 400, i == 3);
        }
        return result;
    }

    private static Typeface styled(File file, List<OriGramFontAxes.Axis> axes, Variation variation,
                                   int weight, boolean italic) {
        if (!supported() || file == null || !file.isFile()) return null;
        try {
            Typeface.Builder builder = new Typeface.Builder(file);
            StringBuilder settings = new StringBuilder();
            boolean hasWeight = false, hasSlant = false, hasItalicAxis = false;
            for (OriGramFontAxes.Axis axis : axes) if ("ital".equals(axis.tag)) hasItalicAxis = true;
            int resolvedWeight = weight;
            for (OriGramFontAxes.Axis axis : axes) {
                float value = variation.value(axis);
                if ("wght".equals(axis.tag)) {
                    hasWeight = true;
                    value = axis.clamp(value + weight - 400);
                    resolvedWeight = Math.max(1, Math.min(1000, Math.round(value)));
                } else if ("ital".equals(axis.tag)) {
                    hasSlant = true;
                    if (italic) value = axis.clamp(1f);
                } else if ("slnt".equals(axis.tag) && !hasItalicAxis) {
                    hasSlant = true;
                    if (italic) value = axis.clamp(value + (axis.min < 0 ? -12f : 12f));
                }
                if (settings.length() > 0) settings.append(',');
                settings.append('\'').append(axis.tag).append("' ").append(Float.toString(value));
            }
            if (settings.length() > 0) builder.setFontVariationSettings(settings.toString());
            if (hasWeight) builder.setWeight(resolvedWeight);
            if (hasSlant && italic) builder.setItalic(true);
            Typeface built = builder.build();
            if (built == null) return null;
            if ((!hasWeight && weight != 400) || (italic && !hasSlant)) {
                return weighted(built, hasWeight ? resolvedWeight : weight, italic);
            }
            return built;
        } catch (RuntimeException e) {
            FileLog.e(e);
            return null;
        }
    }
    public static Typeface preview(Context context, String id) { return load(context, id); }
    public static Typeface weighted(Typeface base, int weight, boolean italic) {
        if (base == null) return null;
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(base, weight, italic);
        return Typeface.create(base, (weight >= 500 ? Typeface.BOLD : Typeface.NORMAL) | (italic ? Typeface.ITALIC : 0));
    }
    /** Regular text for Telegram/custom; null intentionally selects the platform default in Android mode. */
    public static Typeface regular() { return selection.regular; }
    public static boolean pending(Context context) {
        return !matches(context, selection);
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
        clearAxes(context, id, edit);
        AXES.remove(id);
        if (id.equals(requestedId(context))) edit.remove(CUSTOM).putBoolean(KEY, false);
        if (!edit.commit()) return false;
        // Never unlink the font still mapped by this process. Removed active files
        // are reclaimed on a later import, after the next process start.
        if (!usedFiles.contains(id)) file(context, id).delete();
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
                if (safe(key) && !usedFiles.contains(key) && !prefs(context).contains(PREFIX + key)) old.delete();
            }
        } finally {
            tmp.delete();
            if (created && !committed && dest != null) dest.delete();
        }
    }
}
