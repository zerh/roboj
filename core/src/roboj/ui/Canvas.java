package roboj.ui;

import roboj.platform.Bitmap;

/** Lo único que cada plataforma debe saber dibujar. Los colores van en ARGB. */
public interface Canvas {
    void save();
    void restore();
    void translate(float x, float y);
    void scale(float s);
    void rotate(float degrees);
    /** Multiplica la opacidad de lo que se dibuje hasta el próximo restore. */
    void alpha(float a);
    void clipRoundRect(float x, float y, float w, float h, float radius);
    void fillRoundRect(float x, float y, float w, float h, float radius, int color);
    void strokeRoundRect(float x, float y, float w, float h, float radius, float width, int color);
    void line(float x1, float y1, float x2, float y2, float width, int color);
    /** Línea quebrada con puntas redondeadas: x0, y0, x1, y1... */
    void polyline(float[] points, float width, int color);
    void arc(float cx, float cy, float radius, float startDegrees, float sweepDegrees, float width, int color);
    void shadow(float x, float y, float w, float h, float radius, float blur, int color);
    /** {@code y} es la línea base del texto. */
    void text(String text, float x, float y, Font font, int color);

    void image(Bitmap bitmap, float x, float y, float w, float h);
    /** Traza el contorno con puntas redondeadas. */
    void path(Path path, float width, int color);

    default void fillRect(float x, float y, float w, float h, int color) {
        fillRoundRect(x, y, w, h, 0, color);
    }

    default void fillCircle(float cx, float cy, float r, int color) {
        fillRoundRect(cx - r, cy - r, r * 2, r * 2, r, color);
    }
}
