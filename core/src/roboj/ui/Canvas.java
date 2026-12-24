package roboj.ui;

import roboj.platform.Bitmap;

/** The only things each platform must know how to draw. Colors are ARGB. */
public interface Canvas {
    void save();
    void restore();
    void translate(float x, float y);
    void scale(float s);
    void rotate(float degrees);
    /** Multiplies the opacity of whatever is drawn until the next restore. */
    void alpha(float a);
    void clipRoundRect(float x, float y, float w, float h, float radius);
    void fillRoundRect(float x, float y, float w, float h, float radius, int color);
    void strokeRoundRect(float x, float y, float w, float h, float radius, float width, int color);
    void line(float x1, float y1, float x2, float y2, float width, int color);
    /** Polyline with round caps: x0, y0, x1, y1... */
    void polyline(float[] points, float width, int color);
    void arc(float cx, float cy, float radius, float startDegrees, float sweepDegrees, float width, int color);
    void shadow(float x, float y, float w, float h, float radius, float blur, int color);
    /** {@code y} is the text baseline. */
    void text(String text, float x, float y, Font font, int color);

    void image(Bitmap bitmap, float x, float y, float w, float h);
    /** Strokes the outline with round caps. */
    void path(Path path, float width, int color);
    /** Fills the outline. What is inside twice is a hole. */
    void fillPath(Path path, int color);

    /**
     * What is drawn until {@link #endLayer} moves as a whole, with the position and opacity set
     * before. {@code owner} is the same object in every frame. It looks the same either way: it lets
     * a platform keep it on the GPU instead of drawing it in each frame.
     */
    default void beginLayer(Object owner) {
        save();
    }

    default void endLayer() {
        restore();
    }

    default void fillRect(float x, float y, float w, float h, int color) {
        fillRoundRect(x, y, w, h, 0, color);
    }

    default void fillCircle(float cx, float cy, float r, int color) {
        fillRoundRect(cx - r, cy - r, r * 2, r * 2, r, color);
    }
}
