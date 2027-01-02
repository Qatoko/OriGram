package org.telegram.messenger;

import android.content.Context;
import android.net.Uri;
import android.util.LruCache;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** GIF cycle length, without decoding frames or doing I/O on the UI thread. */
public final class OriGramGifThumbnailDuration {
    public static final class Key {
        final String path;
        final int id;
        final long date, size;
        public Key(String path, int id, long date, long size) {
            this.path = path;
            this.id = id;
            this.date = date;
            this.size = size;
        }
        @Override public boolean equals(Object other) {
            if (!(other instanceof Key)) return false;
            Key k = (Key) other;
            return id == k.id && date == k.date && size == k.size && Objects.equals(path, k.path);
        }
        @Override public int hashCode() { return Objects.hash(path, id, date, size); }
    }

    public interface Result { void onDuration(int milliseconds); }

    private static final LruCache<Key, Integer> CACHE = new LruCache<>(512);
    private static final ThreadPoolExecutor WORKER = new ThreadPoolExecutor(1, 1, 10L,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(64), task -> {
        Thread thread = new Thread(task, "OriGram-GifBadge");
        thread.setDaemon(true);
        return thread;
    });
    static { WORKER.allowCoreThreadTimeOut(true); }
    private OriGramGifThumbnailDuration() {}

    public static Integer cached(Key key) { return CACHE.get(key); }

    /** Return a removable queued job; running jobs may finish into the cache. */
    public static Runnable request(Context context, Key key, Result callback) {
        Context app = context.getApplicationContext();
        Runnable task = () -> {
            Integer cached = CACHE.get(key);
            int result = cached != null ? cached : read(app, key.path);
            CACHE.put(key, result);
            AndroidUtilities.runOnUIThread(() -> callback.onDuration(result));
        };
        try {
            WORKER.execute(task);
            return task;
        } catch (RejectedExecutionException ignored) {
            return null;
        }
    }

    public static void cancel(Runnable task) { WORKER.remove(task); }

    private static int read(Context context, String path) {
        try (InputStream raw = path.startsWith("content://") || path.startsWith("file://")
                ? context.getContentResolver().openInputStream(Uri.parse(path)) : new FileInputStream(path)) {
            if (raw == null) return -1;
            return parse(new BufferedInputStream(raw));
        } catch (IOException | RuntimeException ignored) {
            return -1;
        }
    }

    /** -1: unreadable/unknown; 0: a single static frame; otherwise cycle ms.
     * Match common GIF decoders' 100 ms fallback for delays under 20 ms. */
    static int parse(InputStream input) throws IOException {
        Reader r = new Reader(input);
        if (r.byteValue() != 'G' || r.byteValue() != 'I' || r.byteValue() != 'F'
                || r.byteValue() != '8') return -1;
        int version = r.byteValue();
        if ((version != '7' && version != '9') || r.byteValue() != 'a') return -1;
        r.skip(4);
        int global = r.byteValue();
        r.skip(2);
        if ((global & 128) != 0) r.skip(3 << ((global & 7) + 1));
        int frames = 0, delay = 100;
        long total = 0;
        while (frames < 100000) {
            switch (r.byteValue()) {
                case 0x3b:
                    return frames > 1 ? (int) Math.min(Integer.MAX_VALUE, total) : frames == 1 ? 0 : -1;
                case 0x21:
                    int extension = r.byteValue();
                    if (extension == 0xf9) {
                        int size = r.byteValue();
                        if (size == 4) {
                            r.byteValue();
                            int cs = r.byteValue() | (r.byteValue() << 8);
                            delay = cs < 2 ? 100 : cs * 10;
                            r.byteValue();
                            r.blocks();
                        } else {
                            if (size != 0) { r.skip(size); r.blocks(); }
                        }
                    } else {
                        r.blocks();
                        if (extension == 0x01) delay = 100; // plain text is a graphic rendering block
                    }
                    break;
                case 0x2c:
                    r.skip(8);
                    int local = r.byteValue();
                    if ((local & 128) != 0) r.skip(3 << ((local & 7) + 1));
                    r.byteValue();
                    r.blocks();
                    frames++;
                    total += delay;
                    delay = 100;
                    break;
                default:
                    return -1;
            }
        }
        return -1;
    }

    private static final class Reader {
        final InputStream input;
        long budget = 64L * 1024 * 1024;
        Reader(InputStream input) { this.input = input; }
        int byteValue() throws IOException {
            if (--budget < 0) throw new EOFException();
            int b = input.read();
            if (b < 0) throw new EOFException();
            return b;
        }
        void skip(int count) throws IOException {
            while (count > 0) {
                long n = input.skip(count);
                if (n > 0) {
                    budget -= n;
                    if (budget < 0) throw new EOFException();
                    count -= (int) n;
                } else {
                    byteValue();
                    count--;
                }
            }
        }
        void blocks() throws IOException {
            int size;
            while ((size = byteValue()) != 0) skip(size);
        }
    }
}
