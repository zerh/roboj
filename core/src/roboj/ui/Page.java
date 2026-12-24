package roboj.ui;

/** What fills the window: a {@link Screen} or an {@link AppLayout}. */
public abstract class Page extends Box<Page> {
    Page() {
        super(false);
    }

    @Override
    String typeName() {
        return "Screen";
    }
}
