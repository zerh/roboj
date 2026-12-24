package roboj.map;

import java.util.ArrayList;
import java.util.List;
import roboj.device.Position;
import roboj.ui.Path;

/**
 * Something drawn on a map: a route, an area or a circle. Colors are written as in CSS, variables
 * included.
 *
 * <pre>map.add(Shape.line(route).stroke("var(--primary)", 5));</pre>
 */
public final class Shape {
    private final List<List<double[]>> lines = new ArrayList<>();
    private final boolean closed;
    /** Everything is measured from here, because the numbers of a whole world do not fit in a float. */
    private final double x, y;
    private final List<Position> places = new ArrayList<>();
    private String stroke = "var(--primary)", fill;
    private float width = 3;
    private Runnable tap;

    private double drawnAt = Double.NaN;
    private List<float[]> flat = List.of();
    private Path path;

    private Shape(List<List<Position>> parts, boolean closed) {
        this.closed = closed;
        if (parts.isEmpty() || parts.get(0).size() < 2) throw new IllegalArgumentException("A shape needs at least two places");
        x = Mercator.x(parts.get(0).get(0));
        y = Mercator.y(parts.get(0).get(0));
        for (List<Position> part : parts) {
            List<double[]> line = new ArrayList<>();
            double before = 0;
            for (Position p : part) {
                double dx = Mercator.x(p) - x;
                dx -= Math.round(dx - before); // The short way, even if it crosses the end of the map.
                line.add(new double[] {dx, Mercator.y(p) - y});
                before = dx;
            }
            lines.add(line);
            places.addAll(part);
        }
        if (closed) fill = "rgba(0, 106, 245, 0.18)";
    }

    public static Shape line(List<Position> places) {
        return new Shape(List.of(places), false);
    }

    /** The last place joins the first one. */
    public static Shape area(List<Position> outline) {
        return new Shape(List.of(outline), true);
    }

    public static Shape circle(Position center, double meters) {
        double cx = Mercator.x(center), cy = Mercator.y(center), r = Mercator.size(meters, center.latitude());
        List<Position> outline = new ArrayList<>();
        for (int i = 0; i < 64; i++) outline.add(Mercator.position(cx + r * Math.cos(i * Math.PI / 32), cy + r * Math.sin(i * Math.PI / 32)));
        return area(outline);
    }

    /** Several lines, or an area whose other outlines are its holes. */
    static Shape of(List<List<Position>> parts, boolean closed) {
        return new Shape(parts, closed);
    }

    // ---- look ----

    public Shape stroke(String color, double width) {
        stroke = color;
        this.width = (float) width;
        return this;
    }

    public Shape fill(String color) {
        fill = color;
        return this;
    }

    public Shape onTap(Runnable action) {
        tap = action;
        return this;
    }

    /** What it goes through, to show all of it with {@code map.fit(shape.places())}. */
    public List<Position> places() {
        return List.copyOf(places);
    }

    // ---- for MapView ----

    public String stroke() { return stroke; }
    public String fill() { return fill; }
    public float width() { return width; }
    public Runnable tap() { return tap; }

    /** Where its first place is on screen. */
    public float[] origin(Camera camera) {
        return camera.project(x, y);
    }

    /** The outline at this zoom, measured from the origin. It is the same one while the map only moves. */
    public Path path(Camera camera) {
        double scale = camera.scale();
        if (scale == drawnAt) return path;
        drawnAt = scale;
        path = new Path();
        flat = new ArrayList<>();
        for (List<double[]> line : lines) {
            float[] points = new float[line.size() * 2];
            int n = 0;
            for (int i = 0; i < line.size(); i++) {
                float px = (float) (line.get(i)[0] * scale), py = (float) (line.get(i)[1] * scale);
                // A long route has thousands of points that fall on the same pixel.
                boolean last = i == line.size() - 1;
                if (n > 0 && !last && Math.abs(px - points[n - 2]) < 0.75f && Math.abs(py - points[n - 1]) < 0.75f) continue;
                if (n == 0) path.move(px, py);
                else path.line(px, py);
                points[n++] = px;
                points[n++] = py;
            }
            if (closed) path.close();
            flat.add(java.util.Arrays.copyOf(points, n));
        }
        return path;
    }

    /** Whether a finger at that point, measured from the origin, touches it. */
    public boolean touches(float px, float py) {
        boolean inside = false;
        double near = Math.max(12, width / 2 + 8);
        for (float[] p : flat) {
            int n = p.length / 2;
            for (int i = 0; i < n; i++) {
                int j = i == 0 ? n - 1 : i - 1;
                if (i == 0 && !closed) continue;
                float ax = p[j * 2], ay = p[j * 2 + 1], bx = p[i * 2], by = p[i * 2 + 1];
                if (!closed && distance(px, py, ax, ay, bx, by) < near) return true;
                if (ay > py != by > py && px < (bx - ax) * (py - ay) / (by - ay) + ax) inside = !inside;
            }
        }
        return closed && inside;
    }

    private static double distance(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
        float t = length == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / length));
        return Math.hypot(px - ax - t * dx, py - ay - t * dy);
    }
}
