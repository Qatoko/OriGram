package org.telegram.ui.Components;

import org.telegram.messenger.GalleryPhotoPool;
import org.telegram.messenger.MediaController;
import org.telegram.tgnet.SerializedData;
import org.telegram.utils.gallery.GalleryItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;

/**
 * Ordered gallery snapshot. A photo shared between the selection, camera list
 * and pool is encoded once and decoded as the same object. No original file is
 * copied here. Missing file handling and ownership transfer belong to the store
 * integration, not to this codec.
 */
final class OriGramDraftGalleryCodec {
    static final int VERSION = 1;
    private static final int MAX_ITEMS = 4096;

    private OriGramDraftGalleryCodec() {}

    /**
     * First durable gallery group: references to existing MediaStore originals.
     * Camera captures and temporary edit assets are deliberately excluded until
     * they can be transferred into a non-cache, reference-counted directory.
     * This check is metadata-only and does not read media on the UI thread.
     */
    static boolean canPersistOriginals(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft) {
        if (draft == null || !draft.camera.isEmpty() || draft.order.isEmpty()
                || draft.order.size() != draft.photos.size()) return false;
        for (Object key : draft.order) {
            Object value = draft.photos.get(key);
            if (!(value instanceof MediaController.PhotoEntry)) return false;
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) value;
            GalleryItem row = draft.pool.itemOf(entry);
            if (row == null || !(key instanceof Integer) || (Integer) key != entry.imageId
                    || entry.imageId <= 0 || entry.canDeleteAfter || entry.path == null
                    || !entry.path.equals(row.path) || row.size != entry.size
                    || row.date != entry.dateTaken
                    || entry.imagePath != null || entry.thumbPath != null || entry.coverPath != null
                    || entry.filterPath != null || entry.paintPath != null
                    || entry.croppedPaintPath != null || entry.fullPaintPath != null
                    || entry.editedInfo != null || entry.coverPhoto != null
                    || entry.coverPhotoParentObject != null || entry.savedFilterState != null
                    || entry.cropState != null || entry.isFiltered || entry.isPainted || entry.isCropped
                    || (entry.mediaEntities != null && !entry.mediaEntities.isEmpty())
                    || (entry.croppedMediaEntities != null && !entry.croppedMediaEntities.isEmpty())
                    || entry.emojiMarkup != null) return false;
        }
        return true;
    }

    /** Do not rebind a restored selection to a reused MediaStore row. */
    static boolean matchesCurrentOriginals(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft,
            org.telegram.utils.gallery.GallerySnapshot snapshot) {
        if (snapshot == null || !canPersistOriginals(draft)) return false;
        for (Object key : draft.order) {
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) draft.photos.get(key);
            GalleryItem row = draft.pool.itemOf(entry);
            GalleryItem current = snapshot.find(row.id, row.video);
            if (current == null || !row.sameContent(current)) return false;
        }
        return true;
    }

    /**
     * Supported gallery group: owned camera files, crop and ordinary video
     * edits, including text and sticker layers. Existing MediaStore originals
     * are never copied; nested layer paths are included in the asset plan.
     */
    static ArrayList<String> assetPaths(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft) {
        if (draft == null || draft.order.isEmpty() || draft.photos.size() != draft.order.size()) return null;
        java.util.LinkedHashSet<String> paths = new java.util.LinkedHashSet<>();
        java.util.Set<Object> camera = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        camera.addAll(draft.camera);
        if (camera.size() != draft.camera.size()) return null;
        java.util.Set<Object> selected = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Object key : draft.order) {
            Object value = draft.photos.get(key);
            if (!(value instanceof MediaController.PhotoEntry) || !selected.add(value)) return null;
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) value;
            if (!(key instanceof Integer) || (Integer) key != entry.imageId || entry.path == null
                    || entry.coverPhoto != null || entry.coverPhotoParentObject != null
                    || entry.emojiMarkup != null
                    || !OriGramDraftPhotoCodec.collectMediaAssets(entry.mediaEntities, paths)
                    || !OriGramDraftPhotoCodec.collectMediaAssets(entry.croppedMediaEntities, paths)) return null;
            GalleryItem row = draft.pool.itemOf(entry);
            if (camera.contains(entry)) {
                if (row != null || entry.imageId >= 0 || !entry.canDeleteAfter) return null;
                paths.add(entry.path);
            } else {
                if (row == null || entry.imageId <= 0 || entry.canDeleteAfter
                        || !entry.path.equals(row.path) || row.size != entry.size || row.date != entry.dateTaken) return null;
            }
            String[] assets = {entry.thumbPath, entry.coverPath, entry.imagePath, entry.filterPath,
                    entry.paintPath, entry.croppedPaintPath, entry.fullPaintPath};
            for (String path : assets) {
                if (path == null) continue;
                if (!camera.contains(entry) && path.equals(entry.path)) return null;
                paths.add(path);
            }
            org.telegram.messenger.VideoEditedInfo video = entry.editedInfo;
            if (video != null) {
                if (video.file != null || video.encryptedFile != null || video.key != null || video.iv != null
                        || video.hdrInfo != null || video.collage != null || video.collageParts != null
                        || !video.mixedSoundInfos.isEmpty() || video.isStory || video.isSticker
                        || video.notReadyYet || video.alreadyScheduledConverting || video.canceled
                        || !OriGramDraftPhotoCodec.collectMediaAssets(video.mediaEntities, paths)) return null;
                // The video source must be the same original or a known
                // generated image of this entry, never an arbitrary path.
                if (video.originalPath != null && !video.originalPath.equals(entry.path)
                        && !video.originalPath.equals(entry.imagePath)) return null;
                String[] videoAssets = {video.paintPath, video.blurPath, video.messagePath,
                        video.messageVideoMaskPath, video.backgroundPath};
                for (String path : videoAssets) {
                    if (path == null) continue;
                    if (!camera.contains(entry) && path.equals(entry.path)) return null;
                    paths.add(path);
                }
            }
        }
        if (!selected.containsAll(camera)) return null;
        // Never allow a temporary path to alias any selected user's original.
        for (Object key : draft.order) {
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) draft.photos.get(key);
            if (!camera.contains(entry) && paths.contains(entry.path)) return null;
        }
        return new ArrayList<>(paths);
    }

    static boolean matchesAssetOriginals(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft,
            org.telegram.utils.gallery.GallerySnapshot snapshot) {
        if (assetPaths(draft) == null) return false;
        for (Object key : draft.order) {
            MediaController.PhotoEntry entry = (MediaController.PhotoEntry) draft.photos.get(key);
            GalleryItem row = draft.pool.itemOf(entry);
            if (row == null) continue;
            GalleryItem current = snapshot == null ? null : snapshot.find(row.id, row.video);
            if (current == null || !row.sameContent(current)) return false;
        }
        return true;
    }

    static void remapWorkingFiles(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft,
            java.util.Map<String, String> paths) {
        ArrayList<String> expected = assetPaths(draft);
        require(expected != null && paths.keySet().containsAll(expected), "Incomplete draft working copy");
        for (Object key : draft.order) {
            OriGramDraftPhotoCodec.remapWorkingFiles((MediaController.PhotoEntry) draft.photos.get(key), paths);
        }
    }

    static byte[] encode(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft, int account) {
        return encode(draft, account, java.util.Collections.emptyMap());
    }

    static byte[] encode(ChatAttachAlertPhotoLayout.OriGramGalleryDraft draft, int account,
            java.util.Map<String, String> paths) {
        require(draft.photos.size() == draft.order.size(), "Selection/order mismatch");
        checkCount(draft.order.size());
        checkCount(draft.camera.size());
        ArrayList<MediaController.PhotoEntry> entries = new ArrayList<>();
        IdentityHashMap<Object, Integer> refs = new IdentityHashMap<>();
        HashSet<Object> keys = new HashSet<>();
        for (Object key : draft.order) {
            require(key instanceof Integer && keys.add(key), "Unsupported or duplicate selection key");
            Object item = draft.photos.get(key);
            require(item instanceof MediaController.PhotoEntry, "Unsupported selected media");
            require(((MediaController.PhotoEntry) item).imageId == (Integer) key,
                    "Selection key does not identify media");
            add(entries, refs, item);
        }
        for (Object item : draft.camera) add(entries, refs, item);
        checkCount(entries.size());

        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt64(draft.albumId);
            out.writeInt32(draft.albumKind);
            out.writeInt32(draft.position);
            out.writeInt32(draft.top);
            out.writeInt32(draft.itemTop);
            out.writeInt32(entries.size());
            for (MediaController.PhotoEntry entry : entries) {
                out.writeByteArray(OriGramDraftPhotoCodec.encode(entry, account, paths));
                GalleryItem row = draft.pool.itemOf(entry);
                out.writeBool(row != null);
                if (row != null) writeRow(out, row);
            }
            out.writeInt32(draft.order.size());
            for (Object key : draft.order) {
                out.writeInt32((Integer) key);
                out.writeInt32(refs.get(draft.photos.get(key)));
            }
            out.writeInt32(draft.camera.size());
            for (Object item : draft.camera) out.writeInt32(refs.get(item));
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static ChatAttachAlertPhotoLayout.OriGramGalleryDraft decode(byte[] bytes) {
        SerializedData in = new SerializedData(bytes);
        try {
            require(in.readInt32(true) == VERSION, "Unknown gallery draft version");
            long albumId = in.readInt64(true);
            int albumKind = in.readInt32(true);
            int position = in.readInt32(true);
            int top = in.readInt32(true);
            int itemTop = in.readInt32(true);

            int n = count(in);
            ArrayList<MediaController.PhotoEntry> entries = new ArrayList<>(n);
            GalleryPhotoPool pool = new GalleryPhotoPool();
            for (int i = 0; i < n; i++) {
                MediaController.PhotoEntry entry = OriGramDraftPhotoCodec.decode(in.readByteArray(true));
                entries.add(entry);
                if (in.readBool(true)) pool.restoreEntry(readRow(in), entry);
            }
            HashMap<Object, Object> photos = new HashMap<>();
            ArrayList<Object> order = new ArrayList<>();
            boolean[] used = new boolean[n];
            int selected = count(in);
            for (int i = 0; i < selected; i++) {
                int key = in.readInt32(true);
                int ref = reference(in, n);
                MediaController.PhotoEntry entry = entries.get(ref);
                require(entry.imageId == key && !photos.containsKey(key), "Invalid selected media reference");
                photos.put(key, entry);
                order.add(key);
                used[ref] = true;
            }
            ArrayList<Object> camera = new ArrayList<>();
            int cameraCount = count(in);
            for (int i = 0; i < cameraCount; i++) {
                int ref = reference(in, n);
                camera.add(entries.get(ref));
                used[ref] = true;
            }
            for (boolean value : used) require(value, "Unreferenced gallery entry");
            require(in.remaining() == 0, "Trailing gallery draft data");

            ChatAttachAlertPhotoLayout.OriGramGalleryDraft result =
                    new ChatAttachAlertPhotoLayout.OriGramGalleryDraft(photos, order, camera, pool);
            result.albumId = albumId;
            result.albumKind = albumKind;
            result.position = position;
            result.top = top;
            result.itemTop = itemTop;
            return result;
        } finally {
            in.cleanup();
        }
    }

    private static void add(ArrayList<MediaController.PhotoEntry> entries,
                            IdentityHashMap<Object, Integer> refs, Object item) {
        require(item instanceof MediaController.PhotoEntry, "Unsupported camera or gallery item");
        if (!refs.containsKey(item)) {
            require(entries.size() < MAX_ITEMS, "Too many gallery entries");
            refs.put(item, entries.size());
            entries.add((MediaController.PhotoEntry) item);
        }
    }

    private static int reference(SerializedData in, int size) {
        int value = in.readInt32(true);
        require(value >= 0 && value < size, "Invalid gallery reference");
        return value;
    }

    private static int count(SerializedData in) {
        int value = in.readInt32(true);
        checkCount(value);
        return value;
    }

    private static void checkCount(int count) {
        require(count >= 0 && count <= MAX_ITEMS, "Invalid gallery count");
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }

    private static void string(SerializedData out, String value) {
        out.writeBool(value != null);
        if (value != null) out.writeString(value);
    }

    private static String string(SerializedData in) {
        return in.readBool(true) ? in.readString(true) : null;
    }

    private static void writeRow(SerializedData out, GalleryItem row) {
        out.writeInt32(row.id);
        out.writeInt32(row.bucketId);
        out.writeBool(row.video);
        out.writeInt64(row.date);
        string(out, row.path);
        out.writeInt32(row.orientation);
        out.writeInt32(row.duration);
        out.writeInt32(row.width);
        out.writeInt32(row.height);
        out.writeInt64(row.size);
        string(out, row.mimeType);
    }

    private static GalleryItem readRow(SerializedData in) {
        return new GalleryItem(in.readInt32(true), in.readInt32(true), in.readBool(true),
                in.readInt64(true), string(in), in.readInt32(true), in.readInt32(true),
                in.readInt32(true), in.readInt32(true), in.readInt64(true), string(in));
    }
}
