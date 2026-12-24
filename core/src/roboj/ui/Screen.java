package roboj.ui;

import java.util.function.Supplier;

/** A full screen. Extend this class and add components in the constructor. */
public abstract class Screen extends Page {
    private Header header;
    private Component[] actions = {};

    /** Shows a top bar with the title and the back button. */
    protected void title(String text) {
        title(() -> text);
    }

    /** A title that changes with the signals it reads, such as the language. */
    protected void title(Supplier<String> text) {
        if (header != null) removeChild(header);
        header = new Header(text);
        header.actions(actions);
        addChild(0, header);
    }

    /**
     * What goes at the right of the title, usually one or two buttons with an icon. Call it after
     * {@code title}.
     */
    protected void actions(Component... items) {
        actions = items;
        if (header == null) title("");
        else header.actions(items);
    }

    /** Only the screen itself decides what it contains. */
    protected final void add(Component... items) {
        put(items);
    }

    protected final void remove(Component item) {
        removeChild(item);
    }
}
