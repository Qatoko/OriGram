package org.telegram.messenger.utils;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.util.AtomicFile;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Bounded, local-only history of copies originating in OriGram.
 * The keyboard's own clipboard history is not available to the app.
 * Plain copies occupy a slot but only their digest is retained.
 */
public final class OriGramRichClipboard {
    // Estimated heap budget: UTF-16 content plus map/entry/string overhead.
    private static final int MAX_HISTORY_BYTES = 1024 * 1024;
    private static final int ENTRY_OVERHEAD_BYTES = 256;
    private static final int MAX_ENTRY_CHARS = (MAX_HISTORY_BYTES - ENTRY_OVERHEAD_BYTES) / 2 - 44;
    private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private static final int IV_BYTES = 12;
    private static final String KEY_ALIAS = "origram_rich_clipboard_v1";
    private static final String FILE_NAME = "rich_clipboard_v1.enc";
    private static final Object LOCK = new Object();
    private static final Pattern RICH_TAG = Pattern.compile(
            "<(?:b|strong|i|em|u|s|strike|del|a|spoiler|code|pre|blockquote|animated-emoji|h[1-6]|ol|ul|li|table|details|sup|sub|mark)(?:\\s|>)",
            Pattern.CASE_INSENSITIVE);
    private static final LinkedHashMap<String, Entry> history = new LinkedHashMap<>();
    // Exact text index: keyboard input remains O(1) even with thousands of short copies.
    private static final HashMap<String, Entry> richByPlain = new HashMap<>();
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "OriGramRichClipboard");
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private static boolean started;
    private static boolean loaded;
    private static boolean diskEnabled;
    private static boolean dirty;
    private static boolean saving;
    private static boolean pendingEvicted;
    private static Context appContext;

    private OriGramRichClipboard() {}

    private static final class Entry {
        final String digest;
        final String plain;
        final String html;
        final boolean ambiguous;
        final byte[] nativeData;
        final long nativeUserId;

        Entry(String digest, String plain, String html, boolean ambiguous, byte[] nativeData, long nativeUserId) {
            this.digest = digest;
            this.plain = plain;
            this.html = html;
            this.ambiguous = ambiguous;
            this.nativeData = nativeData;
            this.nativeUserId = nativeUserId;
        }

        int size() {
            return ENTRY_OVERHEAD_BYTES + 2 * (digest.length() + (plain == null ? 0 : plain.length() + html.length()))
                    + (nativeData == null ? 0 : nativeData.length);
        }
    }

    public static void warmUp(Context context) {
        if (context == null) return;
        synchronized (LOCK) {
            if (started) return;
            started = true;
            appContext = context.getApplicationContext();
            worker.execute(OriGramRichClipboard::load);
        }
    }

    // Called only after a successful native clipboard write. Never logs copied text.
    public static void remember(Context context, CharSequence plain, String html) {
        remember(context, plain, html, null, 0);
    }

    public static void remember(Context context, CharSequence plain, String html, byte[] nativeData, long nativeUserId) {
        if (plain == null || plain.length() == 0 || plain.length() > MAX_ENTRY_CHARS) return;
        try {
            warmUp(context);
            String raw = plain.toString();
            String digest = Base64.encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)),
                    Base64.NO_WRAP);
            boolean fitsText = html != null && html.length() <= MAX_ENTRY_CHARS - raw.length();
            if (!fitsText || nativeUserId == 0 || nativeData != null
                    && nativeData.length > MAX_HISTORY_BYTES - ENTRY_OVERHEAD_BYTES - 2 * (digest.length() + raw.length() + html.length())) {
                nativeData = null;
                nativeUserId = 0;
            }
            boolean rich = fitsText && (nativeData != null || RICH_TAG.matcher(html).find());
            Entry entry = new Entry(digest, rich ? raw : null, rich ? html : null, false, nativeData, nativeUserId);
            synchronized (LOCK) {
                put(history, entry);
                boolean evicted = trim(history);
                rebuildIndexLocked();
                if (!loaded && evicted) pendingEvicted = true;
                dirty = true;
                scheduleSaveLocked();
            }
        } catch (Exception ignored) {
            // Clipboard copy must remain usable even when the optional history fails.
        }
    }

    private static void put(LinkedHashMap<String, Entry> entries, Entry entry) {
        Entry old = entries.remove(entry.digest);
        if (old != null && entry.html != null
                && (old.ambiguous || !TextUtils.equals(old.html, entry.html) || old.nativeUserId != entry.nativeUserId)) {
            entry = new Entry(entry.digest, entry.plain, entry.html, true, entry.nativeData, entry.nativeUserId);
        }
        entries.put(entry.digest, entry);
    }

    private static boolean trim(LinkedHashMap<String, Entry> entries) {
        long bytes = 0;
        for (Entry entry : entries.values()) bytes += entry.size();
        boolean evicted = false;
        while (bytes > MAX_HISTORY_BYTES) {
            String key = entries.keySet().iterator().next();
            bytes -= entries.remove(key).size();
            evicted = true;
        }
        return evicted;
    }

    private static void rebuildIndexLocked() {
        richByPlain.clear();
        for (Entry entry : history.values()) {
            if (entry.plain != null) richByPlain.put(entry.plain, entry);
        }
    }

    /**
     * Only inspect the Android clipboard after an exact history hit. Ordinary input
     * does not cause clipboard reads, HTML parsing or disk I/O.
     */
    public static Spannable restore(Context context, CharSequence text) {
        if (text == null || text.length() == 0 || text.length() > MAX_ENTRY_CHARS) return null;
        if (text.length() == 1 && text.charAt(0) < 128) return null;
        Entry match;
        synchronized (LOCK) {
            if (richByPlain.isEmpty()) return null;
            match = richByPlain.get(text instanceof String ? text : text.toString());
        }
        if (match == null) return null;

        String html = match.ambiguous ? null : match.html;
        try {
            ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = manager == null ? null : manager.getPrimaryClip();
            if (clip != null && clip.getItemCount() == 1
                    && TextUtils.equals(clip.getItemAt(0).getText(), text)) {
                // A matching current clip is authoritative, including a plain copy.
                html = clip.getItemAt(0).getHtmlText();
            }
        } catch (Exception ignored) {
            // A restricted system clipboard does not invalidate local history.
        }
        if (html == null || html.length() > MAX_ENTRY_CHARS || !RICH_TAG.matcher(html).find()) return null;

        try {
            Spannable parsed = CopyUtilities.fromHTML(html, text);
            if (parsed == null || parsed.length() < text.length()) return null;
            // Android's HTML parser can append paragraph line breaks and decode
            // repeated spaces as NBSP. Keep the keyboard's exact original text.
            for (int i = 0; i < text.length(); i++) {
                char decoded = parsed.charAt(i);
                char original = text.charAt(i);
                if (decoded != original && !(decoded == '\u00a0' && original == ' ')) return null;
            }
            for (int i = text.length(); i < parsed.length(); i++) {
                if (parsed.charAt(i) != '\n') return null;
            }
            SpannableStringBuilder result = new SpannableStringBuilder(text.toString());
            TextUtils.copySpansFrom(parsed, 0, text.length(), Object.class, result, 0);
            return result.getSpans(0, result.length(), Object.class).length == 0 ? null : result;
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Explicit paste uses the current clip; an IME history paste may use an unambiguous older copy. */
    public static byte[] readNative(Context context, long userId, CharSequence keyboardText) {
        if (userId == 0) return null;
        try {
            Entry match = null;
            if (keyboardText != null) {
                if (keyboardText.length() <= 1 || keyboardText.length() > MAX_ENTRY_CHARS) return null;
                synchronized (LOCK) {
                    match = richByPlain.get(keyboardText.toString());
                }
                if (match == null || match.nativeData == null || match.nativeUserId != userId) return null;
            }
            ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = manager == null ? null : manager.getPrimaryClip();
            if (keyboardText == null) {
                if (clip == null || clip.getItemCount() != 1 || clip.getItemAt(0).getText() == null) return null;
                synchronized (LOCK) {
                    match = richByPlain.get(clip.getItemAt(0).getText().toString());
                }
                if (match == null || match.nativeData == null || match.nativeUserId != userId) return null;
            }
            if (clip != null && clip.getItemCount() == 1 && TextUtils.equals(match.plain, clip.getItemAt(0).getText())) {
                return TextUtils.equals(match.html, clip.getItemAt(0).getHtmlText()) ? match.nativeData : null;
            }
            return keyboardText != null && !match.ambiguous ? match.nativeData : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static AtomicFile file() {
        return new AtomicFile(new File(appContext.getNoBackupFilesDir(), FILE_NAME));
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    private static void load() {
        LinkedHashMap<String, Entry> stored = new LinkedHashMap<>();
        boolean available = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && appContext != null;
        if (available) {
            try {
                byte[] encrypted;
                try (FileInputStream in = file().openRead();
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        if (out.size() + count > MAX_FILE_BYTES) throw new IllegalStateException();
                        out.write(buffer, 0, count);
                    }
                    encrypted = out.toByteArray();
                } catch (java.io.FileNotFoundException absent) {
                    if (file().getBaseFile().exists()
                            || new File(file().getBaseFile().getPath() + ".bak").exists()) throw absent;
                    encrypted = null;
                }
                if (encrypted != null) {
                    if (encrypted.length <= IV_BYTES + 16) throw new IllegalStateException();
                    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, encrypted, 0, IV_BYTES));
                    JSONArray array = new JSONArray(new String(
                            cipher.doFinal(encrypted, IV_BYTES, encrypted.length - IV_BYTES), StandardCharsets.UTF_8));
                    // Sanity bound derived from the minimum per-entry cost, not a user-facing count limit.
                    if (array.length() > MAX_HISTORY_BYTES / ENTRY_OVERHEAD_BYTES) throw new IllegalStateException();
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject object = array.getJSONObject(i);
                        String digest = object.getString("d");
                        String plain = object.optString("p", null);
                        String html = object.optString("h", null);
                        if (digest.length() != 44 || ((plain == null) != (html == null))
                                || (plain != null && (plain.length() > MAX_ENTRY_CHARS
                                || html.length() > MAX_ENTRY_CHARS - plain.length()))) {
                            throw new IllegalStateException();
                        }
                        byte[] nativeData = null;
                        long nativeUserId = object.optLong("u", 0);
                        String encoded = object.optString("n", "");
                        if (nativeUserId != 0 && plain != null && !encoded.isEmpty() && encoded.length() <= MAX_HISTORY_BYTES * 2) {
                            nativeData = Base64.decode(encoded, Base64.NO_WRAP);
                            if (nativeData.length > MAX_HISTORY_BYTES - ENTRY_OVERHEAD_BYTES - 2 * (digest.length() + plain.length() + html.length())) {
                                nativeData = null;
                            }
                        }
                        if (nativeData == null) nativeUserId = 0;
                        put(stored, new Entry(digest, plain, html, object.optBoolean("a"), nativeData, nativeUserId));
                    }
                    trim(stored);
                }
            } catch (Exception ignored) {
                // Do not overwrite an unreadable history (e.g. unavailable Keystore).
                stored.clear();
                available = false;
            }
        }
        synchronized (LOCK) {
            if (available && !pendingEvicted) {
                for (Entry entry : history.values()) put(stored, entry);
                trim(stored);
                history.clear();
                history.putAll(stored);
            }
            rebuildIndexLocked();
            loaded = true;
            diskEnabled = available;
            scheduleSaveLocked();
        }
    }

    private static void scheduleSaveLocked() {
        if (!loaded || !diskEnabled || !dirty || saving) return;
        saving = true;
        worker.execute(OriGramRichClipboard::saveLoop);
    }

    private static void saveLoop() {
        for (;;) {
            List<Entry> snapshot;
            synchronized (LOCK) {
                if (!dirty || !diskEnabled) {
                    saving = false;
                    return;
                }
                dirty = false;
                snapshot = new ArrayList<>(history.values());
            }
            try {
                JSONArray array = new JSONArray();
                for (Entry entry : snapshot) {
                    JSONObject object = new JSONObject();
                    object.put("d", entry.digest);
                    if (entry.plain != null) {
                        object.put("p", entry.plain);
                        object.put("h", entry.html);
                        object.put("a", entry.ambiguous);
                        if (entry.nativeData != null) {
                            object.put("n", Base64.encodeToString(entry.nativeData, Base64.NO_WRAP));
                            object.put("u", entry.nativeUserId);
                        }
                    }
                    array.put(object);
                }
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, key());
                byte[] iv = cipher.getIV();
                byte[] encrypted = cipher.doFinal(array.toString().getBytes(StandardCharsets.UTF_8));
                if (iv.length != IV_BYTES || iv.length + encrypted.length > MAX_FILE_BYTES) {
                    throw new IllegalStateException();
                }
                AtomicFile target = file();
                FileOutputStream out = null;
                try {
                    out = target.startWrite();
                    out.write(iv);
                    out.write(encrypted);
                    target.finishWrite(out);
                    out = null;
                } finally {
                    if (out != null) target.failWrite(out);
                }
            } catch (Exception ignored) {
                synchronized (LOCK) {
                    diskEnabled = false;
                    saving = false;
                }
                return;
            }
        }
    }
}
