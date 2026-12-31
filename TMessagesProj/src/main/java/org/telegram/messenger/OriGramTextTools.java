package org.telegram.messenger;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure transformations. Never re-encode path, values, fragments or retained fields. */
public final class OriGramTextTools {
    private OriGramTextTools() {}

    /** Settings demonstration: only text affected by the distorted-text filter. */
    public static final String ZALGO_SAMPLE = "O\u0326r\u0365\u033b\u032ai\u030b\u0325G\u0314\u0342\u0345r\u036a\u0364\u0324\u032da\u0309\u0320m\u0369\u0352\u031c\u0348";

    private static final Pattern TRACKER = Pattern.compile(
            "utm_(source|medium|campaign|term|content|id|source_platform|creative_format|marketing_tactic)|gclid|dclid|fbclid|msclkid|yclid|gbraid|wbraid|mc_cid|mc_eid");
    private static final Pattern SENSITIVE = Pattern.compile(
            "auth|token|key|signature|signed|sig$|^sig|hmac|hash|secret|pass|session|oauth|login|invite|redirect|return_url|callback|referrer|nonce|credential|policy|expires|payment|checkout|x-amz-|x-goog-|^code$|^state$|^jwt$|^sso$|^s$|^h$|^url$|^next$|^continue$|^access$|^ticket$|^proof$");

    private static boolean hostMatches(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    /** Ambiguous parameter names are removed only on known public sharing URLs. */
    private static boolean isTracker(String host, String path, String key) {
        if (TRACKER.matcher(key).matches()) return true;
        if ("si".equals(key) && (hostMatches(host, "youtube.com") || host.equals("youtu.be"))) {
            return host.equals("youtu.be") && path.matches("/[A-Za-z0-9_-]{11}/?")
                    || hostMatches(host, "youtube.com") && (path.equals("/watch")
                    || path.matches("/(?:shorts|live|embed)/[A-Za-z0-9_-]{11}/?"));
        }
        if (hostMatches(host, "instagram.com")
                && ("igsh".equals(key) || "igshid".equals(key))) {
            return path.matches("/(?:p|reels?|tv|stories)/[^/]+(?:/[^/]+)?/?");
        }
        if (hostMatches(host, "open.spotify.com") && "si".equals(key)) {
            return path.matches("/(?:intl-[a-zA-Z-]+/)?(?:track|album|playlist|artist|episode|show)/[A-Za-z0-9]+/?");
        }
        return false;
    }

    public static String cleanUrl(String raw) {
        if (raw == null || raw.length() > 16384 || raw.indexOf('?') < 0 ||
                !(raw.regionMatches(true, 0, "https://", 0, 8) || raw.regionMatches(true, 0, "http://", 0, 7))) return raw;
        URI uri;
        try {
            uri = URI.create(raw);
        } catch (IllegalArgumentException invalid) {
            return raw;
        }
        String host = uri.getHost(), query = uri.getRawQuery();
        if (host == null || query == null || uri.getRawUserInfo() != null || query.indexOf(';') >= 0) return raw;
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".") || host.equals("telesco.pe") || host.endsWith(".telesco.pe") || host.equals("t.me") || host.endsWith(".t.me") || host.equals("telegram.me")
                || host.endsWith(".telegram.me") || host.equals("telegram.org") || host.endsWith(".telegram.org")
                || host.equals("telegram.dog") || host.endsWith(".telegram.dog") || host.equals("tg.dev")
                || SENSITIVE.matcher((host + uri.getPath()).toLowerCase(Locale.ROOT)).find()
                || uri.getPath().startsWith("/+") || uri.getPath().startsWith("/joinchat/")
                || uri.getFragment() != null && SENSITIVE.matcher(uri.getFragment().toLowerCase(Locale.ROOT)).find()) return raw;
        String[] parts = query.split("&", -1);
        StringBuilder kept = new StringBuilder(query.length());
        boolean changed = false;
        for (String part : parts) {
            int eq = part.indexOf('=');
            String key = (eq < 0 ? part : part.substring(0, eq)).toLowerCase(Locale.ROOT);
            if (key.isEmpty() || key.indexOf('%') >= 0 || SENSITIVE.matcher(key).find()) return raw;
            if (eq > 0 && isTracker(host, uri.getPath(), key)) {
                changed = true;
            } else {
                if (kept.length() > 0) kept.append('&');
                kept.append(part);
            }
        }
        if (!changed) return raw;
        int fragment = raw.indexOf('#');
        return raw.substring(0, raw.indexOf('?')) + (kept.length() == 0 ? "" : "?" + kept)
                + (fragment < 0 ? "" : raw.substring(fragment));
    }

    /** Excessive combining runs, including densely decorated adjacent Latin, Greek or Cyrillic letters. */
    public static int nextRun(CharSequence text, int start) {
        for (int i = start + 1, n = text.length(); i + 2 < n; i++) {
            if (!decorative(text.charAt(i))) continue;
            char base = text.charAt(i - 1);
            if (!supportedDecorativeBase(base)) continue;
            int end = i + 1;
            while (end < n && decorative(text.charAt(end))) end++;
            int count = end - i;
            if (count >= 5 || count >= 3 && denseDecoratedNeighbors(text, i - 1, end)) return i;
            i = end - 1;
        }
        return -1;
    }

    /** Short runs qualify only within a cluster of decorated letters, not in isolation.
     * Inspect at most two neighboring letters on each side; preserve ordinary diacritics. */
    private static boolean denseDecoratedNeighbors(CharSequence text, int base, int end) {
        int decorated = 1, strong = 1;
        int previous = base;
        for (int step = 0; step < 2; step++) {
            int p = previous - 1;
            while (p >= 0 && decorative(text.charAt(p))) p--;
            int marks = previous - p - 1;
            if (marks < 2 || p < 0 || !supportedDecorativeBase(text.charAt(p))) break;
            decorated++;
            if (marks >= 3) strong++;
            previous = p;
        }
        int next = end;
        for (int step = 0; step < 2 && next < text.length(); step++) {
            if (!supportedDecorativeBase(text.charAt(next))) break;
            int p = next + 1;
            while (p < text.length() && decorative(text.charAt(p))) p++;
            int marks = p - next - 1;
            if (marks < 2) break;
            decorated++;
            if (marks >= 3) strong++;
            next = p;
        }
        return decorated >= 3 && strong >= 2;
    }

    private static boolean supportedDecorativeBase(char c) {
        // Keep ordinary script-specific shaping intact. Include extended
        // Latin, Greek and Cyrillic letters rather than arbitrary letters.
        return Character.isLetter(c) && (c <= 0x052f
                || c >= 0x1c80 && c <= 0x1c8f
                || c >= 0x1d00 && c <= 0x1dbf
                || c >= 0x1e00 && c <= 0x1fff
                || c >= 0x2c60 && c <= 0x2c7f
                || c >= 0xa640 && c <= 0xa69f
                || c >= 0xa720 && c <= 0xa7ff
                || c >= 0xab30 && c <= 0xab6f);
    }

    public static boolean decorative(char c) {
        // Do not swallow grapheme joiners, keycaps, variation selectors,
        // emoji modifiers, or marks belonging to other writing systems.
        if (c == 0x034f || c == 0x20e3) return false;
        if (!(c >= 0x0300 && c <= 0x036f
                || c >= 0x1ab0 && c <= 0x1aff
                || c >= 0x1dc0 && c <= 0x1dff
                || c >= 0x20d0 && c <= 0x20ff
                || c >= 0xfe20 && c <= 0xfe2f)) return false;
        int type = Character.getType(c);
        return type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }
}
