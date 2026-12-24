package roboj.ui;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import roboj.signal.Signal;
import roboj.testing.AppTester;
import roboj.testing.FakePlatform;

/** Scrolling sideways, pulling to refresh, sliders, the buttons of the title, the eye of the passwords and the clock. */
final class GestureTests {
    private GestureTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static void near(double a, double b, double margin) {
        check(Math.abs(a - b) <= margin, "expected about " + b + " but got " + a);
    }

    private static final class Rig {
        final FakePlatform phone = new FakePlatform();
        final UI ui;
        double t;

        Rig(boolean ios, Page page) {
            phone.ios = ios;
            ui = new UI(phone, "", false);
            ui.resize(400, 800, 0, 0);
            ui.start(new App() {
                @Override public Page start() { return page; }
            });
            run(300);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.frame(AllTests.BLANK, t);
        }

        /** Goes from one point to another in 12 steps; {@code rest} waits before leaving, so there is no momentum. */
        void drag(float x1, float y1, float x2, float y2, boolean rest, boolean leave) {
            ui.pointer(UI.Pointer.DOWN, x1, y1, t, false);
            for (int i = 1; i <= 12; i++) {
                run(10);
                ui.pointer(UI.Pointer.MOVE, x1 + (x2 - x1) * i / 12, y1 + (y2 - y1) * i / 12, t, false);
            }
            if (rest) run(100);
            if (leave) ui.pointer(UI.Pointer.UP, x2, y2, t, false);
        }

        void tap(Component c) {
            float[] p = c.windowPosition();
            ui.pointer(UI.Pointer.DOWN, p[0] + c.w / 2, p[1] + c.h / 2, t, false);
            run(30);
            ui.pointer(UI.Pointer.UP, p[0] + c.w / 2, p[1] + c.h / 2, t, false);
            run(300);
        }
    }

    private static Screen screen(Component... items) {
        return new Screen() {{ add(items); style("padding: 0"); }};
    }

    private static Component[] cards(int count, String css) {
        return IntStream.range(0, count).mapToObj(i -> new Column(new Text("Card " + i)).style(css)).toArray(Component[]::new);
    }

    static void all(MapTests.Runner on) {
        on.test("scroll row: moves to the sides inside a list that moves down", () -> {
            for (boolean ios : new boolean[] {true, false}) {
                ScrollRow row = new ScrollRow(cards(10, "width: 100; height: 80")).style("gap: 10; padding: 0 20");
                ScrollView list = new ScrollView(new Column(row, new Column().style("height: 2000")));
                Rig r = new Rig(ios, screen(list));
                near(row.h, 80, 0);
                near(row.maxOffset(), 10 * 100 + 9 * 10 - 360, 0.01);
                r.drag(300, 40, 100, 45, true, true);
                near(row.offset, 200 - 18, 1);
                near(list.offset, 0, 0);
                r.drag(300, 60, 296, -100, true, true);
                check(list.offset > 100 && Math.abs(row.offset - 182) < 1, row.offset + " " + list.offset);
            }
        });
        on.test("scroll row: snap always stops at the beginning of one", () -> {
            for (boolean ios : new boolean[] {true, false}) {
                ScrollRow row = new ScrollRow(cards(20, "width: 80%; height: 100")).snap().style("gap: 10");
                Rig r = new Rig(ios, screen(row));
                near(row.children.get(0).w, 320, 0.01);
                r.drag(300, 40, 100, 40, true, true);
                r.run(2000);
                near(row.offset, 330, 1);
                r.drag(300, 40, 280, 40, true, true);
                r.run(2000);
                near(row.offset, 330, 1);
                r.drag(350, 40, 40, 40, false, true);
                r.run(3000);
                near(row.offset % 330, 0, 1);
                check(row.offset > 600, "the momentum was lost");
                row.wheel(9000);
                r.drag(350, 40, 20, 40, false, true);
                r.run(3000);
                row.wheel(9000);
                r.drag(350, 40, 20, 40, false, true);
                r.run(3000);
                near(row.offset, row.maxOffset(), 1);
            }
        });
        on.test("scroll row: heights, a tap inside and contents that change", () -> {
            int[] taps = {0};
            Signal<List<String>> names = Signal.signal(List.of("a", "b"));
            ScrollRow row = new ScrollRow(() -> names.get().stream().<Component>map(n -> new Button(n, () -> taps[0]++)).toList());
            Rig r = new Rig(true, screen(row));
            near(row.h, 44, 0);
            r.tap(row.children.get(1));
            check(taps[0] == 1, taps[0]);
            names.set(List.of("a", "b", "c"));
            r.run(50);
            check(row.children.size() == 3, row.children.size());
        });
        on.test("refresh: only when pulled enough, only once, and it goes back", () -> {
            for (boolean ios : new boolean[] {true, false}) {
                List<Runnable> loads = new ArrayList<>();
                ListView<Integer> list = new ListView<>(Signal.listSignal(1, 2, 3), i -> i, i -> new Text("Row " + i));
                list.onRefresh(loads::add);
                Rig r = new Rig(ios, screen(list));
                r.drag(200, 100, 200, 160, true, true);
                r.run(800);
                check(loads.isEmpty(), "too soon");
                near(list.offset, 0, 0.5);
                r.drag(200, 100, 200, 420, true, true);
                r.run(800);
                check(loads.size() == 1 && r.phone.vibrations == 1, loads.size() + " " + r.phone.vibrations);
                near(list.offset, ios ? -56 : 0, 0.5);
                r.drag(200, 100, 200, 420, true, true);
                r.run(800);
                check(loads.size() == 1, "twice at the same time");
                loads.get(0).run();
                loads.get(0).run();
                r.run(800);
                near(list.offset, 0, 0.5);
                check(!list.refresh().loading(), "still loading");
                r.drag(200, 100, 200, 420, true, true);
                check(loads.size() == 2, "a second time");
                r.run(31_000);
                check(!list.refresh().loading(), "nobody stopped it");
                loads.get(1).run();
            }
        });
        on.test("refresh: in the middle of the list it only scrolls, and AppTester can do it", () -> {
            int[] loads = {0};
            ScrollView list = new ScrollView(new Column().style("height: 3000")).onRefresh(done -> { loads[0]++; done.run(); });
            Rig r = new Rig(true, screen(list));
            r.drag(200, 700, 200, 100, true, true);
            r.drag(200, 100, 200, 400, true, true);
            check(loads[0] == 0, "it refreshed");
            AppTester app = new AppTester(new App() {
                @Override public Page start() { return screen(new ScrollView(new Text("x")).onRefresh(done -> { loads[0] += 10; done.run(); })); }
            });
            app.refresh();
            check(loads[0] == 10, loads[0]);
        });
        on.test("slider: moves inside a list, with steps, limits and whole numbers", () -> {
            Signal<Integer> volume = Signal.signal(20);
            int[] released = {0};
            Slider s = new Slider(0, 100).step(5).bindWhole(volume).onRelease(() -> released[0]++);
            ScrollView list = new ScrollView(new Column(s, new Column().style("height: 2000")));
            Rig r = new Rig(true, screen(list));
            float at = 12 + 0.2f * 376;
            r.drag(at, 16, at + 100, 20, true, true);
            check(volume.get() == 45 && released[0] == 1, volume.get() + " " + released[0]);
            r.drag(at + 100, 16, 900, 16, true, true);
            check(volume.get() == 100, volume.get());
            r.drag(200, 16, 196, 300, true, true);
            check(volume.get() == 100, "going down moved it");
            list.wheel(-2000);
            volume.set(500);
            r.run(20);
            check(s.accessibleText().equals("100"), s.accessibleText());
            r.ui.pointer(UI.Pointer.DOWN, 200, 16, r.t, false);
            r.ui.pointer(UI.Pointer.UP, 200, 16, r.t, false);
            check(volume.get() == 50, "tap: " + volume.get());
        });
        on.test("slider: a range does not cross, and two thumbs together can be separated", () -> {
            Signal<Double> from = Signal.signal(20.0), to = Signal.signal(60.0);
            Slider s = new Slider(0, 100).bind(from, to).show(v -> "$" + Math.round(v));
            Rig r = new Rig(true, screen(s));
            java.util.function.DoubleFunction<Float> x = v -> 12 + (float) v / 100 * 376;
            r.drag(x.apply(20), 40, x.apply(90), 40, true, true);
            near(from.get(), 60, 0.01);
            near(to.get(), 60, 0.01);
            r.drag(x.apply(60), 40, x.apply(80), 40, true, true);
            near(from.get(), 60, 0.01);
            near(to.get(), 80, 0.5);
            r.drag(x.apply(60), 40, x.apply(10), 40, true, true);
            near(from.get(), 10, 0.5);
            check(s.accessibleText().equals("$10 - $80"), s.accessibleText());
            from.set(100.0);
            to.set(100.0);
            r.run(20);
            r.drag(x.apply(100), 40, x.apply(50), 40, true, true);
            near(from.get(), 50, 0.5);
            near(to.get(), 100, 0);
        });
        on.test("title: buttons at the right, and a long title is cut", () -> {
            int[] taps = {0};
            Button edit = new Button(Icon.EDIT, () -> taps[0]++).label("Edit");
            Screen s = new Screen() {{ title("A title that is much longer than what fits in the width of a phone"); actions(new Button(Icon.SEARCH, () -> {}).label("Search"), edit); }};
            Rig r = new Rig(true, s);
            float[] p = edit.windowPosition();
            near(p[0] + edit.w, 392, 0.5);
            near(edit.w, 44, 3);
            r.tap(edit);
            check(taps[0] == 1, taps[0]);
        });
        on.test("password: the eye shows it, also in the native field, without losing the focus", () -> {
            Signal<String> password = Signal.signal("secret");
            TextField f = new TextField("Password").password().bind(password);
            Rig r = new Rig(true, screen(new ScrollView(new Column(f))));
            r.phone.nativeText = true;
            r.tap(f);
            check(r.phone.editing.isPassword(), "it is seen");
            check(r.phone.editing.textBounds()[2] < f.w - 44, "the text goes under the eye");
            r.tap(f.children.get(0));
            check(!r.phone.editing.isPassword() && r.ui.focused == f, "it is not seen");
            check(r.ui.accessibleElements().stream().anyMatch(e -> e.text.equals("Hide password")), "a screen reader does not find the eye");
            r.tap(f.children.get(0));
            check(r.phone.editing.isPassword(), "it is still seen");
        });
        on.test("time: 12 or 24 hours, by country", () -> {
            Locale before = Locale.getDefault();
            try {
                for (Locale country : new Locale[] {Locale.US, Locale.GERMANY}) {
                    Locale.setDefault(country);
                    Signal<LocalTime> at = Signal.signal(LocalTime.of(14, 30));
                    AppTester app = new AppTester(new App() {
                        @Override public Page start() { return screen(new TimePicker("Hour").every(15).bind(at)); }
                    });
                    app.tap("Hour");
                    boolean half = country == Locale.US;
                    check(app.texts().contains("PM") == half && app.texts().contains("23") != half, app.texts());
                    if (half) app.tap("AM");
                    app.tap("9");
                    app.tap("45");
                    app.tap("OK");
                    check(at.get().equals(LocalTime.of(9, 45)), at.get());
                }
            } finally {
                Locale.setDefault(before);
            }
        });
    }
}
