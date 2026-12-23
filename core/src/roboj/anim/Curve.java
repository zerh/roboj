package roboj.anim;

/** Curva de una animación: recibe el progreso lineal (0..1) y devuelve el visual. */
public interface Curve {
    double at(double t);

    Curve LINEAR = t -> t;
    Curve EASE = cubicBezier(0.25, 0.1, 0.25, 1);
    Curve EASE_IN = cubicBezier(0.42, 0, 1, 1);
    Curve EASE_OUT = cubicBezier(0, 0, 0.58, 1);
    Curve EASE_IN_OUT = cubicBezier(0.42, 0, 0.58, 1);
    /** Curva de las transiciones de pantalla. */
    Curve EMPHASIZED = cubicBezier(0.32, 0.72, 0, 1);

    static Curve cubicBezier(double x1, double y1, double x2, double y2) {
        return t -> {
            if (t <= 0) return 0;
            if (t >= 1) return 1;
            double lo = 0, hi = 1, u = t;
            for (int i = 0; i < 24; i++) {
                double x = bezier(u, x1, x2);
                if (Math.abs(x - t) < 1e-5) break;
                if (x < t) lo = u; else hi = u;
                u = (lo + hi) / 2;
            }
            return bezier(u, y1, y2);
        };
    }

    private static double bezier(double u, double a, double b) {
        double v = 1 - u;
        return 3 * v * v * u * a + 3 * v * u * u * b + u * u * u;
    }
}
