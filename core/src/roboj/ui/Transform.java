package roboj.ui;

/** Transformación visual: no afecta al layout. La rotación va en grados. */
public record Transform(float x, float y, float scale, float rotate) {
    public static final Transform NONE = new Transform(0, 0, 1, 0);

    Transform mix(Transform to, double t) {
        return new Transform(lerp(x, to.x, t), lerp(y, to.y, t), lerp(scale, to.scale, t), lerp(rotate, to.rotate, t));
    }

    static float lerp(double a, double b, double t) {
        return (float) (a + (b - a) * t);
    }
}
