package org.telegram.messenger;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Deliberately small static SVG subset for user-supplied icon files. */
public final class OriGramIconSvg {
    private static final Set<String> ELEMENTS = new HashSet<>(Arrays.asList(
            "svg", "g", "path", "rect", "circle", "ellipse", "line", "polyline", "polygon"));
    private static final Set<String> ATTRS = new HashSet<>(Arrays.asList(
            "viewBox", "width", "height", "x", "y", "x1", "x2", "y1", "y2", "cx", "cy", "r", "rx", "ry",
            "d", "points", "fill", "fill-rule", "fill-opacity", "stroke", "stroke-width", "stroke-linecap",
            "stroke-linejoin", "stroke-opacity", "opacity"));
    private OriGramIconSvg() {}

    /** No external references, CSS, animation, nested SVGs, entities or unbounded geometry. */
    public static void validate(String xml) throws IOException {
        if (xml == null || xml.length() > 131072 || xml.contains("<!") || xml.contains("&") || xml.contains("\u0000"))
            throw new IOException("Unsupported SVG document");
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            org.xml.sax.XMLReader reader = factory.newSAXParser().getXMLReader();
            reader.setEntityResolver((publicId, systemId) -> { throw new SAXException("External entity"); });
            DefaultHandler handler = new DefaultHandler() {
                int depth, elements;
                @Override public void startElement(String uri, String local, String qualified, Attributes attrs) throws SAXException {
                    if (++depth > 16 || ++elements > 256 || !ELEMENTS.contains(local)
                            || !"http://www.w3.org/2000/svg".equals(uri)
                            || !local.equals(qualified) || (depth == 1) != "svg".equals(local) || attrs.getLength() > 32)
                        throw new SAXException("Unsupported SVG element");
                    for (int i = 0; i < attrs.getLength(); i++) {
                        String key = attrs.getLocalName(i), value = attrs.getValue(i);
                        if (!attrs.getURI(i).isEmpty() || !ATTRS.contains(key) || value.length() > 16384
                                || value.contains("(") || value.contains(":") || value.contains("%"))
                            throw new SAXException("Unsupported SVG attribute");
                        if ("width".equals(key) || "height".equals(key)) dimension(value);
                        if ("d".equals(key) || "points".equals(key)) {
                            if (!value.matches("[MmZzLlHhVvCcSsQqTtAa0-9.,+\\- \\t\\r\\n]+"))
                                throw new SAXException("Unsupported SVG path data");
                            java.util.regex.Matcher numbers = java.util.regex.Pattern.compile("[-+]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)").matcher(value);
                            int count = 0;
                            while (numbers.find()) {
                                if (++count > 2048 || Math.abs(Double.parseDouble(numbers.group())) > 4096)
                                    throw new SAXException("SVG geometry out of range");
                            }
                        }
                        if ("viewBox".equals(key)) {
                            String[] parts = value.split(" ", -1);
                            if (depth != 1 || parts.length != 4 || !"0".equals(parts[0]) || !"0".equals(parts[1]))
                                throw new SAXException("Unsupported SVG viewBox");
                            dimension(parts[2]); dimension(parts[3]);
                        }
                    }
                    if (depth == 1 && attrs.getValue("viewBox") == null &&
                            (attrs.getValue("width") == null || attrs.getValue("height") == null))
                        throw new SAXException("Missing SVG dimensions");
                }
                @Override public void endElement(String uri, String local, String qualified) { depth--; }
                @Override public void characters(char[] ch, int start, int length) throws SAXException {
                    for (int i = start; i < start + length; i++) if (!Character.isWhitespace(ch[i]))
                        throw new SAXException("Unsupported SVG text");
                }
                @Override public void processingInstruction(String target, String data) throws SAXException {
                    throw new SAXException("Unsupported SVG instruction");
                }
            };
            reader.setContentHandler(handler);
            reader.setErrorHandler(handler);
            reader.parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) { throw new IOException("Unsupported SVG icon", e); }
    }

    private static void dimension(String value) throws SAXException {
        if (!value.matches("[0-9]{1,4}(\\.[0-9]{1,4})?")) throw new SAXException("Invalid SVG dimension");
        float n = Float.parseFloat(value);
        if (n < 1 || n > 1024) throw new SAXException("SVG dimension out of range");
    }
}
