package roboj.ui;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** What a row of a {@link ListView} does when it is swiped to one side: what is seen under it, and its action. */
record Swipe<T>(Function<T, Component> under, Consumer<T> action) {
    /** The usual one: an icon and a word. */
    static <T> Swipe<T> of(Icon icon, Supplier<String> text, boolean left, Consumer<T> action) {
        return new Swipe<>(item -> {
            Component image = new IconView(icon).addClass("swipe-icon"), name = new Text(text.get()).maxLines(1).addClass("swipe-text");
            // The icon goes next to the edge, which is what is seen first.
            return left ? new Row(name, image).addClass("swipe", "swipe-left") : new Row(image, name).addClass("swipe", "swipe-right");
        }, action);
    }
}
