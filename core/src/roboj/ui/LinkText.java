package roboj.ui;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;

/** People write links that {@link URI} does not accept, such as {@code irc://irc.libera.chat/##java}. */
final class LinkText {
    private static final String NEVER = " \"<>\\^`{|}";

    private LinkText() {}

    /** Null if it is not a link. */
    static URI read(String text) {
        if (text == null) return null;
        try {
            return new URI(clean(text.trim()));
        } catch (URISyntaxException e) {
            return null;
        }
    }

    /** What cannot go in a link is written as {@code %23}, and {@link URI#getFragment} gives it back as it was. */
    private static String clean(String text) {
        int fragment = text.indexOf('#');
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean wrong = c < ' ' || NEVER.indexOf(c) >= 0 || c == '#' && i != fragment || c == '%' && !escaped(text, i);
            if (wrong) for (byte b : String.valueOf(c).getBytes(StandardCharsets.UTF_8)) out.append(String.format("%%%02X", b));
            else out.append(c);
        }
        return out.toString();
    }

    private static boolean escaped(String text, int at) {
        return at + 2 < text.length() && Character.digit(text.charAt(at + 1), 16) >= 0 && Character.digit(text.charAt(at + 2), 16) >= 0;
    }
}
