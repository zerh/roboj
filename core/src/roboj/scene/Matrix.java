package roboj.scene;

/** Where a point ends up: {@code (a·x + c·y + tx, b·x + d·y + ty)}. */
public record Matrix(float a, float b, float c, float d, float tx, float ty) {
    static final Matrix NONE = new Matrix(1, 0, 0, 1, 0, 0);

    Matrix translate(float x, float y) {
        return new Matrix(a, b, c, d, a * x + c * y + tx, b * x + d * y + ty);
    }

    Matrix scale(float s) {
        return new Matrix(a * s, b * s, c * s, d * s, tx, ty);
    }

    Matrix rotate(float degrees) {
        double r = Math.toRadians(degrees);
        float cos = (float) Math.cos(r), sin = (float) Math.sin(r);
        return new Matrix(a * cos + c * sin, b * cos + d * sin, c * cos - a * sin, d * cos - b * sin, tx, ty);
    }

    /** True if it only moves. */
    boolean straight() {
        return a == 1 && b == 0 && c == 0 && d == 1;
    }

    /** The rectangle that holds {@code o} once transformed. */
    Box box(Box o) {
        if (straight()) return new Box(o.left() + tx, o.top() + ty, o.right() + tx, o.bottom() + ty);
        float ax = a * o.left(), bx = a * o.right(), cx = c * o.top(), dx = c * o.bottom();
        float ay = b * o.left(), by = b * o.right(), cy = d * o.top(), dy = d * o.bottom();
        return new Box(Math.min(ax, bx) + Math.min(cx, dx) + tx, Math.min(ay, by) + Math.min(cy, dy) + ty,
                Math.max(ax, bx) + Math.max(cx, dx) + tx, Math.max(ay, by) + Math.max(cy, dy) + ty);
    }

    /** The same rectangle seen from inside. Null if everything is flattened to nothing. */
    Box inside(Box o) {
        float det = a * d - b * c;
        if (Math.abs(det) < 1e-6f) return null;
        return new Matrix(d / det, -b / det, -c / det, a / det, (c * ty - d * tx) / det, (b * tx - a * ty) / det).box(o);
    }

    /** Moved to exact pixels, so that text stays sharp. */
    Matrix snap(float density) {
        return straight() ? new Matrix(1, 0, 0, 1, Math.round(tx * density) / density, Math.round(ty * density) / density) : this;
    }
}
