package roboj.desktop;

import java.awt.font.FontRenderContext;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import roboj.ui.Font;

/** Inter, la fuente incluida, con las del sistema como respaldo para emojis y otros alfabetos. */
final class Fonts {
    private Fonts() {}

    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private static final java.awt.Font REGULAR = load("Regular", 0), SEMIBOLD = load("SemiBold", 1), BOLD = load("Bold", 1);
    private static final Map<Font, java.awt.Font> CACHE = new HashMap<>();
    private static final Map<String, Float> WIDTHS = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Float> e) {
            return size() > 6000;
        }
    };

    private static java.awt.Font load(String name, int fallbackStyle) {
        try (InputStream in = Fonts.class.getResourceAsStream("/roboj/fonts/Inter-" + name + ".otf")) {
            return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in);
        } catch (Exception e) {
            return new java.awt.Font(java.awt.Font.SANS_SERIF, fallbackStyle, 1);
        }
    }

    static java.awt.Font awt(Font f) {
        return CACHE.computeIfAbsent(f, k -> (k.weight() >= 650 ? BOLD : k.weight() >= 550 ? SEMIBOLD : REGULAR).deriveFont(k.size()));
    }

    static float width(String text, Font f) {
        if (text.isEmpty()) return 0;
        return WIDTHS.computeIfAbsent(f.size() + "/" + f.weight() + "/" + text,
                k -> (float) awt(f).getStringBounds(text, CONTEXT).getWidth());
    }
}
