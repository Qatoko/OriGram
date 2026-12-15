package org.telegram.messenger;
import java.io.IOException;
public final class OriGramIconSvgTest {
    private static int n;
    private static void check(String xml, boolean valid) throws Exception {
        boolean result;
        try { OriGramIconSvg.validate(xml); result = true; } catch (IOException e) { result = false; }
        if (result != valid) throw new AssertionError(xml);
        n++;
    }
    private static String wrap(String body) { return "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'>" + body + "</svg>"; }
    public static void main(String[] args) throws Exception {
        check(wrap("<path d='M1 1L12 12' stroke='#000000' fill='none'/>"), true);
        check(wrap("<g><circle cx='12' cy='12' r='8'/></g>"), true);
        check(wrap("<image href='https://example.com/i.png'/>"), false);
        check(wrap("<path fill='url(#x)'/>"), false);
        check(wrap("<script>test</script>"), false);
        check("<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>" + wrap("&x;"), false);
        check(wrap("<svg width='24' height='24'/>"), false);
        check(wrap("<path onclick='x'/>"), false);
        check(wrap("<rect width='9999' height='2'/>"), false);
        check(wrap("<animate attributeName='r'/>"), false);
        check(wrap("<g>".repeat(17)+"</g>".repeat(17)), false);
        check(wrap("<path/>".repeat(257)), false);
        check(wrap("<?x hi?>"), false);
        check(wrap("<path d='" + "1".repeat(17000) + "'/>"), false);
        check(wrap("<path d='M1 1L999999 12'/>"), false);
        check(wrap("<path d='M1 1LNaN 12'/>"), false);
        System.out.println(n + " SVG validator tests passed");
    }
}
