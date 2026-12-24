package roboj.scene;

import java.util.function.Consumer;
import roboj.ui.Canvas;

/**
 * A piece of the screen that the GPU keeps and can move without drawing it again. Each platform
 * that needs it brings its own. A layer shows a picture or a color, or holds other layers.
 */
public interface Layer {
    /** Creates another one, not yet in the tree. */
    Layer create();

    /** Puts a layer inside this one, in that position from back to front. If it was already here, it moves. */
    void insert(Layer child, int index);

    void remove(Layer child);

    /** Transforms and fades everything inside. */
    void place(Matrix matrix, float alpha);

    /** Cuts what is inside. Coordinates inside stay the same as outside. */
    void clip(Box box, float radius);

    /** Draws once and keeps the result. {@code content} paints in the same coordinates as {@code box}. */
    void picture(Box box, Consumer<Canvas> content);

    /** A plain color, which needs no memory. */
    void solid(Box box, int color);

    /** Forgets its picture. */
    void clear();
}
