package roboj.ui;

import java.util.function.Supplier;

/** Makes the common methods return the component's own type, so they can be chained in any order. */
abstract class Fluent<S extends Fluent<S>> extends Component {
    @SuppressWarnings("unchecked")
    final S self() {
        return (S) this;
    }

    @Override
    public S addClass(String... names) {
        super.addClass(names);
        return self();
    }

    @Override
    public S removeClass(String name) {
        super.removeClass(name);
        return self();
    }

    @Override
    public S addClass(String name, Supplier<Boolean> when) {
        super.addClass(name, when);
        return self();
    }

    @Override
    public S style(String css) {
        super.style(css);
        return self();
    }

    @Override
    public S style(Supplier<String> css) {
        super.style(css);
        return self();
    }

    @Override
    public S onTap(Runnable action) {
        super.onTap(action);
        return self();
    }

    @Override
    public S enabled(Supplier<Boolean> condition) {
        super.enabled(condition);
        return self();
    }

    @Override
    public S enabled(boolean value) {
        super.enabled(value);
        return self();
    }

    @Override
    public S visible(Supplier<Boolean> condition) {
        super.visible(condition);
        return self();
    }

    @Override
    public S visible(Supplier<Boolean> condition, Motion with) {
        super.visible(condition, with);
        return self();
    }

    @Override
    public S grow() {
        super.grow();
        return self();
    }

    @Override
    public S label(Supplier<String> text) {
        super.label(text);
        return self();
    }

    @Override
    public S label(String text) {
        super.label(text);
        return self();
    }
}
