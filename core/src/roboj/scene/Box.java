package roboj.scene;

/** A rectangle by its edges, in points. */
public record Box(float left, float top, float right, float bottom) {
    static final Box NONE = new Box(0, 0, 0, 0);

    static Box of(float x, float y, float w, float h) {
        return new Box(x, y, x + w, y + h);
    }

    public float width() {
        return right - left;
    }

    public float height() {
        return bottom - top;
    }

    boolean empty() {
        return right <= left || bottom <= top;
    }

    Box and(Box o) {
        return new Box(Math.max(left, o.left), Math.max(top, o.top), Math.min(right, o.right), Math.min(bottom, o.bottom));
    }

    /** The smallest one with both inside. */
    Box with(Box o) {
        if (empty()) return o;
        if (o.empty()) return this;
        return new Box(Math.min(left, o.left), Math.min(top, o.top), Math.max(right, o.right), Math.max(bottom, o.bottom));
    }

    Box grow(float x, float y) {
        return new Box(left - x, top - y, right + x, bottom + y);
    }

    boolean contains(Box o) {
        return o.empty() || o.left >= left && o.top >= top && o.right <= right && o.bottom <= bottom;
    }

    /** With whole numbers, which are exact pixels at any density. */
    Box whole() {
        return new Box((float) Math.floor(left), (float) Math.floor(top), (float) Math.ceil(right), (float) Math.ceil(bottom));
    }
}
