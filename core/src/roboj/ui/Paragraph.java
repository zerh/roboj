package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import roboj.platform.Texts;

/** Texto partido en líneas que recuerda qué letras van en cada una. Lo usa {@link TextArea}. */
final class Paragraph {
    record Line(int start, int end) {}

    final String text;
    final List<Line> lines = new ArrayList<>();
    private final Texts texts;
    private final Font font;

    Paragraph(Texts texts, String text, Font font, float width) {
        this.texts = texts;
        this.text = text;
        this.font = font;
        int from = 0;
        while (true) {
            int newline = text.indexOf('\n', from), end = newline < 0 ? text.length() : newline;
            wrap(from, end, width);
            if (newline < 0) break;
            from = newline + 1;
        }
    }

    private void wrap(int from, int end, float width) {
        int start = from;
        while (true) {
            int fit = end;
            if (texts.width(text.substring(start, end), font) > width) {
                int low = start + 1, high = end;
                while (low < high) {
                    int middle = (low + high + 1) >>> 1;
                    if (texts.width(text.substring(start, middle), font) <= width) low = middle;
                    else high = middle - 1;
                }
                fit = low;
                int space = text.lastIndexOf(' ', fit);
                if (space > start && fit < end) fit = Math.min(end, space + 1);
                else if (fit > start + 1 && Character.isLowSurrogate(text.charAt(fit))) fit--;
            }
            lines.add(new Line(start, fit));
            if (fit >= end) return;
            start = fit;
        }
    }

    int lineOf(int index) {
        for (int i = lines.size() - 1; i >= 0; i--) if (index >= lines.get(i).start) return i;
        return 0;
    }

    float xOf(int index) {
        Line l = lines.get(lineOf(index));
        return texts.width(text.substring(l.start, Math.min(index, l.end)), font);
    }

    /** Última posición del cursor en la línea. El final de una línea partida ya pertenece a la siguiente. */
    int lastOf(Line l) {
        return l.end < text.length() && l.end > l.start && text.charAt(l.end) != '\n' ? l.end - 1 : l.end;
    }

    /** Letra más cercana a {@code x} en esa línea. */
    int indexAt(int line, float x) {
        Line l = lines.get(Math.max(0, Math.min(lines.size() - 1, line)));
        int best = l.start;
        float distance = Float.MAX_VALUE;
        int last = lastOf(l);
        for (int i = l.start; i <= last; i++) {
            float d = Math.abs(texts.width(text.substring(l.start, i), font) - x);
            if (d < distance) {
                distance = d;
                best = i;
            }
        }
        return best;
    }
}
