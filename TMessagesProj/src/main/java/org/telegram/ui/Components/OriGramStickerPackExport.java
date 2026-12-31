package org.telegram.ui.Components;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Shared sticker and emoji pack export, using original Telegram documents, never previews. */
public final class OriGramStickerPackExport implements NotificationCenter.NotificationCenterDelegate {
    private static final long IDLE_TIMEOUT = 120000;
    private final Context appContext;
    private final int account;
    private final TLRPC.TL_messages_stickerSet pack;
    private final ArrayList<TLRPC.Document> documents = new ArrayList<>();
    private final ArrayList<File> files = new ArrayList<>();
    private final AlertDialog dialog;
    private final FileLoader loader;
    private final NotificationCenter notifications;
    private final Runnable timeout = () -> finish(false, false);
    private String waiting;
    private volatile boolean running = true;
    private volatile boolean cancelled;
    private boolean observing;

    private OriGramStickerPackExport(Context context, int account, TLRPC.TL_messages_stickerSet pack,
                                     Theme.ResourcesProvider resourcesProvider) {
        this.appContext = context.getApplicationContext();
        this.account = account;
        this.pack = pack;
        this.loader = FileLoader.getInstance(account);
        this.notifications = NotificationCenter.getInstance(account);
        HashSet<Long> seen = new HashSet<>();
        for (TLRPC.Document doc : pack.documents) {
            if (doc != null && doc.id != 0 && seen.add(doc.id)) documents.add(doc);
        }
        dialog = new AlertDialog(context, AlertDialog.ALERT_TYPE_LOADING, resourcesProvider);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(true);
        dialog.setOnCancelListener(d -> cancel());
    }

    public static OriGramStickerPackExport start(Context context, int account, TLRPC.TL_messages_stickerSet pack,
                                                  Theme.ResourcesProvider resourcesProvider) {
        if (context == null || pack == null || pack.set == null || pack.documents == null || pack.documents.isEmpty()) return null;
        OriGramStickerPackExport job = new OriGramStickerPackExport(context, account, pack, resourcesProvider);
        if (job.documents.isEmpty()) {
            job.finish(false, false);
            return null;
        }
        job.notifications.addObserver(job, NotificationCenter.fileLoaded);
        job.notifications.addObserver(job, NotificationCenter.fileLoadFailed);
        job.notifications.addObserver(job, NotificationCenter.fileLoadProgressChanged);
        job.observing = true;
        job.dialog.setMessage(job.progressText());
        job.dialog.show();
        job.next();
        return job;
    }

    public boolean isRunning() { return running; }

    private String progressText() {
        return LocaleController.formatString(R.string.OriGramPackExportProgress, files.size(), documents.size());
    }

    private static boolean complete(File file, TLRPC.Document doc) {
        return file != null && file.isFile() && doc.size > 0 && file.length() == doc.size;
    }

    private void resetTimeout() {
        AndroidUtilities.cancelRunOnUIThread(timeout);
        AndroidUtilities.runOnUIThread(timeout, IDLE_TIMEOUT);
    }

    private void next() {
        if (!running || cancelled) return;
        AndroidUtilities.cancelRunOnUIThread(timeout);
        waiting = null;
        while (files.size() < documents.size()) {
            TLRPC.Document doc = documents.get(files.size());
            File cached = loader.getPathToAttach(doc, true);
            if (!complete(cached, doc)) cached = loader.getPathToAttach(doc);
            if (complete(cached, doc)) {
                files.add(cached);
                continue;
            }
            waiting = FileLoader.getAttachFileName(doc);
            if (waiting == null || waiting.isEmpty()) {
                finish(false, false);
                return;
            }
            updateProgress();
            resetTimeout();
            loader.loadFile(doc, pack, FileLoader.PRIORITY_NORMAL, 1);
            return;
        }
        detach();
        updateProgress();
        dialog.setMessage(LocaleController.getString(R.string.OriGramPackExportWriting));
        new Thread(this::writeArchive, "OriGramPackExport").start();
    }

    private void updateProgress() {
        dialog.setProgress(100 * files.size() / documents.size());
        dialog.setMessage(progressText());
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (!running || cancelled || account != this.account || waiting == null
                || args.length == 0 || !waiting.equals(args[0])) return;
        if (id == NotificationCenter.fileLoadProgressChanged) {
            resetTimeout();
        } else if (id == NotificationCenter.fileLoadFailed) {
            finish(false, false);
        } else if (id == NotificationCenter.fileLoaded) {
            TLRPC.Document doc = documents.get(files.size());
            File file = args.length > 1 && args[1] instanceof File ? (File) args[1] : loader.getPathToAttach(doc, true);
            if (!complete(file, doc)) file = loader.getPathToAttach(doc);
            if (!complete(file, doc)) {
                finish(false, false);
                return;
            }
            files.add(file);
            next();
        }
    }

    private void detach() {
        AndroidUtilities.cancelRunOnUIThread(timeout);
        waiting = null;
        if (observing) {
            observing = false;
            notifications.removeObserver(this, NotificationCenter.fileLoaded);
            notifications.removeObserver(this, NotificationCenter.fileLoadFailed);
            notifications.removeObserver(this, NotificationCenter.fileLoadProgressChanged);
        }
    }

    public void cancel() {
        if (running) finish(false, true);
    }

    private void finish(boolean success, boolean quiet) {
        if (!running) return;
        running = false;
        if (!success) cancelled = true;
        detach();
        if (dialog.isShowing()) dialog.dismiss();
        if (!quiet) {
            Toast.makeText(appContext, LocaleController.getString(success
                    ? R.string.OriGramPackExportSaved : R.string.OriGramPackExportFailed), Toast.LENGTH_LONG).show();
        }
    }

    private void checkCancelled() throws IOException {
        if (cancelled) throw new IOException("Cancelled");
    }

    private String archiveName() {
        String name = pack.set.short_name;
        if (name == null || name.isEmpty()) name = "pack_" + pack.set.id;
        name = name.replaceAll("[^A-Za-z0-9_-]", "_");
        if (name.length() > 100) name = name.substring(0, 100);
        return name + "_" + System.currentTimeMillis() + ".zip";
    }

    private static String extension(TLRPC.Document doc) {
        if ("application/x-tgsticker".equals(doc.mime_type)) return ".tgs";
        if ("video/webm".equals(doc.mime_type)) return ".webm";
        if ("image/webp".equals(doc.mime_type)) return ".webp";
        String name = FileLoader.getAttachFileName(doc);
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            String ext = name.substring(dot);
            if (ext.matches("\\.[A-Za-z0-9]{1,8}")) return ext;
        }
        return ".bin";
    }

    private void zip(OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(out))) {
            byte[] buffer = new byte[65536];
            for (int i = 0; i < documents.size(); i++) {
                checkCancelled();
                TLRPC.Document doc = documents.get(i);
                File file = files.get(i);
                if (!complete(file, doc)) throw new IOException("Missing sticker");
                zip.putNextEntry(new ZipEntry((i + 1) + "_" + doc.id + extension(doc)));
                long copied = 0;
                try (FileInputStream in = new FileInputStream(file)) {
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        checkCancelled();
                        zip.write(buffer, 0, n);
                        copied += n;
                    }
                }
                if (copied != doc.size) throw new IOException("Incomplete sticker");
                zip.closeEntry();
            }
        }
        checkCancelled();
    }

    private void writeArchive() {
        boolean success = false;
        try {
            checkCancelled();
            String name = archiveName();
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver resolver = appContext.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + BuildVars.ORIGRAM_MEDIA_FOLDER);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
                if (uri == null) throw new IOException("No destination");
                try {
                    OutputStream out = resolver.openOutputStream(uri);
                    if (out == null) throw new IOException("No output stream");
                    zip(out);
                    checkCancelled();
                    ContentValues finished = new ContentValues();
                    finished.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    if (resolver.update(uri, finished, null, null) != 1) throw new IOException("Publish failed");
                    success = true;
                } finally {
                    if (!success || cancelled) resolver.delete(uri, null, null);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), BuildVars.ORIGRAM_MEDIA_FOLDER);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No downloads folder");
                File target = new File(dir, name);
                File temp = File.createTempFile(".pack_", ".tmp", dir);
                try {
                    zip(new FileOutputStream(temp));
                    checkCancelled();
                    if (target.exists() || !temp.renameTo(target)) throw new IOException("Publish failed");
                    success = true;
                    if (cancelled) target.delete();
                } finally {
                    temp.delete();
                }
            }
        } catch (Exception e) {
            if (!cancelled) FileLog.e(e);
        }
        final boolean done = success;
        AndroidUtilities.runOnUIThread(() -> finish(done, false));
    }
}
