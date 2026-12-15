package org.telegram.ui.Components;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.util.Base64;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LanguageDetector;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Shared plain-text engine for previews and manual translation. All callbacks are delivered on UI. */
public final class OriGramTranslationEngine {
    private OriGramTranslationEngine() {}

    private static final ThreadPoolExecutor HTTP = new ThreadPoolExecutor(2, 2, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(32));
    private static final LruCache<String, String> CACHE = new LruCache<String, String>(256 * 1024) {
        @Override protected int sizeOf(String key, String value) { return 2 * (key.length() + value.length()); }
    };
    private static final String KEY_ALIAS = "origram_translation_credentials_v1";

    public static boolean external(int provider) {
        return provider != SharedConfig.TRANSLATE_TELEGRAM;
    }

    public static String name(int provider) {
        switch (provider) {
            case SharedConfig.TRANSLATE_GOOGLE: return "Google Translate";
            case SharedConfig.TRANSLATE_YANDEX: return "Yandex Translate";
            case SharedConfig.TRANSLATE_MICROSOFT: return "Microsoft Translator";
            case SharedConfig.TRANSLATE_DEEPL: return "DeepL";
            case SharedConfig.TRANSLATE_ANDROID: return "Android";
            default: return "Telegram";
        }
    }

    public static boolean requiresKey(int provider) {
        return provider == SharedConfig.TRANSLATE_YANDEX || provider == SharedConfig.TRANSLATE_MICROSOFT || provider == SharedConfig.TRANSLATE_DEEPL;
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("origram_translation_credentials", Context.MODE_PRIVATE);
    }

    @android.annotation.TargetApi(23)
    private static synchronized SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    public static boolean saveCredentials(int provider, String apiKey, String extra) {
        if (!requiresKey(provider) || Build.VERSION.SDK_INT < 23) return false;
        try {
            SharedPreferences.Editor editor = preferences().edit();
            if (TextUtils.isEmpty(apiKey)) {
                editor.remove("key_" + provider).remove("iv_" + provider).remove("extra_" + provider);
            } else {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, key());
                byte[] encrypted = cipher.doFinal(apiKey.trim().getBytes(StandardCharsets.UTF_8));
                editor.putString("key_" + provider, Base64.encodeToString(encrypted, Base64.NO_WRAP));
                editor.putString("iv_" + provider, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP));
                editor.putString("extra_" + provider, extra == null ? "" : extra.trim());
            }
            boolean saved = editor.commit();
            CACHE.evictAll();
            return saved;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String extra(int provider) { return preferences().getString("extra_" + provider, ""); }

    private static String credential(int provider) {
        if (Build.VERSION.SDK_INT < 23) return null;
        try {
            String encrypted = preferences().getString("key_" + provider, "");
            String iv = preferences().getString("iv_" + provider, "");
            if (encrypted.isEmpty() || iv.isEmpty()) return null;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static boolean configured(int provider) {
        return !requiresKey(provider) || !TextUtils.isEmpty(credential(provider));
    }

    /** Source language may be null or "auto". No implicit provider fallback. */
    public static void translate(int account, int provider, String text, String from, String to,
                                 CancellationSignal signal, Utilities.Callback<String> done) {
        if (signal.isCanceled()) return;
        if (TextUtils.isEmpty(text) || text.length() > 16000 || !OriGramTranslationLanguages.supports(provider, to)) {
            AndroidUtilities.runOnUIThread(() -> { if (!signal.isCanceled()) done.run(null); });
            return;
        }
        // An unsupported detection result can still be translated using the provider's own autodetection.
        final String source = OriGramTranslationLanguages.supports(provider, from)
                ? OriGramTranslationLanguages.apiCode(provider, from) : "auto";
        final String target = OriGramTranslationLanguages.apiCode(provider, to);
        final String cacheKey = account + ":" + provider + ":" + source + ":" + target + ":" + text;
        String existing = CACHE.get(cacheKey);
        if (existing != null) {
            AndroidUtilities.runOnUIThread(() -> { if (!signal.isCanceled()) done.run(existing); });
            return;
        }
        Utilities.Callback<String> finish = value -> AndroidUtilities.runOnUIThread(() -> {
            if (signal.isCanceled()) return;
            String result = TextUtils.isEmpty(value) || value.length() > 64000 ? null : value;
            if (result != null) CACHE.put(cacheKey, result);
            done.run(result);
        });
        if (provider == SharedConfig.TRANSLATE_TELEGRAM) {
            TLRPC.TL_messages_translateText req = new TLRPC.TL_messages_translateText();
            req.flags = 2;
            TLRPC.TL_textWithEntities sample = new TLRPC.TL_textWithEntities();
            sample.text = text;
            req.text.add(sample);
            req.to_lang = target;
            int requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                String result = null;
                if (response instanceof TLRPC.TL_messages_translateResult) {
                    var items = ((TLRPC.TL_messages_translateResult) response).result;
                    if (!items.isEmpty() && items.get(0) != null) result = items.get(0).text;
                }
                finish.run(result);
            });
            signal.setOnCancelListener(() -> ConnectionsManager.getInstance(account).cancelRequest(requestId, true));
        } else if (provider == SharedConfig.TRANSLATE_ANDROID) {
            Utilities.Callback<String> translate = detected -> {
                if (signal.isCanceled()) return;
                if (TextUtils.isEmpty(detected) || "und".equals(detected)) finish.run(null);
                else if (OriGramTranslationLanguages.sameLanguage(provider, target, detected)) finish.run(text);
                else OriGramInlineTranslation.translateSampleWithAndroid(text, detected, target, signal, finish);
            };
            if (!"auto".equals(source)) translate.run(source);
            else if (LanguageDetector.hasSupport()) LanguageDetector.detectLanguage(text,
                    lang -> AndroidUtilities.runOnUIThread(() -> translate.run(lang)),
                    error -> finish.run(null));
            else finish.run(null);
        } else {
            try {
                HTTP.execute(() -> {
                    if (signal.isCanceled()) return;
                    String result = null;
                    try {
                        if (provider == SharedConfig.TRANSLATE_GOOGLE) {
                            result = google(text, source, target, signal);
                        } else {
                            String secret = credential(provider);
                            if (!TextUtils.isEmpty(secret)) result = official(provider, text, source, target, secret, signal);
                        }
                    } catch (Exception ignored) {}
                    finish.run(result);
                });
            } catch (java.util.concurrent.RejectedExecutionException busy) {
                finish.run(null);
            }
        }
    }

    private static String googleLanguage(String code) {
        if ("nb".equalsIgnoreCase(code)) return "no";
        if ("zh-Hans".equalsIgnoreCase(code)) return "zh-CN";
        if ("zh-Hant".equalsIgnoreCase(code)) return "zh-TW";
        return code;
    }

    private static String google(String text, String from, String to, CancellationSignal signal) throws Exception {
        // Existing Telegram-compatible Google endpoint; unofficial, availability may change.
        StringBuilder translated = new StringBuilder();
        for (int start = 0; start < text.length();) {
            if (signal.isCanceled()) return null;
            int end = Math.min(start + 800, text.length());
            if (end < text.length()) {
                int space = text.lastIndexOf(' ', end - 1);
                int newline = text.lastIndexOf('\n', end - 1);
                int boundary = Math.max(space, newline);
                if (boundary > start + 400) end = boundary + 1;
                if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
            }
            String part = text.substring(start, end);
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl="
                    + Uri.encode(googleLanguage(from)) + "&tl=" + Uri.encode(googleLanguage(to)) + "&q=" + Uri.encode(part);
            JSONArray rows = new JSONArray(http(url, null, null, null, signal)).getJSONArray(0);
            StringBuilder output = new StringBuilder();
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.optJSONArray(i);
                if (row != null && !row.isNull(0)) output.append(row.optString(0));
            }
            if (output.length() == 0) return null;
            translated.append(output);
            if (end < text.length() && Character.isWhitespace(part.charAt(part.length() - 1))
                    && !Character.isWhitespace(translated.charAt(translated.length() - 1))) translated.append(' ');
            start = end;
        }
        return translated.toString();
    }

    private static String official(int provider, String text, String from, String to, String secret, CancellationSignal signal) throws Exception {
        if (provider == SharedConfig.TRANSLATE_DEEPL) {
            // Free keys end in :fx; never retry the key against another host.
            String host = secret.endsWith(":fx") ? "https://api-free.deepl.com" : "https://api.deepl.com";
            JSONObject body = new JSONObject().put("text", new JSONArray().put(text))
                    .put("target_lang", to).put("preserve_formatting", true);
            // DeepL's regional target variants are not source codes.
            if (!"auto".equals(from)) body.put("source_lang", from.split("-")[0]);
            return new JSONObject(http(host + "/v2/translate", body.toString(),
                    new String[]{"Authorization", "DeepL-Auth-Key " + secret}, null, signal))
                    .getJSONArray("translations").getJSONObject(0).getString("text");
        }
        if (provider == SharedConfig.TRANSLATE_YANDEX) {
            JSONObject body = new JSONObject().put("texts", new JSONArray().put(text))
                    .put("targetLanguageCode", to).put("format", "PLAIN_TEXT");
            if (!"auto".equals(from)) body.put("sourceLanguageCode", from);
            String folder = extra(provider);
            if (!folder.isEmpty()) body.put("folderId", folder);
            return new JSONObject(http("https://translate.api.cloud.yandex.net/translate/v2/translate",
                    body.toString(), new String[]{"Authorization", "Api-Key " + secret}, null, signal))
                    .getJSONArray("translations").getJSONObject(0).getString("text");
        }
        if (provider == SharedConfig.TRANSLATE_MICROSOFT) {
            String target = "zh".equalsIgnoreCase(to) || "zh-CN".equalsIgnoreCase(to) ? "zh-Hans"
                    : "zh-TW".equalsIgnoreCase(to) ? "zh-Hant" : "no".equalsIgnoreCase(to) ? "nb" : to;
            String url = "https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&to=" + Uri.encode(target);
            String source = "zh".equalsIgnoreCase(from) || "zh-CN".equalsIgnoreCase(from) ? "zh-Hans"
                    : "zh-TW".equalsIgnoreCase(from) ? "zh-Hant" : "no".equalsIgnoreCase(from) ? "nb" : from;
            if (!"auto".equals(source)) url += "&from=" + Uri.encode(source);
            String region = extra(provider);
            return new JSONArray(http(url, new JSONArray().put(new JSONObject().put("Text", text)).toString(),
                    new String[]{"Ocp-Apim-Subscription-Key", secret},
                    region.isEmpty() ? null : new String[]{"Ocp-Apim-Subscription-Region", region}, signal))
                    .getJSONObject(0).getJSONArray("translations").getJSONObject(0).getString("text");
        }
        return null;
    }

    private static String http(String url, String body, String[] header, String[] extra, CancellationSignal signal) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(12000);
        connection.setInstanceFollowRedirects(false);
        signal.setOnCancelListener(connection::disconnect);
        try {
            if (signal.isCanceled()) return "";
            if (header != null) connection.setRequestProperty(header[0], header[1]);
            if (extra != null) connection.setRequestProperty(extra[0], extra[1]);
            if (body != null) {
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            if (connection.getResponseCode() != 200) return "";
            try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while (!signal.isCanceled() && (count = in.read(buffer)) != -1) {
                    if (out.size() + count > 512 * 1024) return "";
                    out.write(buffer, 0, count);
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }
}
