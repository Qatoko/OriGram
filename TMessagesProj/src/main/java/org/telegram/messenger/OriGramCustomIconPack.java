package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import org.json.JSONObject;
import org.json.JSONArray;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipFile;

/** Ordered imported overlays; bundled resources remain the fallback.
 * Import off the UI thread; changes take effect after a process restart. */
public final class OriGramCustomIconPack {
    private static final String PREFS = "origram_custom_icons";
    private static final String ACTIVE = "requested_generation";
    private static final String NAME = "requested_name";
    private static final String STACK = "requested_stack_v1";
    private static final long MAX_STORAGE = 256L * 1024 * 1024;
    private static final long MAX_ARCHIVE = 100L * 1024 * 1024;
    private static final int MAX_DIMENSION = 512;
    private static final int MAX_METADATA = 256 * 1024;
    private static final java.util.regex.Pattern INDEX_FILE = java.util.regex.Pattern.compile("icon-[0-9]{1,4}");
    private static final java.util.regex.Pattern ICON_KEY = java.util.regex.Pattern.compile("[A-Za-z0-9_]+");
    /** Immutable generation identity, with lazy index construction only at cold start. */
    static final class Prepared {
        final File root;
        final List<String> generations;
        private volatile Map<String, List<File>> files;

        Prepared(File root, List<String> generations, Map<String, List<File>> files) {
            this.root = root;
            this.generations = Collections.unmodifiableList(new ArrayList<>(generations));
            this.files = files;
        }

        static Prepared empty() { return new Prepared(null, Collections.emptyList(), Collections.emptyMap()); }

        Map<String, List<File>> files() {
            Map<String, List<File>> result = files;
            if (result != null) return result;
            synchronized (this) {
                if (files == null) files = buildFiles(root, generations);
                return files;
            }
        }
    }
    private static volatile OriGramIconStack requested = new OriGramIconStack(Collections.emptyList());
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(4 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    };
    private OriGramCustomIconPack() {}

    public static final class ImportResult {
        public final String name;
        public final int supported, skipped;
        ImportResult(String name, int supported, int skipped) {
            this.name = name; this.supported = supported; this.skipped = skipped;
        }
    }

    private static File root(Context context) { return new File(context.getFilesDir(), "origram_custom_icons"); }
    private static SharedPreferences prefs(Context context) { return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    private static boolean generationName(String value) { return value != null && value.matches("pack-[a-f0-9-]{36}"); }
    static Prepared initialize(Context context) {
        requested = readStack(context);
        cache.evictAll();
        return new Prepared(root(context), requested.enabledGenerations(), null);
    }

    static List<String> requestedGenerations() { return requested.enabledGenerations(); }

    static synchronized Prepared prepare(Context context) {
        File root = root(context);
        List<String> generations = requestedGenerations();
        return new Prepared(root, generations, buildFiles(root, generations));
    }

    private static List<String> activeGenerations() {
        return OriGramIconPacks.active().custom.generations;
    }

    /** Run after the screen rebuild, on a worker; no referenced bitmaps are recycled. */
    public static synchronized void pruneInactive(Context context) {
        cleanup(root(context));
    }

    private static OriGramIconStack readStack(Context context) {
        SharedPreferences pref = prefs(context);
        List<OriGramIconStack.Layer> entries = new ArrayList<>();
        try {
            String raw = pref.getString(STACK, null);
            if (raw != null) {
                JSONArray array = new JSONArray(raw);
                for (int i = 0; i < Math.min(array.length(), OriGramIconStack.MAX_PACKS); i++) {
                    JSONObject item = array.getJSONObject(i);
                    String generation = item.getString("generation");
                    if (generationName(generation) && new File(root(context), generation).isDirectory()) {
                        entries.add(new OriGramIconStack.Layer(item.getString("id"), item.getString("name"), generation, item.getBoolean("enabled")));
                    }
                }
            } else {
                String generation = pref.getString(ACTIVE, null);
                if (generationName(generation) && new File(root(context), generation).isDirectory())
                    entries.add(new OriGramIconStack.Layer(generation, pref.getString(NAME, "Custom"), generation, true));
            }
            return new OriGramIconStack(entries);
        } catch (Exception e) { return new OriGramIconStack(Collections.emptyList()); }
    }

    private static void save(Context context, OriGramIconStack next) throws Exception {
        JSONArray array = new JSONArray();
        for (OriGramIconStack.Layer layer : next.layers()) {
            JSONObject item = new JSONObject();
            item.put("id", layer.id); item.put("name", layer.name);
            item.put("generation", layer.generation); item.put("enabled", layer.enabled);
            array.put(item);
        }
        SharedPreferences pref = prefs(context);
        String previous = pref.getString(STACK, null);
        if (!pref.edit().putString(STACK, array.toString()).commit()) {
            pref.edit().putString(STACK, previous).commit();
            throw new IOException("Cannot save icon selection");
        }
        requested = next;
    }

    public static List<OriGramIconStack.Layer> getRequestedLayers() { return requested.layers(); }
    public static boolean isPending(Context context) {
        return !requested.enabledGenerations().equals(activeGenerations());
    }

    public static synchronized void edit(Context context, String generation, int action) throws Exception {
        OriGramIconStack next = requested.edit(generation, action);
        save(context, next);
        cleanup(root(context));
    }

    public static synchronized void move(Context context, String generation, String target) throws Exception {
        OriGramIconStack next = requested.moveTo(generation, target);
        if (next != requested) save(context, next);
    }

    /** Evaluate the requested configuration without changing the active resource mapping. Call off UI thread. */
    public static synchronized Drawable[] preview(Context context, int[] ids) {
        Resources base = OriGramIconResources.unwrap(context.getResources());
        int[] resolved = OriGramIconPacks.previewIds(base, ids);
        Map<String, List<File>> candidates = buildFiles(root(context), requested.enabledGenerations());
        Drawable[] result = new Drawable[ids.length];
        for (int i = 0; i < ids.length; i++) {
            try {
                Drawable fallback = base.getDrawable(resolved[i], null);
                result[i] = render(base, ids[i], fallback, candidates);
            } catch (Resources.NotFoundException ignored) { }
        }
        return result;
    }
    public static boolean canExport(Context context, String generation) {
        return generationName(generation) && new File(new File(root(context), generation), "input.icons").isFile();
    }

    /** Export the exact validated original archive, preserving metadata and vector sources. */
    public static synchronized void export(Context context, String generation, OutputStream output) throws IOException {
        boolean installed = false;
        for (OriGramIconStack.Layer layer : requested.layers()) if (layer.generation.equals(generation)) { installed = true; break; }
        if (!installed || !canExport(context, generation)) throw new IOException("Icon pack no longer available");
        File source = new File(new File(root(context), generation), "input.icons");
        try (InputStream input = new FileInputStream(source)) {
            byte[] buffer = new byte[16384]; long total = 0; int n;
            while ((n = input.read(buffer)) != -1) {
                total += n;
                if (total > MAX_ARCHIVE) throw new IOException("Icon archive too large");
                output.write(buffer, 0, n);
            }
        }
        output.flush();
    }

    private static OriGramIconStack.Layer findGeneration(String generation) throws IOException {
        for (OriGramIconStack.Layer layer : requested.layers()) if (layer.generation.equals(generation)) return layer;
        throw new IOException("Icon pack no longer available");
    }

    private static OriGramIconStack.Layer findId(String id) throws IOException {
        for (OriGramIconStack.Layer layer : requested.layers()) if (layer.id.equals(id)) return layer;
        throw new IOException("Icon pack no longer available");
    }

    /** Create an empty, exportable layer. No active resources change until explicit apply. */
    public static synchronized OriGramIconStack.Layer create(Context context, String name) throws Exception {
        name = name.trim();
        if (name.isEmpty() || name.length() > 200) throw new IOException("Invalid pack name");
        String id = "origram-" + UUID.randomUUID();
        JSONObject metadata = new JSONObject();
        metadata.put("schemaVersion", 1); metadata.put("packId", id); metadata.put("packName", name);
        metadata.put("author", ""); metadata.put("version", "1.0"); metadata.put("icons", new JSONObject());
        rebuild(context, null, null, metadata, null, null, null);
        return findId(id);
    }

    /** Searchable resource catalog: only common interface glyphs, not arbitrary artwork. */
    public static String[] catalog() {
        TreeSet<String> names = new TreeSet<>();
        for (java.lang.reflect.Field field : R.drawable.class.getFields()) {
            String name = field.getName();
            if (field.getType() == int.class && editableName(name)) names.add(name);
        }
        return names.toArray(new String[0]);
    }
    private static boolean editableName(String name) {
        return name != null && name.matches("(msg|menu|input|chats|attach|ic_ab)_[A-Za-z0-9_]+")
                && !name.endsWith("_background") && !name.endsWith("_bg");
    }

    /** Compare the actual native resource to this particular layer, independent of enabled state. */
    public static synchronized Drawable[] editorPreview(Context context, String generation, String name) throws Exception {
        findGeneration(generation);
        Resources base = OriGramIconResources.unwrap(context.getResources());
        String pkg = base.getResourcePackageName(R.array.origram_icon_pack_native_map);
        int id = base.getIdentifier(name, "drawable", pkg);
        if (!editableName(name) || id == 0) throw new IOException("Unknown icon");
        int nativeId = OriGramIconPacks.nativePreviewId(base, id);
        Drawable nativeIcon = base.getDrawable(nativeId, null);
        Map<String, List<File>> files = buildFiles(root(context), Collections.singletonList(generation));
        Drawable fallback = base.getDrawable(nativeId, null);
        Drawable custom = files.containsKey(name) ? render(base, id, fallback, files) : null;
        if (custom == fallback) custom = null;
        return new Drawable[]{nativeIcon, custom};
    }

    public static synchronized OriGramIconStack.Layer replaceIcon(Context context, String generation, String name,
                                                                 InputStream replacement) throws Exception {
        OriGramIconStack.Layer layer = findGeneration(generation);
        if (!editableName(name)) throw new IOException("Unknown icon");
        Resources res = context.getResources();
        if (res.getIdentifier(name, "drawable", res.getResourcePackageName(R.array.origram_icon_pack_native_map)) == 0)
            throw new IOException("Unknown icon");
        File original = new File(new File(root(context), generation), "input.icons");
        OriGramIconArchive.Manifest manifest = OriGramIconArchive.validate(original);
        JSONObject metadata = parseJson(manifest.json);
        JSONObject icons = metadata.getJSONObject("icons");
        String old = icons.has(name) ? requireString(icons, name) : null;
        if (replacement == null && old == null) return layer;
        String path = null; byte[] bytes = null;
        if (replacement != null) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384]; int n;
            while ((n = replacement.read(buffer)) != -1) {
                if (data.size() + n > 10 * 1024 * 1024) throw new IOException("Icon too large");
                data.write(buffer, 0, n);
            }
            bytes = data.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            String extension;
            if ("image/png".equals(bounds.outMimeType) || "image/webp".equals(bounds.outMimeType)) {
                extension = "image/png".equals(bounds.outMimeType) ? "png" : "webp";
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > MAX_DIMENSION || bounds.outHeight > MAX_DIMENSION)
                    throw new IOException("Invalid icon dimensions");
            } else {
                if (bytes.length > 131072) throw new IOException("SVG too large");
                OriGramIconSvg.validate(StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString());
                extension = "svg";
            }
            path = "origram_edit_" + UUID.randomUUID() + "." + extension;
            icons.put(name, path);
        } else icons.remove(name);
        // Preserve shared assets and original ancillary files. Prune only editor-created unused files.
        if (old != null && old.startsWith("origram_edit_")) {
            Iterator<String> keys = icons.keys();
            while (keys.hasNext()) if (old.equals(icons.optString(keys.next()))) { old = null; break; }
        } else old = null;
        rebuild(context, original, manifest, metadata, old, path, bytes);
        return findId(layer.id);
    }

    private static void rebuild(Context context, File original, OriGramIconArchive.Manifest manifest,
                                JSONObject metadata, String removed, String path, byte[] bytes) throws Exception {
        File temporary = File.createTempFile("origram-edit-", ".stage", context.getCacheDir());
        try {
            File output = new File(temporary.getPath() + ".icons");
            try {
                OriGramIconEditorArchive.rewrite(original, manifest, output,
                        metadata.toString().getBytes(StandardCharsets.UTF_8), removed, path, bytes);
                try (InputStream input = new FileInputStream(output)) { install(context, input); }
            } finally { output.delete(); }
        } finally { temporary.delete(); }
    }

    private static long size(File dir) {
        long total = 0;
        File[] children = dir.listFiles();
        if (children != null) for (File child : children) if (child.isFile()) total += child.length();
        return total;
    }

    /** Install and request selection in one transaction. Failure leaves previous selection intact. */
    public static synchronized ImportResult install(Context context, InputStream source) throws Exception {
        File root = root(context);
        if (!root.isDirectory() && !root.mkdirs()) throw new IOException("Cannot create icon storage");
        File stage = new File(root, "pack-" + UUID.randomUUID());
        if (!stage.mkdir()) throw new IOException("Cannot create icon staging directory");
        boolean committed = false;
        try {
            File archive = new File(stage, "input.icons");
            try (OutputStream out = new FileOutputStream(archive)) {
                byte[] buffer = new byte[16384]; long total = 0; int n;
                while ((n = source.read(buffer)) != -1) {
                    total += n;
                    if (total > MAX_ARCHIVE) throw new IOException("Icon archive too large");
                    out.write(buffer, 0, n);
                }
            }
            OriGramIconArchive.Manifest manifest = OriGramIconArchive.validate(archive);
            JSONObject metadata = parseJson(manifest.json);
            if (metadata.optInt("schemaVersion", 1) != 1) throw new IOException("Unsupported icon schema");
            String name = requireString(metadata, "packName").trim();
            String id = requireString(metadata, "packId").trim();
            if (name.isEmpty() || name.length() > 200 || id.isEmpty() || id.length() > 200) throw new IOException("Invalid pack name or ID");
            JSONObject icons = metadata.getJSONObject("icons");
            if (icons.length() > 3000) throw new IOException("Too many icon mappings");
            JSONObject index = new JSONObject();
            Map<String, String> extracted = new HashMap<>();
            Resources resources = context.getResources();
            String packageName = resources.getResourcePackageName(R.array.origram_icon_pack_native_map);
            int skipped = 0;
            long installedBytes = 0;
            try (ZipFile zip = new ZipFile(archive)) {
                Iterator<String> keys = icons.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    String path = requireString(icons, key);
                    OriGramIconArchive.requireEntry(manifest, path);
                    String lower = path.toLowerCase(Locale.ROOT);
                    if (!ICON_KEY.matcher(key).matches() || key.startsWith("origram_pack_")
                            || resources.getIdentifier(key, "drawable", packageName) == 0
                            || !(lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".svg"))) {
                        skipped++; continue;
                    }
                    String filename = extracted.get(path);
                    if (filename == null) {
                        filename = "icon-" + extracted.size();
                        File file = new File(stage, filename);
                        OriGramIconArchive.extractEntry(zip, manifest, path, file);
                        if (lower.endsWith(".svg")) {
                            if (file.length() > 131072) throw new IOException("SVG icon too large");
                            byte[] svgBytes = new byte[(int) file.length()];
                            try (DataInputStream input = new DataInputStream(new FileInputStream(file))) {
                                input.readFully(svgBytes);
                            }
                            String svg = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(svgBytes)).toString();
                            OriGramIconSvg.validate(svg);
                            Bitmap rendered = SvgHelper.getBitmap(svg, 256, 256, false);
                            if (rendered == null) throw new IOException("Unreadable SVG icon: " + key);
                            try (FileOutputStream output = new FileOutputStream(file)) {
                                if (!rendered.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("Cannot render SVG");
                            } finally { rendered.recycle(); }
                        }
                        BitmapFactory.Options bounds = new BitmapFactory.Options();
                        bounds.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(file.getPath(), bounds);
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > MAX_DIMENSION
                                || bounds.outHeight > MAX_DIMENSION || !("image/png".equals(bounds.outMimeType)
                                || "image/webp".equals(bounds.outMimeType))) throw new IOException("Invalid icon image: " + key);
                        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath());
                        if (bitmap == null) throw new IOException("Unreadable icon image: " + key);
                        bitmap.recycle();
                        installedBytes += file.length();
                        if (installedBytes > MAX_ARCHIVE) throw new IOException("Installed icon pack too large");
                        extracted.put(path, filename);
                    }
                    index.put(key, filename);
                }
            }
            if (index.length() == 0 && icons.length() != 0) throw new IOException("No supported icons for this client");
            byte[] data = index.toString().getBytes(StandardCharsets.UTF_8);
            if (data.length > MAX_METADATA) throw new IOException("Icon index too large");
            try (FileOutputStream out = new FileOutputStream(new File(stage, "index.json"))) {
                out.write(data); out.getFD().sync();
            }
            OriGramIconStack next = requested.install(new OriGramIconStack.Layer(id, name, stage.getName(), true));
            Set<String> retained = new HashSet<>(activeGenerations());
            for (OriGramIconStack.Layer layer : next.layers()) retained.add(layer.generation);
            long total = 0;
            for (String generation : retained) total += size(new File(root, generation));
            if (total > MAX_STORAGE) throw new IOException("Icon storage limit exceeded");
            save(context, next);
            committed = true;
            cleanup(root);
            return new ImportResult(name, index.length(), skipped);
        } finally { if (!committed) deleteFlat(stage); }
    }

    private static void cleanup(File root) {
        Set<String> keep = new HashSet<>(activeGenerations());
        for (OriGramIconStack.Layer layer : requested.layers()) keep.add(layer.generation);
        File[] children = root.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (generationName(child.getName()) && !keep.contains(child.getName())) deleteFlat(child);
        }
    }
    private static void deleteFlat(File directory) {
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) if (file.isFile()) file.delete();
        directory.delete();
    }
    private static String requireString(JSONObject object, String key) throws Exception {
        Object value = object.get(key);
        if (!(value instanceof String)) throw new IOException("Expected string: " + key);
        return (String) value;
    }
    private static JSONObject parseJson(String json) throws Exception {
        try { return new JSONObject(json); }
        catch (StackOverflowError e) { throw new IOException("Icon metadata nested too deeply", e); }
    }
    private static Map<String, List<File>> buildFiles(File root, List<String> generations) {
        Map<String, List<File>> result = new HashMap<>();
        for (String generation : generations) {
            File directory = new File(root, generation);
            try (InputStream input = new FileInputStream(new File(directory, "index.json"))) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int n;
                while ((n = input.read(buffer)) != -1) {
                    if (data.size() + n > MAX_METADATA) throw new IOException("Icon index too large");
                    data.write(buffer, 0, n);
                }
                JSONObject index = parseJson(data.toString("UTF-8"));
                Iterator<String> keys = index.keys();
                while (keys.hasNext()) {
                    String key = keys.next(), file = index.optString(key, "");
                    if (INDEX_FILE.matcher(file).matches()) {
                        List<File> candidates = result.get(key);
                        if (candidates == null) { candidates = new ArrayList<>(); result.put(key, candidates); }
                        candidates.add(new File(directory, file));
                    }
                }
            } catch (Exception e) { /* A missing layer must not disable the remaining layers. */ }
        }
        return Collections.unmodifiableMap(result);
    }

    /** Imported static raster images (including rasterized SVG). Preserve dimensions and mirroring. */
    static Drawable overlay(Resources base, int id, Drawable fallback) {
        return overlay(base, id, fallback, OriGramIconPacks.active().custom);
    }

    static Drawable overlay(Resources base, int id, Drawable fallback, Prepared selection) {
        if (selection.generations.isEmpty() || fallback == null) return fallback;
        return render(base, id, fallback, selection.files());
    }
    private static Drawable render(Resources base, int id, Drawable fallback, Map<String, List<File>> candidatesByName) {
        if (fallback == null) return null;
        try {
            List<File> candidates = candidatesByName.get(base.getResourceEntryName(id));
            if (candidates == null) return fallback;
            int width = fallback.getIntrinsicWidth(), height = fallback.getIntrinsicHeight();
            if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) return fallback;
            int dpi = base.getDisplayMetrics().densityDpi;
            for (File file : candidates) {
                try {
                String key = file.getPath() + ':' + width + ':' + height + ':' + dpi;
                Bitmap bitmap = cache.get(key);
                if (bitmap == null) {
                    Bitmap source = BitmapFactory.decodeFile(file.getPath());
                    if (source == null) continue;
                    if (source.getWidth() > MAX_DIMENSION || source.getHeight() > MAX_DIMENSION) { source.recycle(); continue; }
                    float scale = Math.min((float) width / source.getWidth(), (float) height / source.getHeight());
                    bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
                    float w = source.getWidth() * scale, h = source.getHeight() * scale;
                    canvas.drawBitmap(source, null, new android.graphics.RectF((width-w)/2, (height-h)/2, (width+w)/2, (height+h)/2),
                            new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
                    source.recycle();
                    bitmap.setDensity(dpi);
                    cache.put(key, bitmap);
                }
                BitmapDrawable result = new BitmapDrawable(base, bitmap);
                result.setAutoMirrored(fallback.isAutoMirrored());
                return result;
                } catch (Exception e) { /* Try the next layer. */ }
            }
            return fallback;
        } catch (Exception e) { return fallback; }
    }
}
