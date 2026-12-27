package org.telegram.ui.Components;

import android.os.CancellationSignal;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/** Whole-message translation with validated, UTF-16 entity boundaries. */
public final class OriGramTranslationMarkup {
    private OriGramTranslationMarkup() {}

    public static boolean supports(String text, List<TLRPC.MessageEntity> entities) {
        if (entities == null || entities.isEmpty()) return true;
        if (text == null || text.isEmpty() || text.length() > 16000 || entities.size() > 100) return false;
        for (TLRPC.MessageEntity e : entities) {
            if (e == null || !supported(e) || e.offset < 0 || e.length <= 0 || e.offset > text.length()
                    || e.length > text.length() - e.offset || !validBoundary(text, e.offset)
                    || !validBoundary(text, e.offset + e.length)) return false;
        }
        return true;
    }

    /** Slice complete entities; never clip an entity or a surrogate pair. */
    static TLRPC.TL_textWithEntities slice(TLRPC.TL_textWithEntities source, int start, int end) {
        if (source == null || start < 0 || end <= start || end > source.text.length()
                || !validBoundary(source.text, start) || !validBoundary(source.text, end)
                || !supports(source.text, source.entities)) return null;
        TLRPC.TL_textWithEntities result = new TLRPC.TL_textWithEntities();
        result.text = source.text.substring(start, end);
        for (TLRPC.MessageEntity entity : source.entities) {
            int a = entity.offset, b = a + entity.length;
            if (b <= start || a >= end) continue;
            if (a < start || b > end) return null;
            TLRPC.MessageEntity shifted = copy(entity);
            if (shifted == null) return null;
            shifted.offset -= start;
            result.entities.add(shifted);
        }
        return result;
    }

    /** Expected complete draft after replacing a selection, without mutating input entities. */
    static TLRPC.TL_textWithEntities replaceRange(TLRPC.TL_textWithEntities source, int start, int end,
                                                  TLRPC.TL_textWithEntities replacement) {
        if (slice(source, start, end) == null || replacement == null
                || replacement.text == null || replacement.text.isEmpty()
                || !supports(replacement.text, replacement.entities)) return null;
        int delta = replacement.text.length() - (end - start);
        if (source.text.length() + delta > 16000) return null;
        TLRPC.TL_textWithEntities result = new TLRPC.TL_textWithEntities();
        result.text = source.text.substring(0, start) + replacement.text + source.text.substring(end);
        for (TLRPC.MessageEntity entity : source.entities) {
            if (entity.offset >= start && entity.offset < end) continue;
            TLRPC.MessageEntity shifted = copy(entity);
            if (shifted == null) return null;
            if (entity.offset >= end) shifted.offset += delta;
            result.entities.add(shifted);
        }
        for (TLRPC.MessageEntity entity : replacement.entities) {
            TLRPC.MessageEntity shifted = copy(entity);
            if (shifted == null) return null;
            shifted.offset += start;
            result.entities.add(shifted);
        }
        if (!supports(result.text, result.entities)) return null;
        org.telegram.messenger.MediaDataController.sortEntities(result.entities);
        return result;
    }

    /** Include formatting in cache identity; text alone is insufficient after formatting-only edits. */
    public static String identity(String text, List<TLRPC.MessageEntity> entities) {
        if (entities == null || entities.isEmpty()) return text;
        StringBuilder out = new StringBuilder("markup-v1:").append(text.length()).append(':').append(text);
        for (TLRPC.MessageEntity e : entities) {
            if (e == null) {
                out.append(":null");
                continue;
            }
            out.append(':').append(e.getClass().getName()).append(':').append(e.offset).append(':')
                    .append(e.length).append(':').append(e.flags).append(':').append(e.collapsed);
            appendField(out, e.url);
            appendField(out, e.language);
        }
        return out.toString();
    }

    private static void appendField(StringBuilder out, String field) {
        if (field == null) out.append(":-1:");
        else out.append(':').append(field.length()).append(':').append(field);
    }

    public static void translate(int account, int provider, String text, List<TLRPC.MessageEntity> entities,
                                 String from, String to, CancellationSignal signal,
                                 Utilities.Callback<TLRPC.TL_textWithEntities> done) {
        if (signal.isCanceled()) return;
        if (entities == null || entities.isEmpty()) {
            OriGramTranslationEngine.translate(account, provider, text, from, to, signal, value -> {
                TLRPC.TL_textWithEntities result = null;
                if (value != null && !value.isEmpty()) {
                    result = new TLRPC.TL_textWithEntities();
                    result.text = value;
                }
                done.run(result);
            });
            return;
        }
        Prepared prepared = prepare(text, entities);
        // Google's plain-text endpoint chunks at 800 UTF-16 units. Do not split markers.
        if (prepared == null || (provider == SharedConfig.TRANSLATE_GOOGLE && prepared.encoded.length() > 800)) {
            done.run(null);
            return;
        }
        OriGramTranslationEngine.translate(account, provider, prepared.encoded, from, to, signal, value -> {
            TLRPC.TL_textWithEntities result = prepared.restore(value);
            // Do not keep a successful HTTP response that cannot be restored as formatted text.
            if (value != null && result == null) OriGramTranslationEngine.invalidate(account, provider, prepared.encoded, from, to);
            done.run(result);
        });
    }

    static Prepared prepare(String text, List<TLRPC.MessageEntity> entities) {
        if (!supports(text, entities) || entities == null || entities.isEmpty()) return null;
        String prefix = "⟦OG:";
        while (text.contains(prefix)) prefix += "X";
        ArrayList<TLRPC.MessageEntity> copies = new ArrayList<>();
        TreeMap<Integer, ArrayList<Integer>> boundaries = new TreeMap<>();
        for (int i = 0; i < entities.size(); i++) {
            TLRPC.MessageEntity source = entities.get(i);
            TLRPC.MessageEntity copy = copy(source);
            if (copy == null) return null;
            copies.add(copy);
            boundaries.computeIfAbsent(source.offset, ignored -> new ArrayList<>()).add(2 * i);
            boundaries.computeIfAbsent(source.offset + source.length, ignored -> new ArrayList<>()).add(2 * i + 1);
        }
        StringBuilder encoded = new StringBuilder();
        int cursor = 0;
        for (java.util.Map.Entry<Integer, ArrayList<Integer>> entry : boundaries.entrySet()) {
            encoded.append(text, cursor, entry.getKey());
            for (int id : entry.getValue()) encoded.append(prefix).append(id).append('⟧');
            cursor = entry.getKey();
        }
        encoded.append(text, cursor, text.length());
        if (encoded.length() > 16000) return null;
        return new Prepared(text, encoded.toString(), prefix, copies);
    }

    private static boolean validBoundary(String text, int offset) {
        return offset == 0 || offset == text.length() || !Character.isLowSurrogate(text.charAt(offset))
                || !Character.isHighSurrogate(text.charAt(offset - 1));
    }

    private static boolean style(TLRPC.MessageEntity e) {
        return e instanceof TLRPC.TL_messageEntityBold || e instanceof TLRPC.TL_messageEntityItalic
                || e instanceof TLRPC.TL_messageEntityUnderline || e instanceof TLRPC.TL_messageEntityStrike
                || e instanceof TLRPC.TL_messageEntitySpoiler || e instanceof TLRPC.TL_messageEntityBlockquote
                || e instanceof TLRPC.TL_messageEntityTextUrl;
    }

    private static boolean supported(TLRPC.MessageEntity e) {
        return style(e) || e instanceof TLRPC.TL_messageEntityUrl || e instanceof TLRPC.TL_messageEntityCode
                || e instanceof TLRPC.TL_messageEntityPre || e instanceof TLRPC.TL_messageEntityMention
                || e instanceof TLRPC.TL_messageEntityHashtag || e instanceof TLRPC.TL_messageEntityBotCommand
                || e instanceof TLRPC.TL_messageEntityEmail || e instanceof TLRPC.TL_messageEntityPhone
                || e instanceof TLRPC.TL_messageEntityCashtag;
    }

    private static TLRPC.MessageEntity copy(TLRPC.MessageEntity e) {
        TLRPC.MessageEntity n;
        if (e instanceof TLRPC.TL_messageEntityBold) n = new TLRPC.TL_messageEntityBold();
        else if (e instanceof TLRPC.TL_messageEntityItalic) n = new TLRPC.TL_messageEntityItalic();
        else if (e instanceof TLRPC.TL_messageEntityUnderline) n = new TLRPC.TL_messageEntityUnderline();
        else if (e instanceof TLRPC.TL_messageEntityStrike) n = new TLRPC.TL_messageEntityStrike();
        else if (e instanceof TLRPC.TL_messageEntitySpoiler) n = new TLRPC.TL_messageEntitySpoiler();
        else if (e instanceof TLRPC.TL_messageEntityBlockquote) n = new TLRPC.TL_messageEntityBlockquote();
        else if (e instanceof TLRPC.TL_messageEntityTextUrl) n = new TLRPC.TL_messageEntityTextUrl();
        else if (e instanceof TLRPC.TL_messageEntityUrl) n = new TLRPC.TL_messageEntityUrl();
        else if (e instanceof TLRPC.TL_messageEntityCode) n = new TLRPC.TL_messageEntityCode();
        else if (e instanceof TLRPC.TL_messageEntityPre) n = new TLRPC.TL_messageEntityPre();
        else if (e instanceof TLRPC.TL_messageEntityMention) n = new TLRPC.TL_messageEntityMention();
        else if (e instanceof TLRPC.TL_messageEntityHashtag) n = new TLRPC.TL_messageEntityHashtag();
        else if (e instanceof TLRPC.TL_messageEntityBotCommand) n = new TLRPC.TL_messageEntityBotCommand();
        else if (e instanceof TLRPC.TL_messageEntityEmail) n = new TLRPC.TL_messageEntityEmail();
        else if (e instanceof TLRPC.TL_messageEntityPhone) n = new TLRPC.TL_messageEntityPhone();
        else if (e instanceof TLRPC.TL_messageEntityCashtag) n = new TLRPC.TL_messageEntityCashtag();
        else return null;
        n.offset = e.offset;
        n.length = e.length;
        n.flags = e.flags;
        n.collapsed = e.collapsed;
        n.url = e.url;
        n.language = e.language;
        return n;
    }

    static final class Prepared {
        final String source, encoded, prefix;
        final ArrayList<TLRPC.MessageEntity> entities;
        Prepared(String source, String encoded, String prefix, ArrayList<TLRPC.MessageEntity> entities) {
            this.source = source; this.encoded = encoded; this.prefix = prefix; this.entities = entities;
        }

        TLRPC.TL_textWithEntities restore(String value) {
            if (value == null || value.isEmpty() || value.length() > 64000) return null;
            int[] offsets = new int[entities.size() * 2];
            Arrays.fill(offsets, -1);
            StringBuilder plain = new StringBuilder();
            int cursor = 0;
            while (cursor < value.length()) {
                int next = value.indexOf(prefix, cursor);
                if (next < 0) { plain.append(value, cursor, value.length()); break; }
                plain.append(value, cursor, next);
                int end = value.indexOf('⟧', next + prefix.length());
                if (end < 0 || end - next - prefix.length() > 3) return null;
                String number = value.substring(next + prefix.length(), end);
                int id;
                try { id = Integer.parseInt(number); } catch (NumberFormatException e) { return null; }
                if (id < 0 || id >= offsets.length || offsets[id] != -1 || !number.equals(Integer.toString(id))) return null;
                offsets[id] = plain.length();
                cursor = end + 1;
            }
            String translated = plain.toString();
            if (translated.isEmpty()) return null;
            TLRPC.TL_textWithEntities result = new TLRPC.TL_textWithEntities();
            result.text = translated;
            for (int i = 0; i < entities.size(); i++) {
                TLRPC.MessageEntity original = entities.get(i);
                int start = offsets[2 * i], end = offsets[2 * i + 1];
                if (start < 0 || end <= start || !validBoundary(translated, start) || !validBoundary(translated, end)) return null;
                if (!style(original) && !source.substring(original.offset, original.offset + original.length)
                        .equals(translated.substring(start, end))) return null;
                TLRPC.MessageEntity restored = copy(original);
                restored.offset = start;
                restored.length = end - start;
                result.entities.add(restored);
            }
            // Do not accept newly crossing spans (Telegram supports nesting, not crossing).
            for (int i = 0; i < result.entities.size(); i++) {
                TLRPC.MessageEntity a = result.entities.get(i);
                for (int j = i + 1; j < result.entities.size(); j++) {
                    TLRPC.MessageEntity b = result.entities.get(j);
                    int ae = a.offset + a.length, be = b.offset + b.length;
                    if ((a.offset < b.offset && b.offset < ae && ae < be)
                            || (b.offset < a.offset && a.offset < be && be < ae)) return null;
                }
            }
            result.entities.sort((a, b) -> a.offset != b.offset ? Integer.compare(a.offset, b.offset) : Integer.compare(b.length, a.length));
            return result;
        }
    }
}
