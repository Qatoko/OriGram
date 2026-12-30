package org.telegram.ui.Components;

import org.telegram.tlgen.*;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicLongArray;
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
    private static final String REVISION = "deepl_credential_revision";
    private static final Object REQUEST_LOCK = new Object();
    private static final AtomicLongArray SESSIONS = new AtomicLongArray(org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT);
    private static final HashMap<String, Request> ACTIVE = new HashMap<>();
    private static final AtomicLongArray PAUSED_UNTIL = new AtomicLongArray(SharedConfig.TRANSLATE_DEEPL + 1);

    /** Failure is a safe diagnostic code, never a request URL, text or server body. */
    public interface DetailedCallback {
        void run(String value, String failure);
    }

    private static final class Subscriber {
        final CancellationSignal signal;
        final DetailedCallback callback;
        Subscriber(CancellationSignal signal, DetailedCallback callback) {
            this.signal = signal;
            this.callback = callback;
        }
    }

    private static final class Request {
        final String cacheKey, transportKey;
        final int account, provider;
        final long session;
        final CancellationSignal transport = new CancellationSignal();
        final ArrayList<Subscriber> subscribers = new ArrayList<>();
        Runnable task;
        volatile String failure;
        Request(int account, long session, String cacheKey, String transportKey, int provider) {
            this.account = account;
            this.session = session;
            this.cacheKey = cacheKey;
            this.transportKey = transportKey;
            this.provider = provider;
        }
    }

    /** Changes when the implementation or the user's DeepL credentials change. No secret in the key. */
    public static String transportKey(int provider) {
        return (provider == SharedConfig.TRANSLATE_MICROSOFT || provider == SharedConfig.TRANSLATE_GOOGLE
                ? "v3:" : "v2:") + provider + (provider == SharedConfig.TRANSLATE_DEEPL
                ? ":" + preferences().getLong(REVISION, 0) : "");
    }

    public static String sourceCode(int provider, String from) {
        return OriGramTranslationLanguages.supports(provider, from)
                ? OriGramTranslationLanguages.apiCode(provider, from) : "auto";
    }

    private static String cacheKey(int account, String transportKey, String source, String target, String text) {
        return account + ":" + transportKey + ":" + source + ":" + target + ":" + text;
    }

    public static void invalidate(int account, int provider, String text, String from, String to) {
        CACHE.remove(cacheKey(account, transportKey(provider), sourceCode(provider, from),
                OriGramTranslationLanguages.apiCode(provider, to), text));
    }

    /** A slot can be reused by a different user without restarting the process. */
    public static void clearAccount(int account) {
        ArrayList<Request> removed = new ArrayList<>();
        synchronized (REQUEST_LOCK) {
            SESSIONS.incrementAndGet(account);
            String prefix = account + ":";
            for (String key : CACHE.snapshot().keySet()) {
                if (key.startsWith(prefix)) CACHE.remove(key);
            }
            var iterator = ACTIVE.values().iterator();
            while (iterator.hasNext()) {
                Request request = iterator.next();
                if (request.account != account) continue;
                iterator.remove();
                removed.add(request);
            }
        }
        // Cancellation listeners can re-enter the engine.
        for (Request request : removed) {
            if (request.task != null) HTTP.remove(request.task);
            request.transport.cancel();
            for (Subscriber subscriber : request.subscribers) subscriber.signal.cancel();
            request.subscribers.clear();
        }
    }

    private static void unsubscribe(Request request, Subscriber subscriber) {
        Runnable task = null;
        boolean abort = false;
        synchronized (REQUEST_LOCK) {
            if (ACTIVE.get(request.cacheKey) != request) return;
            request.subscribers.remove(subscriber);
            if (request.subscribers.isEmpty()) {
                ACTIVE.remove(request.cacheKey);
                task = request.task;
                abort = true;
            }
        }
        if (abort) {
            if (task != null) HTTP.remove(task);
            request.transport.cancel();
        }
    }

    private static void complete(Request request, String value) {
        AndroidUtilities.runOnUIThread(() -> {
            ArrayList<Subscriber> subscribers;
            String result = TextUtils.isEmpty(value) || value.length() > 64000 ? null : value;
            synchronized (REQUEST_LOCK) {
                if (ACTIVE.get(request.cacheKey) != request) return;
                ACTIVE.remove(request.cacheKey);
                if (!request.transportKey.equals(transportKey(request.provider))) result = null;
                if (result != null) CACHE.put(request.cacheKey, result);
                subscribers = new ArrayList<>(request.subscribers);
                request.subscribers.clear();
            }
            // A successful system translation also owns a Translator until cancellation.
            if (request.provider == SharedConfig.TRANSLATE_ANDROID) request.transport.cancel();
            // Never call a subscriber while holding the request lock.
            for (Subscriber subscriber : subscribers) {
                subscriber.signal.setOnCancelListener(null);
                if (request.session == SESSIONS.get(request.account) && !subscriber.signal.isCanceled()) subscriber.callback.run(result,
                        result != null ? null : request.failure == null ? "empty" : request.failure);
            }
        });
    }

    private static boolean paused(int provider) {
        return provider >= 0 && provider < PAUSED_UNTIL.length()
                && android.os.SystemClock.elapsedRealtime() < PAUSED_UNTIL.get(provider);
    }

    private static void pause(int provider, long durationMs) {
        if (provider < 0 || provider >= PAUSED_UNTIL.length()) return;
        long until = android.os.SystemClock.elapsedRealtime() + durationMs;
        long previous;
        do {
            previous = PAUSED_UNTIL.get(provider);
            if (previous >= until) return;
        } while (!PAUSED_UNTIL.compareAndSet(provider, previous, until));
    }

    private static final class HttpStatusException extends java.io.IOException {
        final int status;
        final long retryAfterMs;
        final String failure;
        HttpStatusException(int status, String retryAfter) {
            this(status, retryAfter, "HTTP " + status);
        }
        HttpStatusException(int status, String retryAfter, String failure) {
            super("HTTP " + status);
            this.status = status;
            this.failure = failure;
            long delay = 30000;
            if (retryAfter != null) {
                try {
                    delay = Long.parseLong(retryAfter.trim()) * 1000L;
                } catch (NumberFormatException ignored) {
                    try {
                        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat(
                                "EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US);
                        java.util.Date date = format.parse(retryAfter);
                        if (date != null) delay = date.getTime() - System.currentTimeMillis();
                    } catch (java.text.ParseException ignoredDate) {}
                }
            }
            retryAfterMs = Math.max(1000, Math.min(60 * 60 * 1000L, delay));
        }
    }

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

    public static boolean supportsCredentials(int provider) {
        return provider == SharedConfig.TRANSLATE_DEEPL;
    }

    public static boolean hasCredential(int provider) {
        // Rendering settings must not open AndroidKeyStore or decrypt the user's key.
        return supportsCredentials(provider) && preferences().contains("key_" + provider);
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

    /** Worker only. Serialize disk commits independently of transport dispatch. */
    public static synchronized boolean saveCredentials(int provider, String apiKey) {
        if (!supportsCredentials(provider) || Build.VERSION.SDK_INT < 23) return false;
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
                editor.remove("extra_" + provider);
            }
            editor.putLong(REVISION, preferences().getLong(REVISION, 0) + 1);
            boolean saved = editor.commit();
            CACHE.evictAll();
            return saved;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static synchronized String credential(int provider) {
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

    /** Source language may be null or "auto". No implicit provider fallback. */
    public static void translate(int account, int provider, String text, String from, String to,
                                 CancellationSignal signal, Utilities.Callback<String> done) {
        translateDetailed(account, provider, text, from, to, signal, (value, failure) -> done.run(value));
    }

    public static void translateDetailed(int account, int provider, String text, String from, String to,
                                         CancellationSignal signal, DetailedCallback done) {
        if (signal.isCanceled()) return;
        if (account < 0 || account >= SESSIONS.length() || TextUtils.isEmpty(text) || text.length() > 16000 || !OriGramTranslationLanguages.supports(provider, to)) {
            AndroidUtilities.runOnUIThread(() -> { if (!signal.isCanceled()) done.run(null, "invalid"); });
            return;
        }
        // An unsupported detection result can still be translated using the provider's own autodetection.
        final String source = sourceCode(provider, from);
        final String target = OriGramTranslationLanguages.apiCode(provider, to);
        final String transportKey = transportKey(provider);
        final String cacheKey = cacheKey(account, transportKey, source, target, text);
        Subscriber subscriber = new Subscriber(signal, done);
        Request request;
        String existing;
        boolean launch = false;
        final long session;
        synchronized (REQUEST_LOCK) {
            session = SESSIONS.get(account);
            existing = CACHE.get(cacheKey);
            request = ACTIVE.get(cacheKey);
            if (existing == null) {
                if (request == null && ACTIVE.size() < 64) {
                    request = new Request(account, session, cacheKey, transportKey, provider);
                    ACTIVE.put(cacheKey, request);
                    launch = true;
                }
                if (request != null && request.subscribers.size() < 128) {
                    request.subscribers.add(subscriber);
                } else {
                    request = null;
                }
            }
        }
        if (existing != null) {
            AndroidUtilities.runOnUIThread(() -> {
                if (session == SESSIONS.get(account) && !signal.isCanceled()) {
                    boolean current = transportKey.equals(transportKey(provider));
                    done.run(current ? existing : null, current ? null : "changed");
                }
            });
            return;
        }
        if (request == null) {
            AndroidUtilities.runOnUIThread(() -> { if (!signal.isCanceled()) done.run(null, "busy"); });
            return;
        }
        final Request shared = request;
        signal.setOnCancelListener(() -> unsubscribe(shared, subscriber));
        if (launch && session == SESSIONS.get(account) && !shared.transport.isCanceled()) {
            start(account, provider, text, source, target, shared);
        }
    }

    private static void start(int account, int provider, String text, String source, String target, Request request) {
        CancellationSignal signal = request.transport;
        Utilities.Callback<String> finish = value -> complete(request, value);
        if (provider == SharedConfig.TRANSLATE_TELEGRAM) {
            TLMethod_messages_translateText req = new TLMethod_messages_translateText();
            req.flags = 2;
            TLRPC.TL_textWithEntities sample = new TLRPC.TL_textWithEntities();
            sample.text = text;
            req.text.add(sample);
            req.to_lang = target;
            int requestId = ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                String result = null;
                if (response instanceof TLGen_messages_TranslatedText) {
                    var items = ((TLGen_messages_TranslatedText) response).result;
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
                Runnable task = () -> {
                    if (signal.isCanceled()) return;
                    if (paused(provider) || !request.transportKey.equals(transportKey(provider))) {
                        request.failure = paused(provider) ? "paused" : "changed";
                        finish.run(null);
                        return;
                    }
                    String result = null;
                    try {
                        if (provider == SharedConfig.TRANSLATE_GOOGLE) {
                            result = google(text, source, target, signal);
                        } else if (provider == SharedConfig.TRANSLATE_YANDEX) {
                            result = yandex(text, source, target, signal);
                        } else if (provider == SharedConfig.TRANSLATE_MICROSOFT) {
                            result = microsoft(text, source, target, signal);
                        } else if (provider == SharedConfig.TRANSLATE_DEEPL) {
                            String secret = credential(provider);
                            // A missing/unreadable saved key must not silently switch to a different transport.
                            if (!request.transportKey.equals(transportKey(provider))) {
                                result = null;
                            } else if (!TextUtils.isEmpty(secret)) {
                                result = official(provider, text, source, target, secret, signal);
                            } else if (!preferences().contains("key_" + provider)) {
                                result = deepLPublic(text, source, target, signal);
                            }
                        }
                    } catch (HttpStatusException error) {
                        request.failure = error.failure;
                        if (error.status == 429 || error.status == 503 || "google-verification".equals(error.failure)) {
                            pause(provider, error.retryAfterMs);
                        }
                    } catch (java.net.SocketTimeoutException error) {
                        request.failure = "timeout";
                    } catch (java.net.UnknownHostException error) {
                        request.failure = "dns";
                    } catch (javax.net.ssl.SSLException error) {
                        request.failure = "tls";
                    } catch (org.json.JSONException error) {
                        request.failure = "response";
                    } catch (java.io.IOException error) {
                        request.failure = "network";
                    } catch (Exception error) {
                        request.failure = "unknown";
                    }
                    finish.run(result);
                };
                synchronized (REQUEST_LOCK) {
                    if (ACTIVE.get(request.cacheKey) != request || signal.isCanceled()) return;
                    request.task = task;
                    HTTP.execute(task);
                }
            } catch (java.util.concurrent.RejectedExecutionException busy) {
                request.failure = "busy";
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
        // Google App response format, as used by Exteraless. Unofficial, availability may change.
        // Identify OriGram honestly; never retry a denied request with an impersonated user agent.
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
            int left = 0, right = part.length();
            while (left < right && Character.isWhitespace(part.charAt(left))) left++;
            while (right > left && Character.isWhitespace(part.charAt(right - 1))) right--;
            if (left == right) {
                translated.append(part);
                start = end;
                continue;
            }
            String url = "https://translate.google.com/translate_a/single?dj=1&client=at&dt=t&otf=2&ie=UTF-8&oe=UTF-8&sl="
                    + Uri.encode(googleLanguage(from)) + "&tl=" + Uri.encode(googleLanguage(to)) + "&q=" + Uri.encode(part.substring(left, right));
            JSONObject response = new JSONObject(http(url, null, new String[]{"Accept", "application/json"},
                    new String[]{"User-Agent", "OriGram"}, signal, "application/json; charset=UTF-8", true));
            JSONArray sentences = response.getJSONArray("sentences");
            StringBuilder output = new StringBuilder();
            for (int i = 0; i < sentences.length(); i++) {
                JSONObject sentence = sentences.getJSONObject(i);
                if (sentence.has("trans") && !sentence.isNull("trans")) {
                    output.append(sentence.getString("trans"));
                }
            }
            String clean = output.toString().trim();
            if (clean.isEmpty()) throw new org.json.JSONException("Missing translation");
            translated.append(part, 0, left).append(clean).append(part, right, part.length());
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
        return null;
    }

    // Public consumer endpoints; no user account, embedded service secret or paid API key.
    private static final String YANDEX_ID = java.util.UUID.randomUUID().toString().replace("-", "");
    private static String yandex(String text, String from, String to, CancellationSignal signal) throws Exception {
        String url = "https://translate.yandex.net/api/v1/tr.json/translate?srv=android&id=" + YANDEX_ID + "-0-0";
        String body = "text=" + Uri.encode(text) + "&lang=" + Uri.encode("auto".equals(from) ? to : from + "-" + to);
        JSONObject result = new JSONObject(http(url, body, null, null, signal, "application/x-www-form-urlencoded; charset=UTF-8"));
        if (result.optInt("code") != 200) return null;
        return result.getJSONArray("text").getString(0);
    }

    // Edge page-translation endpoint; unofficial, no embedded key or bearer token.
    // The old /translate/auth endpoint was retired. Do not retry denied requests.
    private static String microsoft(String text, String from, String to, CancellationSignal signal) throws Exception {
        if (signal.isCanceled()) return null;
        String url = "https://edge.microsoft.com/translate/translatetext?isEnterpriseClient=false&to="
                + Uri.encode(to) + "&from=" + Uri.encode("auto".equals(from) ? "" : from);
        JSONArray result = new JSONArray(http(url, new JSONArray().put(text).toString(),
                new String[]{"Accept", "application/json"}, null, signal));
        if (result.length() != 1) throw new org.json.JSONException("Unexpected translation count");
        return result.getJSONObject(0).getJSONArray("translations").getJSONObject(0).getString("text");
    }

    private static String deepLPublic(String text, String from, String to, CancellationSignal signal) throws Exception {
        if (signal.isCanceled()) return null;
        String target = "ZH-HANS".equals(to) ? "zh-CN" : "ZH-HANT".equals(to) ? "zh-TW" : to;
        String source = "ZH-HANS".equals(from) ? "zh-CN" : "ZH-HANT".equals(from) ? "zh-TW" : from;
        // The library performs a synchronous request on our bounded worker pool.
        // Cancellation discards late results; the library controls its own transport.
        String result = app.nekogram.translator.DeepLTranslator.getInstance().translate(text, source, target).translation;
        return signal.isCanceled() ? null : result;
    }

    private static String http(String url, String body, String[] header, String[] extra, CancellationSignal signal) throws Exception {
        return http(url, body, header, extra, signal, "application/json; charset=UTF-8");
    }

    private static String http(String url, String body, String[] header, String[] extra, CancellationSignal signal, String contentType) throws Exception {
        return http(url, body, header, extra, signal, contentType, false);
    }

    private static boolean googleTranslationUrl(URL url) {
        String host = url.getHost();
        return "https".equalsIgnoreCase(url.getProtocol())
                && (url.getPort() == -1 || url.getPort() == 443)
                && url.getUserInfo() == null && url.getRef() == null
                && ("translate.googleapis.com".equalsIgnoreCase(host) || "translate.google.com".equalsIgnoreCase(host))
                && "/translate_a/single".equals(url.getPath());
    }

    private static boolean googleVerificationUrl(URL url) {
        String host = url.getHost().toLowerCase(java.util.Locale.ROOT);
        String path = url.getPath();
        return ("google.com".equals(host) || host.endsWith(".google.com")
                || "googleapis.com".equals(host) || host.endsWith(".googleapis.com"))
                && ("/sorry".equals(path) || path.startsWith("/sorry/"));
    }

    private static String http(String url, String body, String[] header, String[] extra, CancellationSignal signal,
                               String contentType, boolean googleRedirects) throws Exception {
        URL current = new URL(url);
        // Only the credential-free Google GET may follow a tightly scoped translation redirect.
        boolean allowRedirects = googleRedirects && body == null && googleTranslationUrl(current);
        for (int redirects = 0; ; redirects++) {
            if (signal.isCanceled()) return "";
            HttpURLConnection connection = (HttpURLConnection) current.openConnection();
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
                    connection.setRequestProperty("Content-Type", contentType);
                    connection.setDoOutput(true);
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(body.getBytes(StandardCharsets.UTF_8));
                    }
                }
                int status = connection.getResponseCode();
                if (allowRedirects && (status == 301 || status == 302 || status == 303 || status == 307 || status == 308)) {
                    String location = connection.getHeaderField("Location");
                    String retryAfter = connection.getHeaderField("Retry-After");
                    if (TextUtils.isEmpty(location)) throw new HttpStatusException(status, retryAfter, "redirect-missing");
                    URL next;
                    try {
                        next = new URL(current, location);
                    } catch (java.net.MalformedURLException invalid) {
                        throw new HttpStatusException(status, retryAfter, "redirect-missing");
                    }
                    // Do not request CAPTCHA/consent pages or forward text outside the translation API.
                    if (googleVerificationUrl(next)) throw new HttpStatusException(status, retryAfter, "google-verification");
                    if (!googleTranslationUrl(next)) throw new HttpStatusException(status, retryAfter, "redirect-blocked");
                    if (redirects >= 2 || current.toExternalForm().equals(next.toExternalForm())) {
                        throw new HttpStatusException(status, retryAfter, "redirect-loop");
                    }
                    current = next;
                    continue;
                }
                if (status != 200) throw new HttpStatusException(status, connection.getHeaderField("Retry-After"));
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
                signal.setOnCancelListener(null);
                connection.disconnect();
            }
        }
    }
}
