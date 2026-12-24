package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import roboj.signal.Signal;
import roboj.testing.FakePlatform;

/** The theme while the app runs, things on top of others, proportions, and placing without repeating work. */
final class LookTests {
    private LookTests() {}

    private static void near(double a, double b) {
        if (Math.abs(a - b) > 0.02) throw new AssertionError("expected " + b + " but got " + a);
    }

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static UI open(FakePlatform phone, String css, Component... content) {
        UI ui = new UI(phone, css, false);
        ui.resize(400, 800, 0, 0);
        Screen screen = new Screen() {{ add(content); }};
        ui.start(new App() {
            @Override public Page start() { return screen.style("padding: 0"); }
        });
        for (int i = 0; i < 60; i++) ui.advance(i * 16);
        return ui;
    }

    private static String failure(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            return e.getMessage();
        }
        throw new AssertionError("it should have failed");
    }

    static void all(MapTests.Runner on) {
        on.test("theme: a variable changes the whole app, and a mistake changes nothing", () -> {
            Row box = new Row().style("height: 10; background: var(--primary)");
            UI ui = open(new FakePlatform(), ":root { --sale: #ff0000; }", box);
            Supplier<Integer> color = () -> { ui.advance(5000); return box.<Integer>visual(Prop.BACKGROUND_COLOR, 0); };
            Theme.set("--primary", "#112233", "#445566");
            check(color.get() == 0xFF112233, Integer.toHexString(color.get()));
            Theme.dark(true);
            check(color.get() == 0xFF445566, Integer.toHexString(color.get()));
            check(failure(() -> Theme.set("--primry", "#000")).contains("Did you mean --primary"), "no hint");
            check(failure(() -> Theme.set("--primary", "#fff", "blu")).contains("blu"), "the wrong color was accepted");
            check(failure(() -> Theme.set("--primary", "blu", "#fff")).contains("blu"), "the wrong color of the other mode was accepted");
            check(color.get() == 0xFF445566, "the mistake changed something");
            Theme.set("--sale", "#00ff00");
            ui.css(":root { --sale: #ff0000; } Row { gap: 1; }");
            check(color.get() == 0xFF445566, "reloading the styles forgot it");
            Theme.reset();
            Theme.followPhone();
            check(color.get() == 0xFF006AF5, Integer.toHexString(color.get()));
        });
        on.test("theme: dark by the app or by the phone", () -> {
            FakePlatform phone = new FakePlatform();
            Text mode = new Text(() -> Theme.isDark() ? "night" : "day");
            UI ui = open(phone, "", mode);
            check(mode.accessibleText().equals("day") && phone.appearance == null, "start");
            Theme.dark(true);
            check(mode.accessibleText().equals("night") && phone.appearance, "forced");
            ui.dark(false);
            check(mode.accessibleText().equals("night"), "the phone won");
            Theme.followPhone();
            check(mode.accessibleText().equals("day") && phone.appearance == null, "back to the phone");
            ui.dark(true);
            check(mode.accessibleText().equals("night"), "it does not follow the phone");
        });
        on.test("stack: each one in its place, and on top for the finger", () -> {
            List<String> taps = new ArrayList<>();
            Component base = new Column().style("width: 200; height: 100").onTap(() -> taps.add("base"));
            Component plus = new Row().style("width: 40; height: 30; margin: 5").onTap(() -> taps.add("plus"));
            Component badge = new Row().style("width: 20; height: 20; margin: -8 -8 0 0"), middle = new Row().style("width: 10; height: 10"), veil = new Column();
            Stack s = new Stack(base).over(veil, Place.FILL).over(plus, Place.BOTTOM_RIGHT).over(badge, Place.TOP_RIGHT).over(middle, Place.CENTER).style("align-self: flex-start");
            UI ui = open(new FakePlatform(), "", s);
            near(s.w, 200); near(s.h, 100);
            near(plus.x, 155); near(plus.y, 65);
            near(badge.x, 188); near(badge.y, -8);
            near(middle.x, 95); near(middle.y, 45);
            near(veil.w, 200); near(veil.h, 100);
            ui.pointer(UI.Pointer.DOWN, 170, 80, 2000, false);
            ui.pointer(UI.Pointer.UP, 170, 80, 2020, false);
            check(taps.equals(List.of("plus")), taps);
        });
        on.test("stack: over a list that fills the screen", () -> {
            ListView<Integer> list = new ListView<>(Signal.listSignal(1, 2, 3), i -> i, i -> new Text("" + i));
            Component plus = new Row().style("width: 60; height: 60; margin: 0 20 16 0");
            Stack s = new Stack(list).over(plus, Place.BOTTOM_RIGHT).grow();
            open(new FakePlatform(), "", s);
            near(list.h, 800); near(list.w, 400);
            near(plus.x, 320); near(plus.y, 724);
        });
        on.test("aspect-ratio: from the width, from the height and in a row that stretches", () -> {
            Component wide = new Column().style("aspect-ratio: 16 / 9"), fixed = new Column().style("height: 50; aspect-ratio: 2"), square = new Column().style("aspect-ratio: 1"),
                    half = new Column().style("width: 50%; aspect-ratio: 4/3"), grows = new Column().style("aspect-ratio: 1").grow(), other = new Column().style("aspect-ratio: 1").grow();
            Row row = new Row(square, new Column().style("height: 80; width: 10")).style("align-items: stretch; gap: 0");
            open(new FakePlatform(), "", wide, new Row(fixed), row, half, new Row(grows, other).style("gap: 20"));
            near(wide.w, 400); near(wide.h, 225);
            near(fixed.w, 100); near(fixed.h, 50);
            near(square.w, 80); near(square.h, 80);
            near(half.w, 200); near(half.h, 150);
            near(grows.w, 190); near(grows.h, 190);
            check(failure(() -> Css.inline("aspect-ratio: 16:9")).contains("16 / 9"), "no explanation");
        });
        on.test("layout: remembering sizes gives the same places as calculating everything", () -> {
            Random random = new Random(3);
            for (int i = 0; i < 300; i++) {
                long seed = random.nextLong();
                List<Float> a = places(seed, true), b = places(seed, false);
                check(a.equals(b), "different with seed " + seed + "\n" + a + "\n" + b);
            }
        });
    }

    /** Where everything ends up in a screen made at random. */
    private static List<Float> places(long seed, boolean remember) {
        Component.remember = remember;
        try {
            Component root = random(new Random(seed), 5);
            open(new FakePlatform(), "", root);
            List<Float> out = new ArrayList<>();
            collect(root, out);
            return out;
        } finally {
            Component.remember = true;
        }
    }

    private static void collect(Component c, List<Float> out) {
        out.addAll(List.of(c.x, c.y, c.w, c.h));
        for (Component child : c.children) collect(child, out);
    }

    private static Component random(Random r, int depth) {
        String[] align = {"stretch", "flex-start", "center", "flex-end"};
        String css = (r.nextInt(4) == 0 ? "width: " + (r.nextBoolean() ? "60%" : "120") + ";" : "") + (r.nextInt(6) == 0 ? "height: 70;" : "") + (r.nextInt(7) == 0 ? "aspect-ratio: 1.5;" : "")
                + (r.nextInt(3) == 0 ? "align-items: " + align[r.nextInt(4)] + ";" : "") + (r.nextInt(4) == 0 ? "padding: 7;" : "") + (r.nextInt(5) == 0 ? "margin: 3 6;" : "")
                + (r.nextInt(6) == 0 ? "flex-wrap: wrap;" : "") + (r.nextInt(5) == 0 ? "max-width: 150;" : "") + "gap: " + r.nextInt(9);
        if (depth == 0 || r.nextInt(5) == 0) return new Text("word ".repeat(1 + r.nextInt(14)).strip()).style(css);
        Component[] inside = new Component[1 + r.nextInt(3)];
        for (int i = 0; i < inside.length; i++) inside[i] = random(r, depth - 1);
        Component made = switch (r.nextInt(5)) {
            case 0, 1 -> new Row(inside).style(css);
            case 2 -> new Stack(inside[0]).over(new Text("over"), Place.values()[r.nextInt(10)]).style(css);
            default -> new Column(inside).style(css);
        };
        return r.nextInt(3) == 0 ? made.grow() : made;
    }
}
