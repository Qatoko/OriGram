package org.telegram.ui.Components;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure local parser. No JavaScript, scripting engine, clipboard, or network access. */
final class OriGramComposerCalculator {
    private static final MathContext MC = new MathContext(24, RoundingMode.HALF_EVEN);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal LIMIT = new BigDecimal("1e30");
    private static final Pattern CONVERSION = Pattern.compile(
            "^(.+?)\\s*([\\p{L}°][\\p{L}°²³0-9]*)\\s*(?:->|→|\\s+(?:to|in|в)\\s+)\\s*([\\p{L}°][\\p{L}°²³0-9]*)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Map<String, Unit> UNITS = new HashMap<>();

    private static final class Unit {
        final String dimension, label;
        final BigDecimal scale;
        Unit(String dimension, String label, String scale) {
            this.dimension = dimension;
            this.label = label;
            this.scale = new BigDecimal(scale);
        }
    }
    private static void unit(String dimension, String label, String scale, String... aliases) {
        Unit unit = new Unit(dimension, label, scale);
        for (String alias : aliases) UNITS.put(alias, unit);
    }
    static {
        unit("length", "mm", ".001", "mm", "мм");
        unit("length", "cm", ".01", "cm", "см");
        unit("length", "m", "1", "m", "м");
        unit("length", "km", "1000", "km", "км");
        unit("length", "in", ".0254", "in", "inch", "inches", "дюйм", "дюймов");
        unit("length", "ft", ".3048", "ft", "foot", "feet", "фут");
        unit("length", "yd", ".9144", "yd", "ярд");
        unit("length", "mi", "1609.344", "mi", "mile", "миля", "миль");
        unit("mass", "mg", ".001", "mg", "мг");
        unit("mass", "g", "1", "g", "г");
        unit("mass", "kg", "1000", "kg", "кг");
        unit("mass", "t", "1000000", "t", "т");
        unit("mass", "lb", "453.59237", "lb", "lbs", "фунт");
        unit("mass", "oz", "28.349523125", "oz", "унция");
        unit("volume", "ml", ".001", "ml", "мл");
        unit("volume", "l", "1", "l", "liter", "litre", "л");
        unit("volume", "m³", "1000", "m3", "m³", "м3", "м³");
        unit("time", "ms", ".001", "ms", "мс");
        unit("time", "s", "1", "s", "sec", "с", "сек");
        unit("time", "min", "60", "min", "мин");
        unit("time", "h", "3600", "h", "hr", "ч");
        unit("time", "d", "86400", "d", "day", "д", "сут");
        unit("area", "m²", "1", "m2", "m²", "м2", "м²");
        unit("area", "cm²", ".0001", "cm2", "cm²", "см2", "см²");
        unit("area", "km²", "1000000", "km2", "km²", "км2", "км²");
        unit("area", "ha", "10000", "ha", "га");
        unit("data", "B", "1", "b", "byte", "байт", "б");
        unit("data", "kB", "1000", "kb", "кб");
        unit("data", "MB", "1000000", "mb", "мб");
        unit("data", "GB", "1000000000", "gb", "гб");
        unit("data", "TB", "1000000000000", "tb", "тб");
        unit("data", "KiB", "1024", "kib", "киб");
        unit("data", "MiB", "1048576", "mib", "миб");
        unit("data", "GiB", "1073741824", "gib", "гиб");
        unit("data", "TiB", "1099511627776", "tib", "тиб");
        // Temperature handled separately to keep the 5/9 ratio exact.
    }
    private static int temperature(String name) {
        switch (name) {
            case "°c": case "°с": case "celsius": return 1;
            case "°f": case "fahrenheit": return 2;
            case "k": case "к": case "kelvin": return 3;
            default: return 0;
        }
    }
    private static String temperatureLabel(int type) {
        return type == 1 ? "°C" : type == 2 ? "°F" : "K";
    }

    static String evaluate(String source) {
        if (source == null || source.length() > 256 || source.indexOf('\n') >= 0 || source.indexOf('\r') >= 0) return null;
        String s = source.trim().replace('−', '-').replace('×', '*').replace('÷', '/').replace(',', '.');
        if (s.isEmpty()) return null;
        try {
            Matcher match = CONVERSION.matcher(s);
            if (match.matches()) {
                BigDecimal value = new Parser(match.group(1)).parse(false);
                String from = match.group(2).toLowerCase(Locale.ROOT);
                String to = match.group(3).toLowerCase(Locale.ROOT);
                // Reject bit abbreviations rather than confuse them with byte units.
                if (match.group(2).matches("[kKmMgGtT]?b") || match.group(3).matches("[kKmMgGtT]?b")) return null;
                int a = temperature(from), b = temperature(to);
                if (a != 0 || b != 0) {
                    if (a == 0 || b == 0 || a == b) return null;
                    BigDecimal c = a == 2 ? value.subtract(new BigDecimal("32"), MC).multiply(new BigDecimal("5"), MC).divide(new BigDecimal("9"), MC)
                            : a == 3 ? value.subtract(new BigDecimal("273.15"), MC) : value;
                    if (c.compareTo(new BigDecimal("-273.15")) < 0) return null;
                    BigDecimal result = b == 2 ? c.multiply(new BigDecimal("9"), MC).divide(new BigDecimal("5"), MC).add(new BigDecimal("32"), MC)
                            : b == 3 ? c.add(new BigDecimal("273.15"), MC) : c;
                    return display(result) + " " + temperatureLabel(b);
                }
                Unit u = UNITS.get(from), v = UNITS.get(to);
                if (u == null || v == null || u == v || !u.dimension.equals(v.dimension)) return null;
                return display(value.multiply(u.scale, MC).divide(v.scale, MC)) + " " + v.label;
            }
            // A plain number is not an expression and should not clutter the menu.
            if (s.endsWith("=")) s = s.substring(0, s.length() - 1).trim();
            return display(new Parser(s).parse(true));
        } catch (IllegalArgumentException | ArithmeticException e) {
            return null;
        }
    }

    private static BigDecimal checked(BigDecimal n) {
        if (Math.abs((long) n.scale()) > 1000 || n.abs().compareTo(LIMIT) > 0) throw new ArithmeticException();
        return n;
    }
    private static String display(BigDecimal n) {
        n = checked(n).round(new MathContext(14, RoundingMode.HALF_EVEN)).stripTrailingZeros();
        if (n.signum() != 0 && n.scale() > 18) return n.toEngineeringString();
        return n.toPlainString();
    }

    private static final class Parser {
        final String s;
        int pos, depth, operations;
        Parser(String s) { this.s = s; }
        void space() { while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++; }
        boolean take(char ch) {
            space();
            if (pos < s.length() && s.charAt(pos) == ch) { pos++; return true; }
            return false;
        }
        void op() { if (++operations > 64) throw new IllegalArgumentException(); }
        BigDecimal parse(boolean requireOperation) {
            BigDecimal n = expression();
            space();
            if (pos != s.length() || requireOperation && operations == 0) throw new IllegalArgumentException();
            return n;
        }
        BigDecimal expression() {
            BigDecimal n = term();
            while (true) {
                if (take('+')) { op(); n = checked(n.add(term(), MC)); }
                else if (take('-')) { op(); n = checked(n.subtract(term(), MC)); }
                else return n;
            }
        }
        BigDecimal term() {
            BigDecimal n = unary();
            while (true) {
                if (take('*')) { op(); n = checked(n.multiply(unary(), MC)); }
                else if (take('/')) { op(); n = checked(n.divide(unary(), MC)); }
                else return n;
            }
        }
        BigDecimal unary() {
            if (++depth > 20) throw new IllegalArgumentException();
            try {
                if (take('+')) return unary();
                if (take('-')) return unary().negate();
                return power();
            } finally { depth--; }
        }
        BigDecimal power() {
            BigDecimal n = atom();
            if (take('%')) { op(); n = n.divide(HUNDRED, MC); }
            if (take('^')) {
                op();
                int exponent = unary().intValueExact();
                if (Math.abs((long) exponent) > 12 || n.signum() == 0 && exponent <= 0) throw new ArithmeticException();
                n = checked(n.pow(exponent, MC));
            }
            return n;
        }
        BigDecimal atom() {
            if (take('(')) {
                BigDecimal n = expression();
                if (!take(')')) throw new IllegalArgumentException();
                return n;
            }
            space();
            int start = pos;
            boolean dot = false;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c >= '0' && c <= '9') pos++;
                else if (c == '.' && !dot) { dot = true; pos++; }
                else break;
            }
            if (start == pos || pos - start > 32) throw new IllegalArgumentException();
            return checked(new BigDecimal(s.substring(start, pos), MC));
        }
    }
}
