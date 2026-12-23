package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import roboj.platform.Texts;

/** Texto de una o varias líneas. */
public class Text extends Component {
    private String text = "";
    private int maxLines = Integer.MAX_VALUE;
    private List<String> lines = List.of();
    private String key;

    public Text(String text) {
        set(text);
    }

    /** Se actualiza solo cuando cambia un signal que lea {@code text}. */
    public Text(Supplier<String> text) {
        bind(() -> set(text.get()));
    }

    private void set(String next) {
        String value = next == null ? "" : next;
        if (value.equals(text)) return;
        text = value;
        invalidate();
    }

    /** Corta con puntos suspensivos si pasa de {@code n} líneas. */
    public Text maxLines(int n) {
        maxLines = n;
        return this;
    }

    @Override
    String typeName() {
        return "Text";
    }

    private float lineHeight() {
        return style.num(Prop.FONT_SIZE, 16) * style.num(Prop.LINE_HEIGHT, 1.4f);
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        Font f = style.font();
        String k = text + "\0" + availW + f + maxLines;
        if (!k.equals(key)) {
            key = k;
            lines = breakLines(ui.platform.texts(), text, f, availW, maxLines);
        }
        contentW = 0;
        for (String l : lines) contentW = Math.max(contentW, (float) Math.ceil(ui.textWidth(l, f)));
        contentW = Math.min(contentW, availW);
        contentH = lines.size() * lineHeight();
    }

    static List<String> breakLines(Texts texts, String text, Font f, float width, int maxLines) {
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            String line = "";
            for (String word : paragraph.split("(?<= )")) {
                if (texts.width((line + word).stripTrailing(), f) <= width) {
                    line += word;
                    continue;
                }
                if (!line.isEmpty()) out.add(line.stripTrailing());
                line = word;
                // Una palabra más ancha que la línea se parte por letras.
                while (texts.width(line.stripTrailing(), f) > width && line.stripTrailing().length() > 1) {
                    int n = line.length() - 1;
                    while (n > 1 && texts.width(line.substring(0, n), f) > width) n--;
                    if (Character.isHighSurrogate(line.charAt(n - 1)) && n > 1) n--;
                    out.add(line.substring(0, n));
                    line = line.substring(n);
                }
            }
            out.add(line.stripTrailing());
        }
        if (out.size() > maxLines) {
            String last = out.get(maxLines - 1) + "…";
            while (last.length() > 1 && texts.width(last, f) > width) last = last.substring(0, last.length() - 2).stripTrailing() + "…";
            out = new ArrayList<>(out.subList(0, maxLines));
            out.set(maxLines - 1, last);
        }
        return out;
    }

    @Override
    void paintContent(Canvas c) {
        Font f = style.font();
        int color = visual(Prop.COLOR, 0xFF000000);
        float lh = lineHeight(), base = insetY() + lh / 2 + f.size() * 0.355f;
        String align = style.word(Prop.TEXT_ALIGN, "left"), decoration = style.word(Prop.TEXT_DECORATION, "none");
        for (String l : lines) {
            float tw = align.equals("left") && decoration.equals("none") ? 0 : ui.textWidth(l, f);
            float tx = insetX() + switch (align) {
                case "center" -> (innerW() - tw) / 2;
                case "right" -> innerW() - tw;
                default -> 0;
            };
            c.text(l, tx, base, f, color);
            if (decoration.equals("line-through")) c.line(tx, base - f.size() * 0.32f, tx + tw, base - f.size() * 0.32f, 1.3f, color);
            if (decoration.equals("underline")) c.line(tx, base + 3, tx + tw, base + 3, 1, color);
            base += lh;
        }
    }

    @Override
    String role() {
        return tappable() ? "button" : "text";
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText();
        return own.isEmpty() ? text : own;
    }
}
