package org.telegram.messenger;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Explicit physical units; conversion is entirely local. */
public final class OriGramUnitText {
    private static final Pattern PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}_.,@/+-])([+\\-−]?\\d{1,12}(?:[.,]\\d{1,6})?)[ \\u00a0\\u202f]*(°[ \\u00a0]?[CFСФ]|km/h|км/ч|mph|km|км|cm|см|mm|мм|kg|кг|lbs?|oz|mi|ft|inch(?:es)?|дюйм(?:а|ов)?|миль|мили|миля|фут(?:а|ов)?|литр(?:а|ов)?|ml|мл|m|м|g|l|л)(?![\\p{L}\\p{N}_/]|[.,]\\d)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private enum Unit {
        KM("km", 0, 1000), M("m", 0, 1), CM("cm", 0, .01), MM("mm", 0, .001),
        MI("mi", 0, 1609.344), FT("ft", 0, .3048), IN("in", 0, .0254),
        KG("kg", 1, 1), G("g", 1, .001), LB("lb", 1, .45359237), OZ("oz", 1, .028349523125),
        C("°C", 2, 1), F("°F", 2, 1),
        KMH("km/h", 3, 1), MPH("mph", 3, 1.609344),
        L("L", 4, 1), ML("mL", 4, .001), GAL("US gal", 4, 3.785411784);
        final String label; final int group; final double factor;
        Unit(String label, int group, double factor) {
            this.label = label; this.group = group; this.factor = factor;
        }
    }

    public static final class Match {
        public final int start, end;
        private final double value;
        private final Unit unit;
        Match(int start, int end, double value, Unit unit) {
            this.start = start; this.end = end; this.value = value; this.unit = unit;
        }

        public String formatResults() {
            Unit[] targets;
            switch (unit.group) {
                case 0:
                    targets = unit == Unit.KM || unit == Unit.MI ? new Unit[]{Unit.KM, Unit.MI, Unit.M}
                            : new Unit[]{Unit.M, Unit.CM, Unit.FT, Unit.IN}; break;
                case 1: targets = new Unit[]{Unit.KG, Unit.G, Unit.LB, Unit.OZ}; break;
                case 2: targets = new Unit[]{Unit.C, Unit.F}; break;
                case 3: targets = new Unit[]{Unit.KMH, Unit.MPH}; break;
                default: targets = new Unit[]{Unit.L, Unit.ML, Unit.GAL}; break;
            }
            StringBuilder result = new StringBuilder();
            NumberFormat format = NumberFormat.getNumberInstance();
            for (Unit target : targets) {
                if (target == unit) continue;
                double converted = unit.group == 2 ? (unit == Unit.C ? value * 9.0 / 5 + 32 : (value - 32) * 5 / 9)
                        : value * unit.factor / target.factor;
                if (result.length() > 0) result.append('\n');
                format.setMaximumFractionDigits(Math.abs(converted) > 0 && Math.abs(converted) < .01 ? 8 : 3);
                result.append("≈ ").append(format.format(converted)).append(" ").append(target.label);
            }
            return result.toString();
        }
    }

    public static ArrayList<Match> find(CharSequence text) {
        ArrayList<Match> result = new ArrayList<>();
        if (text == null) return result;
        Matcher matcher = PATTERN.matcher(text);
        while (matcher.find() && result.size() < 64) {
            Unit unit = unit(matcher.group(2));
            if (unit == null) continue;
            // Do not interpret the tail of a grouped number as a separate quantity.
            int start = matcher.start();
            if (start >= 2 && Character.isDigit(text.charAt(start - 2)) && Character.isSpaceChar(text.charAt(start - 1))) continue;
            try {
                double value = Double.parseDouble(matcher.group(1).replace(',', '.').replace('−', '-'));
                if (!Double.isNaN(value) && !Double.isInfinite(value)) result.add(new Match(matcher.start(), matcher.end(), value, unit));
            } catch (NumberFormatException ignored) {}
        }
        return result;
    }

    private static Unit unit(String text) {
        switch (text.toLowerCase(Locale.ROOT).replace(" ", "").replace("\u00a0", "")) {
            case "km": case "км": return Unit.KM;
            case "m": case "м": return Unit.M;
            case "cm": case "см": return Unit.CM;
            case "mm": case "мм": return Unit.MM;
            case "mi": case "миля": case "мили": case "миль": return Unit.MI;
            case "ft": case "фут": case "фута": case "футов": return Unit.FT;
            case "inch": case "inches": case "дюйм": case "дюйма": case "дюймов": return Unit.IN;
            case "kg": case "кг": return Unit.KG;
            case "g": case "г": return Unit.G;
            case "lb": case "lbs": return Unit.LB;
            case "oz": return Unit.OZ;
            case "°c": case "°с": return Unit.C;
            case "°f": case "°ф": return Unit.F;
            case "km/h": case "км/ч": return Unit.KMH;
            case "mph": return Unit.MPH;
            case "l": case "л": case "литр": case "литра": case "литров": return Unit.L;
            case "ml": case "мл": return Unit.ML;
            default: return null;
        }
    }
    private OriGramUnitText() {}
}
