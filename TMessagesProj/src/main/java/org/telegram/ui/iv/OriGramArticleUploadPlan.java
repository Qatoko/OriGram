package org.telegram.ui.iv;

import android.util.Base64;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tlgen.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * Frozen, editor-independent article with local media placeholders.
 * Local media is never submitted as an InputPhoto/InputDocument: resolve()
 * must replace every placeholder with an uploaded Telegram object first.
 *
 * The owner must persist the manifest and article in its outgoing row or
 * pending-task journal before starting uploads, and retain them on failure.
 */
public final class OriGramArticleUploadPlan {
    public static final String PARAM = "oriGramArticleUploadPlan";
    public static final String CLEANUP_PARAM = "oriGramArticleOutboxFolder";
    public static final String USERS_PARAM = "oriGramArticleInputUsers";
    private static final int VERSION = 1;
    public static final int PHOTO = 1, VIDEO = 2, AUDIO = 3, DOCUMENT = 4;
    private static final int MAX_ASSETS = 1000;

    static final class Asset {
        final long id;
        final int kind, width, height, duration;
        final String path;

        Asset(long id, int kind, String path, int width, int height, int duration) {
            this.id = id;
            this.kind = kind;
            this.path = path;
            this.width = width;
            this.height = height;
            this.duration = duration;
        }
    }

    private final int account;
    public final TLGen_RichMessage rich;
    private final ArrayList<Asset> assets;
    private final ArrayList<TLGen_InputUser> users;
    private final String folder;
    private RichMediaUploader uploader;
    private boolean started, cancelled, finished;

    OriGramArticleUploadPlan(int account, TLGen_RichMessage rich, ArrayList<Asset> assets,
                             ArrayList<TLGen_InputUser> users) {
        this(account, rich, assets, users, null);
    }

    private OriGramArticleUploadPlan(int account, TLGen_RichMessage rich, ArrayList<Asset> assets,
                                     ArrayList<TLGen_InputUser> users, String folder) {
        this.account = account;
        this.rich = rich;
        this.assets = new ArrayList<>(assets);
        this.users = users == null ? new ArrayList<>() : new ArrayList<>(users);
        this.folder = folder;
    }

    public ArrayList<TLGen_InputUser> getUsers() {
        return new ArrayList<>(users);
    }

    public String getFolderToken() {
        return folder;
    }

    public String encodeUsers() {
        final SerializedData data = new SerializedData();
        try {
            data.writeInt32(users.size());
            for (TLGen_InputUser user : users) user.serializeToStream(data);
            return Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP);
        } finally {
            data.cleanup();
        }
    }

    public static ArrayList<TLGen_InputUser> decodeUsers(String encoded) {
        if (encoded == null) return null;
        final SerializedData data = new SerializedData(Base64.decode(encoded, Base64.NO_WRAP));
        try {
            int count = data.readInt32(true);
            if (count < 0 || count > 10000) throw new IllegalArgumentException("Invalid article users");
            final ArrayList<TLGen_InputUser> users = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                final TLGen_InputUser user = TLGen_InputUser.TLdeserialize(data, data.readInt32(true), true);
                if (user == null) throw new IllegalArgumentException("Invalid article user");
                users.add(user);
            }
            return users;
        } finally {
            data.cleanup();
        }
    }

    private static final java.util.HashMap<String, Integer> editorLeases = new java.util.HashMap<>();
    private static final java.util.HashSet<String> deferredCleanup = new java.util.HashSet<>();

    Asset findAsset(long id) {
        for (Asset asset : assets) if (asset.id == id) return asset;
        return null;
    }

    void retainForEditor() {
        if (folder == null) return;
        synchronized (editorLeases) {
            final String key = account + ":" + folder;
            final Integer count = editorLeases.get(key);
            editorLeases.put(key, count == null ? 1 : count + 1);
        }
    }

    void releaseFromEditor() {
        if (folder == null) return;
        final boolean cleanup;
        synchronized (editorLeases) {
            final String key = account + ":" + folder;
            final Integer count = editorLeases.get(key);
            if (count != null && count > 1) {
                editorLeases.put(key, count - 1);
                return;
            }
            editorLeases.remove(key);
            cleanup = deferredCleanup.remove(key);
        }
        if (cleanup) org.telegram.messenger.Utilities.globalQueue.postRunnable(() -> deleteStagedFiles(account, folder));
    }

    public static void deleteStagedFiles(int account, String token) {
        if (token == null) return;
        synchronized (editorLeases) {
            final String key = account + ":" + token;
            if (editorLeases.containsKey(key)) {
                deferredCleanup.add(key);
                return;
            }
            try {
                deleteFolder(ownedFolder(account, token));
            } catch (IOException e) {
                FileLog.e(e);
            }
        }
    }

    private static File root(int account) {
        return new File(ApplicationLoader.getFilesDirFixed(), "origram_article_outbox/" + account);
    }

    private static File ownedFolder(int account, String folder) throws IOException {
        if (folder == null || !folder.matches("[0-9a-f-]{36}")) throw new IOException("Invalid article folder");
        final File root = root(account).getCanonicalFile();
        final File dir = new File(root, folder).getCanonicalFile();
        if (!root.equals(dir.getParentFile())) throw new IOException("Invalid article folder");
        return dir;
    }

    private static File ownedFile(File dir, String name) throws IOException {
        if (name == null || !name.matches("[0-9]+\\.[a-zA-Z0-9]{1,12}")) throw new IOException("Invalid article file");
        final File file = new File(dir, name).getCanonicalFile();
        if (!dir.equals(file.getParentFile())) throw new IOException("Invalid article file");
        return file;
    }

    /**
     * Run on a worker queue. Copy selected files out of evictable editor
     * caches before accepting the send. No network operation takes place.
     * On failure, the editor still owns its original files.
     */
    public OriGramArticleUploadPlan stage() throws IOException {
        if (folder != null || assets.size() > MAX_ASSETS) throw new IOException("Invalid article plan");
        final String token = UUID.randomUUID().toString();
        final File dir = ownedFolder(account, token);
        if (!dir.mkdirs()) throw new IOException("Cannot create article outbox");
        final ArrayList<Asset> staged = new ArrayList<>();
        try {
            final TLGen_RichMessage preview = copyRich(rich);
            if (preview == null) throw new IOException("Cannot freeze article");
            for (int i = 0; i < assets.size(); i++) {
                final Asset asset = assets.get(i);
                final File source = new File(asset.path);
                if (!source.isFile() || !source.canRead() || source.length() <= 0) throw new IOException("Missing article attachment");
                final String sourceName = source.getName();
                final int dot = sourceName.lastIndexOf('.');
                String ext = dot >= 0 ? sourceName.substring(dot + 1) : "bin";
                if (!ext.matches("[a-zA-Z0-9]{1,12}")) ext = "bin";
                final File destination = ownedFile(dir, i + "." + ext);
                final long length = source.length();
                try (FileInputStream in = new FileInputStream(source); FileOutputStream out = new FileOutputStream(destination)) {
                    byte[] buffer = new byte[128 * 1024];
                    int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                    out.getFD().sync();
                }
                if (destination.length() != length || source.length() != length) throw new IOException("Article attachment changed while copying");
                staged.add(new Asset(asset.id, asset.kind, destination.getAbsolutePath(), asset.width, asset.height, asset.duration));
                if (asset.kind == PHOTO) {
                    // Native local photo sizes make the outgoing chat bubble
                    // render the picture even before the network is available.
                    // An unavailable thumbnail is not a reason to reject the
                    // original attachment. The staged source remains authoritative.
                    try {
                        TLRPC.TL_photo photo = AccountInstance.getInstance(account).getSendMessagesHelper()
                                .generatePhotoSizes(destination.getAbsolutePath(), null);
                        if (photo != null) {
                            photo.id = asset.id;
                            replacePhoto(preview, asset.id, photo);
                        } else FileLog.e("OriGramArticle: local photo preview unavailable");
                    } catch (RuntimeException e) {
                        FileLog.e(e);
                    }
                }
            }
            final OriGramArticleUploadPlan plan = new OriGramArticleUploadPlan(account, preview, staged, users, token);
            // Verify that the exact manifest which the outgoing row will
            // persist is recoverable before the editor relinquishes its data.
            final TLGen_RichMessage roundTrip = copyRich(preview);
            if (roundTrip == null) throw new IOException("Cannot persist article preview");
            decode(account, roundTrip, plan.encode());
            return plan;
        } catch (Exception e) {
            deleteFolder(dir);
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Cannot stage article", e);
        }
    }

    /**
     * Compact, delimiter-safe value for the native outgoing message params.
     * The rich message itself belongs to the normal message row.
     */
    public String encode() throws IOException {
        if (folder == null) throw new IOException("Article has not been staged");
        final File dir = ownedFolder(account, folder);
        final SerializedData data = new SerializedData();
        try {
            data.writeInt32(VERSION);
            data.writeString(folder);
            data.writeInt32(assets.size());
            for (Asset asset : assets) {
                final File file = new File(asset.path).getCanonicalFile();
                if (!ownedFile(dir, file.getName()).equals(file)) throw new IOException("Invalid staged article file");
                data.writeInt64(asset.id);
                data.writeInt32(asset.kind);
                data.writeString(file.getName());
                data.writeInt32(asset.width);
                data.writeInt32(asset.height);
                data.writeInt32(asset.duration);
            }
            data.writeInt32(users.size());
            for (TLGen_InputUser user : users) user.serializeToStream(data);
            return Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP);
        } finally {
            data.cleanup();
        }
    }

    public static OriGramArticleUploadPlan decode(int account, TLGen_RichMessage rich, String encoded) throws IOException {
        if (rich == null || encoded == null || encoded.length() > 2_000_000) throw new IOException("Invalid article manifest");
        SerializedData data = null;
        try {
            data = new SerializedData(Base64.decode(encoded, Base64.NO_WRAP));
            if (data.readInt32(true) != VERSION) throw new IOException("Unsupported article manifest");
            final String folder = data.readString(true);
            final File dir = ownedFolder(account, folder);
            final int count = data.readInt32(true);
            if (count < 0 || count > MAX_ASSETS) throw new IOException("Invalid article attachment count");
            final HashSet<Long> ids = new HashSet<>();
            final ArrayList<Asset> assets = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                final long id = data.readInt64(true);
                final int kind = data.readInt32(true);
                final File file = ownedFile(dir, data.readString(true));
                final int w = data.readInt32(true), h = data.readInt32(true), duration = data.readInt32(true);
                if (id >= 0 || !ids.add(id) || kind < PHOTO || kind > DOCUMENT || !file.isFile()
                        || !file.canRead() || file.length() <= 0) throw new IOException("Missing or invalid staged article attachment");
                if ((kind == PHOTO ? findPhoto(rich, id) == null : findDocument(rich, id) == null)
                        || countReferences(rich.blocks, id, kind, id) < 1) throw new IOException("Unmatched article placeholder");
                assets.add(new Asset(id, kind, file.getAbsolutePath(), w, h, duration));
            }
            final int usersCount = data.readInt32(true);
            if (usersCount < 0 || usersCount > 10000) throw new IOException("Invalid article users");
            final ArrayList<TLGen_InputUser> users = new ArrayList<>();
            for (int i = 0; i < usersCount; i++) {
                final TLGen_InputUser user = TLGen_InputUser.TLdeserialize(data, data.readInt32(true), true);
                if (user == null) throw new IOException("Invalid article user");
                users.add(user);
            }
            return new OriGramArticleUploadPlan(account, rich, assets, users, folder);
        } catch (Exception e) {
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("Cannot recover article manifest", e);
        } finally {
            if (data != null) data.cleanup();
        }
    }

    public interface Listener {
        void onResolved(TLGen_RichMessage article, ArrayList<TLGen_InputUser> users);
        void onError();
    }

    /** UI thread, single owner. Work on a detached copy; failure never drops a block. */
    public void resolve(Listener listener) {
        if (started || cancelled || finished) return;
        started = true;
        final TLGen_RichMessage resolved = copyRich(rich);
        if (folder == null || resolved == null) {
            fail(listener);
            return;
        }
        uploadNext(resolved, 0, listener);
    }

    private void uploadNext(TLGen_RichMessage resolved, int index, Listener listener) {
        if (cancelled || finished) return;
        if (index == assets.size()) {
            finished = true;
            listener.onResolved(resolved, getUsers());
            return;
        }
        final Asset asset = assets.get(index);
        final File file = new File(asset.path);
        if (!file.isFile() || !file.canRead() || file.length() <= 0) {
            fail(listener);
            return;
        }
        final RichMediaUploader.Listener callback = new RichMediaUploader.Listener() {
            @Override public void onPhotoUploaded(TLRPC.Photo photo) {
                if (cancelled || finished) return;
                if (photo == null || photo.id == 0 || photo.access_hash == 0
                        || countReferences(resolved.blocks, asset.id, asset.kind, photo.id) == 0) {
                    fail(listener); return;
                }
                replacePhoto(resolved, asset.id, photo);
                uploader = null;
                uploadNext(resolved, index + 1, listener);
            }
            private void document(TLRPC.Document document) {
                if (cancelled || finished) return;
                if (document == null || document.id == 0 || document.access_hash == 0
                        || countReferences(resolved.blocks, asset.id, asset.kind, document.id) == 0) {
                    fail(listener); return;
                }
                replaceDocument(resolved, asset.id, document);
                uploader = null;
                uploadNext(resolved, index + 1, listener);
            }
            @Override public void onVideoUploaded(TLRPC.Document d) { document(d); }
            @Override public void onAudioUploaded(TLRPC.Document d) { document(d); }
            @Override public void onDocumentUploaded(TLRPC.Document d) { document(d); }
            @Override public void onError() { fail(listener); }
        };
        try {
            if (asset.kind == PHOTO) {
                uploader = new RichMediaUploader(account, asset.path, callback);
            } else if (asset.kind == VIDEO) {
                uploader = new RichMediaUploader(account, asset.path, true, asset.width, asset.height, asset.duration, callback);
            } else {
                final TLRPC.Document doc = findDocument(resolved, asset.id);
                if (doc == null) { fail(listener); return; }
                uploader = asset.kind == AUDIO ? RichMediaUploader.forAudio(account, asset.path, doc, callback)
                        : RichMediaUploader.forDocument(account, asset.path, doc, callback);
            }
            uploader.start();
        } catch (Exception e) {
            FileLog.e(e);
            fail(listener);
        }
    }

    private void fail(Listener listener) {
        if (cancelled || finished) return;
        finished = true;
        if (uploader != null) uploader.cancel();
        uploader = null;
        listener.onError();
    }

    public void cancel() {
        cancelled = true;
        if (uploader != null) uploader.cancel();
        uploader = null;
    }

    /** Only after the owner has durably retired the outbox entry or cancelled it. */
    public void deleteStagedFiles() {
        if (folder == null) return;
        deleteStagedFiles(account, folder);
    }

    private static void deleteFolder(File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) if (file.isFile()) file.delete();
        dir.delete();
    }

    static TLGen_RichMessage copyRich(TLGen_RichMessage source) {
        final SerializedData output = new SerializedData();
        SerializedData input = null;
        try {
            source.serializeToStream(output);
            input = new SerializedData(output.toByteArray());
            final TLGen_RichMessage copy = TLGen_RichMessage.TLdeserialize(input, input.readInt32(true), true);
            if (copy == null || copy.blocks.size() != source.blocks.size()
                    || (copy.photos == null ? 0 : copy.photos.size()) != (source.photos == null ? 0 : source.photos.size())
                    || (copy.documents == null ? 0 : copy.documents.size()) != (source.documents == null ? 0 : source.documents.size())) return null;
            return copy;
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        } finally {
            if (input != null) input.cleanup();
            output.cleanup();
        }
    }

    private static TLRPC.Photo findPhoto(TLGen_RichMessage rich, long id) {
        if (rich.photos != null) for (TLRPC.Photo photo : rich.photos) if (photo.id == id) return photo;
        return null;
    }

    private static TLRPC.Document findDocument(TLGen_RichMessage rich, long id) {
        if (rich.documents != null) for (TLRPC.Document doc : rich.documents) if (doc.id == id) return doc;
        return null;
    }

    private static void replacePhoto(TLGen_RichMessage rich, long id, TLRPC.Photo photo) {
        for (int i = 0; i < rich.photos.size(); i++) if (rich.photos.get(i).id == id) {
            rich.photos.set(i, photo); return;
        }
        throw new IllegalStateException("Missing article photo placeholder");
    }

    private static void replaceDocument(TLGen_RichMessage rich, long id, TLRPC.Document doc) {
        for (int i = 0; i < rich.documents.size(); i++) if (rich.documents.get(i).id == id) {
            rich.documents.set(i, doc); return;
        }
        throw new IllegalStateException("Missing article document placeholder");
    }

    // These are precisely the nesting shapes emitted by RichEditorListView.
    // Also used for validation with replacement == id.
    private static int countReferences(List<TL_iv.PageBlock> blocks, long id, int kind, long replacement) {
        int count = 0;
        if (blocks == null) return 0;
        for (TL_iv.PageBlock block : blocks) {
            if (kind == PHOTO && block instanceof TL_iv.pageBlockPhoto && ((TL_iv.pageBlockPhoto) block).photo_id == id) {
                ((TL_iv.pageBlockPhoto) block).photo_id = replacement; count++;
            } else if (kind == VIDEO && block instanceof TL_iv.pageBlockVideo && ((TL_iv.pageBlockVideo) block).video_id == id) {
                ((TL_iv.pageBlockVideo) block).video_id = replacement; count++;
            } else if (kind == AUDIO && block instanceof TL_iv.pageBlockAudio && ((TL_iv.pageBlockAudio) block).audio_id == id) {
                ((TL_iv.pageBlockAudio) block).audio_id = replacement; count++;
            } else if (kind == DOCUMENT && block instanceof TL_iv.pageBlockDocument && ((TL_iv.pageBlockDocument) block).document_id == id) {
                ((TL_iv.pageBlockDocument) block).document_id = replacement; count++;
            } else if (block instanceof TL_iv.pageBlockCollage) {
                count += countReferences(((TL_iv.pageBlockCollage) block).items, id, kind, replacement);
            } else if (block instanceof TL_iv.pageBlockSlideshow) {
                count += countReferences(((TL_iv.pageBlockSlideshow) block).items, id, kind, replacement);
            } else if (block instanceof TL_iv.pageBlockDetails) {
                count += countReferences(((TL_iv.pageBlockDetails) block).blocks, id, kind, replacement);
            } else if (block instanceof TL_iv.pageBlockBlockquoteBlocks) {
                count += countReferences(((TL_iv.pageBlockBlockquoteBlocks) block).blocks, id, kind, replacement);
            } else if (block instanceof TL_iv.pageBlockList) {
                for (TLGen_PageListItem item : ((TL_iv.pageBlockList) block).items) {
                    if (item instanceof TLGen_PageListItem_pageListItemBlocks) {
                        count += countReferences(((TLGen_PageListItem_pageListItemBlocks) item).blocks, id, kind, replacement);
                    }
                }
            } else if (block instanceof TL_iv.pageBlockOrderedList) {
                for (TLGen_PageListOrderedItem item : ((TL_iv.pageBlockOrderedList) block).items) {
                    if (item instanceof TLGen_PageListOrderedItem_pageListOrderedItemBlocks) {
                        count += countReferences(((TLGen_PageListOrderedItem_pageListOrderedItemBlocks) item).blocks, id, kind, replacement);
                    }
                }
            }
        }
        return count;
    }
}
