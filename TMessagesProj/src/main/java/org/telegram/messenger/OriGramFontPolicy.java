package org.telegram.messenger;

/** Explicit allowlist: custom and specialist fonts must keep their original assets. */
public final class OriGramFontPolicy {
    private OriGramFontPolicy() {}
    public static final class Face {
        public final String family;
        public final int weight;
        public final boolean italic;
        Face(String family, int weight, boolean italic) {
            this.family = family; this.weight = weight; this.italic = italic;
        }
    }
    public static Face resolve(String path) {
        if (path == null) return null;
        return switch (path) {
            case "fonts/rmedium.ttf" -> new Face("sans-serif", 500, false);
            case "fonts/rmediumitalic.ttf" -> new Face("sans-serif", 500, true);
            case "fonts/ritalic.ttf" -> new Face("sans-serif", 400, true);
            case "fonts/rextrabold.ttf" -> new Face("sans-serif", 800, false);
            case "fonts/rcondensedbold.ttf" -> new Face("sans-serif-condensed", 700, false);
            case "fonts/rmono.ttf" -> new Face("monospace", 400, false);
            default -> null;
        };
    }
}
