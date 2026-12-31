package org.telegram.messenger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only explicit currency amounts, never bare numbers. Independent of Android views. */
public final class OriGramCurrencyText {
    private static final String AMOUNT = "(?:\\d{1,3}(?:[ \\u00a0\\u202f]\\d{3})+(?:[.,]\\d{1,2})?|\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?|\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?|\\d{1,15}(?:[.,]\\d{1,2})?)";
    private static final String CODE = "(?:USD|EUR|RUB|GBP|JPY|CNY|CHF|KZT|UZS|TRY|CAD|AUD|INR|BYN|UAH|PLN|SEK|NOK|DKK|HKD|AED|KRW|SGD|THB|BRL|AMD|GEL|AZN|KGS|TJS|\\$|€|₽|£|¥|₸|₹|₺|₩|руб(?:\\.|лей|ля)?|доллар(?:ов|а)?|евро)";
    private static final Pattern MONEY = Pattern.compile(
            "(?<![\\p{L}\\p{N}_@.,])(?:(" + CODE + ")[ \\u00a0\\u202f]*(" + AMOUNT + ")|(" + AMOUNT + ")[ \\u00a0\\u202f]*(" + CODE + "))(?![\\p{L}\\p{N}_]|[.,]\\d)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public static final class Match {
        public final int start, end;
        public final BigDecimal amount;
        public final String code;

        Match(int start, int end, BigDecimal amount, String code) {
            this.start = start;
            this.end = end;
            this.amount = amount;
            this.code = code;
        }
    }

    public static ArrayList<Match> find(CharSequence text) {
        ArrayList<Match> result = new ArrayList<>();
        if (text == null || text.length() == 0) return result;
        Matcher matcher = MONEY.matcher(text);
        while (matcher.find() && result.size() < 64) {
            String prefix = matcher.group(1);
            String raw = prefix != null ? matcher.group(2) : matcher.group(3);
            String code = currency(prefix != null ? prefix : matcher.group(4));
            if (code == null) continue;
            try {
                BigDecimal amount = number(raw);
                if (amount.signum() >= 0 && amount.precision() <= 17) {
                    result.add(new Match(matcher.start(), matcher.end(), amount, code));
                }
            } catch (NumberFormatException ignored) {}
        }
        return result;
    }

    static BigDecimal number(String raw) {
        String s = raw.replace(" ", "").replace("\u00a0", "").replace("\u202f", "");
        int comma = s.lastIndexOf(','), dot = s.lastIndexOf('.');
        int separator = Math.max(comma, dot);
        if (separator >= 0 && s.length() - separator - 1 <= 2) {
            String whole = s.substring(0, separator).replace(",", "").replace(".", "");
            return new BigDecimal(whole + "." + s.substring(separator + 1));
        }
        return new BigDecimal(s.replace(",", "").replace(".", ""));
    }

    private static String currency(String raw) {
        if (raw == null) return null;
        switch (raw.toUpperCase(Locale.ROOT)) {
            case "$": return "USD";
            case "€": case "ЕВРО": return "EUR";
            case "₽": case "РУБ": case "РУБ.": case "РУБЛЯ": case "РУБЛЕЙ": return "RUB";
            case "£": return "GBP";
            case "¥": return null; // ambiguous JPY / CNY: require an explicit code
            case "₸": return "KZT";
            case "₹": return "INR";
            case "₺": return "TRY";
            case "₩": return "KRW";
            case "ДОЛЛАР": case "ДОЛЛАРА": case "ДОЛЛАРОВ": return "USD";
            default: return raw.toUpperCase(Locale.ROOT);
        }
    }

    private OriGramCurrencyText() {}
}
