import org.telegram.messenger.OriGramFontPolicy;
public class OriGramFontPolicyTest {
    static int checks;
    static void mapped(String path, String family, int weight, boolean italic) {
        var f = OriGramFontPolicy.resolve(path);
        if (f == null || !family.equals(f.family) || f.weight != weight || f.italic != italic) throw new AssertionError(path);
        checks++;
    }
    static void unchanged(String path) {
        if (OriGramFontPolicy.resolve(path) != null) throw new AssertionError(path);
        checks++;
    }
    public static void main(String[] args) {
        mapped("fonts/rmedium.ttf", "sans-serif", 500, false);
        mapped("fonts/rmediumitalic.ttf", "sans-serif", 500, true);
        mapped("fonts/ritalic.ttf", "sans-serif", 400, true);
        mapped("fonts/rextrabold.ttf", "sans-serif", 800, false);
        mapped("fonts/rcondensedbold.ttf", "sans-serif-condensed", 700, false);
        mapped("fonts/rmono.ttf", "monospace", 400, false);
        for (String p : new String[]{null, "", "fonts/rmono_var.ttf", "fonts/mw_bold.ttf", "fonts/mw_bolditalic.ttf", "fonts/num.otf", "fonts/gram.ttf", "fonts/emoji.ttf", "custom/rmedium.ttf", "fonts/RMEDIUM.ttf", "fonts/unknown.ttf"}) unchanged(p);
        System.out.println("Font mapping: " + checks + " checks passed");
    }
}
