package roboj.ui;

import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.signal;

import java.util.ArrayList;
import java.util.List;
import roboj.signal.Signal;
import roboj.testing.AppTester;

/** Leaving the app and coming back, and {@code bind} with a signal. */
final class AppStateTests {
    private AppStateTests() {}

    private static void eq(Object actual, Object expected) {
        if (!actual.equals(expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    private static AppTester open(Page page) {
        return new AppTester(new App() {
            @Override public Page start() { return page; }
        });
    }

    static void all(MapTests.Runner on) {
        on.test("app state: the app knows when the person leaves and comes back", () -> {
            List<AppState> seen = new ArrayList<>();
            AppTester app = open(new Screen() {{
                bind(AppState.now(), seen::add);
                add(new Text(() -> AppState.now().get() == AppState.ACTIVE ? "$120" : "Hidden"));
            }});
            eq(seen, List.of(AppState.ACTIVE));
            app.cover();
            eq(app.texts(), List.of("Hidden"));
            app.show();
            eq(app.texts(), List.of("$120"));
            app.hide();
            app.show();
            eq(seen, List.of(AppState.ACTIVE, AppState.COVERED, AppState.ACTIVE, AppState.COVERED, AppState.HIDDEN, AppState.ACTIVE));
        });
        on.test("app state: who is not on screen does not hear about it, and each app starts active", () -> {
            List<AppState> seen = new ArrayList<>();
            Screen second = new Screen() {{ bind(AppState.now(), seen::add); }};
            Screen first = new Screen() {{ add(new Button("Open", () -> navigate(second))); }};
            AppTester app = open(first);
            app.tap("Open");
            app.back();
            app.hide();
            eq(seen, List.of(AppState.ACTIVE));
            open(new Screen() {{ bind(AppState.now(), seen::add); }});
            eq(seen, List.of(AppState.ACTIVE, AppState.ACTIVE));
        });
        on.test("bind with a signal: only that signal runs it again, and only if its value is another", () -> {
            Signal<Integer> n = signal(1);
            Signal<String> other = signal("a");
            List<String> seen = new ArrayList<>();
            open(new Screen() {{
                bind(n, v -> seen.add(v + other.get()));
                bind(computed(() -> n.get() > 10), big -> seen.add(big ? "big" : "small"));
            }});
            other.set("b");
            n.set(2);
            n.set(20);
            eq(seen, List.of("1a", "small", "2b", "20b", "big"));
        });
        on.test("bind with a signal: it starts again each time that it is mounted", () -> {
            List<String> seen = new ArrayList<>();
            Signal<String> name = signal("Ana");
            Signal<Boolean> there = signal(true);
            class Badge extends Composite {
                Badge() {
                    content(new Text(name));
                    bind(name, seen::add);
                }
            }
            Badge badge = new Badge();
            open(new Screen() {{ add(new Dynamic(() -> there.get() ? badge : new Text("Nobody"))); }});
            there.set(false);
            name.set("Luis");
            name.set("Ana");
            there.set(true);
            eq(seen, List.of("Ana", "Ana"));
        });
    }
}
