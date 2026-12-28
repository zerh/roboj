package roboj.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Many small drawings in one SVG file, each one in its square, as the tiles of a game. They are asked for by the
 * {@code id} of their group or their outline, so they can change places in the file:
 *
 * <pre>
 * private static final SvgSheet ICONS = new SvgSheet(Svg.of("icons.svg"), 24);
 *
 * new SvgView(ICONS.get("truck"));
 * canvas.fillPath(ICONS.path("star"), color);
 * </pre>
 *
 * What it gives is where it would be if its square were the first one.
 */
public final class SvgSheet {
    private final Svg all;
    private final float side;
    private final Map<String, Svg> pieces = new HashMap<>();
    private final Map<String, Path> paths = new HashMap<>();

    /** {@code side} is how much each square measures, as the file counts. */
    public SvgSheet(Svg all, float side) {
        this.all = all;
        this.side = side;
    }

    /** With the colors that it has in the file. */
    public Svg get(String id) {
        return pieces.computeIfAbsent(id, this::cut);
    }

    /** Only its outline, to give it a color or to move it. */
    public Path path(String id) {
        return paths.computeIfAbsent(id, k -> {
            Path out = new Path();
            for (Svg.Shape s : get(id).shapes()) s.path().replay(new Copy(out));
            return out;
        });
    }

    public Set<String> ids() {
        Set<String> out = new LinkedHashSet<>();
        for (Svg.Shape s : all.shapes()) out.addAll(s.ids());
        return out;
    }

    private Svg cut(String id) {
        List<Svg.Shape> mine = all.shapes().stream().filter(s -> s.ids().contains(id)).toList();
        if (mine.isEmpty()) throw new IllegalArgumentException("There is nothing called \"" + id + "\" in the sheet. There is: " + String.join(", ", ids()));
        Bounds bounds = new Bounds();
        for (Svg.Shape s : mine) s.path().replay(bounds);
        // Something of it can go out of its square, but not its middle.
        SvgReader.Matrix home = SvgReader.Matrix.move(-side * square(bounds.left, bounds.right), -side * square(bounds.top, bounds.bottom));
        List<Svg.Shape> out = new ArrayList<>();
        for (Svg.Shape s : mine) out.add(new Svg.Shape(home.of(s.path()), s.fill(), s.width(), s.stroke(), s.currentFill(), s.currentStroke(), s.ids()));
        return new Svg(new float[] {0, 0, side, side}, List.copyOf(out), all.problems());
    }

    private int square(float from, float to) {
        return (int) Math.floor((from + to) / 2 / side);
    }

    private record Copy(Path to) implements Path.Sink {
        @Override public void move(float x, float y) { to.move(x, y); }
        @Override public void line(float x, float y) { to.line(x, y); }
        @Override public void cubic(float x1, float y1, float x2, float y2, float x, float y) { to.cubic(x1, y1, x2, y2, x, y); }
        @Override public void close() { to.close(); }
    }

    private static final class Bounds implements Path.Sink {
        private float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;

        private void see(float x, float y) {
            left = Math.min(left, x);
            top = Math.min(top, y);
            right = Math.max(right, x);
            bottom = Math.max(bottom, y);
        }

        @Override public void move(float x, float y) { see(x, y); }
        @Override public void line(float x, float y) { see(x, y); }
        @Override public void cubic(float x1, float y1, float x2, float y2, float x, float y) { see(x, y); }
        @Override public void close() {}
    }
}
