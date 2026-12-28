package roboj.ui;

import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.listSignal;
import static roboj.signal.Signal.signal;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.tools.ToolProvider;
import roboj.data.DataTests;
import roboj.data.Storage;
import roboj.desktop.LayerTests;
import roboj.anim.Physics;
import roboj.lower.AppCode;
import roboj.lower.PhoneBuild;
import roboj.platform.Key;
import roboj.signal.Effect;
import roboj.signal.Reactive;
import roboj.testing.FakePlatform;

/** RoboJ's tests, without external libraries. */
public final class AllTests {
    private interface Test {
        void run() throws Exception;
    }

    private static int failed, passed;

    private static void test(String name, Test t) {
        try {
            t.run();
            passed++;
        } catch (Throwable e) {
            failed++;
            System.out.println("FAILED  " + name);
            e.printStackTrace(System.out);
        }
    }

    private static void eq(Object actual, Object expected) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    private static void near(double actual, double expected, double tolerance) {
        if (Math.abs(actual - expected) > tolerance) throw new AssertionError("expected about " + expected + " but got " + actual);
    }

    private static float opacity(Component c) {
        return c.<Float>visual(Prop.OPACITY, 1f);
    }

    private static float move(Component c) {
        return c.<Transform>visual(Prop.TRANSFORM, Transform.NONE).x();
    }

    /** Draws nothing. */
    static final Canvas BLANK = (Canvas) java.lang.reflect.Proxy.newProxyInstance(
            Canvas.class.getClassLoader(), new Class<?>[] {Canvas.class}, (p, m, a) -> null);

    private static String cssError(String css) {
        try {
            new StyleSheet(css, false);
        } catch (CssException e) {
            return e.getMessage();
        }
        throw new AssertionError("should have failed: " + css);
    }

    private static final class Rig {
        final FakePlatform host;
        final UI ui;
        double t;

        Rig(String css, Page screen) {
            this(css, screen, new FakePlatform());
        }

        Rig(String css, Page screen, FakePlatform platform) {
            host = platform;
            ui = new UI(host, css, false);
            ui.resize(400, 800, 0, 0);
            ui.start(new App() {
                @Override
                public Page start() {
                    return screen;
                }
            });
            run(20);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.advance(t);
        }

        /** Jumps to a moment. */
        void at(double millis) {
            t = millis;
            ui.advance(t);
        }

        /** Draws and tells whether something is still moving. */
        boolean asksForFrame() {
            host.frames = 0;
            ui.frame(BLANK, t);
            return host.frames > 0;
        }

        void tap(float x, float y) {
            ui.pointer(UI.Pointer.DOWN, x, y, t, false);
            run(30);
            ui.pointer(UI.Pointer.UP, x, y, t, false);
            run(200);
        }

        void tap(Component c) {
            float[] p = c.windowPosition();
            tap(p[0] + c.w / 2, p[1] + c.h / 2);
        }

        void drag(float x1, float y1, float x2, float y2, int steps) {
            ui.pointer(UI.Pointer.DOWN, x1, y1, t, false);
            for (int i = 1; i <= steps; i++) {
                t += 10;
                ui.pointer(UI.Pointer.MOVE, x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps, t, false);
                ui.advance(t);
            }
        }

        void lift(float x, float y) {
            ui.pointer(UI.Pointer.UP, x, y, t, false);
        }
    }

    private static final class TestScreen extends Screen {
        TestScreen(Component... items) {
            add(items);
        }
    }

    public static void main(String[] args) {
        java.util.Locale.setDefault(java.util.Locale.US);
        test("effects run once per batch", () -> {
            var a = signal(1);
            var b = signal(2);
            int[] runs = {0};
            Effect e = Effect.of(() -> { runs[0]++; a.get(); b.get(); });
            Reactive.batch(() -> { a.set(5); b.set(6); });
            eq(runs[0], 2);
            a.set(5);
            eq(runs[0], 2);
            e.dispose();
            a.set(7);
            eq(runs[0], 2);
        });
        test("dependencies are dynamic", () -> {
            var which = signal(true);
            var a = signal("a");
            var b = signal("b");
            List<String> seen = new ArrayList<>();
            Effect.of(() -> seen.add(which.get() ? a.get() : b.get()));
            b.set("x");
            which.set(false);
            a.set("y");
            b.set("z");
            eq(seen, List.of("a", "x", "z"));
        });
        test("computed recalculates only when needed", () -> {
            var n = signal(2);
            int[] runs = {0};
            var twice = computed(() -> { runs[0]++; return n.get() * 2; });
            eq(twice.get() + twice.get(), 8);
            eq(runs[0], 1);
            List<Integer> seen = new ArrayList<>();
            Effect.of(() -> seen.add(twice.get()));
            n.set(5);
            eq(seen, List.of(4, 10));
        });
        test("a signal cycle is detected", () -> {
            var n = signal(0);
            try {
                Effect.of(() -> n.set(n.get() + 1));
                n.set(100);
            } catch (IllegalStateException e) {
                return;
            }
            throw new AssertionError("did not detect the cycle");
        });

        test("CSS errors with line and suggestion", () -> {
            eq(cssError(".a {\n  colr: red;\n}"), "styles.css:2  \"colr\" is not supported. Did you mean color?");
            eq(cssError(".a { display: grid }"), "styles.css:1  \"display\" is not supported. Use Row, Column or flex-wrap.");
            eq(cssError(".a .b { gap: 1 }").contains("nested"), true);
            eq(cssError(".a { color: var(--primry) }").contains("--primary"), true);
            eq(cssError(".a { gap: lots }").contains("invalid value for gap"), true);
            eq(cssError(".a { gap: 1").contains("brace"), true);
            eq(cssError(".a { transition: width 1s }").contains("cannot be animated"), true);
            String pulse = "@keyframes pulse { to { opacity: 0 } }\n";
            eq(cssError(pulse + ".a { animation: pulze 1s }"), "styles.css:2  there is no @keyframes pulze. Did you mean pulse?");
            eq(cssError(pulse + ".a { animation: pulse }").contains("needs a duration"), true);
            eq(cssError(pulse + ".a { animation: 1s pulse }").contains("first"), true);
            eq(cssError(pulse + ".a { animation-name: pulse }").contains("Write it all in animation"), true);
            eq(cssError("@keyframes a {\n  to { width: 10 }\n}").startsWith("styles.css:2  width cannot be animated"), true);
            eq(cssError("@keyframes a {\n  120% { opacity: 1 }\n}").startsWith("styles.css:2  expected from, to or a percentage"), true);
            eq(cssError("@keyframes a { opacity: 1 }").contains("found \"opacity: 1\""), true);
            eq(cssError("@keyframes a { to { opacity: 1 }").contains("closing brace"), true);
            eq(cssError("@keyframes a { }").contains("is empty"), true);
            eq(cssError("@keyframes { to { opacity: 1 } }").contains("needs a name"), true);
        });
        test("style order: type, class, state, direct", () -> {
            Text t = new Text("x");
            Rig r = new Rig("Text { color: #010101; font-size: 10 } .c { color: #020202 } .c:disabled { color: #030303 }", new TestScreen(t));
            eq(t.style.color(Prop.COLOR, 0), 0xFF010101);
            t.addClass("c");
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF020202);
            t.enabled(false);
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF030303);
            t.style("color: #040404");
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF040404);
            eq(t.style.num(Prop.FONT_SIZE, 0), 10f);
        });
        test("dark mode changes the variables", () -> {
            Text t = new Text("x");
            Rig r = new Rig(":root { --k: #111111 } @media (prefers-color-scheme: dark) { :root { --k: #eeeeee } } Text { color: var(--k) }", new TestScreen(t));
            r.ui.dark(true);
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFFEEEEEE);
        });

        test("flex: distribution, space and padding", () -> {
            Component a = new Divider().style("width: 50; height: 10"), b = new Divider().style("height: 10; flex-grow: 1"), c = new Divider().style("height: 10; flex-grow: 3");
            Row row = new Row(a, b, c);
            new Rig("", new TestScreen(row.style("gap: 10; padding: 0 15")));
            eq(a.x, 15f);
            eq(a.w, 50f);
            near(b.w, 75, 0.01);
            near(c.w, 225, 0.01);
            near(c.x + c.w, 385, 0.01);
        });
        test("flex: justify, align and percentages", () -> {
            Component a = new Divider().style("width: 25%; height: 10"), b = new Divider().style("width: 100; height: 30");
            Component row = new Row(a, b).style("justify-content: space-between; gap: 0");
            new Rig("", new TestScreen(row));
            eq(a.w, 100f);
            eq(b.x, 300f);
            eq(a.y, 10f);
            eq(row.h, 30f);
        });
        test("flex-wrap moves to another line", () -> {
            List<Component> chips = new ArrayList<>();
            for (int i = 0; i < 5; i++) chips.add(new Divider().style("width: 150; height: 20"));
            Component row = new Row(chips.toArray(Component[]::new)).style("flex-wrap: wrap; gap: 10");
            new Rig("", new TestScreen(row));
            eq(row.h, 80f);
            eq(chips.get(2).y, 30f);
        });
        test("text wraps and shrinks inside a row", () -> {
            Text t = new Text("palabra ".repeat(20).strip());
            Component b = new Divider().style("width: 100; height: 10");
            new Rig("Text { line-height: 1 }", new TestScreen(new Row(t, b)));
            eq(t.w <= 292.01f, true);
            eq(b.x + b.w <= 400.01f, true);
            eq(t.h, 80f);
        });
        test("maxLines cuts with an ellipsis", () -> {
            List<String> l = Text.breakLines(new FakePlatform().texts(), "uno dos tres cuatro", new Font(10, 400), 40, 2);
            eq(l.size(), 2);
            eq(l.get(1).endsWith("…"), true);
        });

        test("buttons: tap, disabled and release outside", () -> {
            int[] taps = {0};
            Component on = new Button("a", () -> taps[0]++), off = new Button("b", () -> taps[0] += 100).enabled(false);
            Rig r = new Rig("", new TestScreen(on, off));
            r.tap(on);
            eq(taps[0], 1);
            r.tap(off);
            eq(taps[0], 1);
            r.drag(200, 20, 200, 300, 5);
            r.lift(200, 300);
            eq(taps[0], 1);
        });
        test("text field: type, move, select and paste", () -> {
            var value = signal("");
            TextField f = new TextField("x").bind(value);
            Rig r = new Rig("", new TestScreen(f));
            r.tap(f);
            r.ui.type("hola mundo");
            r.ui.key(Key.WORD_BACKSPACE, false);
            eq(value.get(), "hola ");
            r.ui.key(Key.BACKSPACE, false);
            r.ui.key(Key.HOME, false);
            r.ui.key(Key.RIGHT, true);
            r.ui.key(Key.CUT, false);
            eq(value.get(), "ola");
            eq(r.host.clipboard, "h");
            r.ui.key(Key.END, false);
            r.ui.key(Key.PASTE, false);
            r.ui.type("😀");
            eq(value.get(), "olah😀");
            r.ui.key(Key.BACKSPACE, false);
            eq(value.get(), "olah");
            value.set("nuevo");
            r.ui.type("!");
            eq(value.get(), "nuevo!");
        });

        test("the list only creates the visible rows and recycles them", () -> {
            var items = listSignal();
            items.set(IntStream.range(0, 1000).boxed().toList());
            int[] made = {0};
            var list = new ListView<>(items, i -> i, i -> { made[0]++; return new Text("fila " + i).style("height: 50"); });
            Rig r = new Rig("", new TestScreen(list));
            eq(list.children.size() < 25, true);
            eq(made[0] < 25, true);
            int before = made[0];
            items.add(1000);
            r.run(20);
            eq(made[0], before);
            list.scrollTo(500);
            r.run(20);
            eq(list.children.stream().anyMatch(c -> c.accessibleText().equals("fila 500")), true);
            eq(list.children.size() < 30, true);
        });
        test("iOS scrolling: bounces and returns to the edge", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 3000"));
            Rig r = new Rig("", new TestScreen(s));
            r.drag(200, 100, 200, 500, 20);
            eq(s.offset < -50 && s.offset > -300, true);
            r.run(200);
            r.lift(200, 500);
            r.run(2000);
            eq(s.offset, 0f);
            r.drag(200, 700, 200, 300, 8);
            r.lift(200, 300);
            float atLift = s.offset;
            r.run(3000);
            eq(s.offset > atLift + 200, true);
            eq(s.moving(), false);
        });
        test("leaving mid-bounce does not leave the list shifted", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 300"));
            Screen first = new TestScreen(s);
            Rig r = new Rig("", first);
            r.drag(200, 500, 200, 300, 10);
            r.lift(200, 300);
            r.run(30);
            eq(s.offset > 0, true);
            first.removeChild(s);
            r.run(500);
            first.addChild(0, s);
            r.run(20);
            eq(s.offset, 0f);
        });
        test("Android scrolling: does not pass the edge", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 1500"));
            Rig r = new Rig("", new TestScreen(s));
            r.host.ios = false;
            r.drag(200, 100, 200, 500, 10);
            eq(s.offset, 0f);
            r.lift(200, 500);
            for (int i = 0; i < 4; i++) {
                r.drag(200, 700, 200, 100, 5);
                r.lift(200, 100);
                r.run(1500);
            }
            eq(s.offset, s.maxOffset());
        });
        test("swiping a list does not press its buttons", () -> {
            int[] taps = {0};
            ScrollView s = new ScrollView(new Column(new Button("a", () -> taps[0]++), new Divider().style("height: 2000")));
            Rig r = new Rig("", new TestScreen(s));
            r.drag(200, 23, 200, 10, 2);
            r.drag(200, 23, 200, -80, 6);
            r.lift(200, -80);
            eq(taps[0], 0);
        });
        test("physics: friction stops where predicted", () -> {
            var f = new Physics.Friction(0.135, 0, 1000);
            near(f.x(10), f.finalX(), 0.01);
            near(f.x(f.timeAt(300)), 300, 0.01);
        });

        test("navigation: open, back and edge gesture", () -> {
            Screen first = new TestScreen(new Text("uno")), second = new TestScreen(new Text("dos")), third = new TestScreen(new Text("tres"));
            Rig r = new Rig("", first);
            r.ui.push(second);
            r.run(600);
            eq(r.ui.depth(), 2);
            r.drag(5, 400, 300, 400, 10);
            r.lift(300, 400);
            r.run(600);
            eq(r.ui.pages(), List.of(first));
            eq(second.ui == null, true);
            r.ui.push(third);
            r.run(600);
            r.drag(5, 400, 60, 400, 30);
            r.run(100);
            r.lift(60, 400);
            r.run(600);
            eq(r.ui.depth(), 2);
            eq(r.ui.back(), true);
            r.run(600);
            eq(r.ui.back(), false);
        });
        test("visible with animation takes space until it disappears", () -> {
            var on = signal(true);
            Component a = new Divider().style("height: 100").visible(on::get, Component.Motion.SLIDE);
            Component b = new Text("b");
            Rig r = new Rig("Screen { gap: 0 }", new TestScreen(a, b));
            eq(b.y, 100f);
            on.set(false);
            r.run(100);
            eq(b.y > 0 && b.y < 100, true);
            r.run(300);
            eq(b.y, 0f);
        });
        test("transitions are interrupted without jumps", () -> {
            Component a = new Divider().style("height: 10");
            Rig r = new Rig("Divider { opacity: 0; transition: opacity 200ms linear } .on { opacity: 1 }", new TestScreen(a));
            a.addClass("on");
            r.run(120);
            float middle = a.<Float>visual(Prop.OPACITY, 0f);
            eq(middle > 0.3f && middle < 0.8f, true);
            a.removeClass("on");
            r.run(20);
            near(a.<Float>visual(Prop.OPACITY, 0f), middle, 0.2);
            r.run(400);
            eq(a.<Float>visual(Prop.OPACITY, 9f), 0f);
        });
        MapTests.all((name, body) -> test(name, body::run));
        LookTests.all((name, body) -> test(name, body::run));
        GestureTests.all((name, body) -> test(name, body::run));
        GestureTests.sheets((name, body) -> test(name, body::run));
        roboj.cli.LibraryTests.all((name, body) -> test(name, body::run));
        roboj.cli.PluginTests.all((name, body) -> test(name, body::run));
        NativeViewTests.all((name, body) -> test(name, body::run));
        roboj.cli.PhoneTests.all((name, body) -> test(name, body::run));
        LanguageTests.all((name, body) -> test(name, body::run));
        roboj.desktop.SimulatorTests.all((name, body) -> test(name, body::run));
        SwipeTests.all((name, body) -> test(name, body::run));
        MediaTests.all((name, body) -> test(name, body::run));
        PhoneTests.all((name, body) -> test(name, body::run));
        SvgTests.all((name, body) -> test(name, body::run));
        AppStateTests.all((name, body) -> test(name, body::run));
        DataTests.all((name, check) -> test(name, check::run));
        LayerTests.all((name, check) -> test(name, check::run));
        test("grow survives a later style", () -> {
            Component a = new Divider().grow().style("width: 10"), b = new Divider().grow().style("flex-grow: 0; height: 5");
            new Rig("", new TestScreen(a, b));
            eq(a.style.num(Prop.FLEX_GROW, 0), 1f);
            eq(b.style.num(Prop.FLEX_GROW, 1), 0f);
        });
        test("Tasks.ui returns to the UI thread", () -> {
            Rig r = new Rig("", new TestScreen());
            Thread main = Thread.currentThread(), other;
            Thread[] ran = new Thread[1];
            (other = new Thread(() -> Tasks.ui(() -> ran[0] = Thread.currentThread()))).start();
            other.join();
            r.host.finishBackgroundWork();
            eq(ran[0], main);
        });
        test("keyframes: percentages, own value and repetitions", () -> {
            Component a = new Divider().style("height: 10; animation: pulse 100ms linear 2");
            Rig r = new Rig("Divider { opacity: 0.8 } @keyframes pulse { 50% { opacity: 0.4 } }", new TestScreen(a));
            double start = 0;
            r.at(start + 25);
            near(opacity(a), 0.6, 0.01);
            r.at(start + 50);
            near(opacity(a), 0.4, 0.01);
            r.at(start + 175);
            near(opacity(a), 0.6, 0.01);
            r.at(start + 200);
            eq(opacity(a), 0.8f);
            eq(r.asksForFrame(), false);
        });
        test("keyframes: from, to, transform, alternate, delay and forwards", () -> {
            Component a = new Divider().style("height: 10; animation: go 100ms linear 100ms both"),
                    b = new Divider().style("height: 10; animation: go 100ms linear infinite alternate"),
                    c = new Divider().style("height: 10; animation: go 100ms linear 100ms");
            Rig r = new Rig("@keyframes go { from { transform: translateX(10); background: black } to { transform: translateX(20); background: white } }",
                    new TestScreen(a, b, c));
            r.at(50);
            eq(move(a), 10f);
            eq(move(b), 15f);
            eq(move(c), 0f);
            r.at(125);
            near(move(a), 12.5, 0.01);
            near(move(b), 17.5, 0.01);
            near(move(c), 12.5, 0.01);
            r.at(500);
            eq(move(a), 20f);
            eq(a.<Integer>visual(Prop.BACKGROUND_COLOR, 0), 0xFFFFFFFF);
            eq(move(c), 0f);
        });
        test("keyframes start with the class, stop without it and go on through other changes", () -> {
            Component a = new Divider().style("height: 10");
            Rig r = new Rig("Divider { opacity: 1; transition: opacity 50ms linear } .on { animation: fade 200ms linear infinite } .other { gap: 1 }"
                    + " @keyframes fade { from { opacity: 0.2 } to { opacity: 0.6 } }", new TestScreen(a));
            r.at(1000);
            eq(r.asksForFrame(), false);
            a.addClass("on");
            r.at(1000);
            near(opacity(a), 0.2, 0.01);
            r.at(1100);
            near(opacity(a), 0.4, 0.01);
            a.addClass("other").style("height: 10; opacity: 0");
            r.at(1150);
            near(opacity(a), 0.5, 0.01);
            r.ui.dark(true);
            r.at(1150);
            near(opacity(a), 0.5, 0.01);
            r.ui.css(".on { animation: fade 200ms linear infinite } @keyframes fade { from { opacity: 0 } to { opacity: 0.6 } }");
            r.at(1150);
            near(opacity(a), 0, 0.01);
            eq(r.asksForFrame(), true);
            a.removeClass("on").style("height: 10");
            r.at(1300);
            eq(opacity(a), 1f);
            eq(r.asksForFrame(), false);
        });
        test("keyframes: a loop rests off screen, and play again on appearing", () -> {
            Component a = new Divider().style("height: 10; animation: fade 100ms linear infinite");
            var on = signal(true);
            ScrollView s = new ScrollView(a, new Divider().style("height: 3000"));
            Rig r = new Rig("@keyframes fade { from { opacity: 0 } to { opacity: 1 } } .once { animation: fade 100ms linear }", new TestScreen(s));
            r.at(200);
            eq(r.asksForFrame(), true);
            s.wheel(500);
            r.at(2000);
            r.at(4000);
            eq(r.asksForFrame(), false);

            Component once = new Divider().style("height: 10").addClass("once").visible(on::get);
            r = new Rig("@keyframes fade { from { opacity: 0 } to { opacity: 1 } } .once { animation: fade 100ms linear }", new TestScreen(once));
            r.at(1000);
            eq(opacity(once), 1f);
            on.set(false);
            r.at(1100);
            on.set(true);
            r.at(1200);
            eq(opacity(once), 0f);
            r.at(1250);
            near(opacity(once), 0.5, 0.01);
        });
        test("keyframes respect the phone's reduce motion", () -> {
            FakePlatform phone = new FakePlatform();
            phone.reduceMotion = true;
            Component loop = new Divider().style("height: 10; animation: fade 100ms infinite"),
                    end = new Divider().style("height: 10; animation: fade 100ms forwards");
            Rig r = new Rig("Divider { opacity: 0.5 } @keyframes fade { from { opacity: 0 } to { opacity: 0.9 } }", new TestScreen(loop, end), phone);
            r.at(30);
            eq(opacity(loop), 0.5f);
            eq(opacity(end), 0.9f);
            eq(r.asksForFrame(), false);
        });
        test("accessibility: roles and names", () -> {
            var on = signal(true);
            Rig r = new Rig("", new TestScreen(new Button("Save", () -> {}), new Checkbox("Accept").bind(on), new Text("hola")));
            eq(r.ui.accessibleElements().stream().map(e -> e.role + ":" + e.text).toList(), List.of("button:Save", "checkbox:Accept, on", "text:hola"));
            r.ui.accessibleElements().get(1).activate();
            eq(on.get(), false);
        });

        test("text area: lines, arrows and line break", () -> {
            var value = signal("");
            TextArea a = new TextArea("Notes").bind(value);
            Rig r = new Rig("TextArea { font-size: 10; line-height: 1; padding: 0; border: none; min-height: 0; width: 50 }", new TestScreen(new Row(a)));
            r.tap(a);
            r.ui.type("uno dos tres cuatro");
            r.run(20);
            eq(a.h, 30f);
            r.ui.key(Key.UP, false);
            r.ui.key(Key.HOME, false);
            r.ui.type("X");
            eq(value.get(), "uno dos Xtres cuatro");
            r.ui.key(Key.ENTER, false);
            eq(value.get(), "uno dos X\ntres cuatro");
            r.ui.key(Key.DOWN, false);
            r.ui.key(Key.END, false);
            r.ui.type("!");
            eq(value.get().endsWith("cuatro!"), true);
        });
        test("the native field gets focus and returns the changes", () -> {
            var phone = new FakePlatform();
            phone.nativeText = true;
            var value = signal("a");
            TextField f = new TextField("x").bind(value);
            Rig r = new Rig("", new TestScreen(f), phone);
            r.tap(f);
            eq(phone.editing == f.editable, true);
            phone.editing.nativeChange("abc");
            eq(value.get(), "abc");
            r.ui.blur();
            eq(phone.editing == null, true);
        });
        test("the keyboard does not cover the active field", () -> {
            TextField f = new TextField("x");
            ScrollView s = new ScrollView(new Column(new Divider().style("height: 700"), f, new Divider().style("height: 300")));
            Rig r = new Rig("", new TestScreen(s));
            r.tap(f);
            r.ui.resize(400, 800, 0, 300);
            r.run(30);
            eq(f.windowPosition()[1] + f.h <= 500, true);
        });
        test("dialog: accept, tap outside and back button", () -> {
            int[] yes = {0};
            Rig r = new Rig("", new TestScreen(new Button("fondo", () -> yes[0] += 100)));
            Dialog.confirm("Sure?", () -> yes[0]++);
            r.run(300);
            eq(r.ui.accessibleElements().stream().map(e -> e.text).toList().contains("fondo"), false);
            r.ui.accessibleElements().getLast().activate();
            r.run(300);
            eq(yes[0], 1);
            eq(r.ui.accessibleElements().size(), 1);
            Dialog.alert("hola");
            r.run(300);
            r.tap(5, 5);
            r.run(300);
            eq(r.ui.accessibleElements().size(), 1);
            Dialog.alert("hola");
            r.run(300);
            eq(r.ui.back(), true);
            r.run(300);
            eq(r.ui.back(), false);
            eq(yes[0], 1);
        });
        test("Select and DatePicker change their signal", () -> {
            var size = signal((String) null);
            var date = signal(java.time.LocalDate.of(2026, 2, 10));
            Component s = new Select<>("Size", List.of("S", "M")).bind(size), d = new DatePicker("Date").bind(date);
            Rig r = new Rig("", new TestScreen(s, d));
            r.tap(s);
            r.run(400);
            r.ui.accessibleElements().stream().filter(e -> e.text.equals("M")).findFirst().orElseThrow().activate();
            r.run(400);
            eq(size.get(), "M");
            r.tap(d);
            r.run(400);
            r.ui.accessibleElements().stream().filter(e -> e.text.equals("28")).findFirst().orElseThrow().activate();
            eq(date.get(), java.time.LocalDate.of(2026, 2, 28));
        });
        test("image: proportions and a photo that changes", () -> {
            var phone = new FakePlatform();
            var photo = signal((roboj.device.Photo) null);
            Component i = new Image(photo::get, "Foto").style("width: 100");
            Rig r = new Rig("", new TestScreen(new Row(i)), phone);
            photo.set(new roboj.device.Photo(new byte[] {40, 20}));
            phone.finishBackgroundWork();
            r.run(20);
            eq(i.w, 100f);
            eq(i.h, 50f);
        });
        test("services: photo, denied permission, notifications and saved data", () -> {
            var phone = new FakePlatform();
            Rig r = new Rig("", new TestScreen(new Text("x")), phone);
            var got = new ArrayList<Integer>();
            roboj.device.Camera.takePhoto(p -> got.add(p.size()));
            eq(got, List.of(1));
            phone.denied.add("camera");
            roboj.device.Camera.takePhoto(p -> got.add(p.size()));
            r.run(300);
            eq(got.size(), 1);
            r.ui.accessibleElements().getLast().activate();
            eq(phone.settingsOpened, 1);
            roboj.device.Notifications.after(java.time.Duration.ofMinutes(1), "a", "b");
            roboj.device.Notifications.show("c", "d");
            roboj.device.Notifications.cancelAll();
            eq(phone.notifications, List.of("c: d"));
            var name = Storage.signal("nombre", "");
            name.set("Ana");
            eq(Storage.signal("nombre", "").get(), "Ana");
            eq(Storage.signal("n", 3).get(), 3);
            var list = Storage.list("lista", (String x) -> x, x -> x);
            list.set(List.of("uno\ndos", "", "a\\n"));
            eq(Storage.list("lista", (String x) -> x, x -> x).get(), List.of("uno\ndos", "", "a\\n"));
        });
        test("AppLayout: tabs, fixed menu and preserved state", () -> {
            var text = signal("");
            Tab one = new Tab("One", Icon.HOME, () -> new TestScreen(new TextField("field").bind(text)));
            Tab two = new Tab("Two", Icon.USER, () -> new TestScreen(new Text("second"))).badge(() -> 4);
            AppLayout m = new AppLayout() {
                {
                    title("App");
                    addTabs(one, two);
                }
            };
            Rig r = new Rig("", m);
            var tabs = r.ui.accessibleElements().stream().filter(e -> e.role.equals("tab")).toList();
            eq(tabs.stream().map(e -> e.text.split(",")[0]).toList(), List.of("One", "Two"));
            eq(two.opened(), false);
            Screen first = one.screen();
            r.tap(300, 785);
            eq(m.selected() == two, true);
            eq(r.ui.accessibleElements().stream().anyMatch(e -> e.text.equals("second")), true);
            r.tap(100, 785);
            eq(one.screen() == first, true);
            r.ui.resize(900, 700, 0, 0);
            r.run(20);
            eq(r.ui.accessibleElements().stream().noneMatch(e -> e.role.equals("tab")), true);
            eq(first.x, 250f);
            eq(first.w, 650f);
            r.tap(100, 130);
            eq(m.selected() == two, true);
            m.select(one);
            eq(m.selected() == one, true);
            AppLayout next = new AppLayout() {
                {
                    addTabs(new Tab("One", Icon.HOME, () -> new TestScreen()), new Tab("Two", Icon.USER, () -> new TestScreen()));
                }
            };
            m.select(two);
            List<Screen> copied = new ArrayList<>();
            UI.restoreTabs(m, next, (from, to) -> copied.add(from));
            eq(copied, List.of(first, two.screen()));
            eq(next.selected().text(), "Two");
        });
        test("Composite: own style name, own margins and content nobody else reaches", () -> {
            class Badge extends Composite {
                Badge(Component inside) {
                    content(inside);
                }
            }
            Component inside = new Divider().style("height: 20; margin: 5 10");
            Badge badge = new Badge(inside).grow() instanceof Badge b ? b : null;
            Component side = new Divider().style("width: 100; height: 10");
            new Rig("Badge { padding: 3 } Row { gap: 0 }", new TestScreen(new Row(badge, side)));
            eq(badge.w, 300f);
            eq(badge.h, 36f);
            eq(inside.x, 13f);
            eq(inside.y, 8f);
            eq(inside.w, 274f);
            try {
                badge.content(new Divider());
            } catch (IllegalStateException e) {
                return;
            }
            throw new AssertionError("should accept only one content");
        });
        test("encapsulation: what an app can and cannot write", () -> {
            for (String code : List.of(
                    "new TextField(\"a\").addClass(\"x\").style(\"gap: 1\").grow().bind(text)",
                    "new Checkbox(\"a\").addClass(\"x\").bind(on)",
                    "new Select<>(\"a\", java.util.List.of(\"b\")).grow().bind(text)",
                    "new Row().addClass(\"x\").add(new Text(\"a\"))",
                    "new TextField(\"a\").keyboard(Keyboard.EMAIL)",
                    "new Mine().addClass(\"x\").visible(() -> true)")) {
                if (!compiles(code)) throw new AssertionError("should compile: " + code);
            }
            for (String code : List.of(
                    "layout.add(new Text(\"a\"))",
                    "screen.add(new Text(\"a\"))",
                    "new Dynamic(() -> null).add(new Text(\"a\"))",
                    "new Mine().content(new Text(\"a\"))",
                    "new Mine().add(new Text(\"a\"))",
                    "new Button(\"a\", () -> {}).add(new Text(\"a\"))",
                    "new TextField(\"a\").nativeChange(\"b\")",
                    "new Tab(\"a\", Icon.BOX, () -> layout)",
                    "new Component() {}",
                    "new Row().x")) {
                if (compiles(code)) throw new AssertionError("should not compile: " + code);
            }
        });
        test("SVG icons", () -> {
            for (Icon i : Icon.values()) {
                float[] box = {99, 99, -99, -99};
                i.path().replay(new roboj.ui.Path.Sink() {
                    void see(float x, float y) {
                        box[0] = Math.min(box[0], x);
                        box[1] = Math.min(box[1], y);
                        box[2] = Math.max(box[2], x);
                        box[3] = Math.max(box[3], y);
                    }
                    @Override public void move(float x, float y) { see(x, y); }
                    @Override public void line(float x, float y) { see(x, y); }
                    @Override public void cubic(float a, float b, float c, float d, float x, float y) { see(x, y); }
                    @Override public void close() {}
                });
                if (box[0] < 0 || box[1] < 0 || box[2] > 24 || box[3] > 24 || box[2] < 10) throw new AssertionError(i + " " + java.util.Arrays.toString(box));
            }
        });
        test("permissions deduced from the code", () -> {
            Path dir = Files.createTempDirectory("roboj"), src = dir.resolve("P.java");
            Files.writeString(src, "class P { void f() { roboj.device.Camera.takePhoto(p -> {}); roboj.device.Share.text(\"x\"); } }");
            ToolProvider.getSystemJavaCompiler().run(null, null, null, "-cp", "build/classes", "-d", dir.resolve("out").toString(), src.toString());
            eq(roboj.lower.Permission.usedBy(new AppCode(dir.resolve("out"))).toString(), "[CAMERA]");
        });

        if (Runtime.version().feature() >= 25) test("converted Java 25 behaves the same", AllTests::java25);
        test("the checker finds what phones do not have", () -> {
            Path dir = Files.createTempDirectory("roboj");
            Path src = dir.resolve("Bad.java");
            Files.writeString(src, "class Bad { void f() { Thread.ofVirtual(); \"a\".isBlank(); java.util.List.of(1).getFirst(); } }");
            ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", dir.resolve("out").toString(), src.toString());
            var w = PhoneBuild.warnings(new AppCode(dir.resolve("out")));
            eq(w.size(), 1);
            eq(w.iterator().next(), "Bad.java:1  Thread.ofVirtual() is not available on phones. Use Tasks.run(...).");
        });

        System.out.println(passed + " tests passed" + (failed > 0 ? ", " + failed + " failed" : ""));
        System.exit(failed > 0 ? 1 : 0);
    }

    /** Compiles an expression as an app would, outside RoboJ's packages. */
    private static boolean compiles(String expression) throws Exception {
        Path dir = Files.createTempDirectory("roboj"), src = dir.resolve("Use.java");
        Files.writeString(src, """
                import roboj.signal.Signal;
                import roboj.ui.*;
                class Use {
                    static class Mine extends Composite { Mine() { content(new Row()); } }
                    Object use(Signal<String> text, Signal<Boolean> on, AppLayout layout, Screen screen) { return\s""" + expression + "; }\n}\n");
        return ToolProvider.getSystemJavaCompiler().run(null, null, new ByteArrayOutputStream(), "-proc:none", "-cp", "build/classes", "-d", dir.toString(), src.toString()) == 0;
    }

    private static void java25() throws Exception {
        Path dir = Files.createTempDirectory("roboj"), classes = dir.resolve("out"), jar = dir.resolve("app.jar");
        eq(ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "25", "-encoding", "UTF-8", "-d", classes.toString(), "tests/java25/Java25.java"), 0);
        PhoneBuild.jar(new AppCode(classes), jar);
        String before = output(classes.toUri().toURL()), after = output(jar.toUri().toURL());
        eq(before.lines().count() > 30, true);
        eq(after, before);
    }

    private static String output(URL where) throws Exception {
        PrintStream console = System.out;
        var bytes = new ByteArrayOutputStream();
        try (var loader = new URLClassLoader(new URL[] {where}, ClassLoader.getPlatformClassLoader())) {
            System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
            var main = Class.forName("Java25", true, loader).getMethod("main", String[].class);
            main.invoke(null, (Object) new String[0]);
        } finally {
            System.setOut(console);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
