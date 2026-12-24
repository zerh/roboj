package roboj.ui;

/**
 * Something that follows the fingers in every direction, such as a map. Points are in its own
 * coordinates.
 */
interface Movable {
    /** A finger touched it: whatever was moving stops. */
    void grab();

    void drag(float dx, float dy);

    /** Two fingers: {@code factor} is how much farther apart they are than a moment ago. */
    void pinch(float factor, float px, float py);

    /** The last finger left, with this velocity in points per second. */
    void release(float vx, float vy);

    void doubleTap(float px, float py);

    /** Mouse wheel. Positive is down. */
    void wheel(float px, float py, float dy);
}
