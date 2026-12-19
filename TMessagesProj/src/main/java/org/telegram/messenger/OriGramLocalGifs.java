package org.telegram.messenger;

import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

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

        Entry(TLRPC.Document document, File file, long savedAt) {
            this.document = document;
            this.file = file;
            this.savedAt = savedAt;
        }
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
        long owner = userId(account);
        if (owner == 0) {
            finish(callback, "local_gif_save_failed");
            return;
        }
        TLRPC.Document document = message.getDocument();
        TLRPC.Message original = message.messageOwner;
        String attachPath = original.attachPath;
        Worker.queue.postRunnable(() -> {
            String result = "local_gif_save_failed";
            File stage = null;
            try {
                if (!sameUser(account, owner)) return;
                File directory = accountDirectory(account, owner);
                File destination = entryDirectory(account, owner, document);
                if (contains(account, document)) {
                    result = "local_gif_saved";
                    return;
                }
                File source = attachPath == null || attachPath.isEmpty() ? null : new File(attachPath);
                if (!complete(source, document)) source = FileLoader.getInstance(account).getPathToMessage(original);
                if (!complete(source, document)) source = FileLoader.getInstance(account).getPathToAttach(document, true);
                if (!complete(source, document)) {
                    result = "local_gif_download_first";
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
                if (sameUser(account, owner)) finish(callback, result);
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
            File entry = entryDirectory(account, owner, document);
            File directory = accountDirectory(account, owner);
            String result = "local_gif_removed";
            if (entry.exists()) {
                File tombstone = new File(directory, PENDING + "delete-" + document.id);
                deleteEntry(tombstone);
                if (!entry.renameTo(tombstone)) result = "local_gif_remove_failed";
                else deleteEntry(tombstone);
            }
            if (sameUser(account, owner)) finish(callback, result);
        });
    }

    /** The next UI stage can read the real local files without touching Telegram's synced list. */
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
                                result.add(new Entry(document, media, entry.lastModified()));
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

    /** A different account must never inherit these local files. Logout removes this account's archive. */
    public static void clearAccount(int account, long owner) {
        if (owner == 0) return;
        File directory = accountDirectory(account, owner);
        if (!directory.exists()) return;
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

    private static void finish(Result callback, String key) {
        if (callback != null) AndroidUtilities.runOnUIThread(() -> callback.done(key));
    }
}
