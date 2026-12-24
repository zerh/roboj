package roboj.ui;

/** A full screen. Extend this class and add components in the constructor. */
public abstract class Screen extends Page {
    private Header header;

    /** Shows a top bar with the title and the back button. */
    protected void title(String text) {
        if (header != null) removeChild(header);
        header = new Header(text);
        addChild(0, header);
    }

    /** Only the screen itself decides what it contains. */
    protected final void add(Component... items) {
        put(items);
    }

    protected final void remove(Component item) {
        removeChild(item);
    }
}
