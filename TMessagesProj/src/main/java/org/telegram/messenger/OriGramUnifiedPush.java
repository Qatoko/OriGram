package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONObject;
import org.unifiedpush.android.connector.UnifiedPush;

import java.net.URI;
import java.net.URLEncoder;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Opt-in UnifiedPush provider. No gateway is configured by default. */
public final class OriGramUnifiedPush implements PushListenerController.IPushListenerServiceProvider {
    public static final OriGramUnifiedPush INSTANCE = new OriGramUnifiedPush();
    private Runnable timeout;

    private OriGramUnifiedPush() {}

    private static Context context() {
        return ApplicationLoader.applicationContext;
    }

    private static SharedPreferences prefs() {
        return context().getSharedPreferences("origram_unified_push", Context.MODE_PRIVATE);
    }

    public static boolean isEnabled() {
        return context() != null && prefs().getBoolean("enabled", false);
    }

    public static boolean isSimpleDistributor(String distributor) {
        return "io.heckel.ntfy".equals(distributor);
    }

    public static String getGateway() {
        return prefs().getString("gateway", "");
    }

    public static List<String> getDistributors() {
        try {
            return UnifiedPush.getDistributors(context());
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    public static boolean isValidGateway(String gateway) {
        try {
            URI uri = URI.create(gateway);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getUserInfo() == null && uri.getQuery() == null && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String instance() {
        return prefs().getString("instance", "");
    }

    static boolean accepts(String id) {
        return isEnabled() && !TextUtils.isEmpty(id) && id.equals(instance());
    }

    public static void enable(String distributor, String gateway) {
        if (!getDistributors().contains(distributor)
                || (!isSimpleDistributor(distributor) && !isValidGateway(gateway))) return;
        String old = instance();
        INSTANCE.cancelTimeout();
        SharedConfig.pushStringStatus = "__UNIFIEDPUSH_GENERATING__";
        prefs().edit().putBoolean("enabled", true).putString("distributor", distributor)
                .putString("gateway", gateway).putString("instance", UUID.randomUUID().toString()).apply();
        ApplicationLoader.setAutomaticPushFallback(true);
        try {
            if (!TextUtils.isEmpty(old)) UnifiedPush.unregister(context(), old);
            UnifiedPush.saveDistributor(context(), distributor);
            INSTANCE.onRequestPushToken();
        } catch (Exception e) {
            INSTANCE.failed(instance());
        }
    }

    public static void disable() {
        if (!isEnabled()) return;
        String old = instance();
        INSTANCE.cancelTimeout();
        SharedConfig.pushStringStatus = "__FIREBASE_GENERATING__";
        prefs().edit().putBoolean("enabled", false).remove("instance").apply();
        ApplicationLoader.setAutomaticPushFallback(true);
        try {
            if (!TextUtils.isEmpty(old)) UnifiedPush.unregister(context(), old);
        } catch (Exception ignored) {}
        ApplicationLoader.requestCurrentPushProvider();
    }

    @Override public boolean hasServices() {
        return getDistributors().contains(prefs().getString("distributor", ""));
    }

    @Override public String getLogTitle() {
        return "UnifiedPush";
    }

    @Override public int getPushType() {
        return isSimpleDistributor(prefs().getString("distributor", ""))
                ? PushListenerController.PUSH_TYPE_SIMPLE : PushListenerController.PUSH_TYPE_WEB;
    }

    @Override public void onRequestPushToken() {
        AndroidUtilities.runOnUIThread(() -> {
            if (!isEnabled()) return;
            final String id = instance();
            cancelTimeout();
            SharedConfig.pushStringGetTimeStart = SystemClock.elapsedRealtime();
            timeout = () -> failed(id);
            AndroidUtilities.runOnUIThread(timeout, 60_000L);
            try {
                String distributor = prefs().getString("distributor", "");
                if (!getDistributors().contains(distributor)) {
                    failed(id);
                    return;
                }
                if (!distributor.equals(UnifiedPush.getSavedDistributor(context()))) {
                    UnifiedPush.saveDistributor(context(), distributor);
                }
                UnifiedPush.register(context(), id, "OriGram", null);
            } catch (Exception e) {
                failed(id);
            }
        });
    }

    private void cancelTimeout() {
        if (timeout != null) {
            AndroidUtilities.cancelRunOnUIThread(timeout);
            timeout = null;
        }
    }

    void failed(String id) {
        if (!accepts(id)) return;
        cancelTimeout();
        SharedConfig.pushStringStatus = "__UNIFIEDPUSH_FAILED__";
        ApplicationLoader.setAutomaticPushFallback(true);
    }

    void endpoint(String id, String endpoint) {
        if (!accepts(id)) return;
        final String gateway = getGateway();
        final int type = getPushType();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                URI uri = URI.create(endpoint);
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                        || uri.getUserInfo() != null || uri.getFragment() != null) {
                    throw new IllegalArgumentException("Invalid endpoint");
                }
                String token;
                if (type == PushListenerController.PUSH_TYPE_SIMPLE) {
                    token = endpoint;
                } else {
                    if (!isValidGateway(gateway)) throw new IllegalArgumentException("Invalid gateway");
                    Keys keys = loadKeys(true);
                    JSONObject registration = new JSONObject();
                    registration.put("endpoint", (gateway.endsWith("/") ? gateway : gateway + "/")
                            + "aesgcm?e=" + URLEncoder.encode(endpoint, "UTF-8"));
                    JSONObject publicKeys = new JSONObject();
                    publicKeys.put("p256dh", encodeUrl(keys.publicKey));
                    publicKeys.put("auth", encodeUrl(keys.auth));
                    registration.put("keys", publicKeys);
                    token = registration.toString();
                }
                final String result = token;
                AndroidUtilities.runOnUIThread(() -> {
                    if (!accepts(id)) return;
                    cancelTimeout();
                    SharedConfig.pushStringGetTimeEnd = SystemClock.elapsedRealtime();
                    SharedConfig.pushStringStatus = "";
                    PushListenerController.sendRegistrationToServer(type, result);
                });
            } catch (Exception e) {
                AndroidUtilities.runOnUIThread(() -> failed(id));
            }
        });
    }

    private static String encodeUrl(byte[] value) {
        return Base64.encodeToString(value, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
    }

    static final class Keys {
        final PrivateKey privateKey;
        final byte[] publicKey;
        final byte[] auth;
        Keys(PrivateKey privateKey, byte[] publicKey, byte[] auth) {
            this.privateKey = privateKey;
            this.publicKey = publicKey;
            this.auth = auth;
        }
    }

    static synchronized Keys loadKeys(boolean create) throws Exception {
        SharedPreferences store = prefs();
        String privateKey = store.getString("private_key", "");
        String publicKey = store.getString("public_key", "");
        String auth = store.getString("auth", "");
        if (!privateKey.isEmpty() && !publicKey.isEmpty() && !auth.isEmpty()) {
            return new Keys(KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(
                    Base64.decode(privateKey, Base64.DEFAULT))), Base64.decode(publicKey, Base64.DEFAULT),
                    Base64.decode(auth, Base64.DEFAULT));
        }
        if (!create) return null;
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = generator.generateKeyPair();
        byte[] raw = LegacyWebPush.encodePublicKey((ECPublicKey) pair.getPublic());
        byte[] secret = new byte[16];
        new java.security.SecureRandom().nextBytes(secret);
        if (!store.edit().putString("private_key", Base64.encodeToString(pair.getPrivate().getEncoded(), Base64.NO_WRAP))
                .putString("public_key", Base64.encodeToString(raw, Base64.NO_WRAP))
                .putString("auth", Base64.encodeToString(secret, Base64.NO_WRAP)).commit()) {
            throw new java.io.IOException("Could not save Web Push keys");
        }
        return new Keys(pair.getPrivate(), raw, secret);
    }
}
