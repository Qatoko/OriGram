package org.telegram.messenger;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import androidx.core.app.NotificationCompat;

import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

/** Keeps explicitly requested Telegram downloads alive without changing the loader's queue. */
public final class OriGramBackgroundDownloadService extends Service {
    private static final String PREF = "oriGramBackgroundDownloads";
    private static final String CHANNEL = "origram_background_downloads";
    private static final String ACTION_PAUSE = "org.origram.action.PAUSE_BACKGROUND_DOWNLOADS";
    private static final int NOTIFICATION_ID = 0x4f470d01;
    private static final long UPDATE_MS = 1000;
    private static final long WAKE_TIMEOUT_MS = 60_000;
    private static OriGramBackgroundDownloadService instance;
    private final HashMap<String, Long> previousBytes = new HashMap<>();
    private long previousTime, lastWakeRenewal, lastProgressTime;
    private double speed;
    private String lastDetail;
    private int lastPercent;
    private boolean lastIndeterminate;
    private PowerManager.WakeLock wakeLock;

    public static boolean isEnabled() {
        return MessagesController.getGlobalMainSettings().getBoolean(PREF, true);
    }

    /** Called on the main thread, including from the existing download controller. */
    public static void setEnabled(boolean enabled) {
        MessagesController.getGlobalMainSettings().edit().putBoolean(PREF, enabled).apply();
        if (enabled) {
            startIfNeeded();
        } else if (instance != null) {
            instance.stopSelf();
        }
    }

    private static ArrayList<Download> activeDownloads() {
        ArrayList<Download> result = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (!UserConfig.getInstance(account).isClientActivated()) continue;
            FileLoader loader = FileLoader.getInstance(account);
            for (MessageObject message : DownloadController.getInstance(account).downloadingFiles) {
                if (message == null || message.getDocument() == null) continue;
                String name = message.getFileName();
                if (name == null || !loader.isLoadingFile(name)) continue;
                String key = account + ":" + name;
                if (seen.add(key)) result.add(new Download(account, message, name, key));
            }
        }
        return result;
    }

    public static void startIfNeeded() {
        if (!isEnabled() || instance != null || activeDownloads().isEmpty()) return;
        Context context = ApplicationLoader.applicationContext;
        try {
            Intent intent = new Intent(context, OriGramBackgroundDownloadService.class);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent);
            else context.startService(intent);
        } catch (RuntimeException e) {
            // Android can disallow new foreground services while the app is in the background.
            // Never interrupt the ordinary download in this case.
            FileLog.e(e);
        }
    }

    private static final class Download {
        final int account;
        final MessageObject message;
        final String name, key;
        Download(int account, MessageObject message, String name, String key) {
            this.account = account;
            this.message = message;
            this.name = name;
            this.key = key;
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (instance != OriGramBackgroundDownloadService.this) return;
            if (!isEnabled()) {
                stopSelf();
                return;
            }
            ArrayList<Download> downloads = activeDownloads();
            if (downloads.isEmpty()) {
                stopSelf();
                return;
            }
            long now = SystemClock.elapsedRealtime();
            long loaded = 0, total = 0, delta = 0;
            boolean knownTotal = true, newDownload = false;
            HashMap<String, Long> snapshot = new HashMap<>();
            for (Download download : downloads) {
                long[] progress = ImageLoader.getInstance().getFileProgressSizes(download.name);
                long size = progress != null && progress[1] > 0 ? progress[1] : download.message.getDocument().size;
                long bytes = progress != null ? Math.max(0, progress[0]) : 0;
                if (size > 0) {
                    bytes = Math.min(bytes, size);
                    total += size;
                } else {
                    knownTotal = false;
                }
                loaded += bytes;
                Long previous = previousBytes.get(download.key);
                if (previous != null) delta += Math.max(0, bytes - previous);
                else newDownload = true;
                snapshot.put(download.key, bytes);
            }
            if (previousTime != 0 && now > previousTime) {
                double measured = delta * 1000.0 / (now - previousTime);
                speed = speed * .55 + measured * .45;
                if (delta == 0 && speed < 1024) speed = 0;
            }
            if (delta > 0 || newDownload) lastProgressTime = now;
            previousTime = now;
            previousBytes.clear();
            previousBytes.putAll(snapshot);
            // Bound CPU wake time. A stalled or offline queue cannot hold a permanent lock.
            if (now - lastProgressTime < WAKE_TIMEOUT_MS && now - lastWakeRenewal >= WAKE_TIMEOUT_MS / 2) {
                renewWakeLock(now);
            }
            int percent = knownTotal && total > 0 ? (int) Math.min(100, loaded * 100.0 / total) : 0;
            String loadedText = OriGramSettingsStrings.formatFileSize(loaded);
            String totalText = knownTotal && total > 0 ? OriGramSettingsStrings.formatFileSize(total) : "—";
            String speedText = OriGramSettingsStrings.formatFileSize((long) speed);
            String detail = LocaleController.nullable(LocaleController.formatString(R.string.OriGramBackgroundDownloadProgress,
                    downloads.size(), loadedText, totalText, speedText));
            if (detail == null) {
                detail = downloads.size() + " · " + loadedText + " / " + totalText + " · " + speedText
                        + ("ru".equals(OriGramSettingsStrings.language()) ? "/с" : "/s");
            }
            boolean indeterminate = !knownTotal || total <= 0;
            if (percent != lastPercent || indeterminate != lastIndeterminate || !detail.equals(lastDetail)) {
                try {
                    NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    if (manager != null) {
                        manager.notify(NOTIFICATION_ID, buildNotification(detail, percent, indeterminate));
                        lastDetail = detail;
                        lastPercent = percent;
                        lastIndeterminate = indeterminate;
                    }
                } catch (RuntimeException e) {
                    FileLog.e(e);
                }
            }
            AndroidUtilities.runOnUIThread(this, UPDATE_MS);
        }
    };

    private void renewWakeLock(long now) {
        lastWakeRenewal = now;
        try {
            if (wakeLock == null) {
                PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
                if (manager == null) return;
                wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OriGram:BackgroundDownloads");
                wakeLock.setReferenceCounted(false);
            }
            if (wakeLock.isHeld()) wakeLock.release();
            wakeLock.acquire(WAKE_TIMEOUT_MS);
        } catch (RuntimeException e) {
            FileLog.e(e);
        }
    }

    // A foreground service must always have readable text, even if a language pack fails.
    private static String notificationTitle() {
        String title = LocaleController.nullable(LocaleController.getString(R.string.OriGramBackgroundDownloads));
        return title != null ? title : "ru".equals(OriGramSettingsStrings.language()) ? "Фоновые загрузки" : "Background downloads";
    }

    private static String pauseLabel() {
        String label = LocaleController.nullable(LocaleController.getString(R.string.OriGramBackgroundDownloadPause));
        return label != null ? label : "ru".equals(OriGramSettingsStrings.language()) ? "Приостановить" : "Pause";
    }

    private Notification buildNotification(String detail, int percent, boolean indeterminate) {
        Intent open = new Intent(this, LaunchActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openIntent = PendingIntent.getActivity(this, NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent pause = new Intent(this, OriGramBackgroundDownloadService.class).setAction(ACTION_PAUSE);
        PendingIntent pauseIntent = PendingIntent.getService(this, NOTIFICATION_ID, pause,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(notificationTitle())
                .setContentText(detail)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(detail))
                .setContentIntent(openIntent)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setProgress(100, percent, indeterminate)
                .addAction(android.R.drawable.ic_media_pause,
                        pauseLabel(), pauseIntent)
                .build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_PAUSE.equals(intent.getAction())) {
            // Same cancellation path as the Downloads UI: incomplete parts are kept for resume.
            for (Download download : activeDownloads()) {
                FileLoader.getInstance(download.account).cancelLoadFile(download.message.getDocument(), false);
            }
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        // A start may already be queued when a previous tick calls stopSelf.
        // Re-evaluate the queue without creating a second polling loop.
        if (instance == this) {
            AndroidUtilities.cancelRunOnUIThread(tick);
            tick.run();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                NotificationChannel channel = new NotificationChannel(CHANNEL,
                        notificationTitle(), NotificationManager.IMPORTANCE_LOW);
                channel.setShowBadge(false);
                if (manager != null) manager.createNotificationChannel(channel);
            }
            // Promote before inspecting the queue; even a tiny file may have completed already.
            startForeground(NOTIFICATION_ID, buildNotification("", 0, true));
        } catch (RuntimeException e) {
            FileLog.e(e);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        instance = this;
        if (!isEnabled()) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        lastProgressTime = SystemClock.elapsedRealtime();
        lastWakeRenewal = lastProgressTime - WAKE_TIMEOUT_MS;
        tick.run();
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onTimeout(int startId, int fgsType) {
        // Respect Android's dataSync foreground-service budget; ordinary downloads remain intact.
        stopSelf(startId);
    }

    @Override public void onDestroy() {
        AndroidUtilities.cancelRunOnUIThread(tick);
        if (instance == this) instance = null;
        if (wakeLock != null && wakeLock.isHeld()) {
            try { wakeLock.release(); } catch (RuntimeException e) { FileLog.e(e); }
        }
        stopForeground(true);
        super.onDestroy();
    }
}
