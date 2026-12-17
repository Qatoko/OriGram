package org.telegram.messenger;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative lexical inventory of local working-generation references in stored TL data. */
final class OriGramDraftWorkingReferences {
    private static final Pattern WORKING_PATH = Pattern.compile(
            "/origram_draft_work/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})/");
    private static final String PREVIOUS_MEDIA = "||prevMedia|=|";

    private OriGramDraftWorkingReferences() {}

    private static void collectPaths(String value, Set<String> result) {
        Matcher matcher = WORKING_PATH.matcher(value);
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
    }

    static void collect(ByteBuffer blob, Set<String> result, Function<String, byte[]> decodePrevious) {
        // ISO-8859-1 preserves every ASCII path byte, even in otherwise binary
        // TL payloads. Do not advance the SQLite-owned buffer.
        String value = StandardCharsets.ISO_8859_1.decode(blob.duplicate()).toString();
        collectPaths(value, result);
        int from = 0;
        while (true) {
            int marker = value.indexOf(PREVIOUS_MEDIA, from);
            if (marker < 0) return;
            int start = marker + PREVIOUS_MEDIA.length();
            int end = value.indexOf("||", start);
            if (end <= start) {
                throw new IllegalArgumentException("Incomplete previous media reference");
            }
            byte[] previous = decodePrevious.apply(value.substring(start, end));
            if (previous == null || previous.length == 0) {
                throw new IllegalArgumentException("Empty previous media reference");
            }
            collectPaths(new String(previous, StandardCharsets.ISO_8859_1), result);
            // The ending delimiter may also begin the next parameter.
            from = end;
        }
    }
}
