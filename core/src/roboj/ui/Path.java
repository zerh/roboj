package roboj.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Outline made of lines and curves. */
public final class Path {
    /** Receives the outline piece by piece. */
    public interface Sink {
        void move(float x, float y);
        void line(float x, float y);
        void cubic(float x1, float y1, float x2, float y2, float x, float y);
        void close();
    }

    private final List<float[]> parts = new ArrayList<>();

    public Path move(float x, float y) {
        parts.add(new float[] {x, y});
        return this;
    }

    public Path line(float x, float y) {
        parts.add(new float[] {x, y, 0});
        return this;
    }

    public Path cubic(float x1, float y1, float x2, float y2, float x, float y) {
        parts.add(new float[] {x1, y1, x2, y2, x, y});
        return this;
    }

    public Path close() {
        parts.add(new float[0]);
        return this;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof Path p && Arrays.deepEquals(parts.toArray(), p.parts.toArray());
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(parts.toArray());
    }

    public void replay(Sink s) {
        for (float[] p : parts) {
            switch (p.length) {
                case 2 -> s.move(p[0], p[1]);
                case 3 -> s.line(p[0], p[1]);
                case 6 -> s.cubic(p[0], p[1], p[2], p[3], p[4], p[5]);
                default -> s.close();
            }
        }
    }

    /** Reads the {@code d} attribute of an SVG {@code <path>}. */
    public static Path svg(String d) {
        return new Reader(d).read();
    }

    private static final class Reader {
        private final String s;
        private final Path out = new Path();
        private int i;
        private float x, y, startX, startY, controlX, controlY;

        Reader(String s) {
            this.s = s;
        }

        private void skip() {
            while (i < s.length() && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) i++;
        }

        private boolean more() {
            skip();
            return i < s.length() && !Character.isLetter(s.charAt(i));
        }

        private float number() {
            skip();
            int from = i;
            if (s.charAt(i) == '-' || s.charAt(i) == '+') i++;
            boolean dot = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == '.' && !dot) dot = true;
                else if (c == 'e' && i + 1 < s.length()) i++;
                else if (c < '0' || c > '9') break;
                i++;
            }
            return Float.parseFloat(s.substring(from, i));
        }

        /** Arc flags may be glued together: "a1 1 0 01.5.5". */
        private boolean flag() {
            skip();
            return s.charAt(i++) == '1';
        }

        Path read() {
            char previous = ' ';
            skip();
            while (i < s.length()) {
                char command = s.charAt(i++);
                do {
                    boolean relative = Character.isLowerCase(command);
                    float ox = relative ? x : 0, oy = relative ? y : 0;
                    switch (Character.toUpperCase(command)) {
                        case 'M' -> {
                            x = ox + number();
                            y = oy + number();
                            startX = x;
                            startY = y;
                            out.move(x, y);
                            command = relative ? 'l' : 'L';
                        }
                        case 'L' -> to(ox + number(), oy + number());
                        case 'H' -> to(ox + number(), y);
                        case 'V' -> to(x, oy + number());
                        case 'C' -> curve(ox + number(), oy + number(), ox + number(), oy + number(), ox + number(), oy + number());
                        case 'S' -> {
                            boolean smooth = "CS".indexOf(Character.toUpperCase(previous)) >= 0;
                            curve(smooth ? 2 * x - controlX : x, smooth ? 2 * y - controlY : y, ox + number(), oy + number(), ox + number(), oy + number());
                        }
                        case 'Q' -> quad(ox + number(), oy + number(), ox + number(), oy + number());
                        case 'T' -> {
                            boolean smooth = "QT".indexOf(Character.toUpperCase(previous)) >= 0;
                            quad(smooth ? 2 * x - controlX : x, smooth ? 2 * y - controlY : y, ox + number(), oy + number());
                        }
                        case 'A' -> arc(number(), number(), number(), flag(), flag(), ox + number(), oy + number());
                        case 'Z' -> {
                            out.close();
                            x = startX;
                            y = startY;
                        }
                        default -> throw new IllegalArgumentException("SVG: unknown command \"" + command + "\" in " + s);
                    }
                    previous = command;
                } while (Character.toUpperCase(command) != 'Z' && more());
                skip();
            }
            return out;
        }

        private void to(float nx, float ny) {
            x = nx;
            y = ny;
            out.line(x, y);
        }

        private void curve(float x1, float y1, float x2, float y2, float nx, float ny) {
            out.cubic(x1, y1, x2, y2, nx, ny);
            controlX = x2;
            controlY = y2;
            x = nx;
            y = ny;
        }

        private void quad(float cx, float cy, float nx, float ny) {
            out.cubic(x + (cx - x) * 2 / 3, y + (cy - y) * 2 / 3, nx + (cx - nx) * 2 / 3, ny + (cy - ny) * 2 / 3, nx, ny);
            controlX = cx;
            controlY = cy;
            x = nx;
            y = ny;
        }

        /** Converts the arc into curves, following appendix B.2 of the SVG specification. */
        private void arc(double rx, double ry, double rotation, boolean large, boolean sweep, float nx, float ny) {
            rx = Math.abs(rx);
            ry = Math.abs(ry);
            if (rx == 0 || ry == 0 || (nx == x && ny == y)) {
                to(nx, ny);
                return;
            }
            double phi = Math.toRadians(rotation), cos = Math.cos(phi), sin = Math.sin(phi);
            double dx = (x - nx) / 2.0, dy = (y - ny) / 2.0, px = cos * dx + sin * dy, py = cos * dy - sin * dx;
            double grow = px * px / (rx * rx) + py * py / (ry * ry);
            if (grow > 1) {
                rx *= Math.sqrt(grow);
                ry *= Math.sqrt(grow);
            }
            double under = rx * rx * py * py + ry * ry * px * px;
            double k = Math.sqrt(Math.max(0, (rx * rx * ry * ry - under) / under)) * (large == sweep ? -1 : 1);
            double qx = k * rx * py / ry, qy = -k * ry * px / rx;
            double cx = cos * qx - sin * qy + (x + nx) / 2.0, cy = sin * qx + cos * qy + (y + ny) / 2.0;
            double from = Math.atan2((py - qy) / ry, (px - qx) / rx), to = Math.atan2((-py - qy) / ry, (-px - qx) / rx), span = to - from;
            if (sweep && span < 0) span += 2 * Math.PI;
            if (!sweep && span > 0) span -= 2 * Math.PI;
            int pieces = (int) Math.ceil(Math.abs(span) / (Math.PI / 2) - 1e-6);
            double step = span / pieces, handle = 4.0 / 3 * Math.tan(step / 4);
            for (int n = 0; n < pieces; n++) {
                double a = from + n * step, b = a + step;
                double ax = Math.cos(a) - handle * Math.sin(a), ay = Math.sin(a) + handle * Math.cos(a);
                double bx = Math.cos(b) + handle * Math.sin(b), by = Math.sin(b) - handle * Math.cos(b);
                boolean last = n == pieces - 1;
                curve(px(ax, ay, rx, ry, cos, sin, cx), py(ax, ay, rx, ry, cos, sin, cy), px(bx, by, rx, ry, cos, sin, cx), py(bx, by, rx, ry, cos, sin, cy),
                        last ? nx : px(Math.cos(b), Math.sin(b), rx, ry, cos, sin, cx), last ? ny : py(Math.cos(b), Math.sin(b), rx, ry, cos, sin, cy));
            }
        }

        private static float px(double ux, double uy, double rx, double ry, double cos, double sin, double cx) {
            return (float) (cos * rx * ux - sin * ry * uy + cx);
        }

        private static float py(double ux, double uy, double rx, double ry, double cos, double sin, double cy) {
            return (float) (sin * rx * ux + cos * ry * uy + cy);
        }
    }
}
