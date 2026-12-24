package roboj.map;

import java.util.List;
import roboj.device.Position;

/** Which part of the world a map shows. Used by {@link roboj.ui.MapView}; apps do not need it. */
public final class Viewport {
    /** Side of a tile, in points. */
    static final int TILE = 256;

    private double x, y, zoom, min = 0, max = 20;
    private float width, height;

    public Viewport(Position center, double zoom) {
        look(center, zoom);
    }

    // ---- what it shows ----

    public Position center() {
        return Mercator.position(x, y);
    }

    public double zoom() {
        return zoom;
    }

    /** Points that the side of the world measures. */
    double scale() {
        return TILE * Math.pow(2, zoom);
    }

    double left() {
        return x * scale() - width / 2.0;
    }

    double top() {
        return y * scale() - height / 2.0;
    }

    float width() {
        return width;
    }

    float height() {
        return height;
    }

    /** Where a place is, in points from the top left corner. The world repeats: it is the nearest copy. */
    public float[] project(Position p) {
        return project(Mercator.x(p), Mercator.y(p));
    }

    float[] project(double wx, double wy) {
        wx += Math.round(x - wx);
        return new float[] {(float) (wx * scale() - left()), (float) (wy * scale() - top())};
    }

    public Position at(float px, float py) {
        return Mercator.position((left() + px) / scale(), Math.max(0, Math.min(1, (top() + py) / scale())));
    }

    // ---- moving it ----

    public void resize(float w, float h) {
        width = w;
        height = h;
        settle();
    }

    public void limits(double min, double max) {
        this.min = min;
        this.max = max;
        settle();
    }

    public void look(Position center, double zoom) {
        x = Mercator.x(center);
        y = Mercator.y(center);
        this.zoom = zoom;
        settle();
    }

    public void drag(float dx, float dy) {
        x -= dx / scale();
        y -= dy / scale();
        settle();
    }

    /** Changes the zoom and leaves what is under the point where it was. */
    public void zoomAt(double next, float px, float py) {
        double wx = (left() + px) / scale(), wy = (top() + py) / scale();
        zoom = next;
        settle();
        x = wx - (px - width / 2) / scale();
        y = wy - (py - height / 2) / scale();
        settle();
    }

    /** The zoom at which all the places fit, with that margin around. */
    public double zoomFor(List<Position> places, float margin) {
        double[] b = bounds(places);
        double w = Math.max(1, width - margin * 2), h = Math.max(1, height - margin * 2);
        double side = Math.min(w / Math.max(1e-9, b[2] - b[0]), h / Math.max(1e-9, b[3] - b[1]));
        return Math.max(min, Math.min(Math.min(max, 17), Math.log(side / TILE) / Math.log(2)));
    }

    public static Position middle(List<Position> places) {
        double[] b = bounds(places);
        return Mercator.position((b[0] + b[2]) / 2, (b[1] + b[3]) / 2);
    }

    private static double[] bounds(List<Position> places) {
        if (places.isEmpty()) throw new IllegalArgumentException("There are no places to show");
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        double first = Mercator.x(places.get(0));
        for (Position p : places) {
            double px = Mercator.x(p), py = Mercator.y(p);
            px += Math.round(first - px); // Fiji is on both sides of the map, but it is one place.
            b[0] = Math.min(b[0], px);
            b[1] = Math.min(b[1], py);
            b[2] = Math.max(b[2], px);
            b[3] = Math.max(b[3], py);
        }
        return b;
    }

    /** Never shows beyond the poles, and goes around the world. */
    private void settle() {
        double fill = height > 0 ? Math.log(height / (double) TILE) / Math.log(2) : 0;
        zoom = Math.max(Math.max(min, fill), Math.min(max, zoom));
        double half = height / 2.0 / scale();
        y = half >= 0.5 ? 0.5 : Math.max(half, Math.min(1 - half, y));
        x -= Math.floor(x);
    }
}
