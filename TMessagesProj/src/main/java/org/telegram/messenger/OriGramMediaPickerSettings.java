package org.telegram.messenger;

import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.View;
import org.telegram.utils.grid.GridSpacing;
import org.telegram.utils.gallery.GalleryAlbum;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/** Gallery-only policy shared by the real picker and its demonstration grid. */
public final class OriGramMediaPickerSettings {
    private OriGramMediaPickerSettings() {}
    public static final int MIN_COLUMNS = 1, MAX_COLUMNS = 6;
    private static SharedPreferences prefs() { return MessagesController.getGlobalMainSettings(); }
    public static final int SOFT = 0, TELEGRAM = 1, CLASSIC = 2;
    public static boolean pinchEnabled() { return true; }
    public static final int MOSAIC_OFF = 0, MOSAIC_ONE = 1, MOSAIC_ALL = 2;
    public static int mosaicMode() {
        int value = prefs().getInt("origram_media_mosaic", MOSAIC_OFF);
        return value >= MOSAIC_OFF && value <= MOSAIC_ALL ? value : MOSAIC_OFF;
    }
    public static void setMosaicMode(int mode) {
        if (mode >= MOSAIC_OFF && mode <= MOSAIC_ALL) prefs().edit().putInt("origram_media_mosaic", mode).apply();
    }
    public static boolean mosaicEnabled(int columns) {
        int mode = mosaicMode();
        return mode == MOSAIC_ALL || mode == MOSAIC_ONE && columns == 1;
    }
    public static boolean separatorsEnabled() { return prefs().getBoolean("origram_media_separators", true); }
    public static void setSeparatorsEnabled(boolean value) {
        prefs().edit().putBoolean("origram_media_separators", value).apply();
    }
    public static int gridGap(int width, int side, int columns, int maxGap) {
        return separatorsEnabled() ? GridSpacing.scaledGap(width, side, columns, maxGap, 1f / 56f) : 0;
    }
    public static int transition() {
        int value = prefs().getInt("origram_media_pinch_style",
                prefs().getBoolean("origram_media_pinch_soft", true) ? SOFT : TELEGRAM);
        return value >= SOFT && value <= CLASSIC ? value : SOFT;
    }
    public static void setTransition(int value) {
        if (value >= SOFT && value <= CLASSIC)
            prefs().edit().putInt("origram_media_pinch_style", value).apply();
    }
    public static boolean softTransition() { return transition() == SOFT; }
    public static boolean classicTransition() { return transition() == CLASSIC; }
    // Preserve the user's off/on choice from all three former intensity levels.
    public static boolean hapticEnabled() { return prefs().getInt("origram_media_pinch_haptic", 2) != 0; }
    public static void setHapticEnabled(boolean value) {
        prefs().edit().putInt("origram_media_pinch_haptic", value ? 2 : 0).apply();
    }
    public static int columns(int base) {
        return Math.max(MIN_COLUMNS, Math.min(MAX_COLUMNS, base + prefs().getInt("attachGridColumnsChange", 0)));
    }
    public static void tick(View view) {
        if (view == null || !view.isAttachedToWindow() || !hapticEnabled()) return;
        // The original SlopGram media-picker tick, honoring Android touch feedback.
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    private static final String ALBUM_ORDER = "origram_media_album_order";

    // A folder has one identity in both photo-only and mixed media pickers.
    private static String albumKey(GalleryAlbum album) {
        if (album.kind == GalleryAlbum.KIND_BUCKET_MEDIA || album.kind == GalleryAlbum.KIND_BUCKET_PHOTOS) {
            return "folder:" + album.bucketId;
        }
        return "type:" + album.kind;
    }

    private static List<String> storedAlbumOrder() {
        String stored = prefs().getString(ALBUM_ORDER, "");
        return stored.isEmpty() ? new ArrayList<>() : Arrays.asList(stored.split(","));
    }

    public static void applyAlbumOrder(List<GalleryAlbum> albums) {
        List<String> order = storedAlbumOrder();
        if (order.isEmpty()) return;
        HashMap<String, Integer> ranks = new HashMap<>();
        for (int i = 0; i < order.size(); i++) ranks.put(order.get(i), i);
        // Unknown/new folders keep their natural relative order after known albums.
        albums.sort((a, b) -> Integer.compare(
                ranks.getOrDefault(albumKey(a), Integer.MAX_VALUE),
                ranks.getOrDefault(albumKey(b), Integer.MAX_VALUE)));
    }

    public static void saveAlbumOrder(List<GalleryAlbum> albums) {
        List<String> visible = new ArrayList<>();
        HashSet<String> visibleKeys = new HashSet<>();
        for (GalleryAlbum album : albums) {
            String key = albumKey(album);
            if (visibleKeys.add(key)) visible.add(key);
        }
        // Keep unavailable folders/type albums in the stored order (e.g. photo-only mode).
        List<String> merged = new ArrayList<>();
        HashSet<String> added = new HashSet<>();
        int next = 0;
        for (String key : storedAlbumOrder()) {
            if (visibleKeys.contains(key)) {
                if (next < visible.size()) {
                    String replacement = visible.get(next++);
                    if (added.add(replacement)) merged.add(replacement);
                }
            } else if (added.add(key)) {
                merged.add(key);
            }
        }
        while (next < visible.size()) {
            String key = visible.get(next++);
            if (added.add(key)) merged.add(key);
        }
        prefs().edit().putString(ALBUM_ORDER, TextUtils.join(",", merged)).apply();
    }

    public static void reset() {
        prefs().edit().remove("origram_media_pinch").remove("origram_media_pinch_soft").remove("origram_media_pinch_style").remove("origram_media_pinch_haptic").remove("origram_media_mosaic").remove("origram_media_separators").remove(ALBUM_ORDER).apply();
    }
}
