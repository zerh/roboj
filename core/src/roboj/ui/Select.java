package roboj.ui;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import roboj.signal.Signal;

/** Field to choose one option from a list. */
public class Select<T> extends Fluent<Select<T>> {
    private String placeholder;
    private Function<T, String> show = String::valueOf;
    private Signal<T> value = Signal.signal(null);

    public Select(String placeholder, List<T> options) {
        this.placeholder = placeholder;
        tap = () -> Dialog.choose(this.placeholder, options, show, value.peek(), value::set);
    }

    /** A hint that changes with the signals it reads, such as the language. */
    public Select(Supplier<String> placeholder, List<T> options) {
        this("", options);
        bind(() -> {
            this.placeholder = placeholder.get();
            repaint();
        });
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
