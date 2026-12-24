package roboj.ui;

import java.util.function.Supplier;

/** Multi-line text field. Grows with its content; limit it with {@code max-height}. */
public class TextArea extends Field<TextArea> {
    private Paragraph paragraph;
    private float paragraphWidth = -1, scroll;
    private Font paragraphFont;

    public TextArea(String placeholder) {
        super(placeholder);
    }

    /** A hint that changes with the signals it reads, such as the language. */
    public TextArea(Supplier<String> placeholder) {
        super(placeholder);
    }

    @Override boolean isMultiline() { return true; }

    @Override
    String typeName() {
        return "TextArea";
    }

    @Override
    void edited() {
        invalidate();
    }

    private Paragraph paragraph() {
        return paragraph(innerW());
    }

    private Paragraph paragraph(float width) {
        Font f = style.font();
        if (paragraph == null || !paragraph.text.equals(value) || paragraphWidth != width || !f.equals(paragraphFont)) {
            paragraph = new Paragraph(ui.platform.texts(), value, f, width);
            paragraphWidth = width;
            paragraphFont = f;
        }
        return paragraph;
    }

    @Override
    int vertical(int direction) {
        Paragraph p = paragraph();
        int line = p.lineOf(caret) + direction;
        if (line < 0) return 0;
        if (line >= p.lines.size()) return value.length();
        return p.indexAt(line, p.xOf(caret));
    }

    @Override
    int lineEdge(int direction) {
        Paragraph p = paragraph();
        Paragraph.Line l = p.lines.get(p.lineOf(caret));
        return direction < 0 ? l.start() : p.lastOf(l);
    }

    @Override
    int indexAt(float px, float py) {
        return paragraph().indexAt((int) Math.floor((py - insetY() + scroll) / lineHeight()), px - insetX());
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = paragraph(contentW).lines.size() * lineHeight();
    }

    @Override
    void paintContent(Canvas c) {
        boolean focused = ui.focused == this;
        if (focused && ui.nativeInput) return;
        Font f = style.font();
        Paragraph p = paragraph();
        float lh = lineHeight(), height = innerH();
        int caretLine = p.lineOf(caret);
        if (focused) {
            if (caretLine * lh < scroll) scroll = caretLine * lh;
            if ((caretLine + 1) * lh > scroll + height) scroll = (caretLine + 1) * lh - height;
        }
        scroll = Math.max(0, Math.min(scroll, p.lines.size() * lh - height));
        c.save();
        c.clipRoundRect(insetX() - 1, insetY(), innerW() + 2, height, 0);
        c.translate(insetX(), insetY() - scroll);
        if (value.isEmpty()) c.text(placeholder(), 0, lh / 2 + f.size() * 0.355f, f, ui.theme.color("--muted"));
        int from = Math.min(caret, anchor), to = Math.max(caret, anchor);
        for (int i = 0; i < p.lines.size(); i++) {
            Paragraph.Line l = p.lines.get(i);
            float top = i * lh;
            if (top + lh < scroll || top > scroll + height) continue;
            if (focused && from < to && from <= l.end() && to > l.start()) {
                float a = ui.textWidth(value.substring(l.start(), Math.max(l.start(), from)), f);
                float b = ui.textWidth(value.substring(l.start(), Math.min(l.end(), to)), f);
                c.fillRect(a, top, Math.max(4, b - a), lh, selectionColor());
            }
            c.text(value.substring(l.start(), l.end()), 0, top + lh / 2 + f.size() * 0.355f, f, textColor());
        }
        if (focused && caretVisible()) c.fillRect(p.xOf(caret) - 0.5f, caretLine * lh + lh / 2 - f.size() * 0.65f, 1.6f, f.size() * 1.3f, ui.theme.color("--primary"));
        c.restore();
    }
}
