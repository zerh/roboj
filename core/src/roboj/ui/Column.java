package roboj.ui;

/** Places its components one below the other. */
public class Column extends Container {
    public Column(Component... items) {
        super(false, items);
    }

    @Override
    String typeName() {
        return "Column";
    }
}
