package roboj.ui;

/** Coloca sus componentes uno al lado del otro. */
public class Row extends Container {
    public Row(Component... items) {
        super(true, items);
    }

    @Override
    String typeName() {
        return getClass() == Header.class ? "Header" : "Row";
    }
}
