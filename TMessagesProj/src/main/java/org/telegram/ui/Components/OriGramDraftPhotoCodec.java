package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.text.SpannableStringBuilder;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.VideoEditedInfo;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/** Versioned local PhotoEntry payload. Never writes bitmap pixels or copies media files.
 * Capture/restore rich text on the UI thread; only the resulting bytes go to the store.
 * Unsupported editing state fails explicitly rather than producing a lossy saved draft.
 */
final class OriGramDraftPhotoCodec {
    static final int VERSION = 1;
    private static final int MAX_ITEMS = 4096;

    private OriGramDraftPhotoCodec() {}

    static byte[] encode(MediaController.PhotoEntry photo, int account) {
        return encode(photo, account, java.util.Collections.emptyMap());
    }

    static byte[] encode(MediaController.PhotoEntry photo, int account, java.util.Map<String, String> paths) {
        if (photo.coverPhotoParentObject != null) {
            throw new IllegalArgumentException("Unsupported cover parent");
        }
        SerializedData out = new SerializedData();
        try {
            out.writeInt32(VERSION);
            out.writeInt32(photo.bucketId);
            out.writeInt32(photo.imageId);
            out.writeInt64(photo.dateTaken);
            text(out, remap(photo.path, paths));
            out.writeInt32(photo.orientation);
            out.writeInt32(photo.duration);
            out.writeBool(photo.isVideo);
            out.writeInt32(photo.width);
            out.writeInt32(photo.height);
            out.writeInt64(photo.size);
            out.writeInt32(photo.invert);
            out.writeInt32(photo.videoOrientation);
            out.writeBool(photo.isMuted);
            out.writeBool(photo.canDeleteAfter);
            out.writeBool(photo.hasSpoiler);
            out.writeInt64(photo.starsAmount);
            text(out, photo.emoji);
            optionalBool(out, photo.discardLivePhoto);
            out.writeInt64(photo.livePhotoTimestampUs);
            out.writeInt64(photo.livePhotoVideoOffset);
            out.writeBool(photo.isLivePhoto);
            out.writeInt32(photo.gradientTopColor);
            out.writeInt32(photo.gradientBottomColor);
            object(out, photo.emojiMarkup);

            CharSequence[] caption = { photo.caption == null ? null : new SpannableStringBuilder(photo.caption) };
            ArrayList<TLRPC.MessageEntity> spans = caption[0] == null ? null
                    : MediaDataController.getInstance(account).getEntities(caption, true, false);
            text(out, caption[0] == null ? null : caption[0].toString());
            // Preserve send-time entities separately from the editable caption spans.
            objects(out, spans);
            objects(out, photo.entities);
            text(out, remap(photo.thumbPath, paths));
            out.writeInt64(photo.coverSavedPosition);
            object(out, photo.coverPhoto);
            text(out, remap(photo.coverPath, paths));
            text(out, remap(photo.imagePath, paths));
            text(out, remap(photo.filterPath, paths));
            text(out, remap(photo.paintPath, paths));
            text(out, remap(photo.croppedPaintPath, paths));
            text(out, remap(photo.fullPaintPath, paths));
            filter(out, photo.savedFilterState);
            media(out, photo.mediaEntities, paths);
            media(out, photo.croppedMediaEntities, paths);
            objects(out, photo.stickers);
            video(out, photo.editedInfo, paths);
            out.writeInt64(photo.averageDuration);
            out.writeBool(photo.isFiltered);
            out.writeBool(photo.isPainted);
            out.writeBool(photo.isCropped);
            out.writeInt32(photo.ttl);
            out.writeInt64(photo.effectId);
            optionalBool(out, photo.highQuality);
            object(out, photo.cropState);
            return out.toByteArray();
        } finally {
            out.cleanup();
        }
    }

    static MediaController.PhotoEntry decode(byte[] bytes) {
        SerializedData in = new SerializedData(bytes);
        try {
            require(in.readInt32(true) == VERSION, "Unknown photo draft version");
            MediaController.PhotoEntry photo = new MediaController.PhotoEntry(
                    in.readInt32(true), in.readInt32(true), in.readInt64(true), text(in),
                    in.readInt32(true), in.readInt32(true), in.readBool(true),
                    in.readInt32(true), in.readInt32(true), in.readInt64(true));
            photo.invert = in.readInt32(true);
            photo.videoOrientation = in.readInt32(true);
            photo.isMuted = in.readBool(true);
            photo.canDeleteAfter = in.readBool(true);
            photo.hasSpoiler = in.readBool(true);
            photo.starsAmount = in.readInt64(true);
            photo.emoji = text(in);
            photo.discardLivePhoto = optionalBool(in);
            photo.livePhotoTimestampUs = in.readInt64(true);
            photo.livePhotoVideoOffset = in.readInt64(true);
            photo.isLivePhoto = in.readBool(true);
            photo.gradientTopColor = in.readInt32(true);
            photo.gradientBottomColor = in.readInt32(true);
            if (in.readBool(true)) {
                photo.emojiMarkup = TLRPC.VideoSize.TLdeserialize(in, in.readInt32(true), true);
            }
            String caption = text(in);
            ArrayList<TLRPC.MessageEntity> spans = entities(in);
            if (caption != null) {
                SpannableStringBuilder editable = new SpannableStringBuilder(caption);
                if (spans != null) {
                    MessageObject.addEntitiesToText(editable, spans, true, true, false, true);
                    photo.caption = MessageObject.replaceAnimatedEmoji(editable, spans, null);
                } else {
                    photo.caption = editable;
                }
            }
            photo.entities = entities(in);
            photo.thumbPath = text(in);
            photo.coverSavedPosition = in.readInt64(true);
            if (in.readBool(true)) {
                photo.coverPhoto = TLRPC.Photo.TLdeserialize(in, in.readInt32(true), true);
            }
            photo.coverPath = text(in);
            photo.imagePath = text(in);
            photo.filterPath = text(in);
            photo.paintPath = text(in);
            photo.croppedPaintPath = text(in);
            photo.fullPaintPath = text(in);
            photo.savedFilterState = filter(in);
            photo.mediaEntities = media(in);
            photo.croppedMediaEntities = media(in);
            int stickers = count(in);
            if (stickers >= 0) {
                photo.stickers = new ArrayList<>(stickers);
                for (int i = 0; i < stickers; i++) {
                    photo.stickers.add(TLGen_InputDocument.TLdeserialize(in, in.readInt32(true), true));
                }
            }
            photo.editedInfo = video(in);
            photo.averageDuration = in.readInt64(true);
            photo.isFiltered = in.readBool(true);
            photo.isPainted = in.readBool(true);
            photo.isCropped = in.readBool(true);
            photo.ttl = in.readInt32(true);
            photo.effectId = in.readInt64(true);
            photo.highQuality = optionalBool(in);
            photo.cropState = crop(in);
            require(in.remaining() == 0, "Trailing photo draft data");
            return photo;
        } finally {
            in.cleanup();
        }
    }

    static String remap(String path, java.util.Map<String, String> paths) {
        return path == null ? null : paths.getOrDefault(path, path);
    }

    /** Only used for supported snapshots whose nested edit state has no paths. */
    static void remapWorkingFiles(MediaController.PhotoEntry photo, java.util.Map<String, String> paths) {
        photo.path = remap(photo.path, paths);
        photo.thumbPath = remap(photo.thumbPath, paths);
        photo.coverPath = remap(photo.coverPath, paths);
        photo.imagePath = remap(photo.imagePath, paths);
        photo.filterPath = remap(photo.filterPath, paths);
        photo.paintPath = remap(photo.paintPath, paths);
        photo.croppedPaintPath = remap(photo.croppedPaintPath, paths);
        photo.fullPaintPath = remap(photo.fullPaintPath, paths);
        remapMediaFiles(photo.mediaEntities, paths);
        remapMediaFiles(photo.croppedMediaEntities, paths);
        remapVideoFiles(photo.editedInfo, paths);
    }

    static void remapVideoFiles(VideoEditedInfo v, java.util.Map<String, String> paths) {
        if (v != null) {
            v.originalPath = remap(v.originalPath, paths);
            v.paintPath = remap(v.paintPath, paths);
            v.blurPath = remap(v.blurPath, paths);
            v.messagePath = remap(v.messagePath, paths);
            v.messageVideoMaskPath = remap(v.messageVideoMaskPath, paths);
            v.backgroundPath = remap(v.backgroundPath, paths);
            remapMediaFiles(v.mediaEntities, paths);
        }
    }

    /** Shared path graph for both standalone gallery and poll media. */
    static boolean collectPhotoAssets(MediaController.PhotoEntry entry, boolean owned,
                                      java.util.Set<String> paths) {
        if (entry == null || entry.path == null || !new java.io.File(entry.path).isAbsolute()
                || entry.coverPhoto != null || entry.coverPhotoParentObject != null
                || entry.emojiMarkup != null
                || !collectMediaAssets(entry.mediaEntities, paths)
                || !collectMediaAssets(entry.croppedMediaEntities, paths)) return false;
        if (owned) {
            if (entry.imageId >= 0 || !entry.canDeleteAfter) return false;
            paths.add(entry.path);
        } else if (entry.imageId <= 0 || entry.canDeleteAfter) {
            return false;
        }
        String[] assets = {entry.thumbPath, entry.coverPath, entry.imagePath, entry.filterPath,
                entry.paintPath, entry.croppedPaintPath, entry.fullPaintPath};
        for (String path : assets) {
            if (path == null) continue;
            if ((!owned && path.equals(entry.path)) || !addAsset(paths, path)) return false;
        }
        if (!collectVideoAssets(entry.editedInfo, entry.path, entry.imagePath, owned, paths)) return false;
        return owned || !paths.contains(entry.path);
    }

    static boolean collectVideoAssets(VideoEditedInfo video, String original, String edited,
                                      boolean owned, java.util.Set<String> paths) {
        if (video == null) return true;
        if (video.file != null || video.encryptedFile != null || video.key != null || video.iv != null
                || video.hdrInfo != null || video.collage != null || video.collageParts != null
                || !video.mixedSoundInfos.isEmpty() || video.isStory || video.isSticker
                || video.notReadyYet || video.alreadyScheduledConverting || video.canceled
                || !collectMediaAssets(video.mediaEntities, paths)) return false;
        if (video.originalPath != null && !video.originalPath.equals(original)
                && !video.originalPath.equals(edited)) return false;
        String[] assets = {video.paintPath, video.blurPath, video.messagePath,
                video.messageVideoMaskPath, video.backgroundPath};
        for (String path : assets) {
            if (path == null) continue;
            if ((!owned && path.equals(original)) || !addAsset(paths, path)) return false;
        }
        return true;
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }

    static void text(SerializedData out, String value) {
        out.writeBool(value != null);
        if (value != null) out.writeString(value);
    }

    static String text(SerializedData in) {
        return in.readBool(true) ? in.readString(true) : null;
    }

    private static void optionalBool(SerializedData out, Boolean value) {
        out.writeInt32(value == null ? -1 : value ? 1 : 0);
    }

    private static Boolean optionalBool(SerializedData in) {
        int value = in.readInt32(true);
        require(value >= -1 && value <= 1, "Invalid optional boolean");
        return value == -1 ? null : value == 1;
    }

    private static void object(SerializedData out, TLObject value) {
        out.writeBool(value != null);
        if (value != null) value.serializeToStream(out);
    }

    private static void size(SerializedData out, ArrayList<?> list) {
        require(list == null || list.size() <= MAX_ITEMS, "Too many draft entities");
        out.writeInt32(list == null ? -1 : list.size());
    }

    static int count(SerializedData in) {
        int value = in.readInt32(true);
        require(value >= -1 && value <= MAX_ITEMS, "Invalid draft entity count");
        return value;
    }

    static void objects(SerializedData out, ArrayList<? extends TLObject> list) {
        size(out, list);
        if (list != null) for (TLObject item : list) item.serializeToStream(out);
    }

    static ArrayList<TLRPC.MessageEntity> entities(SerializedData in) {
        int n = count(in);
        if (n < 0) return null;
        ArrayList<TLRPC.MessageEntity> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            result.add(TLRPC.MessageEntity.TLdeserialize(in, in.readInt32(true), true));
        }
        return result;
    }

    private static void filter(SerializedData out, MediaController.SavedFilterState state) {
        out.writeBool(state != null);
        if (state != null) state.serializeToStream(out);
    }

    private static MediaController.SavedFilterState filter(SerializedData in) {
        if (!in.readBool(true)) return null;
        MediaController.SavedFilterState state = new MediaController.SavedFilterState();
        state.readParams(in, true);
        return state;
    }

    private static MediaController.CropState crop(SerializedData in) {
        if (!in.readBool(true)) return null;
        require(in.readInt32(true) == MediaController.CropState.constructor, "Invalid crop state");
        MediaController.CropState state = new MediaController.CropState();
        state.readParams(in, true);
        // Telegram's CropState codec writes nine zeroes for a null matrix
        // and reads them as a singular matrix. Restore the absent state.
        if (state.matrix != null) {
            float[] values = new float[9];
            state.matrix.getValues(values);
            boolean allZero = true;
            for (float value : values) allZero &= value == 0f;
            if (allZero) state.matrix = null;
        }
        return state;
    }

    // A negative marker other than -1 introduces the extended overlay format.
    // Older positive counts (and null lists) remain readable.
    private static final int EXTENDED_MEDIA = -2;

    static boolean collectMediaAssets(ArrayList<VideoEditedInfo.MediaEntity> list,
                                      java.util.Set<String> paths) {
        if (list == null) return true;
        if (list.size() > MAX_ITEMS) return false;
        for (VideoEditedInfo.MediaEntity item : list) {
            if (item == null || item.text == null || item.entities == null
                    || item.entities.size() > MAX_ITEMS || item.crop != null
                    || (item.segmentedPath != null && !item.segmentedPath.isEmpty())
                    || !OriGramDraftPollMediaCodec.supportsStickerParent(item.parentObject)) return false;
            if (item.type == VideoEditedInfo.MediaEntity.TYPE_STICKER) {
                if (item.document == null || !addAsset(paths, item.text)) return false;
            } else if (item.type != VideoEditedInfo.MediaEntity.TYPE_TEXT) {
                return false;
            }
            for (VideoEditedInfo.EmojiEntity emoji : item.entities) {
                if (emoji == null) return false;
                if (item.type == VideoEditedInfo.MediaEntity.TYPE_TEXT
                        && (emoji.offset < 0 || emoji.length < 0
                        || emoji.offset > item.text.length()
                        || emoji.length > item.text.length() - emoji.offset)) return false;
                if (emoji.documentAbsolutePath != null && !emoji.documentAbsolutePath.isEmpty()
                        && !addAsset(paths, emoji.documentAbsolutePath)) return false;
            }
        }
        return true;
    }

    private static boolean addAsset(java.util.Set<String> paths, String path) {
        if (path == null || path.isEmpty() || !new java.io.File(path).isAbsolute()) return false;
        paths.add(path);
        return true;
    }

    private static void remapMediaFiles(ArrayList<VideoEditedInfo.MediaEntity> list,
                                       java.util.Map<String, String> paths) {
        if (list == null) return;
        for (VideoEditedInfo.MediaEntity item : list) {
            if (item.type == VideoEditedInfo.MediaEntity.TYPE_STICKER) {
                item.text = remap(item.text, paths);
            }
            for (VideoEditedInfo.EmojiEntity emoji : item.entities) {
                emoji.documentAbsolutePath = remap(emoji.documentAbsolutePath, paths);
            }
        }
    }

    private static void media(SerializedData out, ArrayList<VideoEditedInfo.MediaEntity> list,
                              java.util.Map<String, String> paths) {
        require(collectMediaAssets(list, new java.util.HashSet<>()), "Unsupported media overlay");
        if (list == null || list.isEmpty()) {
            size(out, list);
            return;
        }
        out.writeInt32(EXTENDED_MEDIA);
        size(out, list);
        for (VideoEditedInfo.MediaEntity item : list) {
            // The native copy shares emoji entries; detach them before rewriting
            // paths so the live editor and any other snapshot stay untouched.
            VideoEditedInfo.MediaEntity detached = item.copy();
            detached.entities = new ArrayList<>(item.entities.size());
            for (VideoEditedInfo.EmojiEntity original : item.entities) {
                VideoEditedInfo.EmojiEntity emoji = new VideoEditedInfo.EmojiEntity();
                emoji.offset = original.offset;
                emoji.length = original.length;
                emoji.document_id = original.document_id;
                emoji.subType = original.subType;
                emoji.documentAbsolutePath = remap(original.documentAbsolutePath, paths);
                detached.entities.add(emoji);
            }
            if (item.type == VideoEditedInfo.MediaEntity.TYPE_STICKER) {
                detached.text = remap(item.text, paths);
            }
            detached.serializeTo(out, true);
            out.writeFloat(item.additionalWidth);
            out.writeFloat(item.additionalHeight);
            out.writeFloat(item.roundRadius);
            out.writeBool(item.customTextView);
            OriGramDraftPollMediaCodec.writeStickerParent(out, item.parentObject);
            // The base EmojiEntity serializer stores the id, not its document.
            for (VideoEditedInfo.EmojiEntity emoji : item.entities) object(out, emoji.document);
        }
    }

    private static ArrayList<VideoEditedInfo.MediaEntity> media(SerializedData in) {
        int n = in.readInt32(true);
        boolean extended = n == EXTENDED_MEDIA;
        if (extended) n = count(in);
        require(n >= -1 && n <= MAX_ITEMS, "Invalid overlay count");
        if (n < 0) return null;
        ArrayList<VideoEditedInfo.MediaEntity> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            VideoEditedInfo.MediaEntity item = new VideoEditedInfo.MediaEntity(in, true, true);
            require(item.type == VideoEditedInfo.MediaEntity.TYPE_STICKER
                    || item.type == VideoEditedInfo.MediaEntity.TYPE_TEXT, "Unsupported media overlay");
            item.additionalWidth = in.readFloat(true);
            item.additionalHeight = in.readFloat(true);
            item.roundRadius = in.readFloat(true);
            item.customTextView = in.readBool(true);
            if (extended) {
                item.parentObject = OriGramDraftPollMediaCodec.readStickerParent(in);
                for (VideoEditedInfo.EmojiEntity emoji : item.entities) {
                    if (in.readBool(true)) {
                        emoji.document = TLRPC.Document.TLdeserialize(in, in.readInt32(true), true);
                    }
                }
            }
            result.add(item);
        }
        require(collectMediaAssets(result, new java.util.HashSet<>()), "Invalid restored overlay");
        return result;
    }

    static void video(SerializedData out, VideoEditedInfo v) {
        video(out, v, java.util.Collections.emptyMap());
    }

    static void video(SerializedData out, VideoEditedInfo v, java.util.Map<String, String> paths) {
        out.writeBool(v != null);
        if (v == null) return;
        require(v.file == null && v.encryptedFile == null && v.key == null && v.iv == null
                && v.hdrInfo == null && v.collage == null && v.collageParts == null
                && v.mixedSoundInfos.isEmpty() && !v.isStory && !v.isSticker
                && !v.notReadyYet && !v.alreadyScheduledConverting && !v.canceled,
                "Unsupported video editor state");
        out.writeInt64(v.startTime);
        out.writeInt64(v.endTime);
        out.writeInt64(v.avatarStartTime);
        out.writeFloat(v.start);
        out.writeFloat(v.end);
        out.writeInt32(v.compressQuality);
        out.writeInt32(v.rotationValue);
        out.writeInt32(v.originalWidth);
        out.writeInt32(v.originalHeight);
        out.writeInt32(v.originalBitrate);
        out.writeInt32(v.resultWidth);
        out.writeInt32(v.resultHeight);
        out.writeInt32(v.bitrate);
        out.writeInt32(v.framerate);
        text(out, remap(v.originalPath, paths));
        out.writeInt64(v.videoOffset);
        out.writeInt64(v.estimatedSize);
        out.writeInt64(v.estimatedDuration);
        out.writeBool(v.roundVideo);
        out.writeBool(v.muted);
        out.writeFloat(v.volume);
        out.writeInt64(v.originalDuration);
        filter(out, v.filterState);
        text(out, remap(v.paintPath, paths));
        text(out, remap(v.blurPath, paths));
        text(out, remap(v.messagePath, paths));
        text(out, remap(v.messageVideoMaskPath, paths));
        text(out, remap(v.backgroundPath, paths));
        media(out, v.mediaEntities, paths);
        object(out, v.cropState);
        out.writeBool(v.isPhoto);
        out.writeBool(v.gradientTopColor != null);
        if (v.gradientTopColor != null) out.writeInt32(v.gradientTopColor);
        out.writeBool(v.gradientBottomColor != null);
        if (v.gradientBottomColor != null) out.writeInt32(v.gradientBottomColor);
        out.writeInt32(v.account);
        out.writeBool(v.isDark);
        out.writeInt64(v.wallpaperPeerId);
        out.writeBool(v.forceFragmenting);
        out.writeBool(v.shouldLimitFps);
        out.writeBool(v.fromCamera);
    }

    static VideoEditedInfo video(SerializedData in) {
        if (!in.readBool(true)) return null;
        VideoEditedInfo v = new VideoEditedInfo();
        v.startTime = in.readInt64(true);
        v.endTime = in.readInt64(true);
        v.avatarStartTime = in.readInt64(true);
        v.start = in.readFloat(true);
        v.end = in.readFloat(true);
        v.compressQuality = in.readInt32(true);
        v.rotationValue = in.readInt32(true);
        v.originalWidth = in.readInt32(true);
        v.originalHeight = in.readInt32(true);
        v.originalBitrate = in.readInt32(true);
        v.resultWidth = in.readInt32(true);
        v.resultHeight = in.readInt32(true);
        v.bitrate = in.readInt32(true);
        v.framerate = in.readInt32(true);
        v.originalPath = text(in);
        v.videoOffset = in.readInt64(true);
        v.estimatedSize = in.readInt64(true);
        v.estimatedDuration = in.readInt64(true);
        v.roundVideo = in.readBool(true);
        v.muted = in.readBool(true);
        v.volume = in.readFloat(true);
        v.originalDuration = in.readInt64(true);
        v.filterState = filter(in);
        v.paintPath = text(in);
        v.blurPath = text(in);
        v.messagePath = text(in);
        v.messageVideoMaskPath = text(in);
        v.backgroundPath = text(in);
        v.mediaEntities = media(in);
        v.cropState = crop(in);
        v.isPhoto = in.readBool(true);
        v.gradientTopColor = in.readBool(true) ? in.readInt32(true) : null;
        v.gradientBottomColor = in.readBool(true) ? in.readInt32(true) : null;
        v.account = in.readInt32(true);
        v.isDark = in.readBool(true);
        v.wallpaperPeerId = in.readInt64(true);
        v.forceFragmenting = in.readBool(true);
        v.shouldLimitFps = in.readBool(true);
        v.fromCamera = in.readBool(true);
        return v;
    }
}
