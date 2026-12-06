package org.telegram.messenger;

import android.os.PowerManager;

import org.json.JSONObject;
import org.telegram.tgnet.ConnectionsManager;
import org.unifiedpush.android.connector.FailedReason;
import org.unifiedpush.android.connector.PushService;
import org.unifiedpush.android.connector.data.PushEndpoint;
import org.unifiedpush.android.connector.data.PushMessage;

import java.nio.charset.StandardCharsets;

public final class OriGramUnifiedPushService extends PushService {
    @Override public void onNewEndpoint(PushEndpoint endpoint, String instance) {
        AndroidUtilities.runOnUIThread(() -> {
            if (!OriGramUnifiedPush.accepts(instance)) return;
            ApplicationLoader.postInitApplication();
            OriGramUnifiedPush.INSTANCE.endpoint(instance, endpoint.getUrl());
        });
    }

    @Override public void onRegistrationFailed(FailedReason reason, String instance) {
        registrationFailed(instance);
    }

    @Override public void onUnregistered(String instance) {
        registrationFailed(instance);
    }

    private void registrationFailed(String instance) {
        AndroidUtilities.runOnUIThread(() -> {
            if (!OriGramUnifiedPush.accepts(instance)) return;
            ApplicationLoader.postInitApplication();
            OriGramUnifiedPush.INSTANCE.failed(instance);
        });
    }

    @Override public void onMessage(PushMessage message, String instance) {
        if (!OriGramUnifiedPush.accepts(instance)) return;
        PowerManager manager = (PowerManager) getSystemService(POWER_SERVICE);
        PowerManager.WakeLock lock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "origram:unifiedpush");
        lock.acquire(30_000L);
        byte[] body = message.getContent();
        Utilities.globalQueue.postRunnable(() -> {
            boolean handedOff = false;
            try {
                if (!OriGramUnifiedPush.accepts(instance)) return;
                if (OriGramUnifiedPush.INSTANCE.getPushType() == PushListenerController.PUSH_TYPE_WEB) {
                    try {
                        OriGramUnifiedPush.Keys keys = OriGramUnifiedPush.loadKeys(false);
                        if (keys != null) {
                            byte[] decoded = LegacyWebPush.decryptEnvelope(body, keys.privateKey, keys.publicKey, keys.auth);
                            String payload = new JSONObject(new String(decoded, StandardCharsets.UTF_8)).getString("p");
                            PushListenerController.processRemoteMessage(PushListenerController.PUSH_TYPE_WEB,
                                    payload, System.currentTimeMillis());
                            return;
                        }
                    } catch (Exception ignored) {}
                }
                AndroidUtilities.runOnUIThread(() -> {
                    if (!OriGramUnifiedPush.accepts(instance)) {
                        release(lock);
                        return;
                    }
                    ApplicationLoader.postInitApplication();
                    Utilities.stageQueue.postRunnable(() -> {
                        try {
                            if (!OriGramUnifiedPush.accepts(instance)) return;
                            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                                if (UserConfig.getInstance(account).isClientActivated()) {
                                    ConnectionsManager.onInternalPushReceived(account);
                                    ConnectionsManager.getInstance(account).resumeNetworkMaybe();
                                }
                            }
                        } finally {
                            release(lock);
                        }
                    });
                });
                handedOff = true;
            } finally {
                if (!handedOff) release(lock);
            }
        });
    }

    private static void release(PowerManager.WakeLock lock) {
        try {
            if (lock.isHeld()) lock.release();
        } catch (RuntimeException ignored) {}
    }
}
