package roboj.ui;

/** Places its components side by side. */
public class Row extends Container {
    public Row(Component... items) {
        super(true, items);
    }

    @Override
    String typeName() {
        return getClass() == Header.class ? "Header" : "Row";
    }
}
