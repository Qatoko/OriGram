package org.telegram.ui.Components;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only explicit, unambiguous zones. Time without a date means today in the source zone. */
public final class OriGramTimeZoneText {
    private static final Pattern TIME = Pattern.compile(
            "(?<![\\p{L}\\p{N}_:/])([01]?\\d|2[0-3]):([0-5]\\d)[ \\u00a0\\u202f]+((?:UTC|GMT)(?:[ \\u00a0]*[+−-](?:0?\\d|1[0-4])(?::[0-5]\\d)?)?|MSK|МСК|[A-Za-z_]+(?:/[A-Za-z_+-]+){1,2})(?![\\p{L}\\p{N}_:/+−-])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern OFFSET = Pattern.compile("(?:UTC|GMT)(?:([+−-])(\\d{1,2})(?::(\\d{2}))?)?", Pattern.CASE_INSENSITIVE);

    public static final class Match {
        public final int start, end;
        private final int hour, minute;
        private final TimeZone zone;

        Match(int start, int end, int hour, int minute, TimeZone zone) {
            this.start = start; this.end = end;
            this.hour = hour; this.minute = minute; this.zone = zone;
        }

        public long instant(long now) {
            Calendar date = new GregorianCalendar(zone);
            date.setTimeInMillis(now);
            int year = date.get(Calendar.YEAR), month = date.get(Calendar.MONTH), day = date.get(Calendar.DAY_OF_MONTH);
            date.clear();
            date.set(year, month, day, hour, minute, 0);
            date.setLenient(false);
            return date.getTimeInMillis();
        }

        public String formatLocal() {
            long now = System.currentTimeMillis();
            try {
                SimpleDateFormat format = new SimpleDateFormat("dd MMM · HH:mm z", Locale.getDefault());
                format.setTimeZone(TimeZone.getDefault());
                return format.format(new Date(instant(now)));
            } catch (IllegalArgumentException ex) {
                return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.OriGramInlineTimeZoneInvalid);
            }
        }
    }

    private static TimeZone zone(String raw) {
        String s = raw.replace(" ", "").replace("\u00a0", "");
        if (s.equalsIgnoreCase("MSK") || s.equalsIgnoreCase("МСК")) return TimeZone.getTimeZone("Europe/Moscow");
        Matcher offset = OFFSET.matcher(s);
        if (offset.matches()) {
            if (offset.group(1) == null) return TimeZone.getTimeZone("GMT");
            int h = Integer.parseInt(offset.group(2));
            int m = offset.group(3) == null ? 0 : Integer.parseInt(offset.group(3));
            if (h > 14 || h == 14 && m != 0 || m > 59) return null;
            return TimeZone.getTimeZone(String.format(Locale.US, "GMT%s%02d:%02d",
                    offset.group(1).equals("+") ? "+" : "-", h, m));
        }
        // TimeZone silently falls back to GMT for unknown names; verify exact ID first.
        for (String id : TimeZone.getAvailableIDs()) {
            if (id.equalsIgnoreCase(s)) return TimeZone.getTimeZone(id);
        }
        return null;
    }

    public static ArrayList<Match> find(CharSequence text) {
        ArrayList<Match> result = new ArrayList<>();
        if (text == null) return result;
        Matcher matcher = TIME.matcher(text);
        while (matcher.find() && result.size() < 32) {
            TimeZone zone = zone(matcher.group(3));
            if (zone != null) result.add(new Match(matcher.start(), matcher.end(),
                    Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)), zone));
        }
        return result;
    }
    private OriGramTimeZoneText() {}
}
