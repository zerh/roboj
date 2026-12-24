package roboj.ui;

/** Where something goes inside a {@link Stack}. */
public enum Place {
    TOP_LEFT, TOP, TOP_RIGHT, LEFT, CENTER, RIGHT, BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT,
    /** Covers everything. */
    FILL;

    /** 0 is the left, 0.5 the middle and 1 the right. */
    float across() {
        return switch (this) {
            case TOP_LEFT, LEFT, BOTTOM_LEFT, FILL -> 0;
            case TOP, CENTER, BOTTOM -> 0.5f;
            case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> 1;
        };
    }

    /** 0 is the top, 0.5 the middle and 1 the bottom. */
    float down() {
        return switch (this) {
            case TOP_LEFT, TOP, TOP_RIGHT, FILL -> 0;
            case LEFT, CENTER, RIGHT -> 0.5f;
            case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> 1;
        };
    }
}
