package roboj.ui;

import java.util.function.Supplier;
import roboj.signal.Reactive;

/** Shows whatever the function returns, and swaps it when its signals change. */
public class Dynamic extends Box<Dynamic> {
    public Dynamic(Supplier<Component> content) {
        super(false);
        bind(() -> {
            Component next = content.get();
            Reactive.untracked(() -> {
                clear();
                if (next != null) put(next);
                return null;
            });
        });
    }

    @Override
    String typeName() {
        return "Dynamic";
    }
}
