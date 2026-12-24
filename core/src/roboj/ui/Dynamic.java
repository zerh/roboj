package roboj.ui;

import java.util.function.Supplier;
import roboj.signal.Reactive;

/** Shows whatever the function returns, and swaps it when its signals change. */
public class Dynamic extends Column {
    public Dynamic(Supplier<Component> content) {
        bind(() -> {
            Component next = content.get();
            Reactive.untracked(() -> {
                removeAll();
                if (next != null) add(next);
                return null;
            });
        });
    }
}
