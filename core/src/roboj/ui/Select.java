package roboj.ui;

import java.util.List;
import java.util.function.Function;
import roboj.signal.Signal;

/** Field to choose one option from a list. */
public class Select<T> extends Fluent<Select<T>> {
    private final String placeholder;
    private Function<T, String> show = String::valueOf;
    private Signal<T> value = Signal.signal(null);

    public Select(String placeholder, List<T> options) {
        this.placeholder = placeholder;
        tap = () -> Dialog.choose(placeholder, options, show, value.peek(), value::set);
    }

    public Select<T> bind(Signal<T> signal) {
        value = signal;
        bind(() -> {
            signal.get();
            repaint();
        });
        return this;
    }

    /** How each option is written: {@code show(Category::name)}. */
    public Select<T> show(Function<T, String> text) {
        show = text;
        return this;
    }

    @Override
    String typeName() {
        return "Select";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
    }

    @Override
    void paintContent(Canvas c) {
        T v = value.peek();
        FieldLook.paint(this, c, v == null ? placeholder : show.apply(v), v == null, Icon.DOWN);
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), name = own.isEmpty() ? placeholder : own;
        return value.peek() == null ? name : name + ", " + show.apply(value.peek());
    }
}
