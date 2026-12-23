package roboj.ui;

import java.util.function.Supplier;
import roboj.signal.Reactive;

/** Muestra lo que devuelva la función, y lo cambia cuando cambian sus signals. */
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
