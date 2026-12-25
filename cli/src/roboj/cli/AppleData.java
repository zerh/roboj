package roboj.cli;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/** What Apple's tools write, JSON or property lists, as maps, lists, texts, numbers and booleans. */
final class AppleData {
    private final String text;
    private int at;

    private AppleData(String text) {
        this.text = text;
    }

    static Object json(String text) throws IOException {
        AppleData d = new AppleData(text);
        try {
            return d.value();
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw new IOException("Could not read what Xcode answered", e);
        }
    }

    /** The one in {@code path}, or null if any step is missing. */
    static Object at(Object data, String... path) {
        for (String key : path) data = data instanceof Map<?, ?> m ? m.get(key) : null;
        return data;
    }

    static String text(Object data, String... path) {
        return at(data, path) instanceof String s ? s : "";
    }

    private char next() {
        while (Character.isWhitespace(text.charAt(at))) at++;
        return text.charAt(at);
    }

    private Object value() {
        char c = next();
        if (c == '{') {
            Map<String, Object> out = new LinkedHashMap<>();
            at++;
            while (next() != '}') {
                String key = string();
                next();
                at++; // :
                out.put(key, value());
                if (next() == ',') at++;
            }
            at++;
            return out;
        }
        if (c == '[') {
            List<Object> out = new ArrayList<>();
            at++;
            while (next() != ']') {
                out.add(value());
                if (next() == ',') at++;
            }
            at++;
            return out;
        }
        if (c == '"') return string();
        int from = at;
        while (at < text.length() && ",]} \t\r\n".indexOf(text.charAt(at)) < 0) at++;
        String word = text.substring(from, at);
        return switch (word) {
            case "true" -> true;
            case "false" -> false;
            case "null" -> null;
            default -> Double.valueOf(word);
        };
    }

    private String string() {
        StringBuilder b = new StringBuilder();
        for (at++; text.charAt(at) != '"'; at++) {
            char c = text.charAt(at);
            if (c != '\\') {
                b.append(c);
                continue;
            }
            char e = text.charAt(++at);
            if (e == 'u') {
                b.append((char) Integer.parseInt(text.substring(at + 1, at + 5), 16));
                at += 4;
            } else {
                b.append(e == 'n' ? '\n' : e == 't' ? '\t' : e == 'r' ? '\r' : e == 'b' ? '\b' : e == 'f' ? '\f' : e);
            }
        }
        at++;
        return b.toString();
    }

    /** A property list written as XML. */
    static Object plist(String xml) throws IOException {
        int from = xml.indexOf("<?xml"), to = xml.lastIndexOf("</plist>");
        if (from < 0 || to < from) throw new IOException("Could not read what Xcode answered");
        try {
            var builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
            // Its DTD is on the internet, and it is not needed.
            builder.setEntityResolver((id, system) -> new InputSource(new StringReader("")));
            builder.setErrorHandler(null);
            byte[] bytes = xml.substring(from, to + "</plist>".length()).getBytes(StandardCharsets.UTF_8);
            return node(children(builder.parse(new ByteArrayInputStream(bytes)).getDocumentElement()).getFirst());
        } catch (Exception e) {
            throw new IOException("Could not read what Xcode answered", e);
        }
    }

    private static Object node(Element e) {
        switch (e.getTagName()) {
            case "dict" -> {
                Map<String, Object> out = new LinkedHashMap<>();
                List<Element> all = children(e);
                for (int i = 0; i + 1 < all.size(); i += 2) out.put(all.get(i).getTextContent(), node(all.get(i + 1)));
                return out;
            }
            case "array" -> {
                return new ArrayList<>(children(e).stream().map(AppleData::node).toList());
            }
            case "true" -> {
                return true;
            }
            case "false" -> {
                return false;
            }
            default -> {
                return e.getTextContent();
            }
        }
    }

    private static List<Element> children(Element e) {
        List<Element> out = new ArrayList<>();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element x) out.add(x);
        return out;
    }
}
