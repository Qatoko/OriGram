package org.telegram.messenger;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Small, bounded thumbnail cache; never part of the chat emoji rendering cache. */
public final class OriGramFontThumbnails {
    private static final int WIDTH = 192, HEIGHT = 64;
    private static final int MAX_DISK_ENTRIES = 64;
    private static final LruCache<String, Bitmap> MEMORY = new LruCache<>(24);
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor();
    private static final String[] SAMPLE = {"😀", "❤️", "🐱"};

    private OriGramFontThumbnails() {}

    public static void load(Context context, String id, boolean emoji, Consumer<Bitmap> callback) {
        if (id == null || !id.matches(emoji ? "[a-f0-9-]{36}\\.font" : "[a-f0-9]{64}")) return;
        Context app = context.getApplicationContext();
        String key = (emoji ? "e-" : "f-") + id + "-v1";
        Bitmap memory = MEMORY.get(key);
        if (memory != null) {
            callback.accept(memory);
            return;
        }
        QUEUE.execute(() -> {
            Bitmap bitmap = MEMORY.get(key);
            if (bitmap == null) {
                File dir = new File(app.getCacheDir(), "origram_font_thumbnails");
                File file = new File(dir, key + ".png");
                if (file.isFile()) {
                    try {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                        if (options.outWidth == WIDTH && options.outHeight == HEIGHT) {
                            options.inJustDecodeBounds = false;
                            bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                        }
                        if (bitmap != null) file.setLastModified(System.currentTimeMillis());
                    } catch (RuntimeException e) { FileLog.e(e); }
                }
                if (bitmap == null) {
                    try { bitmap = generate(app, id, emoji); }
                    catch (RuntimeException e) { FileLog.e(e); }
                    if (bitmap != null && (dir.isDirectory() || dir.mkdirs())) {
                        File tmp = new File(dir, key + ".tmp");
                        try (FileOutputStream out = new FileOutputStream(tmp)) {
                            if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                                out.flush();
                                tmp.renameTo(file);
                            }
                        } catch (Exception e) { FileLog.e(e); }
                        finally { tmp.delete(); }
                        prune(dir);
                    }
                }
                if (bitmap != null) MEMORY.put(key, bitmap);
            }
            final Bitmap result = bitmap;
            if (result != null) AndroidUtilities.runOnUIThread(() -> callback.accept(result));
        });
    }

    private static Bitmap generate(Context context, String id, boolean emoji) {
        if (emoji) {
            Bitmap[] samples = OriGramLocalEmoji.preview(context, id, SAMPLE);
            Bitmap result = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(result);
            boolean drawn = false;
            for (int i = 0; i < samples.length; i++) {
                Bitmap sample = samples[i];
                if (sample == null) continue;
                canvas.drawBitmap(sample, i * HEIGHT, 0, null);
                sample.recycle();
                drawn = true;
            }
            if (!drawn) { result.recycle(); return null; }
            return result;
        }
        Typeface face = OriGramSystemFonts.preview(context, id);
        if (face == null) return null;
        Bitmap result = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xff000000);
        paint.setTypeface(face);
        paint.setTextSize(42);
        paint.setTextAlign(Paint.Align.CENTER);
        String sample = "Aa Бб";
        float width = paint.measureText(sample);
        if (width > WIDTH - 12) paint.setTextSize(42 * (WIDTH - 12) / width);
        Paint.FontMetrics metrics = paint.getFontMetrics();
        canvas.drawText(sample, WIDTH / 2f, HEIGHT / 2f - (metrics.ascent + metrics.descent) / 2f, paint);
        return result;
    }

    private static void prune(File dir) {
        File[] files = dir.listFiles((parent, name) -> name.endsWith(".png"));
        if (files == null || files.length <= MAX_DISK_ENTRIES) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        for (int i = 0; i < files.length - MAX_DISK_ENTRIES; i++) files[i].delete();
    }
}
