package org.telegram.ui.Components;

import org.telegram.tlgen.*;

import android.net.Uri;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.poll.PollAttachedMedia;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaFile;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaGallery;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaLink;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaLocation;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaMusic;
import org.telegram.ui.Components.poll.attached.PollAttachedMediaSticker;

import java.util.ArrayList;
import java.util.HashMap;

/** Detached poll attachment data. Encoding never builds a preview or an image receiver. */
final class OriGramDraftPollMediaCodec {
    private static final int GALLERY = 1, FILE = 2, MUSIC = 3, STICKER = 4, LOCATION = 5, LINK = 6;
    private static final int MAX_ITEMS = 4096;

    private OriGramDraftPollMediaCodec() {}

    static final class Snapshot implements ChatAttachAlertPollLayout.DraftMediaFactory {
        final int kind;
        SendMessagesHelper.SendingMediaInfo gallery;
        String path, url, fileName;
        Uri uri;
        boolean trustedWorkingFile;
        MessageObject music;
        TLRPC.Document sticker;
        Object parent;
        TLRPC.MessageMedia location;

        Snapshot(int kind) {
            this.kind = kind;
        }

        static Snapshot capture(PollAttachedMedia media) {
            Snapshot result;
            if (media instanceof PollAttachedMediaGallery) {
                result = new Snapshot(GALLERY);
                result.gallery = ((PollAttachedMediaGallery) media).sendingMediaInfo;
            } else if (media instanceof PollAttachedMediaFile) {
                result = new Snapshot(FILE);
                result.path = ((PollAttachedMediaFile) media).path;
                result.uri = ((PollAttachedMediaFile) media).uri;
                result.fileName = ((PollAttachedMediaFile) media).name;
                result.trustedWorkingFile = ((PollAttachedMediaFile) media).oriGramDraftWorkingCopy;
                if (result.path == null && result.uri == null) return null;
            } else if (media instanceof PollAttachedMediaMusic) {
                result = new Snapshot(MUSIC);
                result.music = ((PollAttachedMediaMusic) media).messageObject;
                result.trustedWorkingFile = ((PollAttachedMediaMusic) media).oriGramDraftWorkingCopy;
            } else if (media instanceof PollAttachedMediaSticker) {
                result = new Snapshot(STICKER);
                PollAttachedMediaSticker sticker = (PollAttachedMediaSticker) media;
                result.sticker = sticker.sticker;
                // Same policy as the existing detached snapshot.
                result.parent = sticker.parent instanceof org.telegram.tgnet.TLObject ? sticker.parent : null;
            } else if (media instanceof PollAttachedMediaLocation) {
                result = new Snapshot(LOCATION);
                result.location = ((PollAttachedMediaLocation) media).media;
            } else if (media instanceof PollAttachedMediaLink) {
                result = new Snapshot(LINK);
                result.url = ((PollAttachedMediaLink) media).url;
            } else {
                return null;
            }
            return result;
        }

        @Override
        public PollAttachedMedia build() {
            switch (kind) {
                case GALLERY: return new PollAttachedMediaGallery(gallery);
                case FILE: return path != null ? new PollAttachedMediaFile(path, trustedWorkingFile) : new PollAttachedMediaFile(uri);
                case MUSIC: return new PollAttachedMediaMusic(music, trustedWorkingFile);
                case STICKER: return new PollAttachedMediaSticker(sticker, parent);
                case LOCATION: return new PollAttachedMediaLocation(location);
                case LINK: return new PollAttachedMediaLink(url);
                default: throw new IllegalStateException("Unknown poll attachment");
            }
        }
    }

    /** File-backed attachments need durable file/URI ownership before activation. */
    static boolean canPersistWithoutLocalFiles(ChatAttachAlertPollLayout.DraftMediaFactory factory) {
        if (!(factory instanceof Snapshot)) return false;
        Snapshot s = (Snapshot) factory;
        return s.kind == LINK || s.kind == LOCATION || s.kind == STICKER;
    }

    /** Null denotes an unsupported form; an empty map needs no protected files. */
    static java.util.LinkedHashMap<String, String> assetNames(ChatAttachAlertPollLayout.OriGramPollDraft form) {
        if (form == null) return null;
        java.util.LinkedHashMap<String, String> assets = new java.util.LinkedHashMap<>();
        for (int i = 0; i < form.medias.size(); i++) {
            ChatAttachAlertPollLayout.DraftMediaFactory factory = form.medias.valueAt(i);
            if (canPersistWithoutLocalFiles(factory)) continue;
            if (!(factory instanceof Snapshot)) return null;
            Snapshot s = (Snapshot) factory;
            if (s.kind == GALLERY) {
                java.util.LinkedHashSet<String> mediaPaths = new java.util.LinkedHashSet<>();
                if (!collectGalleryAssets(s.gallery, mediaPaths)) return null;
                for (String mediaPath : mediaPaths) {
                    if (!assets.containsKey(mediaPath)) assets.put(mediaPath, null);
                }
                continue;
            }
            String path;
            if (s.kind == FILE) {
                if (s.path != null) {
                    path = s.path;
                } else if (s.uri != null && "content".equals(s.uri.getScheme())) {
                    path = s.uri.toString();
                } else {
                    return null;
                }
            } else if (s.kind == MUSIC) {
                if (s.music == null || s.music.messageOwner == null
                        || !(s.music.getDocument() instanceof TLRPC.TL_document)) return null;
                path = s.music.messageOwner.attachPath;
            } else {
                return null;
            }
            if (path == null || (!new java.io.File(path).isAbsolute() && !path.startsWith("content://"))) return null;
            String name = path.startsWith("content://") ? s.fileName : new java.io.File(path).getName();
            if (name == null) return null;
            if (name.isEmpty()) return null;
            assets.put(path, name);
        }
        // A document attachment must not cause another attachment's
        // MediaStore original to be remapped into the temporary vault.
        for (int i = 0; i < form.medias.size(); i++) {
            if (!(form.medias.valueAt(i) instanceof Snapshot)) return null;
            Snapshot s = (Snapshot) form.medias.valueAt(i);
            if (s.kind == GALLERY && s.gallery.originalPhotoEntry.imageId > 0
                    && assets.containsKey(s.gallery.originalPhotoEntry.path)) return null;
        }
        return assets;
    }

    private static boolean collectGalleryAssets(SendMessagesHelper.SendingMediaInfo info,
                                                java.util.Set<String> paths) {
        if (info == null || info.originalPhotoEntry == null || info.uri != null
                || info.searchImage != null || info.inlineResult != null
                || info.coverPhoto != null || info.emojiMarkup != null || info.isLivePhoto
                || (info.params != null && !info.params.isEmpty())) return false;
        org.telegram.messenger.MediaController.PhotoEntry photo = info.originalPhotoEntry;
        boolean owned = photo.imageId < 0 && photo.canDeleteAfter;
        if (info.canDeleteAfter && !owned) return false;
        if (photo.isLivePhoto) return false;
        if (!OriGramDraftPhotoCodec.collectPhotoAssets(photo, owned, paths)) return false;
        // The send object may refer to a flattened edit rather than the
        // original PhotoEntry. Accept only paths emitted by the picker.
        if (info.path == null || (!info.path.equals(photo.path) && !paths.contains(info.path))) return false;
        String[] extra = {info.imagePath, info.thumbPath, info.coverPath, info.paintPath};
        for (String path : extra) {
            if (path == null) continue;
            if (!paths.contains(path)) return false;
        }
        return OriGramDraftPhotoCodec.collectVideoAssets(info.videoEditedInfo, photo.path,
                photo.imagePath, owned, paths) && (owned || !paths.contains(photo.path));
    }

    static boolean hasGalleryOriginals(ChatAttachAlertPollLayout.OriGramPollDraft form) {
        if (form == null) return false;
        for (int i = 0; i < form.medias.size(); i++) {
            if (form.medias.valueAt(i) instanceof Snapshot) {
                Snapshot s = (Snapshot) form.medias.valueAt(i);
                if (s.kind == GALLERY && s.gallery != null && s.gallery.originalPhotoEntry != null
                        && s.gallery.originalPhotoEntry.imageId > 0) return true;
            }
        }
        return false;
    }

    static boolean matchesGalleryOriginals(ChatAttachAlertPollLayout.OriGramPollDraft form,
            org.telegram.utils.gallery.GallerySnapshot snapshot) {
        if (!hasGalleryOriginals(form)) return true;
        if (snapshot == null) return false;
        for (int i = 0; i < form.medias.size(); i++) {
            if (!(form.medias.valueAt(i) instanceof Snapshot)) return false;
            Snapshot s = (Snapshot) form.medias.valueAt(i);
            if (s.kind != GALLERY) continue;
            if (!collectGalleryAssets(s.gallery, new java.util.HashSet<>())) return false;
            org.telegram.messenger.MediaController.PhotoEntry photo = s.gallery.originalPhotoEntry;
            if (photo.imageId < 0) continue;
            org.telegram.utils.gallery.GalleryItem row = snapshot.find(photo.imageId, photo.isVideo);
            if (row == null || !photo.path.equals(row.path) || photo.size != row.size
                    || photo.dateTaken != row.date || photo.bucketId != row.bucketId) return false;
        }
        return true;
    }

    static java.util.Set<String> trustedWorkingSources(ChatAttachAlertPollLayout.OriGramPollDraft form) {
        java.util.HashSet<String> result = new java.util.HashSet<>();
        for (int i = 0; i < form.medias.size(); i++) {
            if (!(form.medias.valueAt(i) instanceof Snapshot)) continue;
            Snapshot s = (Snapshot) form.medias.valueAt(i);
            if (s.kind == FILE && s.trustedWorkingFile && s.path != null) result.add(s.path);
            if (s.kind == MUSIC && s.music != null && s.music.messageOwner != null
                    && s.music.messageOwner.attachPath != null
                    && s.trustedWorkingFile) result.add(s.music.messageOwner.attachPath);
        }
        return result;
    }

    static void remapWorkingFiles(ChatAttachAlertPollLayout.OriGramPollDraft form,
                                  java.util.Map<String, String> paths) {
        java.util.Map<String, String> expected = assetNames(form);
        require(expected != null && paths.keySet().containsAll(expected.keySet()), "Incomplete poll working copy");
        for (int i = 0; i < form.medias.size(); i++) {
            Snapshot s = (Snapshot) form.medias.valueAt(i);
            if (s.kind == GALLERY) {
                SendMessagesHelper.SendingMediaInfo info = s.gallery;
                OriGramDraftPhotoCodec.remapWorkingFiles(info.originalPhotoEntry, paths);
                info.path = OriGramDraftPhotoCodec.remap(info.path, paths);
                info.imagePath = OriGramDraftPhotoCodec.remap(info.imagePath, paths);
                info.thumbPath = OriGramDraftPhotoCodec.remap(info.thumbPath, paths);
                info.coverPath = OriGramDraftPhotoCodec.remap(info.coverPath, paths);
                info.paintPath = OriGramDraftPhotoCodec.remap(info.paintPath, paths);
                OriGramDraftPhotoCodec.remapVideoFiles(info.videoEditedInfo, paths);
            } else if (s.kind == FILE) {
                s.path = paths.get(s.path);
                s.uri = null;
                s.trustedWorkingFile = true;
            } else if (s.kind == MUSIC) {
                s.music.messageOwner.attachPath = paths.get(s.music.messageOwner.attachPath);
                s.music.attachPathExists = true;
                s.trustedWorkingFile = true;
            }
        }
    }

    static void write(SerializedData out, ChatAttachAlertPollLayout.DraftMediaFactory factory, int account) {
        write(out, factory, account, java.util.Collections.emptyMap());
    }

    static void write(SerializedData out, ChatAttachAlertPollLayout.DraftMediaFactory factory, int account,
                      java.util.Map<String, String> paths) {
        require(factory instanceof Snapshot, "Unsupported poll attachment snapshot");
        Snapshot s = (Snapshot) factory;
        out.writeInt32(s.kind);
        switch (s.kind) {
            case GALLERY:
                writeGallery(out, s.gallery, account, paths);
                break;
            case FILE:
                require(s.path != null || s.uri != null, "Missing document reference");
                String uriSource = s.uri == null ? null : s.uri.toString();
                String fileSource = s.path != null ? s.path : uriSource;
                String mapped = paths.get(fileSource);
                text(out, mapped != null ? mapped : s.path);
                text(out, mapped != null ? null : uriSource);
                break;
            case MUSIC:
                require(s.music != null && s.music.currentAccount == account
                        && s.music.getDocument() != null && s.music.messageOwner != null,
                        "Invalid music attachment");
                // Keep the original TL message and explicit local path. Its local
                // attach-path suffix is decoded with Telegram's own reader.
                SerializedData message = new SerializedData();
                try {
                    s.music.messageOwner.serializeToStream(message);
                    out.writeByteArray(message.toByteArray());
                } finally {
                    message.cleanup();
                }
                String source = s.music.messageOwner.attachPath;
                text(out, source == null ? null : paths.getOrDefault(source, source));
                break;
            case STICKER:
                require(s.sticker != null, "Missing sticker");
                s.sticker.serializeToStream(out);
                writeStickerParent(out, s.parent);
                break;
            case LOCATION:
                require(s.location != null && s.location.geo != null, "Missing location");
                s.location.serializeToStream(out);
                break;
            case LINK:
                require(s.url != null && !s.url.isEmpty(), "Missing link");
                out.writeString(s.url);
                break;
            default:
                throw new IllegalArgumentException("Unknown poll attachment");
        }
    }

    static Snapshot read(SerializedData in, int account) {
        Snapshot s = new Snapshot(in.readInt32(true));
        switch (s.kind) {
            case GALLERY:
                s.gallery = readGallery(in);
                break;
            case FILE:
                s.path = text(in);
                String uri = text(in);
                s.uri = uri == null ? null : Uri.parse(uri);
                require(s.path != null || s.uri != null, "Missing document reference");
                break;
            case MUSIC:
                SerializedData message = new SerializedData(in.readByteArray(true));
                TLRPC.Message owner;
                try {
                    owner = TLRPC.Message.TLdeserialize(message, message.readInt32(true), true);
                    require(owner != null, "Missing music message");
                    if (message.remaining() > 0) {
                        owner.readAttachPath(message, UserConfig.getInstance(account).getClientUserId());
                    }
                    require(message.remaining() == 0, "Unexpected music message data");
                } finally {
                    message.cleanup();
                }
                owner.attachPath = text(in);
                s.music = new MessageObject(account, owner, false, false);
                require(s.music.getDocument() != null, "Missing music document");
                break;
            case STICKER:
                s.sticker = TLRPC.Document.TLdeserialize(in, in.readInt32(true), true);
                require(s.sticker != null, "Missing sticker");
                s.parent = readStickerParent(in);
                break;
            case LOCATION:
                s.location = TLRPC.MessageMedia.TLdeserialize(in, in.readInt32(true), true);
                require(s.location != null && s.location.geo != null, "Missing location");
                break;
            case LINK:
                s.url = in.readString(true);
                require(!s.url.isEmpty(), "Missing link");
                break;
            default:
                throw new IllegalArgumentException("Unknown poll attachment");
        }
        return s;
    }

    private static void writeGallery(SerializedData out, SendMessagesHelper.SendingMediaInfo info, int account,
                                     java.util.Map<String, String> paths) {
        require(info != null && info.originalPhotoEntry != null
                && info.searchImage == null && info.inlineResult == null, "Unsupported poll gallery item");
        out.writeByteArray(OriGramDraftPhotoCodec.encode(info.originalPhotoEntry, account, paths));
        text(out, info.uri == null ? null : info.uri.toString());
        text(out, OriGramDraftPhotoCodec.remap(info.imagePath, paths));
        text(out, OriGramDraftPhotoCodec.remap(info.path, paths));
        text(out, info.caption);
        text(out, OriGramDraftPhotoCodec.remap(info.thumbPath, paths));
        text(out, OriGramDraftPhotoCodec.remap(info.coverPath, paths));
        out.writeBool(info.coverPhoto != null);
        if (info.coverPhoto != null) info.coverPhoto.serializeToStream(out);
        text(out, OriGramDraftPhotoCodec.remap(info.paintPath, paths));
        out.writeInt32(info.ttl);
        OriGramDraftPhotoCodec.objects(out, info.entities);
        OriGramDraftPhotoCodec.objects(out, info.masks);
        OriGramDraftPhotoCodec.video(out, info.videoEditedInfo, paths);
        out.writeInt32(info.params == null ? -1 : info.params.size());
        if (info.params != null) {
            require(info.params.size() <= MAX_ITEMS, "Too many poll media parameters");
            for (java.util.Map.Entry<String, String> entry : info.params.entrySet()) {
                text(out, entry.getKey());
                text(out, entry.getValue());
            }
        }
        out.writeBool(info.isVideo);
        out.writeBool(info.isLivePhoto);
        out.writeBool(info.discardLivePhoto);
        out.writeBool(info.canDeleteAfter);
        out.writeBool(info.forceImage);
        out.writeBool(info.updateStickersOrder);
        out.writeBool(info.hasMediaSpoilers);
        out.writeBool(info.emojiMarkup != null);
        if (info.emojiMarkup != null) info.emojiMarkup.serializeToStream(out);
        out.writeInt64(info.stars);
        out.writeBool(info.highQuality);
        out.writeInt64(info.livePhotoVideoOffset);
        out.writeInt64(info.livePhotoTimestampUs);
        out.writeInt32(info.pollIndex);
    }

    private static SendMessagesHelper.SendingMediaInfo readGallery(SerializedData in) {
        SendMessagesHelper.SendingMediaInfo info = new SendMessagesHelper.SendingMediaInfo();
        info.originalPhotoEntry = OriGramDraftPhotoCodec.decode(in.readByteArray(true));
        String uri = text(in);
        info.uri = uri == null ? null : Uri.parse(uri);
        info.imagePath = text(in);
        info.path = text(in);
        info.caption = text(in);
        info.thumbPath = text(in);
        info.coverPath = text(in);
        if (in.readBool(true)) info.coverPhoto = TLRPC.Photo.TLdeserialize(in, in.readInt32(true), true);
        info.paintPath = text(in);
        info.ttl = in.readInt32(true);
        info.entities = OriGramDraftPhotoCodec.entities(in);
        int masks = OriGramDraftPhotoCodec.count(in);
        if (masks >= 0) {
            info.masks = new ArrayList<>(masks);
            for (int i = 0; i < masks; i++) {
                info.masks.add(TLGen_InputDocument.TLdeserialize(in, in.readInt32(true), true));
            }
        }
        info.videoEditedInfo = OriGramDraftPhotoCodec.video(in);
        int params = OriGramDraftPhotoCodec.count(in);
        if (params >= 0) {
            info.params = new HashMap<>();
            for (int i = 0; i < params; i++) {
                String key = text(in);
                require(!info.params.containsKey(key), "Duplicate poll media parameter");
                info.params.put(key, text(in));
            }
        }
        info.isVideo = in.readBool(true);
        info.isLivePhoto = in.readBool(true);
        info.discardLivePhoto = in.readBool(true);
        info.canDeleteAfter = in.readBool(true);
        info.forceImage = in.readBool(true);
        info.updateStickersOrder = in.readBool(true);
        info.hasMediaSpoilers = in.readBool(true);
        if (in.readBool(true)) info.emojiMarkup = TLRPC.VideoSize.TLdeserialize(in, in.readInt32(true), true);
        info.stars = in.readInt64(true);
        info.highQuality = in.readBool(true);
        info.livePhotoVideoOffset = in.readInt64(true);
        info.livePhotoTimestampUs = in.readInt64(true);
        info.pollIndex = in.readInt32(true);
        return info;
    }

    static boolean supportsStickerParent(Object parent) {
        return parent == null || parent instanceof TLGen_InputStickerSet
                || parent instanceof TLRPC.StickerSet || parent instanceof TLGen_StickerSetCovered
                || parent instanceof TLRPC.TL_messages_stickerSet || parent instanceof String;
    }

    static void writeStickerParent(SerializedData out, Object parent) {
        if (parent == null) {
            out.writeInt32(0);
        } else if (parent instanceof TLGen_InputStickerSet) {
            out.writeInt32(1);
            ((TLGen_InputStickerSet) parent).serializeToStream(out);
        } else if (parent instanceof TLRPC.StickerSet) {
            out.writeInt32(2);
            ((TLRPC.StickerSet) parent).serializeToStream(out);
        } else if (parent instanceof TLGen_StickerSetCovered) {
            out.writeInt32(3);
            ((TLGen_StickerSetCovered) parent).serializeToStream(out);
        } else if (parent instanceof TLRPC.TL_messages_stickerSet) {
            out.writeInt32(4);
            ((TLRPC.TL_messages_stickerSet) parent).serializeToStream(out);
        } else if (parent instanceof String) {
            out.writeInt32(5);
            out.writeString((String) parent);
        } else {
            throw new IllegalArgumentException("Unsupported sticker parent");
        }
    }

    static Object readStickerParent(SerializedData in) {
        switch (in.readInt32(true)) {
            case 0: return null;
            case 1: return TLGen_InputStickerSet.TLdeserialize(in, in.readInt32(true), true);
            case 2: return TLRPC.StickerSet.TLdeserialize(in, in.readInt32(true), true);
            case 3: return TLGen_StickerSetCovered.TLdeserialize(in, in.readInt32(true), true);
            case 4: return TLRPC.messages_StickerSet.TLdeserialize(in, in.readInt32(true), true);
            case 5: return in.readString(true);
            default: throw new IllegalArgumentException("Unknown sticker parent");
        }
    }

    private static void text(SerializedData out, String value) {
        OriGramDraftPhotoCodec.text(out, value);
    }

    private static String text(SerializedData in) {
        return OriGramDraftPhotoCodec.text(in);
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }
}
