package org.telegram.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;

public class NotificationPermissionDialog extends OriGramPermissionSheet {
    public NotificationPermissionDialog(Context context, boolean settings, Utilities.Callback<Boolean> whenGranted) {
        this(context, settings, whenGranted, false);
    }

    public NotificationPermissionDialog(Context context, boolean settings, Utilities.Callback<Boolean> whenGranted, boolean automatic) {
        super(context, null, R.drawable.msg_notifications,
                LocaleController.getString(R.string.NotificationsPermissionAlertTitle),
                LocaleController.getString(R.string.NotificationsPermissionAlertSubtitle) + "\n\n"
                        + LocaleController.getString(R.string.NotificationsPermissionAlert1) + "\n"
                        + LocaleController.getString(R.string.NotificationsPermissionAlert2) + "\n"
                        + LocaleController.getString(R.string.NotificationsPermissionAlert3),
                LocaleController.getString(settings ? R.string.NotificationsPermissionSettings : R.string.NotificationsPermissionContinue),
                LocaleController.getString(R.string.ContactsPermissionAlertNotNow), automatic,
                () -> { if (whenGranted != null) whenGranted.run(true); },
                () -> {
                    askLater();
                    if (whenGranted != null) whenGranted.run(false);
                });
    }

    public static boolean shouldAsk(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M || activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        long askAfter = MessagesController.getGlobalMainSettings().getLong("askNotificationsAfter", -1);
        return askAfter != -2 && (askAfter < 0 || System.currentTimeMillis() >= askAfter);
    }

    public static void askLater() {
        long askAfter;
        final long day = 1000L * 60L * 60L * 24L;
        long nextDuration = MessagesController.getGlobalMainSettings().getLong("askNotificationsDuration", day);
        askAfter = System.currentTimeMillis() + nextDuration;
        if (nextDuration < day * 3) {
            nextDuration = day * 3;
        } else if (nextDuration < day * 7) {
            nextDuration = day * 7;
        } else {
            nextDuration = day * 30;
        }
        MessagesController.getGlobalMainSettings().edit().putLong("askNotificationsAfter", askAfter).putLong("askNotificationsDuration", nextDuration).apply();
    }
}
