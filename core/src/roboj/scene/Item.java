package roboj.scene;

import java.util.List;

/** A piece of a frame, from back to front. */
sealed interface Item {
    /** Something drawn, which does not move by itself. */
    record Drawn(Picture picture) implements Item {}

    /** Something that moves as a whole. {@code owner} recognizes it from one frame to the next. */
    record Moving(Object owner, Matrix matrix, float alpha, List<Item> items) implements Item {}

    /** What is seen through a window, such as the rows of a list. */
    record Clipped(Clip clip, List<Item> items) implements Item {}

    record Clip(Box box, float radius) {}
}
