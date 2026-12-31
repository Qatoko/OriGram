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
import android.os.SystemClock;

import androidx.core.app.NotificationCompat;

import org.telegram.ui.LaunchActivity;
import org.telegram.ui.Components.ForegroundDetector;

/** Keeps the explicitly requested APK transfer visible and alive when the UI is paused. */
public final class OriGramUpdateDownloadService extends Service {
    private static final String CHANNEL = "origram_update_download";
    public static final String ACTION_OPEN_UPDATE = "org.origram.messenger.OPEN_UPDATE_DOWNLOAD";
    private static final int ID = 0x4f470d02, READY_ID = 0x4f470d03;
    // The installer and Service callbacks are all on the main thread.
    private static OriGramUpdateDownloadService instance;
    private static boolean active, known;
    private static int percent;
    private static String version = "", detail = "";
    private static long lastNotification;

    private static Context context() { return ApplicationLoader.applicationContext; }

    private static NotificationManager manager() {
        return (NotificationManager) context().getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static String title(boolean ready) {
        return OriGramSettingsStrings.ogText(ready ? "update_ready" : "update_downloading");
    }

    private static void channel() {
        if (Build.VERSION.SDK_INT >= 26 && manager() != null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,
                    LocaleController.getString(R.string.OriGramUpdateTitle), NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            manager().createNotificationChannel(channel);
        }
    }

    private static Notification notification(boolean ready) {
        Intent open = new Intent(context(), LaunchActivity.class);
        open.setAction(ACTION_OPEN_UPDATE);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(context(), ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String heading = title(ready) + (version == null || version.isEmpty() ? "" : " · " + version);
        String value = ready ? LocaleController.getString(R.string.OriGramUpdateInstall)
                : known ? percent + "% · " + detail : detail;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context(), CHANNEL)
                .setSmallIcon(ready ? android.R.drawable.stat_sys_download_done : android.R.drawable.stat_sys_download)
                .setContentTitle(heading)
                .setContentText(value)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(value))
                .setContentIntent(pending)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setOngoing(!ready)
                .setAutoCancel(ready)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE);
        if (!ready) builder.setProgress(100, percent, !known);
        return builder.build();
    }

    public static void begin(String targetVersion) {
        active = true;
        version = targetVersion;
        percent = 0;
        known = false;
        detail = "";
        lastNotification = 0;
        try {
            channel();
            if (manager() != null) manager().cancel(READY_ID);
            if (instance != null) {
                publish(true);
                return;
            }
            Intent intent = new Intent(context(), OriGramUpdateDownloadService.class);
            if (Build.VERSION.SDK_INT >= 26) context().startForegroundService(intent);
            else context().startService(intent);
        } catch (RuntimeException e) {
            // If Android denies a foreground-service start, still report the live transfer.
            FileLog.e(e);
            publish(true);
        }
    }

    public static void update(int value, boolean totalKnown, String text) {
        if (!active) return;
        boolean force = known != totalKnown || (percent != 100 && value == 100);
        percent = Math.max(0, Math.min(100, value));
        known = totalKnown;
        detail = text;
        publish(force);
    }

    private static void publish(boolean force) {
        if (!active) return;
        long now = SystemClock.elapsedRealtime();
        if (!force && now - lastNotification < 700) return;
        lastNotification = now;
        try {
            if (manager() != null) manager().notify(ID, notification(false));
        } catch (RuntimeException e) { FileLog.e(e); }
    }

    public static void finish(boolean ready) {
        boolean wasActive = active;
        active = false;
        if (instance != null) {
            OriGramUpdateDownloadService stopping = instance;
            instance = null;
            stopping.stopForeground(true);
            stopping.stopSelf();
        }
        try {
            NotificationManager manager = manager();
            if (manager == null) return;
            manager.cancel(ID);
            manager.cancel(READY_ID);
            ForegroundDetector detector = ForegroundDetector.getInstance();
            if (ready && wasActive && detector != null && detector.isBackground()) {
                manager.notify(READY_ID, notification(true));
            }
        } catch (RuntimeException e) { FileLog.e(e); }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            channel();
            startForeground(ID, notification(false));
        } catch (RuntimeException e) {
            FileLog.e(e);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        instance = this;
        if (!active) {
            instance = null;
            stopForeground(true);
            stopSelf(startId);
        } else {
            publish(true);
        }
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onTimeout(int startId, int fgsType) {
        if (instance == this) instance = null;
        stopForeground(true);
        stopSelf(startId);
    }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        stopForeground(true);
        super.onDestroy();
    }
}
