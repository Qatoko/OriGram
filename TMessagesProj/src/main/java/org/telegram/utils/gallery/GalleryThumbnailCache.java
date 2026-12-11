package org.telegram.utils.gallery;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.provider.MediaStore;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** App-private, disposable gallery previews. Never changes the source files or the gallery index. */
public final class GalleryThumbnailCache {
    private static final long MIB = 1024L * 1024L;
    private static final long FREE_RESERVE = 2048 * MIB;
    private static final int EDGE = 512;
    private static final long FULL_CHECK_INTERVAL = 24L * 60 * 60 * 1000;
    private static volatile long lastFullCheck = -1L;
    // Worker-owned, disposable index. Never used to authorize reads.
    private static GallerySnapshot indexedSnapshot;
    private static HashMap<Long, String> indexedKeys = new HashMap<>();
    private static HashMap<String, Long> cachedSizes = new HashMap<>();
    private static boolean indexedPhotos, indexedVideos;
    private static int indexedLimit = Integer.MIN_VALUE;
    private static String settledStatus;
    private static final String LIMIT = "gallery_thumbnail_cache_limit_mb";
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, "oriGalleryPreviews"));
    private static volatile GallerySnapshot snapshot;
    private static volatile boolean dirty = true;
    private static volatile long revision;
    private static volatile long bytes = -1;
    private static volatile int thumbnailCount = -1;
    private static boolean running, pending, clearRequested, statsRequested;
    private static volatile String status = "gallery_cache_status_waiting";
    private static volatile int eligibleCount;
    private static volatile int preparationPercent;
    private static final android.os.Handler retryHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final Runnable retry = GalleryThumbnailCache::retryPausedFill;
    private static volatile boolean clearing;
    private static volatile long lastInteraction, lastGalleryScroll;
    private static long lastDeviceCheck = -5000;
    private static String devicePauseReason;

    public static void noteUserInteraction() {
        lastInteraction = SystemClock.uptimeMillis();
    }

    public static void noteGalleryScroll() {
        lastGalleryScroll = SystemClock.uptimeMillis();
    }

    private static long generationDelay() {
        final long now = SystemClock.uptimeMillis();
        if (lastGalleryScroll != 0 && now - lastGalleryScroll < 900) return 100;
        if (lastInteraction != 0 && now - lastInteraction < 5000) return 40;
        return 10;
    }

    private GalleryThumbnailCache() {}

    private static Context context() {
        return ApplicationLoader.applicationContext;
    }

    private static File directory() {
        return new File(context().getCacheDir(), "ori_gallery_thumbnails_v1");
    }

    /** -1 disables, zero is unlimited; positive values are MiB. */
    public static int limitMb() {
        final android.content.SharedPreferences prefs = context().getSharedPreferences("ori_gallery_cache", Context.MODE_PRIVATE);
        int limit = prefs.getInt(LIMIT, Integer.MIN_VALUE);
        if (limit != Integer.MIN_VALUE) return limit;
        synchronized (GalleryThumbnailCache.class) {
            limit = prefs.getInt(LIMIT, Integer.MIN_VALUE);
            if (limit == Integer.MIN_VALUE) {
                // Older implicit unlimited caches keep their budget on upgrade.
                limit = existsOnDisk() ? 0 : 1024;
                prefs.edit().putInt(LIMIT, limit).apply();
            }
            return limit;
        }
    }

    public static long sizeBytes() {
        return bytes;
    }

    public static int thumbnailCount() {
        return thumbnailCount;
    }

    public static String statusKey() {
        return limitMb() < 0 && !clearing ? "gallery_cache_status_disabled" : status;
    }

    public static int preparationPercent() {
        return preparationPercent;
    }

    public static int progressPercent() {
        final int total = eligibleCount;
        return total <= 0 ? 0 : (int) Math.min(100L, Math.max(0L, thumbnailCount) * 100L / total);
    }

    /** Settings can count persistent previews without querying MediaStore or opening the picker. */
    public static synchronized void requestStats() {
        if (bytes >= 0 && thumbnailCount >= 0) return;
        statsRequested = true;
        startLocked();
    }

    /** UI thread: start a verified gallery scan if settings is opened before the picker. */
    public static void prepareFromSettings() {
        requestStats();
        if (limitMb() < 0 || !permitted(false) && !permitted(true)) return;
        if (snapshot == null || dirty) {
            GalleryStore store = GalleryStore.getInstance();
            if (!store.isLoading()) store.load(0);
        }
    }

    /** UI thread, after the normal gallery revalidation has been requested on resume. */
    public static void onAppForeground() {
        retryHandler.removeCallbacks(retry);
        if (GalleryStore.peek() != null && limitMb() >= 0) {
            retryHandler.postDelayed(retry, 1000);
        }
    }

    private static void retryPausedFill() {
        if (ApplicationLoader.mainInterfacePaused || limitMb() < 0 || clearing) return;
        if (!permitted(false) && !permitted(true)) {
            status = "gallery_cache_status_permission";
            return;
        }
        // Never reuse an unverified snapshot. If the resume scan was lost or
        // failed, ask the store to validate it again, independently of picker UI.
        if (dirty || snapshot == null) {
            GalleryStore store = GalleryStore.peek();
            if (store == null) return;
            if (!store.isLoading()) store.load(0);
            retryHandler.postDelayed(retry, 15000);
            return;
        }
        final String currentStatus = status;
        final boolean paused = "gallery_cache_status_power".equals(currentStatus)
                || "gallery_cache_status_space".equals(currentStatus)
                || "gallery_cache_status_battery".equals(currentStatus)
                || "gallery_cache_status_thermal".equals(currentStatus)
                || "gallery_cache_status_background".equals(currentStatus)
                || "gallery_cache_status_waiting".equals(currentStatus);
        synchronized (GalleryThumbnailCache.class) {
            // A worker still finishing the pre-resume pass may overwrite
            // the pause status. Only restart once no fill is already queued.
            if (running) {
                retryHandler.postDelayed(retry, 15000);
                return;
            }
        }
        if (!paused && !"gallery_cache_status_preparing".equals(currentStatus)
                && !"gallery_cache_status_filling".equals(currentStatus) && !fullCheckDue()) {
            scheduleDailyCheck();
            return;
        }
        final String reason = pauseReason();
        if (reason == null) scheduleFill();
        else if (!"gallery_cache_status_background".equals(reason)) {
            status = reason;
            retryHandler.postDelayed(retry, 15000);
        }
    }

    private static boolean fullCheckDue() {
        return lastFullCheck < 0 || SystemClock.elapsedRealtime() - lastFullCheck >= FULL_CHECK_INTERVAL;
    }

    private static void scheduleDailyCheck() {
        if (ApplicationLoader.mainInterfacePaused || limitMb() < 0 || clearing) return;
        retryHandler.removeCallbacks(retry);
        final long remaining = lastFullCheck < 0 ? 1000L
                : FULL_CHECK_INTERVAL - (SystemClock.elapsedRealtime() - lastFullCheck);
        retryHandler.postDelayed(retry, Math.max(1000L, remaining));
    }

    public static void setLimitMb(int limit) {
        context().getSharedPreferences("ori_gallery_cache", Context.MODE_PRIVATE).edit().putInt(LIMIT, limit).apply();
        if (limit < 0) {
            clear();
        } else {
            scheduleFill();
        }
    }

    /** The disk cache is never a source of gallery membership. */
    public static boolean existsOnDisk() {
        return directory().isDirectory();
    }

    public static synchronized void invalidate() {
        dirty = true;
        retryHandler.removeCallbacks(retry);
        status = "gallery_cache_status_waiting";
        revision++;
        if (limitMb() >= 0 && !ApplicationLoader.mainInterfacePaused) {
            retryHandler.postDelayed(retry, 15000);
        }
        // Full permission loss is also handled before the gallery query has completed.
        if (!permitted(false) && !permitted(true)) {
            clear();
        }
    }

    public static long revision() {
        return revision;
    }

    /** Only a successful query started after the last invalidation can authorize previews. */
    public static synchronized void publish(GallerySnapshot current, long checkedRevision) {
        if (current == null || revision != checkedRevision) return;
        snapshot = current;
        dirty = false;
        scheduleFill();
    }

    private static synchronized void scheduleFill() {
        if (dirty || snapshot == null) return;
        retryHandler.removeCallbacks(retry);
        pending = true;
        startLocked();
    }

    /** Native loader uses this to avoid republishing an old decoded gallery row after an update. */
    public static GalleryItem trackedItem(String location) {
        if (location == null) return null;
        final boolean video = location.startsWith("vthumb://");
        if (!video && !location.startsWith("thumb://")) return null;
        try {
            int start = video ? 9 : 8;
            int separator = location.indexOf(':', start);
            GallerySnapshot current = snapshot;
            if (separator < 0 || current == null) return null;
            GalleryItem item = current.find(Integer.parseInt(location.substring(start, separator)), video);
            return item != null && location.substring(separator + 1).equals(item.path) ? item : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static boolean isCurrent(GalleryItem item) {
        if (item == null) return true;
        GallerySnapshot current = snapshot;
        GalleryItem next = current == null ? null : current.find(item.id, item.video);
        return next != null && item.sameContent(next);
    }

    public static boolean mayUsePreview(GalleryItem item, long checkedRevision) {
        return item != null && !dirty && !clearing && revision == checkedRevision
            && limitMb() >= 0 && permitted(item.video) && isCurrent(item);
    }

    public static synchronized void clear() {
        retryHandler.removeCallbacks(retry);
        status = "gallery_cache_status_clearing";
        clearRequested = true;
        clearing = true;
        pending = false;
        startLocked();
    }

    private static void startLocked() {
        if (running) return;
        running = true;
        worker.execute(() -> {
            for (;;) {
                final GallerySnapshot current;
                final boolean clear, scanStats, fillRequested;
                final long fillRevision;
                synchronized (GalleryThumbnailCache.class) {
                    if (!pending && !clearRequested && !statsRequested) {
                        running = false;
                        return;
                    }
                    clear = clearRequested;
                    clearRequested = false;
                    scanStats = statsRequested;
                    statsRequested = false;
                    fillRequested = pending;
                    current = snapshot;
                    fillRevision = revision;
                    pending = false;
                }
                try {
                    if (clear || fillRequested && limitMb() < 0) {
                        deleteAll();
                        status = limitMb() < 0 ? "gallery_cache_status_disabled" : "gallery_cache_status_cleared";
                    } else {
                        if (scanStats) readDiskStats();
                        if (fillRequested && current != null && !dirty) {
                            fill(current, fillRevision);
                            if (!dirty && !pending && !clearing && settledStatus != null) scheduleDailyCheck();
                        }
                    }
                } catch (Exception e) {
                    // A broken/unmounted cache must never break the gallery.
                    org.telegram.messenger.FileLog.e(e);
                    indexedSnapshot = null;
                    settledStatus = null;
                    lastFullCheck = -1L;
                    status = "gallery_cache_status_error";
                } finally {
                    synchronized (GalleryThumbnailCache.class) {
                        if (clear && !clearRequested) clearing = false;
                        // No pass is allowed to leave a running label behind
                        // when it exited early after a resume/invalidation.
                        if (fillRequested && !clearing && limitMb() >= 0
                                && ("gallery_cache_status_preparing".equals(status)
                                    || "gallery_cache_status_filling".equals(status))) {
                            status = "gallery_cache_status_waiting";
                            if (!pending && !ApplicationLoader.mainInterfacePaused) {
                                retryHandler.removeCallbacks(retry);
                                retryHandler.postDelayed(retry, 1000);
                            }
                        }
                    }
                }
            }
        });
    }

    private static boolean permitted(boolean video) {
        if (Build.VERSION.SDK_INT < 23) return true;
        final String permission = Build.VERSION.SDK_INT >= 33
            ? (video ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_MEDIA_IMAGES)
            : Manifest.permission.READ_EXTERNAL_STORAGE;
        // Do not retain or serve previews in Android's selected-photos-only mode.
        return context().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private static String key(GalleryItem item) throws Exception {
        final String input = item.key() + ":" + item.date + ":" + item.size + ":" + item.orientation
            + ":" + item.width + ":" + item.height + ":" + item.path;
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder(64);
        final char[] hex = "0123456789abcdef".toCharArray();
        for (byte b : digest) {
            out.append(hex[(b >>> 4) & 15]).append(hex[b & 15]);
        }
        return out.append(".thumb").toString();
    }

    /** Only static local gallery thumbnail requests, never originals or remote media. ImageLoader worker only. */
    public static Bitmap read(String location, String filter) {
        if (location == null || (filter != null && !"120_120".equals(filter)) || dirty || clearing || limitMb() < 0) return null;
        final long checkedRevision = revision;
        final boolean video = location.startsWith("vthumb://");
        if (!video && !location.startsWith("thumb://")) return null;
        try {
            int start = video ? 9 : 8;
            int separator = location.indexOf(':', start);
            if (separator < 0 || !permitted(video)) return null;
            GallerySnapshot current = snapshot;
            if (current == null) return null;
            GalleryItem item = current.find(Integer.parseInt(location.substring(start, separator)), video);
            if (item == null || !location.substring(separator + 1).equals(item.path)
                || !new File(item.path).canRead()) return null;
            File file = new File(directory(), key(item));
            Bitmap bitmap = file.isFile() ? BitmapFactory.decodeFile(file.getAbsolutePath()) : null;
            if (bitmap != null && !mayUsePreview(item, checkedRevision)) {
                bitmap.recycle();
                return null;
            }
            return bitmap;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String pauseReason() {
        if (ApplicationLoader.mainInterfacePaused) return "gallery_cache_status_background";
        PowerManager power = (PowerManager) context().getSystemService(Context.POWER_SERVICE);
        if (Build.VERSION.SDK_INT >= 21 && power != null && power.isPowerSaveMode()) return "gallery_cache_status_power";
        if (directory().getUsableSpace() < FREE_RESERVE) return "gallery_cache_status_space";
        return checkDeviceConditions(power);
    }

    private static synchronized String checkDeviceConditions(PowerManager power) {
        final long now = SystemClock.elapsedRealtime();
        if (now - lastDeviceCheck < 3000) return devicePauseReason;
        lastDeviceCheck = now;
        devicePauseReason = null;
        if (Build.VERSION.SDK_INT >= 29 && power != null
                && power.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE) {
            devicePauseReason = "gallery_cache_status_thermal";
        } else if (Build.VERSION.SDK_INT >= 23) {
            android.os.BatteryManager battery = (android.os.BatteryManager) context().getSystemService(Context.BATTERY_SERVICE);
            if (battery != null) {
                final int capacity = battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (capacity >= 0 && capacity <= 20 && !battery.isCharging()) {
                    devicePauseReason = "gallery_cache_status_battery";
                }
            }
        }
        return devicePauseReason;
    }

    private static boolean passInvalid(GallerySnapshot current, int limit, long fillRevision) {
        return dirty || clearing || snapshot != current || revision != fillRevision || limitMb() != limit;
    }

    private static boolean shouldStop(GallerySnapshot current, int limit, long fillRevision) {
        if (passInvalid(current, limit, fillRevision)) return true;
        final String reason = pauseReason();
        if (reason == null) return false;
        status = reason;
        retryHandler.removeCallbacks(retry);
        // A foreground transition can race the final background-stop frame.
        // Leave a retry even for that reason; it exits if still backgrounded.
        retryHandler.postDelayed(retry, 15000);
        return true;
    }

    private static void readDiskStats() {
        File[] files = directory().listFiles();
        long total = 0;
        int count = 0;
        if (files != null) {
            for (File file : files) {
                if (!file.isFile() || !file.getName().endsWith(".thumb")) continue;
                long length = file.length();
                total += length;
                if (length > 0) count++;
            }
        }
        bytes = total;
        thumbnailCount = count;
    }

    private static void fill(GallerySnapshot current, long fillRevision) throws Exception {
        final int limit = limitMb();
        final File dir = directory();
        final boolean directoryWasPresent = dir.isDirectory();
        if (!directoryWasPresent && !dir.mkdirs() && !dir.isDirectory()) {
            status = "gallery_cache_status_error";
            return;
        }
        final boolean photos = permitted(false), videos = permitted(true);
        final long cap = limit == 0 ? Long.MAX_VALUE : limit * MIB;
        final boolean full = indexedSnapshot == null || !directoryWasPresent || fullCheckDue()
                || indexedPhotos != photos || indexedVideos != videos || indexedLimit != limit;
        if (passInvalid(current, limit, fillRevision)) return;
        if (!full && current == indexedSnapshot && settledStatus != null) {
            // Resume with no changes: no directory enumeration, hashing or file probes.
            status = settledStatus;
            return;
        }
        settledStatus = null;
        final GalleryItem[] items = current.allMedia == null ? new GalleryItem[0] : current.allMedia.items;
        if (full || current != indexedSnapshot) {
            final HashMap<Long, String> nextKeys = new HashMap<>();
            final HashMap<String, GalleryItem> valid = new HashMap<>();
            if (full) {
                preparationPercent = 0;
                status = "gallery_cache_status_preparing";
            }
            for (int i = 0; i < items.length; i++) {
                if (passInvalid(current, limit, fillRevision)) return;
                final GalleryItem item = items[i];
                if (item.path != null && (item.video ? videos : photos)) {
                    String name = null;
                    if (!full && indexedSnapshot != null) {
                        final GalleryItem old = indexedSnapshot.find(item.id, item.video);
                        if (old == item || old != null && item.sameContent(old)) {
                            name = indexedKeys.get(item.key());
                        }
                    }
                    if (name == null) name = key(item);
                    nextKeys.put(item.key(), name);
                    valid.put(name, item);
                }
                if (full && (i & 63) == 0) preparationPercent = (int) (50L * i / Math.max(1, items.length));
            }
            if (full) {
                preparationPercent = 50;
                final HashMap<String, Long> nextSizes = new HashMap<>();
                final File[] files = dir.listFiles();
                if (files == null) {
                    indexedSnapshot = null;
                    status = "gallery_cache_status_error";
                    return;
                }
                for (int i = 0; i < files.length; i++) {
                    if (passInvalid(current, limit, fillRevision)) return;
                    final File file = files[i];
                    final GalleryItem item = valid.get(file.getName());
                    if (item == null || !permitted(item.video) || !new File(item.path).canRead()) {
                        file.delete();
                    } else {
                        final long length = file.length();
                        if (length > 0) nextSizes.put(file.getName(), length);
                        else file.delete();
                    }
                    if ((i & 15) == 0) preparationPercent = 50 + (int) (50L * i / Math.max(1, files.length));
                }
                if (passInvalid(current, limit, fillRevision)) return;
                cachedSizes = nextSizes;
                lastFullCheck = SystemClock.elapsedRealtime();
                preparationPercent = 100;
            } else {
                // Only disappeared or replaced identities touch the disk.
                // Keep the index consistent even if this pass is interrupted.
                final Iterator<Map.Entry<String, Long>> iterator = cachedSizes.entrySet().iterator();
                while (iterator.hasNext()) {
                    if (passInvalid(current, limit, fillRevision)) return;
                    final Map.Entry<String, Long> entry = iterator.next();
                    if (valid.containsKey(entry.getKey())) continue;
                    final File stale = new File(dir, entry.getKey());
                    if (stale.delete() || !stale.exists()) iterator.remove();
                    else lastFullCheck = -1L;
                }
            }
            indexedKeys = nextKeys;
            indexedSnapshot = current;
            indexedPhotos = photos;
            indexedVideos = videos;
            indexedLimit = limit;
        }
        eligibleCount = indexedKeys.size();
        long total = 0;
        for (long size : cachedSizes.values()) total += size;
        int count = cachedSizes.size();
        bytes = total;
        thumbnailCount = count;
        // Keep the newest previews when the user imposes a smaller limit.
        for (int i = items.length - 1; i >= 0 && total > cap; i--) {
            if (passInvalid(current, limit, fillRevision)) return;
            final String name = indexedKeys.get(items[i].key());
            final Long size = cachedSizes.get(name);
            if (size == null) continue;
            final File file = new File(dir, name);
            if (file.delete() || !file.exists()) {
                cachedSizes.remove(name);
                bytes = total -= size;
                thumbnailCount = --count;
            }
        }
        if (!photos && !videos) {
            status = "gallery_cache_status_permission";
            return;
        }
        if (shouldStop(current, limit, fillRevision)) return;
        status = "gallery_cache_status_filling";
        boolean limited = false;
        for (int index = 0; index < items.length; index++) {
            if (passInvalid(current, limit, fillRevision)) return;
            if ((index & 15) == 0 && shouldStop(current, limit, fillRevision)) return;
            final GalleryItem item = items[index];
            if (total >= cap) {
                settledStatus = status = count >= eligibleCount ? "gallery_cache_status_complete" : "gallery_cache_status_limit";
                return;
            }
            final String name = indexedKeys.get(item.key());
            if (name == null || cachedSizes.containsKey(name)) continue;
            final File file = new File(dir, name);
            if (!new File(item.path).canRead()) continue;
            if (shouldStop(current, limit, fillRevision) || !permitted(item.video)) return;
            Bitmap bitmap = null;
            final File temp = new File(dir, name + ".tmp");
            try {
                bitmap = create(item);
                if (bitmap == null) continue;
                try (FileOutputStream stream = new FileOutputStream(temp)) {
                    // Photos remain in their raw orientation: the existing grid applies MediaStore rotation.
                    if (!bitmap.compress(bitmap.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 85, stream)) continue;
                }
                if (shouldStop(current, limit, fillRevision)) return;
                if (temp.length() > cap - total) {
                    limited = true;
                    continue;
                }
                if (permitted(item.video) && temp.renameTo(file)) {
                    final long length = file.length();
                    cachedSizes.put(name, length);
                    bytes = total += length;
                    thumbnailCount = ++count;
                }
            } catch (Exception ignored) {
                // Inaccessible or corrupt media is still handled by native ImageLoader.
            } finally {
                if (bitmap != null) bitmap.recycle();
                temp.delete();
                SystemClock.sleep(generationDelay());
            }
        }
        if (shouldStop(current, limit, fillRevision)) return;
        settledStatus = status = count >= eligibleCount ? "gallery_cache_status_complete"
                : limited ? "gallery_cache_status_limit" : "gallery_cache_status_partial";
    }

    private static Bitmap create(GalleryItem item) {
        if (!new File(item.path).canRead()) return null;
        Bitmap bitmap;
        if (item.video) {
            bitmap = MediaStore.Video.Thumbnails.getThumbnail(context().getContentResolver(), item.id,
                MediaStore.Video.Thumbnails.MINI_KIND, null);
        } else {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(item.path, options);
            if (options.outWidth <= 0 || options.outHeight <= 0) return null;
            int edge = Math.max(options.outWidth, options.outHeight);
            options.inSampleSize = 1;
            while (edge / options.inSampleSize > EDGE * 2) options.inSampleSize *= 2;
            options.inJustDecodeBounds = false;
            bitmap = BitmapFactory.decodeFile(item.path, options);
        }
        if (bitmap == null) return null;
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (Math.max(w, h) <= EDGE) return bitmap;
        float scale = EDGE / (float) Math.max(w, h);
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), true);
        if (scaled != bitmap) bitmap.recycle();
        return scaled;
    }

    private static void deleteAll() {
        indexedSnapshot = null;
        indexedKeys.clear();
        cachedSizes.clear();
        settledStatus = null;
        lastFullCheck = -1L;
        File[] files = directory().listFiles();
        long remaining = 0;
        int count = 0;
        if (files != null) {
            for (File file : files) {
                if (!file.delete()) {
                    remaining += file.length();
                    if (file.getName().endsWith(".thumb") && file.length() > 0) count++;
                }
            }
        }
        bytes = remaining;
        thumbnailCount = count;
    }
}
