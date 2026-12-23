package roboj.ui;

/** Coloca sus componentes uno debajo del otro. */
public class Column extends Container {
    public Column(Component... items) {
        super(false, items);
    }

    @Override
    String typeName() {
        return this instanceof Screen ? "Screen" : "Column";
    }
}
