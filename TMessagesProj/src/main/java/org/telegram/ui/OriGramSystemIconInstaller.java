package org.telegram.ui;

import org.telegram.tlgen.*;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import static org.telegram.messenger.OriGramSettingsStrings.ogText;
import static org.telegram.messenger.OriGramSettingsStrings.formatFileSize;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.OriGramUpdateDownloadService;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import static org.telegram.messenger.AndroidUtilities.dp;

import java.io.File;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OriGramSystemIconInstaller implements NotificationCenter.NotificationCenterDelegate {
    // Same private build channel as origram-tools/build_upload.py.
    // Access is through the user's existing Telegram account, never bot credentials.
    private static final long BUILD_CHANNEL = 4324232598L;
    private static OriGramSystemIconInstaller active;
    public static final int INSTALL_UPDATE_REQUEST = 0x4f47;
    private static final String PENDING_INSTALL_KEY = "pending_update_cache_key";
    private static final String PENDING_INSTALL_ACCOUNT = "pending_update_cache_account";
    private static boolean cacheCleanupStarted;

    /** Only at the first UI launch, never on a service restart or while downloading. */
    public static void cleanupUpdateCacheOnLaunch() {
        if (cacheCleanupStarted) return;
        cacheCleanupStarted = true;
        File[] old = FileLoader.getOriGramUpdateRoot().listFiles();
        prefs().edit().remove(PENDING_INSTALL_KEY).remove(PENDING_INSTALL_ACCOUNT).apply();
        Utilities.globalQueue.postRunnable(() -> {
            if (old != null) for (File dir : old) FileLoader.deleteOriGramUpdateDirectory(dir);
            cleanupLegacyUpdateCache();
        });
    }

    public static void onUpdateInstallerResult() {
        String key = prefs().getString(PENDING_INSTALL_KEY, "");
        int account = prefs().getInt(PENDING_INSTALL_ACCOUNT, UserConfig.selectedAccount);
        SharedPreferences.Editor editor = prefs().edit().remove(PENDING_INSTALL_KEY).remove(PENDING_INSTALL_ACCOUNT);
        // Returning to the same process means the self-update did not replace
        // it. Keep the exact verified APK and its ready sheet for another try.
        OriGramSystemIconInstaller operation = active;
        if (!key.isEmpty() && operation != null && !operation.closed
                && operation.update && !operation.iconChange && operation.handedToInstaller
                && operation.account == account && key.equals(operation.attachName)
                && operation.readyUpdateFile != null && operation.readyUpdateFile.isFile()) {
            operation.handedToInstaller = false;
            if (operation.updateCommit.equals(prefs().getString("pending_global_icon_commit", ""))) {
                editor.remove("pending_global_icon_commit");
            }
            editor.apply();
            operation.showReadyUpdate();
            notifyUpdateListeners();
            return;
        }
        editor.apply();
        if (!key.isEmpty() && UserConfig.isValidAccount(account)) {
            FileLoader.getInstance(account).discardOriGramUpdate(key);
        } else if (key.matches("ogupd_[0-9a-f-]{36}")) {
            Utilities.globalQueue.postRunnable(() -> FileLoader.deleteOriGramUpdateDirectory(
                    new File(FileLoader.getOriGramUpdateRoot(), key)));
        }
    }

    /** Legacy releases used Telegram's numbered cache entries. Only remove
     * verified older OriGram archives from cache, not files in Downloads. */
    private static void cleanupLegacyUpdateCache() {
        if (prefs().getBoolean("legacy_update_cache_cleaned_v1", false)) return;
        try {
            Context ctx = ApplicationLoader.applicationContext;
            PackageManager pm = ctx.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            Signature[] installed = signers(pm.getPackageInfo(ctx.getPackageName(), flags));
            if (installed == null || installed.length == 0) return;
            java.util.HashSet<File> roots = new java.util.HashSet<>();
            roots.add(ctx.getCacheDir());
            File[] external = ctx.getExternalCacheDirs();
            if (external != null) for (File dir : external) if (dir != null) roots.add(dir);
            File current = FileLoader.checkDirectory(FileLoader.MEDIA_DIR_CACHE);
            if (current != null) roots.add(current);
            long currentTime = installedBuildTime();
            for (File root : roots) {
                File[] files = root.listFiles((dir, name) -> name.matches("[0-9]+_-?[0-9]+\\.apk"));
                if (files == null) continue;
                for (File file : files) {
                    try {
                        PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags | PackageManager.GET_META_DATA);
                        if (archive == null || archive.applicationInfo == null || !ctx.getPackageName().equals(archive.packageName)
                                || !Arrays.equals(installed, signers(archive))) continue;
                        Bundle meta = archive.applicationInfo.metaData;
                        String ver = meta == null ? null : meta.getString("org.origram.BUILD_VERSION");
                        String commit = meta == null ? null : meta.getString("org.origram.BUILD_COMMIT");
                        String time = meta == null ? null : meta.getString("org.origram.BUILD_TIME");
                        if (ver == null || commit == null || time == null || !ver.startsWith("v") || !time.startsWith("t")) continue;
                        int relation = compareVersions(ver.substring(1), BuildVars.ORIGRAM_VERSION);
                        if (relation < 0 || ("c" + BuildVars.ORIGRAM_BUILD_COMMIT).equals(commit)
                                || (relation == 0 && currentTime > 0 && Long.parseLong(time.substring(1)) <= currentTime)) {
                            file.delete();
                        }
                    } catch (Exception ignored) {
                        // An unidentified or incomplete legacy file is not ours to delete.
                    }
                }
            }
            prefs().edit().putBoolean("legacy_update_cache_cleaned_v1", true).apply();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
    // APK/version state belongs to the installation, not to the selected Telegram account.
    // Keep the offer's transport account with its peer and message reference.
    private static UpdateOffer availableOffer;
    private static int catalogAccount = -1;
    private static long catalogUserId;

    private static boolean isSameAccount(int account, long userId) {
        return UserConfig.isValidAccount(account) && UserConfig.getInstance(account).getClientUserId() == userId;
    }

    private static UpdateOffer getOffer() {
        return availableOffer != null && isSameAccount(availableOffer.account, availableOffer.userId) ? availableOffer : null;
    }

    private boolean backgroundCheck;
    private boolean downloadOnOffer;
    private boolean automaticCheck;
    private boolean checkingCatalog;
    public static final int UPDATE_UNKNOWN = 0, UPDATE_CHECKING = 1, UPDATE_CURRENT = 2,
            UPDATE_AVAILABLE = 3, UPDATE_ERROR = 4;
    public static final long UPDATE_POLL_MS = 10 * 60 * 1000L;
    private static final long UPDATE_CACHE_MS = UPDATE_POLL_MS;
    private static final long ERROR_RETRY_MS = 60 * 1000L;
    private static long eventGeneration;
    private static int lastCheckResult = UPDATE_UNKNOWN;
    private static long lastCheckTime;
    private static final java.util.HashSet<Runnable> updateListeners = new java.util.HashSet<>();

    // All catalog state and observers are owned by the UI thread.
    public static void addUpdateListener(Runnable listener) {
        updateListeners.add(listener);
    }

    public static void removeUpdateListener(Runnable listener) {
        updateListeners.remove(listener);
    }

    private static void notifyUpdateListeners() {
        for (Runnable listener : new java.util.ArrayList<>(updateListeners)) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                FileLog.e(e);
            }
        }
    }

    public static int getUpdateState(int account) {
        if (active != null && !active.iconChange && active.checkingCatalog) return UPDATE_CHECKING;
        if (getOffer() != null) return UPDATE_AVAILABLE;
        return lastCheckResult == UPDATE_AVAILABLE ? UPDATE_UNKNOWN : lastCheckResult;
    }

    public static String getAvailableVersion(int account) {
        UpdateOffer offer = getOffer();
        return offer == null ? null : offer.version;
    }

    /** Update discovery is always enabled, including installations with an old disabled preference. */
    public static boolean isAutoUpdateEnabled() {
        return true;
    }

    /** Retained for source compatibility; discovery is no longer a user preference. */
    @Deprecated
    public static void setAutoUpdateEnabled(boolean enabled, BaseFragment fragment, int account) {
        if (enabled) refreshUpdateStatus(fragment, account, false);
    }

    public static void refreshUpdateStatus(BaseFragment fragment, int account, boolean force) {
        if (fragment == null || fragment.getParentActivity() == null) return;
        if (active != null) {
            if (force && isUpdateReady(account)) {
                // Checking the catalog must not discard an already verified APK.
                active.fragment = fragment;
                active.reopenDownload();
                return;
            } else if (force && active.readyUpdateFile != null && (active.updateSheet == null || !active.updateSheet.isShowing())) {
                active.close(false);
            } else if (active.backgroundCheck) {
                // The in-flight check is already shared by every account.
                return;
            } else {
                if (force && !active.backgroundCheck) {
                    android.widget.Toast.makeText(fragment.getParentActivity(),
                        ogText("busy_sheet"),
                        android.widget.Toast.LENGTH_SHORT).show();
                }
                return;
            }
        }
        long cacheTime = lastCheckResult == UPDATE_ERROR ? ERROR_RETRY_MS : UPDATE_CACHE_MS;
        boolean staleSource = catalogAccount >= 0 && !isSameAccount(catalogAccount, catalogUserId);
        if (!force && !staleSource && lastCheckTime != 0 && SystemClock.elapsedRealtime() - lastCheckTime < cacheTime) return;
        if (LauncherIconController.getSystemIcon() == null) {
            lastCheckResult = UPDATE_ERROR;
            lastCheckTime = SystemClock.elapsedRealtime();
            notifyUpdateListeners();
            return;
        }
        pollUpdate(fragment, account, null, !force);
    }

    private void completeCatalog(int result) {
        checkingCatalog = false;
        lastCheckResult = result;
        lastCheckTime = SystemClock.elapsedRealtime();
    }
    private Runnable onCheckDone;
    private OriGramUpdateSheet updateSheet;

    private static final class UpdateOffer {
        final String version, commit;
        final long time;
        final String[] icons;
        final TLRPC.Message message;
        final TLGen_InputPeer peer;
        final int account;
        final long userId;

        UpdateOffer(String version, String commit, long time, String[] icons, TLRPC.Message message, TLGen_InputPeer peer, int account) {
            this.account = account;
            this.userId = UserConfig.getInstance(account).getClientUserId();
            this.version = version;
            this.commit = commit;
            this.time = time;
            this.icons = icons;
            this.message = message;
            this.peer = peer;
        }
    }

    // Normal Telegram new-message path; no separate connection or history request.
    public static void onNewMessages(int account, long dialogId, java.util.ArrayList<MessageObject> messages) {
        if (dialogId != -BUILD_CHANNEL || !UserConfig.isValidAccount(account)) return;
        TLGen_Chat chat = MessagesController.getInstance(account).getChat(BUILD_CHANNEL);
        if (chat == null || !ChatObject.isChannel(chat) || ChatObject.isNotInChat(chat)) return;
        TLGen_InputPeer peer = MessagesController.getInputPeer(chat);
        if (peer == null) return;
        UpdateOffer best = getOffer();
        UpdateOffer before = best;
        long currentTime = installedBuildTime();
        for (MessageObject object : messages) {
            TLRPC.Message item = object.messageOwner;
            if (item == null || item.id <= 0 || item.peer_id == null || item.peer_id.channel_id != BUILD_CHANNEL
                    || item.message == null) continue;
            TLRPC.Document doc = MessageObject.getDocument(item);
            if (doc == null) continue;
            String name = FileLoader.getDocumentFileName(doc);
            if (name == null) continue;
            Matcher base = BASE_NAME.matcher(name);
            Matcher catalog = CATALOG.matcher(item.message);
            if (!base.matches() || !catalog.find()) continue;
            try {
                String ver = base.group(1), commit = base.group(2);
                long time = Long.parseLong(catalog.group(1));
                int relation = compareVersions(ver, BuildVars.ORIGRAM_VERSION);
                if (relation < 0 || commit.equals(BuildVars.ORIGRAM_BUILD_COMMIT)
                        || (relation == 0 && (currentTime == 0 || time <= currentTime))) continue;
                UpdateOffer offer = new UpdateOffer(ver, commit, time, catalog.group(2).split(","), item, peer, account);
                if (isNewer(offer, best)) best = offer;
            } catch (RuntimeException ignored) {
                // Ignore malformed catalog entries, just like history lookup.
            }
        }
        if (best == before) return;
        availableOffer = best;
        eventGeneration++;
        lastCheckResult = UPDATE_AVAILABLE;
        // A live event is not a full scan; keep the periodic fallback deadline.
        notifyUpdateListeners();
        if (active != null && !active.iconChange && active.readyUpdateFile != null
                && active.updateSheet != null && active.updateSheet.isShowing()) {
            active.showReadyUpdate();
        }
    }

    private static boolean isNewer(UpdateOffer candidate, UpdateOffer previous) {
        if (candidate == null) return false;
        if (previous == null) return true;
        int relation = compareVersions(candidate.version, previous.version);
        return relation > 0 || (relation == 0 && candidate.time > previous.time);
    }

    public static String getDownloadingVersion(int account) {
        return isDownloading(account) ? active.updateVersion : null;
    }

    public static boolean hasVisibleUpdate(int account) {
        UpdateOffer offer = getOffer();
        return offer != null && !offer.commit.equals(prefs().getString("hidden_update_commit", ""));
    }

    // Shared badge for navigation buttons that are not GlassTabViews.
    private static final java.util.WeakHashMap<android.view.View, java.lang.ref.WeakReference<NavigationBadge>> navigationBadges = new java.util.WeakHashMap<>();
    private static final android.view.View.OnLayoutChangeListener badgeLayout = (v, l, t, right, bottom, ol, ot, oright, obottom) -> {
        java.lang.ref.WeakReference<NavigationBadge> reference = navigationBadges.get(v);
        NavigationBadge badge = reference == null ? null : reference.get();
        if (badge != null) badge.place(v);
    };

    private static final class NavigationBadge extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int color;

        void place(android.view.View view) {
            int size = dp(15);
            int right = view.getWidth() - dp(2);
            int top = dp(2);
            setBounds(right - size, top, right, top + size);
        }

        @Override public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect bounds = getBounds();
            if (bounds.isEmpty()) return;
            paint.setColor(color);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), bounds.width() / 2f, paint);
            paint.setColor(android.graphics.Color.WHITE);
            paint.setTypeface(AndroidUtilities.bold());
            paint.setTextSize(dp(11));
            paint.setTextAlign(android.graphics.Paint.Align.CENTER);
            canvas.drawText("!", bounds.exactCenterX(),
                    bounds.exactCenterY() - (paint.ascent() + paint.descent()) / 2f, paint);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(android.graphics.ColorFilter filter) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    /** Do not replace the target's icon, ripple, background or click listener. */
    public static void setNavigationBadge(android.view.View target, boolean visible, Theme.ResourcesProvider provider) {
        if (target == null) return;
        java.lang.ref.WeakReference<NavigationBadge> reference = navigationBadges.get(target);
        NavigationBadge badge = reference == null ? null : reference.get();
        if (!visible) {
            if (badge != null) {
                target.getOverlay().remove(badge);
                target.removeOnLayoutChangeListener(badgeLayout);
                navigationBadges.remove(target);
            }
            return;
        }
        if (badge == null) {
            badge = new NavigationBadge();
            navigationBadges.put(target, new java.lang.ref.WeakReference<>(badge));
            target.getOverlay().add(badge);
            target.addOnLayoutChangeListener(badgeLayout);
        }
        badge.color = Theme.getColor(Theme.key_telegram_color, provider);
        badge.place(target);
        badge.invalidateSelf();
    }

    public static boolean hasUnseenUpdate(int account) {
        // A verified, ready APK is a separate event from discovering its version.
        // A ready APK deserves its own badge, independently of discovery.
        if (isUpdateReady(account) && !active.readyUpdateAcknowledged) return true;
        UpdateOffer offer = getOffer();
        return hasVisibleUpdate(account) && offer != null && !offer.commit.equals(prefs().getString("seen_update_commit", ""));
    }

    public static void acknowledgeUpdate(int account) {
        UpdateOffer offer = getOffer();
        if (offer != null && !offer.commit.equals(prefs().getString("seen_update_commit", ""))) {
            prefs().edit().putString("seen_update_commit", offer.commit).apply();
            notifyUpdateListeners();
        }
    }

    public static boolean isDownloading(int account) {
        return active != null && active.update && !active.iconChange && active.filename != null && !active.closed;
    }

    public static boolean isUpdateReady(int account) {
        return isDownloading(account) && active.readyUpdateFile != null;
    }

    public static int getDownloadPercent(int account) {
        return isDownloading(account) ? active.downloadPercent : 0;
    }

    public static void pollUpdate(BaseFragment fragment, int account, Runnable done) {
        pollUpdate(fragment, account, done, true);
    }

    private static void pollUpdate(BaseFragment fragment, int account, Runnable done, boolean automatic) {
        if (active != null || fragment == null || fragment.isPaused() || fragment.getParentActivity() == null) return;
        LauncherIconController.LauncherIcon installed = LauncherIconController.getSystemIcon();
        if (installed == null) return;
        active = new OriGramSystemIconInstaller(fragment, account, installed, null);
        active.backgroundCheck = true;
        active.automaticCheck = automatic;
        active.onCheckDone = done;
        active.start();
    }

    /** Reopen the existing transfer or verified APK; never start a second download from a notification. */
    public static boolean openDownloadFromNotification(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null || fragment.isPaused()
                || !isDownloading(UserConfig.selectedAccount)) return false;
        OriGramSystemIconInstaller operation = active;
        operation.fragment = fragment;
        operation.reopenDownload();
        return operation.updateSheet != null && operation.updateSheet.isShowing();
    }

    public static void openAvailableUpdate(BaseFragment fragment, int account, Runnable done) {
        if (active != null && active.backgroundCheck) active.close(true);
        if (fragment == null || fragment.getParentActivity() == null) return;
        if (isDownloading(account)) {
            active.fragment = fragment;
            active.reopenDownload();
            return;
        }
        if (active != null) return;
        UpdateOffer offer = getOffer();
        LauncherIconController.LauncherIcon installed = LauncherIconController.getSelectedIcon();
        if (offer == null || installed == null) {
            checkUpdate(fragment, account, true);
            return;
        }
        active = new OriGramSystemIconInstaller(fragment, offer.account, installed, null);
        active.onCheckDone = done;
        active.downloadOnOffer = true;
        active.showOffer(offer);
    }
    private BaseFragment fragment;
    private UpdateOffer displayedOffer;
    private boolean iconFallback;
    private boolean iconChange, iconStarted;
    private java.util.function.Consumer<IconOffer> iconPreviewCallback;
    private int downloadPercent;
    private File readyUpdateFile;
    private boolean readyUpdateAcknowledged;
    private String downloadMessage, downloadAmount = "—", downloadSpeedText = "—", downloadRemaining = "—";
    private int account;
    private final LauncherIconController.LauncherIcon icon;
    private String filename;
    private final boolean update;
    private String updateCommit;
    private long updateTime;
    private String updateVersion;
    private LauncherIconController.LauncherIcon downloadIcon;
    private AlertDialog progress;
    private TLRPC.Document document;
    private String attachName;
    private boolean handedToInstaller;
    private int requestId;
    private boolean closed;
    private boolean observing;
    private boolean verifying;

    private long downloadedBytes = -1;
    private long totalBytes;
    private long sampleBytes;
    private long sampleTime;
    private long lastAdvanceTime;
    private double downloadSpeed;
    private boolean speedMeasured;
    private final Runnable speedTick = new Runnable() {
        @Override
        public void run() {
            if (closed || verifying || !observing || (progress == null && updateSheet == null && !iconChange)) return;
            if (SystemClock.elapsedRealtime() - lastAdvanceTime >= 120000) {
                fail(R.string.OriGramSystemIconDownloadFailed);
                return;
            }
            updateDownloadStats();
            AndroidUtilities.runOnUIThread(this, 1000);
        }
    };
    private final Runnable catalogTimeout = this::onCatalogTimeout;

    private void onCatalogTimeout() {
        if (closed) return;
        if (checkingCatalog) fail(R.string.OriGramUpdateCheckFailed);
        else if (document == null && filename != null) {
            fail(R.string.OriGramSystemIconUnavailable);
        }
    }

    private OriGramSystemIconInstaller(BaseFragment fragment, int account, LauncherIconController.LauncherIcon icon, String filename) {
        this.fragment = fragment;
        this.account = account;
        this.icon = icon;
        this.filename = filename;
        this.update = filename == null;
        this.downloadIcon = icon;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_launcher_icon", Context.MODE_PRIVATE);
    }

    public static boolean isSystemMode() {
        return true;
    }

    public static void setSystemMode(boolean enabled) {
        prefs().edit().putBoolean("system_mode", true).apply();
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
        message(fragment, R.string.OriGramSystemIcon, res);
    }

    private static void message(BaseFragment fragment, int title, int res) {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        // A download can finish while the user is on a different settings screen.
        // Show the notice on the current visible fragment of the same Activity.
        BaseFragment current = LaunchActivity.getSafeLastFragment();
        BaseFragment host = current != null && current.getParentActivity() == activity
                ? current : fragment;
        Theme.ResourcesProvider resources = host.getResourceProvider();
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(16));

        ImageView icon = OriGramUpdateSheet.createSheetIcon(activity, resources, R.drawable.msg_download);
        content.addView(icon, LayoutHelper.createLinear(60, 60, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 12));

        TextView heading = new TextView(activity);
        heading.setText(text(title));
        heading.setTextSize(21);
        heading.setTypeface(AndroidUtilities.bold());
        heading.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
        heading.setGravity(Gravity.CENTER);
        content.addView(heading, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 8));

        TextView description = new TextView(activity);
        description.setText(res == R.string.OriGramUpdateNotAvailable
                ? String.format(text(res), BuildVars.ORIGRAM_VERSION) : text(res));
        description.setTextSize(16);
        description.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resources));
        description.setGravity(Gravity.CENTER);
        content.addView(description, LayoutHelper.createLinear(-1, -2, 0, 0, 0, 16));

        TextView ok = OriGramUpdateSheet.createActionButton(activity, resources, text(R.string.OK), true);
        content.addView(ok, LayoutHelper.createLinear(-1, 48));

        final long[] actionsUnlockAt = {Long.MAX_VALUE};
        // Match the working call-permission prompt: a focusable dialog with
        // direct predictive Back dismissal, independent of the touch guard.
        BottomSheet sheet = new BottomSheet(activity, true, resources) {
            @Override
            public boolean wantsOriGramInteractiveBackground() { return false; }

            @Override
            public void onBackPressed() { dismiss(); }

            private boolean guardActive() {
                return SystemClock.uptimeMillis() < actionsUnlockAt[0];
            }

            @Override
            protected boolean canDismissWithSwipe() {
                return !guardActive() && super.canDismissWithSwipe();
            }

            @Override
            protected boolean canDismissWithTouchOutside() {
                return !guardActive() && super.canDismissWithTouchOutside();
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if (event.getDownTime() < actionsUnlockAt[0]) return true;
                return super.dispatchTouchEvent(event);
            }
        };
        sheet.setCustomView(content);
        sheet.setApplyTopPadding(false);
        sheet.setApplyBottomPadding(true);
        sheet.setOriGramDragHandle(true);
        sheet.setOriGramPredictiveBackRequested(true);
        sheet.setOriGramModalHostRequested(false);
        sheet.setOriGramActivityBackOwner(activity);
        ok.setOnTouchListener((v, event) -> event.getDownTime() < actionsUnlockAt[0]);
        ok.setOnClickListener(v -> {
            if (SystemClock.uptimeMillis() >= actionsUnlockAt[0]) sheet.dismiss();
        });
        actionsUnlockAt[0] = SystemClock.uptimeMillis() + 1500L;
        if (host.showDialog(sheet) != null) {
            actionsUnlockAt[0] = SystemClock.uptimeMillis() + 1500L;
        }
    }

    public static boolean isIconDownloading(LauncherIconController.LauncherIcon icon) {
        return active != null && active.iconChange && active.iconStarted && !active.closed && active.downloadIcon == icon;
    }

    public static boolean isIconReady(LauncherIconController.LauncherIcon icon) {
        return isIconDownloading(icon) && active.readyUpdateFile != null;
    }

    public static int getIconProgress(LauncherIconController.LauncherIcon icon) {
        return isIconDownloading(icon) ? active.downloadPercent : 0;
    }

    public static void cancelIcon(LauncherIconController.LauncherIcon icon) {
        if (isIconDownloading(icon) && !isIconReady(icon)) active.close(true);
    }

    public static void request(BaseFragment fragment, int account, LauncherIconController.LauncherIcon icon) {
        if (isIconReady(icon)) {
            active.fragment = fragment;
            active.installReadyUpdate();
        }
    }

    /** A catalog result is not a download. Retain the exact source document
     * only in the contextual menu, and acquire the global operation on confirmation. */
    public static final class IconOffer {
        private final OriGramSystemIconInstaller operation;
        private final TLRPC.Message message;
        private final TLRPC.Document document;
        private final long sourceUserId;

        private IconOffer(OriGramSystemIconInstaller operation, TLRPC.Message message, TLRPC.Document document) {
            this.operation = operation;
            this.message = message;
            this.document = document;
            sourceUserId = UserConfig.getInstance(operation.account).getClientUserId();
        }

        public long getSize() {
            return document.size;
        }

        public void download() {
            Activity activity = operation.fragment.getParentActivity();
            if (operation.closed || operation.iconStarted || activity == null || activity.isFinishing()
                    || operation.fragment.isPaused()
                    || LauncherIconController.getSystemIcon() == operation.icon) return;
            if (!isSameAccount(operation.account, sourceUserId)) {
                OriGramSystemIconInstaller.message(operation.fragment, R.string.OriGramSystemIconUnavailable);
                return;
            }
            if (active != null && active.backgroundCheck) active.close(true);
            if (active != null && active.iconChange && !active.iconStarted) active.close(false);
            if (active != null) {
                android.widget.Toast.makeText(activity, ogText("busy"), android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            active = operation;
            operation.iconStarted = true;
            notifyUpdateListeners();
            operation.load(message, document);
        }
    }

    public static Runnable previewIcon(BaseFragment fragment, int account, LauncherIconController.LauncherIcon icon,
                                       java.util.function.Consumer<IconOffer> callback) {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing() || icon.key.startsWith("Telegram")
                || LauncherIconController.getSystemIcon() == icon) return () -> {};
        if (active != null && active.backgroundCheck) active.close(true);
        if (active != null && active.iconChange && (!active.iconStarted || active.readyUpdateFile != null)) {
            active.close(false);
        }
        if (active != null) {
            android.widget.Toast.makeText(activity, ogText("busy"), android.widget.Toast.LENGTH_SHORT).show();
            return () -> {};
        }
        OriGramSystemIconInstaller operation = new OriGramSystemIconInstaller(fragment, account, icon, null);
        active = operation;
        operation.iconChange = true;
        operation.iconPreviewCallback = callback;
        operation.start();
        return () -> {
            if (active == operation && !operation.iconStarted) operation.close(false);
        };
    }

    private void iconOffer(TLRPC.Message item, TLRPC.Document candidate) {
        if (closed) return;
        if (candidate == null || candidate.size <= 0) {
            fail(R.string.OriGramSystemIconUnavailable);
            return;
        }
        AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
        checkingCatalog = false;
        java.util.function.Consumer<IconOffer> callback = iconPreviewCallback;
        iconPreviewCallback = null;
        if (active == this) active = null;
        if (callback != null) callback.accept(new IconOffer(this, item, candidate));
    }

    private static String apkName(String version, String commit, LauncherIconController.LauncherIcon icon) {
        return "OriGram-v" + version + "-" + commit
                + (icon == LauncherIconController.LauncherIcon.DEFAULT ? "" : "-icon-" + variant(icon)) + ".apk";
    }

    private static final Pattern BASE_NAME = Pattern.compile("^OriGram-v([0-9]+\\.[0-9]+\\.[0-9]+)-([0-9a-f]{12})\\.apk$");
    private static final Pattern CATALOG = Pattern.compile("(?m)^OriGramUpdateV1 ([0-9]{1,12}) ([a-z0-9,-]+)$");

    public static void checkUpdate(BaseFragment fragment, int account) {
        checkUpdate(fragment, account, false);
    }

    private static void checkUpdate(BaseFragment fragment, int account, boolean downloadOnOffer) {
        if (active != null && active.backgroundCheck) active.close(true);
        if (fragment == null || fragment.getParentActivity() == null || active != null) return;
        LauncherIconController.LauncherIcon installedIcon = LauncherIconController.getSelectedIcon();
        if (installedIcon == null) {
            message(fragment, R.string.OriGramSystemIconInvalid);
            return;
        }
        active = new OriGramSystemIconInstaller(fragment, account, installedIcon, null);
        active.downloadOnOffer = downloadOnOffer;
        active.start();
    }

    private static long installedBuildTime() {
        try {
            Context ctx = ApplicationLoader.applicationContext;
            Bundle data = ctx.getPackageManager().getApplicationInfo(ctx.getPackageName(), PackageManager.GET_META_DATA).metaData;
            String value = data == null ? null : data.getString("org.origram.BUILD_TIME");
            return value == null ? 0 : Long.parseLong(value.substring(1));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int compareVersions(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        if (x.length != 3 || y.length != 3) throw new IllegalArgumentException("Invalid version");
        for (int i = 0; i < 3; i++) {
            int c = Long.compare(Long.parseLong(x[i]), Long.parseLong(y[i]));
            if (c != 0) return c;
        }
        return 0;
    }

    private void checkCatalog(TLGen_InputPeer peer) {
        final long requestEventGeneration = eventGeneration;
        TLMethod_messages_getHistory req = new TLMethod_messages_getHistory();
        req.peer = peer;
        req.limit = 30;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    requestId = 0;
                    if (closed) return;
                    AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
                    if (!backgroundCheck && !iconChange && fragment.isPaused()) {
                        close(false);
                        return;
                    }
                    if (!(response instanceof TLGen_messages_Messages)) {
                        fail(R.string.OriGramUpdateCheckFailed);
                        return;
                    }
                    if (!iconChange) {
                        catalogAccount = account;
                        catalogUserId = UserConfig.getInstance(account).getClientUserId();
                    }
                    long currentTime = installedBuildTime();
                    TLRPC.Message newest = null;
                    String[] available = null;
                    for (TLRPC.Message item : ((TLGen_messages_Messages) response).messages) {
                        if (item.peer_id == null || item.peer_id.channel_id != BUILD_CHANNEL) continue;
                        TLRPC.Document doc = MessageObject.getDocument(item);
                        if (doc == null || item.message == null) continue;
                        String name = FileLoader.getDocumentFileName(doc);
                        if (name == null) continue;
                        Matcher base = BASE_NAME.matcher(name);
                        Matcher catalog = CATALOG.matcher(item.message);
                        if (!base.matches() || !catalog.find()) continue;
                        try {
                            String ver = base.group(1), commit = base.group(2);
                            long time = Long.parseLong(catalog.group(1));
                            int relation = compareVersions(ver, BuildVars.ORIGRAM_VERSION);
                            boolean sameCommit = commit.equals(BuildVars.ORIGRAM_BUILD_COMMIT);
                            if (relation < 0 || (!iconChange && sameCommit)
                                    || (!sameCommit && relation == 0 && (currentTime == 0 || time <= currentTime))) continue;
                            if (iconChange && !Arrays.asList(catalog.group(2).split(",")).contains(variant(icon))) continue;
                            if (newest != null && (compareVersions(ver, updateVersion) < 0
                                    || (ver.equals(updateVersion) && time <= updateTime))) continue;
                            newest = item;
                            updateVersion = ver;
                            updateCommit = commit;
                            updateTime = time;
                            available = catalog.group(2).split(",");
                        } catch (RuntimeException ignored) {
                            // Ignore malformed catalog entries.
                        }
                    }
                    // A live release may arrive before this history response.
                    if (!iconChange && requestEventGeneration != eventGeneration) {
                        UpdateOffer live = getOffer();
                        if (live != null && (newest == null
                                || compareVersions(live.version, updateVersion) > 0
                                || (live.version.equals(updateVersion) && live.time > updateTime))) {
                            completeCatalog(UPDATE_AVAILABLE);
                            notifyUpdateListeners();
                            if (backgroundCheck) close(false);
                            else {
                                account = live.account;
                                showOffer(live);
                            }
                            return;
                        }
                    }
                    if (newest == null) {
                        if (iconChange) {
                            checkingCatalog = false;
                            fail(R.string.OriGramSystemIconUnavailable);
                            return;
                        }
                        availableOffer = null;
                        completeCatalog(UPDATE_CURRENT);
                        fail(R.string.OriGramUpdateNotAvailable);
                        return;
                    }
                    UpdateOffer offer = new UpdateOffer(updateVersion, updateCommit, updateTime, available, newest, peer, account);
                    if (iconChange) {
                        checkingCatalog = false;
                        displayedOffer = offer;
                        downloadIcon = icon;
                        filename = apkName(updateVersion, updateCommit, downloadIcon);
                        if (icon == LauncherIconController.LauncherIcon.DEFAULT) {
                            iconOffer(newest, MessageObject.getDocument(newest));
                        } else {
                            AndroidUtilities.runOnUIThread(catalogTimeout, 20000);
                            search(peer);
                        }
                        return;
                    }
                    availableOffer = offer;
                    completeCatalog(UPDATE_AVAILABLE);
                    notifyUpdateListeners();
                    if (backgroundCheck) {
                        close(false);
                    } else {
                        showOffer(offer);
                    }
                }));
    }

    private void showOffer(UpdateOffer offer) {
        displayedOffer = offer;
        updateVersion = offer.version;
        updateCommit = offer.commit;
        updateTime = offer.time;
        LauncherIconController.LauncherIcon selected = LauncherIconController.getSelectedIcon();
        java.util.List<String> variants = offer.icons == null ? java.util.Collections.emptyList() : Arrays.asList(offer.icons);
        // Never install a different global icon as a side effect of updating.
        if (selected != LauncherIconController.LauncherIcon.DEFAULT && !variants.contains(variant(selected))) {
            fail(R.string.OriGramSystemIconUnavailable);
            return;
        }
        downloadIcon = selected;
        iconFallback = false;
        acknowledgeUpdate(account);
        showUpdateSheet(false);
    }

    private void reopenDownload() {
        if (updateSheet == null || !updateSheet.isShowing()) {
            showUpdateSheet(true);
        }
        // Only opening the actual ready panel acknowledges completion, not
        // entering the profile/settings or viewing an in-progress download.
        if (readyUpdateFile != null && !readyUpdateAcknowledged
                && updateSheet != null && updateSheet.isShowing()) {
            readyUpdateAcknowledged = true;
            notifyUpdateListeners();
        }
    }

    private void showUpdateSheet(boolean downloading) {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) {
            if (!downloading) close(false);
            return;
        }
        UpdateOffer offer = displayedOffer;
        if (offer == null) return;
        OriGramUpdateSheet panel = new OriGramUpdateSheet(activity, fragment.getResourceProvider(),
                offer.version, iconFallback);
        updateSheet = panel;
        panel.setActions(() -> startOfferDownload(panel, offer), () -> {});
        final boolean startImmediately = !downloading && downloadOnOffer;
        if (startImmediately) {
            // The user already pressed Update in the version panel. The next
            // sheet is the download itself, never a second confirmation.
            panel.showDownloading(text(R.string.OriGramSystemIconSearching), () -> close(true));
        } else if (downloading) {
            if (readyUpdateFile != null) {
                showReadyUpdate();
            } else {
                panel.showDownloading(downloadMessage, () -> close(true));
                panel.setDownloadAmount(downloadAmount);
                panel.setDownloadStats(downloadSpeedText, downloadRemaining);
                panel.setDownloadProgress(downloadPercent);
            }
        }
        if (fragment.showDialog(panel, dialog -> {
            if (updateSheet != panel) return;
            if (filename == null) close(false);
        }) == null) {
            if (!downloading) close(false);
        } else if (startImmediately) {
            startOfferDownload(panel, offer);
        }
    }

    private void startOfferDownload(OriGramUpdateSheet panel, UpdateOffer offer) {
        if (closed || filename != null || updateSheet != panel) return;
        if (isNewer(getOffer(), displayedOffer)) {
            openNewestOffer();
            return;
        }
        filename = apkName(updateVersion, updateCommit, downloadIcon);
        setProgressMessage(text(R.string.OriGramSystemIconSearching));
        panel.showDownloading(downloadMessage, () -> close(true));
        notifyUpdateListeners();
        if (update && !iconChange) OriGramUpdateDownloadService.begin(updateVersion);
        if (downloadIcon == LauncherIconController.LauncherIcon.DEFAULT) {
            load(offer.message, MessageObject.getDocument(offer.message));
        } else {
            search(offer.peer);
        }
    }

    private void openNewestOffer() {
        BaseFragment target = fragment;
        UpdateOffer latest = getOffer();
        if (latest == null) return;
        close(false);
        AndroidUtilities.runOnUIThread(() -> {
            if (active == null && !target.isPaused() && target.getParentActivity() != null) {
                openAvailableUpdate(target, latest.account, null);
            }
        }, 300);
    }

    private void showReadyUpdate() {
        if (updateSheet == null) return;
        updateSheet.showReady(this::installReadyUpdate);
        UpdateOffer latest = getOffer();
        if (!iconChange && isNewer(latest, displayedOffer)) {
            updateSheet.setNewerUpdate(ogText("update_available") + ": " + latest.version, this::openNewestOffer);
        }
    }

    private void installReadyUpdate() {
        if (closed || handedToInstaller || readyUpdateFile == null) return;
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) return;
        if (!readyUpdateFile.isFile()) {
            fail(R.string.OriGramSystemIconDownloadFailed);
            return;
        }
        try {
            // A normal update stays ready until the process is replaced or
            // the user explicitly chooses a newer offer. Icon installs retain
            // their existing separate lifecycle.
            if (launchInstaller(activity, readyUpdateFile) && iconChange) close(false);
        } catch (Exception e) {
            FileLog.e(e);
            message(fragment, update && !iconChange ? R.string.OriGramUpdateTitle : R.string.OriGramSystemIcon,
                    R.string.OriGramSystemIconDownloadFailed);
        }
    }

    private boolean launchInstaller(Activity activity, File file) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            org.telegram.ui.Components.AlertsCreator.createApkRestrictedDialog(activity, null).show();
            return false;
        }
        android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_INSTALL_PACKAGE);
        android.net.Uri uri = Build.VERSION.SDK_INT >= 24
                ? androidx.core.content.FileProvider.getUriForFile(activity, ApplicationLoader.getApplicationId() + ".provider", file)
                : android.net.Uri.fromFile(file);
        intent.setData(uri);
        intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        // Do not request an install status result: Android then suppresses the
        // success UI (including Open), and a self-update kills our caller.
        // Keep startActivityForResult to release the installer handoff on
        // cancellation; regular verified updates stay available for retry.
        SharedPreferences.Editor editor = prefs().edit().putString(PENDING_INSTALL_KEY, attachName)
                .putInt(PENDING_INSTALL_ACCOUNT, account);
        if (update) editor.putString("pending_global_icon_commit", updateCommit);
        // Persist before handing off: a successful self-update kills this process.
        editor.commit();
        try {
            handedToInstaller = true;
            activity.startActivityForResult(intent, INSTALL_UPDATE_REQUEST);
            return true;
        } catch (RuntimeException e) {
            handedToInstaller = false;
            SharedPreferences.Editor rollback = prefs().edit().remove(PENDING_INSTALL_KEY).remove(PENDING_INSTALL_ACCOUNT);
            if (update && updateCommit != null && updateCommit.equals(prefs().getString("pending_global_icon_commit", ""))) {
                rollback.remove("pending_global_icon_commit");
            }
            rollback.apply();
            throw e;
        }
    }

    private void setProgressMessage(String value) {
        downloadMessage = value;
        if (updateSheet != null) updateSheet.setDownloadMessage(value);
        else if (progress != null) progress.setMessage(value);
    }

    private void setDownloadProgress(int value) {
        boolean changed = downloadPercent != value;
        downloadPercent = value;
        if (updateSheet != null) updateSheet.setDownloadProgress(value);
        else if (progress != null) progress.setProgress(value);
        if (update && changed) notifyUpdateListeners();
    }

    private boolean showProgress() {
        Activity activity = fragment.getParentActivity();
        if (activity == null || activity.isFinishing()) {
            close(false);
            return false;
        }
        progress = new AlertDialog(activity, AlertDialog.ALERT_TYPE_LOADING);
        progress.setTitle(text(update ? R.string.OriGramUpdateTitle : R.string.OriGramSystemIcon));
        progress.setMessage(text(R.string.OriGramSystemIconSearching));
        progress.setNegativeButton(text(R.string.Cancel), (dialog, which) -> close(true));
        progress.setOnCancelListener(dialog -> close(true));
        if (fragment.showDialog(progress, dialog -> close(true)) == null) {
            close(false);
            return false;
        }
        progress.setCanceledOnTouchOutside(false);
        return true;
    }

    private void start() {
        // Checking the catalog is silent; only show the result or a download.
        if (update) {
            checkingCatalog = true;
            notifyUpdateListeners();
            AndroidUtilities.runOnUIThread(catalogTimeout, 20000);
        } else if (!showProgress()) {
            return;
        }
        final int requestedAccount = account;
        final int preferredAccount = isSameAccount(catalogAccount, catalogUserId) ? catalogAccount : -1;
        Utilities.globalQueue.postRunnable(() -> {
            // Reuse a known authorized account; otherwise try the selected account,
            // then other signed-in accounts. Never reuse one account's input peer in another.
            int source = preferredAccount;
            TLGen_Chat chat = findBuildChannel(source);
            if (chat == null) {
                source = requestedAccount;
                chat = findBuildChannel(source);
            }
            if (chat == null) {
                for (int candidate = 0; candidate < UserConfig.MAX_ACCOUNT_COUNT; candidate++) {
                    if (candidate == preferredAccount || candidate == requestedAccount) continue;
                    chat = findBuildChannel(candidate);
                    if (chat != null) {
                        source = candidate;
                        break;
                    }
                }
            }
            final int foundAccount = source;
            final TLGen_Chat found = chat;
            final long foundUserId = found == null ? 0 : UserConfig.getInstance(foundAccount).getClientUserId();
            AndroidUtilities.runOnUIThread(() -> {
                if (closed) return;
                if (found == null || !isSameAccount(foundAccount, foundUserId)) {
                    fail(R.string.OriGramSystemIconNoChannel);
                    return;
                }
                account = foundAccount;
                MessagesController.getInstance(account).putChat(found, true);
                TLGen_InputPeer peer = MessagesController.getInputPeer(found);
                if (update) checkCatalog(peer); else search(peer);
            });
        });
    }

    private static TLGen_Chat findBuildChannel(int account) {
        if (!UserConfig.isValidAccount(account)) return null;
        TLGen_Chat chat = MessagesController.getInstance(account).getChat(BUILD_CHANNEL);
        if (chat == null) chat = MessagesStorage.getInstance(account).getChatSync(BUILD_CHANNEL);
        return chat != null && ChatObject.isChannel(chat) && !ChatObject.isNotInChat(chat) ? chat : null;
    }

    private void search(TLGen_InputPeer peer) {
        AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
        AndroidUtilities.runOnUIThread(catalogTimeout, 20000);
        TLMethod_messages_search req = new TLMethod_messages_search();
        req.peer = peer;
        req.q = filename;
        req.saved_reaction = null;
        req.filter = new TLGen_MessagesFilter_inputMessagesFilterDocument();
        req.limit = 30;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    requestId = 0;
                    if (closed || document != null) return;
                    if (response instanceof TLGen_messages_Messages && find((TLGen_messages_Messages) response)) return;
                    // Some Telegram clients/servers don't index complete filenames.
                    // The recent channel history is a reliable fallback.
                    history(peer);
                }));
    }

    private void history(TLGen_InputPeer peer) {
        AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
        AndroidUtilities.runOnUIThread(catalogTimeout, 20000);
        TLMethod_messages_getHistory req = new TLMethod_messages_getHistory();
        req.peer = peer;
        req.limit = 100;
        requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
                AndroidUtilities.runOnUIThread(() -> {
                    requestId = 0;
                    if (closed || document != null) return;
                    if (response instanceof TLGen_messages_Messages && find((TLGen_messages_Messages) response)) return;
                    fail(R.string.OriGramSystemIconUnavailable);
                }));
    }

    private boolean find(TLGen_messages_Messages result) {
        for (TLRPC.Message item : result.messages) {
            TLRPC.Document candidate = MessageObject.getDocument(item);
            if (item.peer_id == null || item.peer_id.channel_id != BUILD_CHANNEL || candidate == null
                    || !filename.equals(FileLoader.getDocumentFileName(candidate))) continue;
            if (iconChange) iconOffer(item, candidate);
            else load(item, candidate);
            return true;
        }
        return false;
    }

    private void load(TLRPC.Message item, TLRPC.Document candidate) {
            if (closed || document != null) return;
            AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
            if (candidate == null) {
                fail(R.string.OriGramSystemIconUnavailable);
                return;
            }
            cleanupUpdateCacheOnLaunch();
            document = candidate;
            attachName = FileLoader.newOriGramUpdateKey();
            FileLoader loader = FileLoader.getInstance(account);
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.addObserver(this, NotificationCenter.fileLoaded);
            center.addObserver(this, NotificationCenter.fileLoadFailed);
            center.addObserver(this, NotificationCenter.fileLoadProgressChanged);
            observing = true;
            setProgressMessage(text(updateSheet != null ? R.string.OriGramUpdateDownloading : R.string.OriGramSystemIconDownloading));
            downloadedBytes = -1;
            lastAdvanceTime = SystemClock.elapsedRealtime();
            totalBytes = document.size;
            downloadAmount = formatFileSize(0) + " / " + formatFileSize(totalBytes);
            publishDownloadNotification();
            if (updateSheet != null) {
                updateSheet.setDownloadAmount(downloadAmount);
                updateSheet.setDownloadStats("—", "—");
            }
            sampleTime = 0;
            downloadSpeed = 0;
            speedMeasured = false;
            AndroidUtilities.runOnUIThread(speedTick, 1000);
            loader.loadOriGramUpdate(document, new MessageObject(account, item, false, false), FileLoader.PRIORITY_HIGH, attachName);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (closed || args.length == 0 || !attachName.equals(args[0])) return;
        if (id == NotificationCenter.fileLoaded) {
            if (args.length > 1 && args[1] instanceof File) {
                verify((File) args[1]);
            } else {
                fail(R.string.OriGramSystemIconDownloadFailed);
            }
        } else if (id == NotificationCenter.fileLoadFailed) {
            fail(R.string.OriGramSystemIconDownloadFailed);
        } else if (id == NotificationCenter.fileLoadProgressChanged && args.length >= 3) {
            long loaded = ((Number) args[1]).longValue();
            long total = ((Number) args[2]).longValue();
            if (total > 0) {
                long now = SystemClock.elapsedRealtime();
                loaded = Math.max(0, Math.min(loaded, total));
                if (downloadedBytes < 0 || loaded < downloadedBytes) {
                    // A resumed/cached partial file is not newly downloaded traffic.
                    sampleBytes = loaded;
                    sampleTime = now;
                    downloadSpeed = 0;
                    speedMeasured = false;
                    lastAdvanceTime = now;
                } else if (loaded > downloadedBytes) {
                    lastAdvanceTime = now;
                }
                downloadedBytes = loaded;
                totalBytes = total;
                setDownloadProgress((int) Math.min(100, loaded * 100.0 / total));
                downloadAmount = formatFileSize(loaded) + " / " + formatFileSize(total);
                if (updateSheet != null) updateSheet.setDownloadAmount(downloadAmount);
                publishDownloadNotification();
            }
        }
    }

    private void updateDownloadStats() {
        if (downloadedBytes < 0 || sampleTime == 0 || totalBytes <= 0) return;
        long now = SystemClock.elapsedRealtime();
        long elapsed = now - sampleTime;
        if (elapsed < 500) return;
        double instant = Math.max(0, downloadedBytes - sampleBytes) * 1000.0 / elapsed;
        if (instant > 0) {
            downloadSpeed = speedMeasured ? downloadSpeed * 0.65 + instant * 0.35 : instant;
            speedMeasured = true;
        } else {
            downloadSpeed *= 0.65;
            if (now - lastAdvanceTime >= 3000) downloadSpeed = 0;
        }
        sampleBytes = downloadedBytes;
        sampleTime = now;

        String speed = speedMeasured
                ? String.format(text(R.string.OriGramDownloadSpeed), formatFileSize(Math.round(downloadSpeed)))
                : "—";
        String remaining = downloadSpeed >= 1
                ? AndroidUtilities.formatDuration((int) Math.min(864000, Math.ceil((totalBytes - downloadedBytes) / downloadSpeed)), true)
                : "—";
        downloadSpeedText = speed;
        downloadRemaining = "—".equals(remaining) ? remaining : "≈ " + remaining;
        publishDownloadNotification();
        if (updateSheet != null) {
            updateSheet.setDownloadStats(downloadSpeedText, downloadRemaining);
        } else {
            setProgressMessage(text(R.string.OriGramSystemIconDownloading) + "\n"
                    + formatFileSize(downloadedBytes) + " / " + formatFileSize(totalBytes) + "\n"
                    + speed + "  •  " + String.format(text(R.string.OriGramDownloadRemaining), remaining));
        }
    }

    private void publishDownloadNotification() {
        if (update && !iconChange) {
            OriGramUpdateDownloadService.update(downloadPercent, totalBytes > 0,
                    downloadAmount + " · " + downloadSpeedText + " · " + downloadRemaining);
        }
    }

    private void verify(File file) {
        if (closed || verifying) return;
        verifying = true;
        AndroidUtilities.cancelRunOnUIThread(speedTick);
        removeObservers();
        setDownloadProgress(100);
        if (update && !iconChange) {
            // Keep the download UI at 100% while the existing security checks run silently.
            setProgressMessage(text(R.string.OriGramUpdateDownloading));
            downloadAmount = formatFileSize(document.size) + " / " + formatFileSize(document.size);
            downloadSpeedText = downloadRemaining = "—";
            if (updateSheet != null) {
                updateSheet.setDownloadAmount(downloadAmount);
                updateSheet.setDownloadStats(downloadSpeedText, downloadRemaining);
            }
            publishDownloadNotification();
        } else {
            setProgressMessage(text(R.string.OriGramSystemIconDownloading));
        }
        Utilities.globalQueue.postRunnable(() -> {
            boolean valid = false;
            try {
                Context ctx = ApplicationLoader.applicationContext;
                PackageManager pm = ctx.getPackageManager();
                int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
                PackageInfo installed = pm.getPackageInfo(ctx.getPackageName(), flags);
                PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(),
                        flags | PackageManager.GET_ACTIVITIES | PackageManager.MATCH_DISABLED_COMPONENTS | PackageManager.GET_META_DATA);
                // Resource IDs can change between builds; compare against the
                // alias from the downloaded APK itself, not the installed APK.
                int expectedIcon = 0;
                if (archive != null && archive.activities != null) {
                    for (ActivityInfo alias : archive.activities) {
                        if (downloadIcon.getComponentName(ctx).getClassName().equals(alias.name)) {
                            expectedIcon = alias.icon;
                            break;
                        }
                    }
                }
                Bundle meta = archive == null || archive.applicationInfo == null ? null : archive.applicationInfo.metaData;
                boolean buildMatches;
                if (update) {
                    buildMatches = meta != null
                            && ("c" + updateCommit).equals(meta.getString("org.origram.BUILD_COMMIT"))
                            && ("t" + updateTime).equals(meta.getString("org.origram.BUILD_TIME"))
                            && ("v" + updateVersion).equals(meta.getString("org.origram.BUILD_VERSION"));
                } else {
                    // New builds carry their signed identity; legacy builds
                    // used only a filename and Android package version.
                    buildMatches = installedBuildTime() == 0 || (meta != null
                            && ("c" + BuildVars.ORIGRAM_BUILD_COMMIT).equals(meta.getString("org.origram.BUILD_COMMIT"))
                            && ("v" + BuildVars.ORIGRAM_VERSION).equals(meta.getString("org.origram.BUILD_VERSION")));
                }
                if (archive != null && archive.applicationInfo != null
                        && file.isFile() && file.length() == document.size
                        && installed.packageName.equals(archive.packageName)
                        && (update ? version(archive) >= version(installed) : version(installed) == version(archive))
                        && buildMatches && expectedIcon != 0 && archive.applicationInfo.icon == expectedIcon) {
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
                if (update) {
                    readyUpdateFile = file;
                    if (!iconChange) {
                        // If the user is still watching the download, the ready
                        // state is already visible. Otherwise re-arm all badges
                        // until they reopen the update panel, even for the same commit.
                        readyUpdateAcknowledged = updateSheet != null && updateSheet.isShowing()
                                && !fragment.isPaused() && !ApplicationLoader.mainInterfacePaused;
                        OriGramUpdateDownloadService.finish(true);
                        showReadyUpdate();
                    }
                    notifyUpdateListeners();
                    return;
                }
                Activity activity = fragment.getParentActivity();
                if (activity != null && !activity.isFinishing()) {
                    try {
                        launchInstaller(activity, file);
                    } catch (Exception e) {
                        FileLog.e(e);
                        message(fragment, R.string.OriGramSystemIconDownloadFailed);
                    }
                }
                close(false);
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
        if (iconChange && !iconStarted) {
            java.util.function.Consumer<IconOffer> callback = iconPreviewCallback;
            close(false);
            if (callback != null) callback.accept(null);
            return;
        }
        if (checkingCatalog && !iconChange) {
            completeCatalog(UPDATE_ERROR);
        }
        boolean show = !backgroundCheck && (!update || progress != null || updateSheet != null || !fragment.isPaused());
        close(false);
        if (show) message(fragment, update && !iconChange ? R.string.OriGramUpdateTitle : R.string.OriGramSystemIcon, res);
    }

    private void close(boolean cancel) {
        if (closed) return;
        closed = true;
        if (update && !iconChange && filename != null) OriGramUpdateDownloadService.finish(false);
        AndroidUtilities.cancelRunOnUIThread(speedTick);
        AndroidUtilities.cancelRunOnUIThread(catalogTimeout);
        if (active == this) active = null;
        checkingCatalog = false;
        iconPreviewCallback = null;
        removeObservers();
        if (requestId != 0) ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
        if (attachName != null && !handedToInstaller) {
            FileLoader.getInstance(account).discardOriGramUpdate(attachName);
        }
        if (progress != null && progress.isShowing()) progress.dismiss();
        if (updateSheet != null && updateSheet.isShowing()) updateSheet.dismiss();
        if (update) notifyUpdateListeners();
        if (onCheckDone != null) {
            Runnable done = onCheckDone;
            onCheckDone = null;
            done.run();
        }
    }
}
