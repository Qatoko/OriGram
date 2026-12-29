package org.telegram.messenger;

import android.graphics.Bitmap;

import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;

/**
 * Local GIF archive: actual MP4 files and their document descriptors, independent of Telegram's
 * saved-GIF RPCs and web_recent_v3. Only explicitly requested, complete media is copied.
 * All mutations and enumeration are serialized on a dedicated, lazily started worker.
 */
public final class OriGramLocalGifs {
    private static final String MEDIA = "animation.mp4";
    private static final String DOCUMENT = "document.tl";
    private static final String PENDING = ".pending-";
    private static final long FREE_SPACE_RESERVE = 4L * 1024 * 1024;
    private static final long SAVE_DOWNLOAD_IDLE_MS = 5 * 60 * 1000L;
    // Accessed only on the UI thread. One explicit save per account owner and document.
    private static final HashMap<String, PendingSave> pendingSaves = new HashMap<>();
    private static final class Worker {
        static final DispatchQueue queue = new DispatchQueue("oriGramLocalGifs");
    }

    private OriGramLocalGifs() {}

    public interface Result {
        void done(String messageKey);
    }

    public interface Entries {
        void done(ArrayList<Entry> entries);
    }

    public static final class Entry {
        public final TLRPC.Document document;
        public final File file;
        public final long savedAt;
        private final int account;
        private final long owner;

        Entry(int account, long owner, TLRPC.Document document, File file, long savedAt) {
            this.account = account;
            this.owner = owner;
            this.document = document;
            this.file = file;
            this.savedAt = savedAt;
        }

        public boolean belongsTo(int account) {
            return this.account == account && sameUser(account, owner);
        }
    }

    /** Separate cache file owned by the native send/retry pipeline, never the archive itself. */
    public static final class Prepared {
        public final TLRPC.TL_document document;
        public final File file;

        Prepared(TLRPC.TL_document document, File file) {
            this.document = document;
            this.file = file;
        }

        public void discard() { file.delete(); }
    }

    public interface PreparedCallback {
        void done(Prepared prepared);
    }

    private static File accountDirectory(int account, long userId) {
        return new File(ApplicationLoader.applicationContext.getNoBackupFilesDir(),
                "origram_local_gifs/" + account + "_" + userId);
    }

    private static File entryDirectory(int account, long userId, TLRPC.Document document) {
        return new File(accountDirectory(account, userId), Long.toString(document.id));
    }

    private static long userId(int account) {
        return UserConfig.getInstance(account).getClientUserId();
    }

    private static boolean sameUser(int account, long owner) {
        return owner != 0 && owner == userId(account);
    }

    public static boolean allowed(int account, MessageObject message) {
        if (message == null || message.messageOwner == null || message.getId() <= 0
                || message.isEphemeral() || message.isSecret() || message.isSecretMedia()
                || DialogObject.isEncryptedDialog(message.getDialogId())
                || message.isSponsored() || message.isRestrictedMessage || message.messageOwner.noforwards
                || message.type == MessageObject.TYPE_PAID_MEDIA || message.hasRevealedExtendedMedia()
                || message.isPaidSuggestedPostProtected() || message.needDrawBluredPreview()
                || message.getDialogId() == UserObject.VERIFY
                || MessagesController.getInstance(account).isPeerNoForwards(message.getDialogId())) return false;
        TLRPC.MessageMedia media = MessageObject.getMedia(message);
        TLRPC.Document document = message.getDocument();
        return (media == null || media.ttl_seconds == 0) && document != null
                && document.id != 0 && document.size > 0 && MessageObject.isNewGifDocument(document);
    }

    private static boolean complete(File file, TLRPC.Document document) {
        return file != null && file.isFile() && document.size > 0 && file.length() == document.size;
    }

    public static boolean contains(int account, TLRPC.Document document) {
        long owner = userId(account);
        if (owner == 0 || document == null) return false;
        File entry = entryDirectory(account, owner, document);
        return new File(entry, DOCUMENT).isFile() && complete(new File(entry, MEDIA), document);
    }

    public static void save(int account, MessageObject message, Result callback) {
        if (!allowed(account, message)) {
            finish(callback, "local_gif_save_failed");
            return;
        }
        requestSave(account, message.getDocument(), message, message, callback);
    }

    /** Called only by the native public GIF picker, not by arbitrary message sources. */
    public static void savePickerDocument(int account, TLRPC.Document document, Object parent, Result callback) {
        if (document == null || document.id == 0 || document.size <= 0 || !MessageObject.isNewGifDocument(document)) {
            finish(callback, "local_gif_save_failed");
            return;
        }
        requestSave(account, document, null, parent == null ? "gif" : parent, callback);
    }

    private static void requestSave(int account, TLRPC.Document document, MessageObject message, Object parent, Result callback) {
        final long owner = userId(account);
        AndroidUtilities.runOnUIThread(() -> {
            if (!sameUser(account, owner) || message != null && !allowed(account, message)) return;
            if (document.key != null) {
                if (callback != null) callback.done("local_gif_save_failed");
                return;
            }
            String key = account + ":" + owner + ":" + document.id;
            PendingSave current = pendingSaves.get(key);
            if (current != null) {
                if (callback != null) current.callback = callback;
                return;
            }
            PendingSave pending = new PendingSave(key, account, owner, document, message, parent, callback);
            pendingSaves.put(key, pending);
            pending.copy();
        });
    }

    /** Reuses the native transfer. A completed file is verified on the archive worker. */
    private static final class PendingSave implements NotificationCenter.NotificationCenterDelegate {
        final String key, fileName;
        final int account;
        final long owner;
        final TLRPC.Document document;
        final MessageObject message;
        final Object parent;
        Result callback;
        File downloadedFile;
        boolean copying, observing, downloadStarted, downloadComplete, downloadFailed, copyAfterCompletion, closed;
        final Runnable timeout = () -> {
            downloadFailed = true;
            if (!copying) finishRequest("local_gif_save_failed");
        };

        PendingSave(String key, int account, long owner, TLRPC.Document document, MessageObject message, Object parent, Result callback) {
            this.key = key;
            this.account = account;
            this.owner = owner;
            this.document = document;
            this.message = message;
            this.parent = parent;
            this.callback = callback;
            fileName = FileLoader.getAttachFileName(document);
        }

        boolean active() {
            return !closed && sameUser(account, owner) && pendingSaves.get(key) == this;
        }

        void copy() {
            if (!active()) {
                finishRequest(null);
                return;
            }
            copying = true;
            copyAfterCompletion = downloadComplete;
            saveDocument(account, owner, document, message == null ? null : message.messageOwner,
                    downloadedFile, this::onCopy);
        }

        void onCopy(String result) {
            copying = false;
            if (!active()) {
                finishRequest(null);
                return;
            }
            if (!"local_gif_download_first".equals(result)) {
                finishRequest(result);
            } else if (downloadComplete && !copyAfterCompletion) {
                // A completion may arrive while the second existence check is running.
                copy();
            } else if (downloadComplete || downloadFailed) {
                finishRequest("local_gif_save_failed");
            } else if (!downloadStarted) {
                beginDownload();
            }
            // Otherwise the download observer will continue the same operation.
        }

        void beginDownload() {
            if (!active() || message != null && !allowed(account, message) || fileName.isEmpty()) {
                finishRequest("local_gif_save_failed");
                return;
            }
            downloadStarted = true;
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.addObserver(this, NotificationCenter.fileLoaded);
            center.addObserver(this, NotificationCenter.fileLoadFailed);
            center.addObserver(this, NotificationCenter.fileLoadProgressChanged);
            observing = true;
            resetTimeout();
            try {
                FileLoader.getInstance(account).loadFile(document, parent, FileLoader.PRIORITY_NORMAL, 1);
            } catch (Exception e) {
                FileLog.e(e);
                finishRequest("local_gif_save_failed");
                return;
            }
            // Covers a file that became complete before the observer was attached.
            copy();
        }

        void resetTimeout() {
            AndroidUtilities.cancelRunOnUIThread(timeout);
            AndroidUtilities.runOnUIThread(timeout, SAVE_DOWNLOAD_IDLE_MS);
        }

        @Override public void didReceivedNotification(int id, int notifiedAccount, Object... args) {
            if (notifiedAccount != account || args.length == 0 || !fileName.equals(args[0])) return;
            if (!active()) {
                finishRequest(null);
                return;
            }
            if (id == NotificationCenter.fileLoadProgressChanged) {
                resetTimeout();
                return;
            }
            if (id == NotificationCenter.fileLoaded) {
                downloadComplete = true;
                if (args.length > 1 && args[1] instanceof File) downloadedFile = (File) args[1];
                if (!copying) copy();
            } else if (id == NotificationCenter.fileLoadFailed) {
                downloadFailed = true;
                // The in-flight check may still find a complete cached file.
                if (!copying) copy();
            }
        }

        void finishRequest(String result) {
            if (closed) return;
            closed = true;
            AndroidUtilities.cancelRunOnUIThread(timeout);
            if (observing) {
                NotificationCenter center = NotificationCenter.getInstance(account);
                center.removeObserver(this, NotificationCenter.fileLoaded);
                center.removeObserver(this, NotificationCenter.fileLoadFailed);
                center.removeObserver(this, NotificationCenter.fileLoadProgressChanged);
                observing = false;
            }
            if (pendingSaves.get(key) == this) pendingSaves.remove(key);
            // Never cancel the shared native transfer: another view may be using it.
            Result listener = callback;
            callback = null;
            if (result != null && sameUser(account, owner) && listener != null) listener.done(result);
        }
    }

    private static void saveDocument(int account, long owner, TLRPC.Document document, TLRPC.Message original,
                                     File downloadedFile, Result callback) {
        String attachPath = original == null ? null : original.attachPath;
        Worker.queue.postRunnable(() -> {
            String result = "local_gif_save_failed";
            File stage = null;
            try {
                if (!sameUser(account, owner)) return;
                File directory = accountDirectory(account, owner);
                File destination = entryDirectory(account, owner, document);
                if (contains(account, document)) {
                    // Re-saving a complete entry changes only its position, never copies the MP4.
                    destination.setLastModified(System.currentTimeMillis());
                    result = "local_gif_saved";
                    return;
                }
                File source = attachPath == null || attachPath.isEmpty() ? null : new File(attachPath);
                if (!complete(source, document) && original != null) source = FileLoader.getInstance(account).getPathToMessage(original);
                if (!complete(source, document)) source = FileLoader.getInstance(account).getPathToAttach(document, true);
                if (!complete(source, document)) source = FileLoader.getInstance(account).getPathToAttach(document);
                if (!complete(source, document)) source = downloadedFile;
                if (!complete(source, document)) {
                    long free = ApplicationLoader.applicationContext.getNoBackupFilesDir().getUsableSpace();
                    result = free - FREE_SPACE_RESERVE < document.size
                            ? "local_gif_no_space" : "local_gif_download_first";
                    return;
                }
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create GIF archive");
                if (directory.getUsableSpace() - FREE_SPACE_RESERVE < source.length()) {
                    result = "local_gif_no_space";
                    return;
                }
                cleanPending(directory);
                stage = File.createTempFile(PENDING, ".tmp", directory);
                if (!stage.delete() || !stage.mkdir()) throw new IOException("Cannot stage GIF");
                File target = new File(stage, MEDIA);
                try (FileInputStream input = new FileInputStream(source); FileOutputStream output = new FileOutputStream(target)) {
                    byte[] buffer = new byte[64 * 1024];
                    long copied = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (count == 0) continue;
                        copied += count;
                        if (copied > document.size || !sameUser(account, owner)) throw new IOException("GIF copy interrupted");
                        output.write(buffer, 0, count);
                    }
                    if (copied != document.size) throw new IOException("Incomplete GIF");
                    output.getFD().sync();
                }
                SerializedData descriptor = new SerializedData(document.getObjectSize());
                try {
                    document.serializeToStream(descriptor);
                    try (FileOutputStream output = new FileOutputStream(new File(stage, DOCUMENT))) {
                        output.write(descriptor.toByteArray());
                        output.getFD().sync();
                    }
                } finally {
                    descriptor.cleanup();
                }
                if (!sameUser(account, owner)) return;
                if (destination.exists()) deleteEntry(destination);
                if (destination.exists() || !stage.renameTo(destination)) throw new IOException("Cannot publish GIF");
                destination.setLastModified(System.currentTimeMillis());
                result = "local_gif_saved";
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (stage != null && stage.exists()) deleteEntry(stage);
                finishMutation(account, owner, document.id, callback, result, "local_gif_saved".equals(result));
            }
        });
    }

    public static void remove(int account, TLRPC.Document document, Result callback) {
        long owner = userId(account);
        if (owner == 0 || document == null) {
            finish(callback, "local_gif_remove_failed");
            return;
        }
        Worker.queue.postRunnable(() -> {
            if (!sameUser(account, owner)) return;
            boolean removed = removeOnWorker(account, owner, document);
            finishMutation(account, owner, document.id, callback, removed ? "local_gif_removed" : "local_gif_remove_failed", removed);
        });
    }

    /** Delete only explicitly selected entries belonging to the original owner.
     * Each archive entry is independently unpublished; failures leave other entries usable. */
    public static void removeEntries(int account, java.util.List<Entry> selected, Result callback) {
        final long owner = userId(account);
        final ArrayList<Entry> snapshot = new ArrayList<>(selected);
        if (owner == 0 || snapshot.isEmpty()) {
            finish(callback, "local_gif_remove_failed");
            return;
        }
        for (Entry entry : snapshot) {
            if (entry == null || entry.account != account || entry.owner != owner) {
                finish(callback, "local_gif_remove_failed");
                return;
            }
        }
        Worker.queue.postRunnable(() -> {
            boolean success = true;
            for (Entry entry : snapshot) {
                if (!sameUser(account, owner)) return;
                if (!removeOnWorker(account, owner, entry.document)) success = false;
            }
            final String result = success ? "local_gif_removed" : "local_gif_remove_failed";
            AndroidUtilities.runOnUIThread(() -> {
                if (sameUser(account, owner) && callback != null) callback.done(result);
            });
        });
    }

    private static boolean removeOnWorker(int account, long owner, TLRPC.Document document) {
        File entry = entryDirectory(account, owner, document);
        if (!entry.exists()) return true;
        File tombstone = new File(accountDirectory(account, owner), PENDING + "delete-" + document.id);
        deleteEntry(tombstone);
        if (!sameUser(account, owner) || !entry.renameTo(tombstone)) return false;
        deleteEntry(tombstone);
        return true;
    }

    /** Read the real local files without touching Telegram's synced list. */
    public static void load(int account, Entries callback) {
        long owner = userId(account);
        Worker.queue.postRunnable(() -> {
            ArrayList<Entry> result = new ArrayList<>();
            if (sameUser(account, owner)) {
                File directory = accountDirectory(account, owner);
                cleanPending(directory);
                File[] files = directory.listFiles();
                if (files != null) {
                    Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
                    for (File entry : files) {
                        if (!entry.isDirectory() || entry.getName().startsWith(PENDING)) continue;
                        File descriptor = new File(entry, DOCUMENT);
                        File media = new File(entry, MEDIA);
                        if (!descriptor.isFile() || !media.isFile()) continue;
                        SerializedData data = null;
                        try {
                            data = new SerializedData(descriptor);
                            TLRPC.Document document = TLRPC.Document.TLdeserialize(data, data.readInt32(false), false);
                            if (document != null && Long.toString(document.id).equals(entry.getName())
                                    && MessageObject.isNewGifDocument(document) && complete(media, document)) {
                                result.add(new Entry(account, owner, document, media, entry.lastModified()));
                            }
                        } catch (Exception e) {
                            FileLog.e(e);
                        } finally {
                            if (data != null) data.cleanup();
                        }
                    }
                }
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (sameUser(account, owner)) callback.done(result);
            });
        });
    }

    /** Copy and build an upload document without server access hashes or file references. */
    public static void prepareForSend(int account, Entry entry, boolean encrypted, PreparedCallback callback) {
        if (entry == null || !entry.belongsTo(account)) {
            AndroidUtilities.runOnUIThread(() -> callback.done(null));
            return;
        }
        final long owner = entry.owner;
        Worker.queue.postRunnable(() -> {
            File output = null;
            Prepared prepared = null;
            try {
                File source = new File(entryDirectory(account, owner, entry.document), MEDIA);
                if (!sameUser(account, owner) || !source.equals(entry.file)
                        || !complete(source, entry.document)) throw new IOException("Local GIF unavailable");
                File cache = FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE);
                if (cache.getUsableSpace() - FREE_SPACE_RESERVE < source.length()) throw new IOException("No space for GIF upload");
                output = File.createTempFile("origram_gif_", ".mp4", cache);
                try (FileInputStream input = new FileInputStream(source); FileOutputStream stream = new FileOutputStream(output)) {
                    byte[] buffer = new byte[64 * 1024];
                    long total = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (count == 0) continue;
                        total += count;
                        if (total > entry.document.size || !sameUser(account, owner)) throw new IOException("GIF copy interrupted");
                        stream.write(buffer, 0, count);
                    }
                    if (total != entry.document.size) throw new IOException("Incomplete GIF upload");
                    stream.getFD().sync();
                }
                TLRPC.TL_document document = new TLRPC.TL_document();
                document.id = 0;
                document.access_hash = 0;
                document.dc_id = 0;
                document.file_reference = new byte[0];
                document.date = (int) (System.currentTimeMillis() / 1000L);
                document.mime_type = "video/mp4";
                document.size = output.length();
                document.attributes.add(new TLRPC.TL_documentAttributeAnimated());
                TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
                name.file_name = "animation.mp4";
                document.attributes.add(name);
                boolean videoFound = false;
                for (TLRPC.DocumentAttribute attribute : entry.document.attributes) {
                    if (attribute instanceof TLRPC.TL_documentAttributeVideo) {
                        TLRPC.TL_documentAttributeVideo video = encrypted
                                ? new TLRPC.TL_documentAttributeVideo_layer159() : new TLRPC.TL_documentAttributeVideo();
                        video.w = attribute.w;
                        video.h = attribute.h;
                        video.duration = attribute.duration;
                        video.supports_streaming = !encrypted;
                        document.attributes.add(video);
                        videoFound = true;
                        break;
                    }
                }
                if (!videoFound || !MessageObject.isNewGifDocument(document)) throw new IOException("Invalid GIF descriptor");
                Bitmap thumb = SendMessagesHelper.createVideoThumbnailAtTime(output.getAbsolutePath(), 0);
                if (thumb != null) {
                    try {
                        int side = encrypted ? 90 : 320;
                        TLRPC.PhotoSize size = ImageLoader.scaleAndSaveImage(thumb, side, side, encrypted ? 55 : 80, encrypted);
                        if (size != null) {
                            document.thumbs.add(size);
                            document.flags |= 1;
                        }
                    } finally {
                        thumb.recycle();
                    }
                }
                if (!sameUser(account, owner)) throw new IOException("Account changed");
                prepared = new Prepared(document, output);
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                if (prepared == null && output != null) output.delete();
            }
            final Prepared result = prepared;
            AndroidUtilities.runOnUIThread(() -> {
                if (!sameUser(account, owner)) {
                    if (result != null) result.discard();
                    return;
                }
                callback.done(result);
            });
        });
    }

    /** A different account must never inherit these local files. Logout removes this account's archive. */
    public static void clearAccount(int account, long owner) {
        if (owner == 0) return;
        AndroidUtilities.runOnUIThread(() -> {
            for (PendingSave pending : new ArrayList<>(pendingSaves.values())) {
                if (pending.account == account && pending.owner == owner) pending.finishRequest(null);
            }
            MessagesController.getEmojiSettings(account).edit().remove(orderKey(owner)).apply();
        });
        File directory = accountDirectory(account, owner);
        Worker.queue.postRunnable(() -> {
            File[] files = directory.listFiles();
            if (files != null) for (File entry : files) deleteEntry(entry);
            directory.delete();
        });
    }

    private static void cleanPending(File directory) {
        File[] files = directory.listFiles((dir, name) -> name.startsWith(PENDING));
        if (files != null) for (File entry : files) deleteEntry(entry);
    }

    private static void deleteEntry(File entry) {
        if (entry.isDirectory()) {
            new File(entry, MEDIA).delete();
            new File(entry, DOCUMENT).delete();
        }
        entry.delete();
    }

    private static void finishMutation(int account, long owner, long documentId, Result callback, String key, boolean changed) {
        AndroidUtilities.runOnUIThread(() -> {
            if (!sameUser(account, owner)) return;
            if (changed) {
                if ("local_gif_saved".equals(key)) recordCollectionSave(account, documentId);
                else if ("local_gif_removed".equals(key)) forgetCollectionOrder(account, documentId);
                NotificationCenter.getInstance(account).postNotificationName(
                        NotificationCenter.recentDocumentsDidLoad, true, MediaDataController.TYPE_IMAGE);
            }
            if (callback != null) callback.done(key);
        });
    }

    private static String orderKey(long owner) {
        return "origram_gif_collection_order_" + owner;
    }

    /** The order is presentation-only and never becomes part of Telegram's saved-GIF RPC/hash. */
    public static void recordCollectionSave(int account, long documentId) {
        long owner = userId(account);
        if (owner == 0 || documentId == 0) return;
        android.content.SharedPreferences prefs = MessagesController.getEmojiSettings(account);
        String key = orderKey(owner);
        String previous = prefs.getString(key, "");
        String next = OriGramGifOrder.touch(previous, documentId);
        if (!next.equals(previous)) prefs.edit().putString(key, next).apply();
    }

    public static void forgetCollectionOrder(int account, long documentId) {
        long owner = userId(account);
        if (owner == 0) return;
        android.content.SharedPreferences prefs = MessagesController.getEmojiSettings(account);
        String key = orderKey(owner);
        String previous = prefs.getString(key, "");
        String next = OriGramGifOrder.remove(previous, documentId);
        if (!next.equals(previous)) prefs.edit().putString(key, next).apply();
    }

    public static ArrayList<TLRPC.Document> orderCollection(int account, ArrayList<TLRPC.Document> documents) {
        long owner = userId(account);
        if (owner == 0) return documents;
        return OriGramGifOrder.prioritize(documents, document -> document.id,
                MessagesController.getEmojiSettings(account).getString(orderKey(owner), ""));
    }

    /** Same feedback regardless of storage location. */
    public static String collectionFeedback(String key) {
        switch (key) {
            case "local_gif_saved": return "gif_collection_saved";
            case "local_gif_removed": return "gif_collection_removed";
            case "local_gif_download_first": return key;
            case "local_gif_no_space": return key;
            case "local_gif_remove_failed": return "gif_collection_remove_failed";
            default: return "gif_collection_save_failed";
        }
    }

    private static void finish(Result callback, String key) {
        if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.done(key));
    }
}
