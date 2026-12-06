package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

import java.io.File;
import java.util.Arrays;

public final class OriGramSystemIconInstaller implements NotificationCenter.NotificationCenterDelegate {
    // Same private build channel as origram-tools/build_upload.py.
    // Access is through the user's existing Telegram account, never bot credentials.
    private static final long BUILD_CHANNEL = 4324232598L;
    private static OriGramSystemIconInstaller active;
    private final BaseFragment fragment;
    private final int account;
    private final LauncherIconController.LauncherIcon icon;
    private final String filename;
    private AlertDialog progress;
    private TLRPC.Document document;
    private String attachName;
    private int requestId;
    private boolean closed;
    private boolean observing;
    private boolean verifying;

    private OriGramSystemIconInstaller(BaseFragment fragment, int account, LauncherIconController.LauncherIcon icon, String filename) {
        this.fragment = fragment;
        this.account = account;
        this.icon = icon;
        this.filename = filename;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_launcher_icon", Context.MODE_PRIVATE);
    }

    public static boolean isSystemMode() {
        return prefs().getBoolean("system_mode", false);
    }

    public static void setSystemMode(boolean enabled) {
        prefs().edit().putBoolean("system_mode", enabled).apply();
    }

    public static String text(int res) {
        String value = LocaleController.getString(res);
        if (value == null || value.startsWith("LOC_ERR:")) {
            return ApplicationLoader.applicationContext.getString(res);
        }
        return value;
    }

    private static String variant(LauncherIconController.LauncherIcon icon) {
        switch (icon) {
            case DEFAULT: return "sky";
            case SHADOW: return "shadow";
            case RETRO: return "retro";
            case ORIGRAM_VINTAGE: return "vintage";
            case VINTAGE: return "paper";
            case KRAFT: return "kraft";
            case TELEGRAM_DEFAULT: return "telegram-default";
            case AQUA: return "telegram-aqua";
            case PREMIUM: return "telegram-premium";
            case TURBO: return "telegram-turbo";
            case NOX: return "telegram-nox";
            default: throw new IllegalArgumentException("Unknown launcher icon");
        }
    }

    private static void message(BaseFragment fragment, int res) {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        fragment.showDialog(new AlertDialog.Builder(activity)
                .setTitle(text(R.string.OriGramSystemIcon))
                .setMessage(text(res))
                .setPositiveButton(text(R.string.OK), null).create());
    }

    public static void request(BaseFragment fragment, int account, LauncherIconController.LauncherIcon icon) {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing() || active != null) return;
        String commit = BuildVars.ORIGRAM_BUILD_COMMIT;
        if (commit == null || !commit.matches("[0-9a-f]{12}")) {
            message(fragment, R.string.OriGramSystemIconUnavailable);
            return;
        }
        String filename = "OriGram-v" + BuildVars.ORIGRAM_VERSION + "-" + commit + "-icon-" + variant(icon) + ".apk";
        fragment.showDialog(new AlertDialog.Builder(activity)
                .setTitle(text(icon.title))
                .setMessage(text(R.string.OriGramSystemIconConfirm))
                .setNegativeButton(text(R.string.Cancel), null)
                .setPositiveButton(text(R.string.OriGramSystemIconDownload), (dialog, which) -> {
                    if (active == null) {
                        active = new OriGramSystemIconInstaller(fragment, account, icon, filename);
                        active.start();
                    }
                }).create());
    }

    private void start() {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) {
            close(false);
            return;
        }
        progress = new AlertDialog(activity, AlertDialog.ALERT_TYPE_LOADING);
        progress.setTitle(text(R.string.OriGramSystemIcon));
        progress.setMessage(text(R.string.OriGramSystemIconSearching));
        progress.setNegativeButton(text(R.string.Cancel), (dialog, which) -> close(true));
        progress.setCanceledOnTouchOutside(false);
        progress.setOnCancelListener(dialog -> close(true));
        // A modal progress dialog owns this request. Dismissing it cancels
        // the search/download, but a completed download is kept in the cache.
        if (fragment.showDialog(progress, dialog -> close(true)) == null) {
            close(false);
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(BUILD_CHANNEL);
            if (chat == null) {
                chat = MessagesStorage.getInstance(account).getChatSync(BUILD_CHANNEL);
            }
            final TLRPC.Chat found = chat;
            AndroidUtilities.runOnUIThread(() -> {
                if (closed) return;
                if (!ChatObject.isChannel(found) || ChatObject.isNotInChat(found)) {
                    fail(R.string.OriGramSystemIconNoChannel);
                    return;
                }
                MessagesController.getInstance(account).putChat(found, true);
                search(MessagesController.getInputPeer(found));
            });
        });
    }

    private void search(TLRPC.InputPeer peer) {
        TLRPC.TL_messages_search req = new TLRPC.TL_messages_search();
        req.peer = peer;
        req.q = filename;
        req.saved_reaction = null;
        req.filter = new TLRPC.TL_inputMessagesFilterDocument();
        req.limit = 30;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    requestId = 0;
                    if (closed) return;
                    if (response instanceof TLRPC.messages_Messages && find((TLRPC.messages_Messages) response)) return;
                    // Some Telegram clients/servers don't index complete filenames.
                    // The recent channel history is a reliable fallback.
                    history(peer);
                }));
    }

    private void history(TLRPC.InputPeer peer) {
        TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
        req.peer = peer;
        req.limit = 100;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    requestId = 0;
                    if (closed) return;
                    if (response instanceof TLRPC.messages_Messages && find((TLRPC.messages_Messages) response)) return;
                    fail(R.string.OriGramSystemIconUnavailable);
                }));
    }

    private boolean find(TLRPC.messages_Messages result) {
        for (TLRPC.Message item : result.messages) {
            TLRPC.Document candidate = MessageObject.getDocument(item);
            if (item.peer_id == null || item.peer_id.channel_id != BUILD_CHANNEL || candidate == null
                    || !filename.equals(FileLoader.getDocumentFileName(candidate))) continue;
            document = candidate;
            attachName = FileLoader.getAttachFileName(document);
            FileLoader loader = FileLoader.getInstance(account);
            File cached = loader.getPathToAttach(document, true);
            if (cached.isFile() && cached.length() == document.size) {
                verify(cached);
                return true;
            }
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.addObserver(this, NotificationCenter.fileLoaded);
            center.addObserver(this, NotificationCenter.fileLoadFailed);
            center.addObserver(this, NotificationCenter.fileLoadProgressChanged);
            observing = true;
            progress.setMessage(text(R.string.OriGramSystemIconDownloading));
            loader.loadFile(document, new MessageObject(account, item, false, false), FileLoader.PRIORITY_HIGH, 1);
            return true;
        }
        return false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (closed || args.length == 0 || !attachName.equals(args[0])) return;
        if (id == NotificationCenter.fileLoaded) {
            File file = args.length > 1 && args[1] instanceof File ? (File) args[1]
                    : FileLoader.getInstance(account).getPathToAttach(document, true);
            verify(file);
        } else if (id == NotificationCenter.fileLoadFailed) {
            fail(R.string.OriGramSystemIconDownloadFailed);
        } else if (id == NotificationCenter.fileLoadProgressChanged && args.length >= 3) {
            long loaded = ((Number) args[1]).longValue();
            long total = ((Number) args[2]).longValue();
            if (total > 0) progress.setProgress((int) Math.min(100, loaded * 100.0 / total));
        }
    }

    private void verify(File file) {
        if (closed || verifying) return;
        verifying = true;
        removeObservers();
        progress.setMessage(text(R.string.OriGramSystemIconChecking));
        Utilities.globalQueue.postRunnable(() -> {
            boolean valid = false;
            try {
                Context ctx = ApplicationLoader.applicationContext;
                PackageManager pm = ctx.getPackageManager();
                int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
                PackageInfo installed = pm.getPackageInfo(ctx.getPackageName(), flags);
                PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
                int expectedIcon = pm.getActivityInfo(icon.getComponentName(ctx), PackageManager.MATCH_DISABLED_COMPONENTS).icon;
                if (archive != null && archive.applicationInfo != null
                        && file.isFile() && file.length() == document.size
                        && installed.packageName.equals(archive.packageName)
                        && version(installed) == version(archive)
                        && expectedIcon != 0 && archive.applicationInfo.icon == expectedIcon) {
                    Signature[] a = signers(installed), b = signers(archive);
                    valid = a != null && a.length > 0 && b != null && Arrays.equals(a, b);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            final boolean verified = valid;
            AndroidUtilities.runOnUIThread(() -> {
                if (closed) return;
                if (!verified) {
                    fail(R.string.OriGramSystemIconInvalid);
                    return;
                }
                Activity activity = fragment.getParentActivity();
                close(false);
                if (activity != null && !activity.isFinishing()) {
                    try {
                        AndroidUtilities.openForView(file, filename, "application/vnd.android.package-archive", activity, null, false);
                    } catch (Exception e) {
                        FileLog.e(e);
                        message(fragment, R.string.OriGramSystemIconDownloadFailed);
                    }
                }
            });
        });
    }

    private static long version(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static Signature[] signers(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28
                ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners())
                : info.signatures;
    }

    private void removeObservers() {
        if (!observing) return;
        observing = false;
        NotificationCenter center = NotificationCenter.getInstance(account);
        center.removeObserver(this, NotificationCenter.fileLoaded);
        center.removeObserver(this, NotificationCenter.fileLoadFailed);
        center.removeObserver(this, NotificationCenter.fileLoadProgressChanged);
    }

    private void fail(int res) {
        close(false);
        message(fragment, res);
    }

    private void close(boolean cancel) {
        if (closed) return;
        closed = true;
        if (active == this) active = null;
        removeObservers();
        if (requestId != 0) ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
        if (cancel && document != null && !verifying) FileLoader.getInstance(account).cancelLoadFile(document);
        if (progress != null && progress.isShowing()) progress.dismiss();
    }
}
