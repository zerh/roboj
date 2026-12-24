package roboj.ui;

/** A full screen. Extend this class and add components in the constructor. */
public abstract class Screen extends Column {
    private Header header;

    @Override
    String typeName() {
        return "Screen";
    }

    /** Shows a top bar with the title and the back button. */
    protected void title(String text) {
        if (header != null) removeChild(header);
        header = new Header(text);
        addChild(0, header);
    }
}
