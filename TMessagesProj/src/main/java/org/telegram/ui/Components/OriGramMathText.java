package org.telegram.ui.Components;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Detect explicit arithmetic, using the existing bounded composer evaluator. */
public final class OriGramMathText {
    private static final Pattern CANDIDATE = Pattern.compile(
            "(?<![\\p{L}\\p{N}_@.,:/+−-])(?:\\(|[+−-]?\\d)[\\d.,() +−*/×÷^%\\-\\u00a0\\u202f]{0,255}=?");
    private static final Pattern EXPLICIT = Pattern.compile("[×÷*^]|[ \\u00a0\\u202f][+−/%-][ \\u00a0\\u202f]|=$");
    private static final Pattern AMBIGUOUS = Pattern.compile("\\d[./-]\\d+[./-]\\d|\\d[ \\u00a0\\u202f]+\\d");

    public static final class Match {
        public final int start, end;
        public final String result;
        Match(int start, int end, String result) {
            this.start = start;
            this.end = end;
            this.result = result;
        }
    }

    public static ArrayList<Match> find(CharSequence text) {
        ArrayList<Match> results = new ArrayList<>();
        if (text == null) return results;
        Matcher matcher = CANDIDATE.matcher(text);
        while (matcher.find() && results.size() < 32) {
            int start = matcher.start(), end = matcher.end();
            while (end > start && (Character.isWhitespace(text.charAt(end - 1)) || Character.isSpaceChar(text.charAt(end - 1)))) end--;
            if (end <= start) continue;
            // Do not match the first piece of a longer mathematical token or a URL.
            if (end < text.length() && (Character.isDigit(text.charAt(end)) || "_@:/".indexOf(text.charAt(end)) >= 0)) continue;
            String candidate = text.subSequence(start, end).toString().replace('\u00a0', ' ').replace('\u202f', ' ');
            if (!EXPLICIT.matcher(candidate).find() || AMBIGUOUS.matcher(candidate).find()) continue;
            String value = OriGramComposerCalculator.evaluate(candidate);
            if (value != null) results.add(new Match(start, end, value));
        }
        return results;
    }

    private OriGramMathText() {}
}
