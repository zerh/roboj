package roboj.ui;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntFunction;
import roboj.testing.FakePlatform;

/** How long it takes to place a screen after something in it changes. A frame has 16.7 ms, or 8.3 ms at 120 Hz. */
public final class Bench {
    private Bench() {}

    private static final Canvas BLANK = (Canvas) java.lang.reflect.Proxy.newProxyInstance(
            Canvas.class.getClassLoader(), new Class<?>[] {Canvas.class}, (p, m, a) -> null);

    public static void main(String[] args) {
        System.out.println("Java " + Runtime.version().feature() + ", " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        for (int depth : new int[] {4, 8, 12, 16, 20}) measure("column in column, " + depth + " deep", n -> nested(depth, false));
        for (int depth : new int[] {4, 8, 12, 16, 20}) measure("row in column, " + depth + " deep", n -> nested(depth, true));
        for (int rows : new int[] {20, 100, 500}) measure(rows + " cards in a ScrollView", n -> cards(rows));
    }

    private static Component nested(int depth, boolean mixed) {
        Component inside = new Text("The deepest text of all");
        for (int i = 0; i < depth; i++) {
            Text next = new Text("Level " + i);
            inside = mixed && i % 2 == 0 ? new Row(next, inside) : new Column(next, inside);
        }
        return inside;
    }

    private static Component cards(int count) {
        Column all = new Column();
        for (int i = 0; i < count; i++) {
            all.add(new Column(
                    new Row(new IconView(Icon.STAR), new Column(new Text("Card number " + i), new Text("With a second line of text that is a little longer than the screen")).grow(), new Text("$" + i)),
                    new Row(new Button("Save", () -> {}), new Button("Delete", () -> {}))).addClass("card"));
        }
        return new ScrollView(all);
    }

    private static void measure(String name, IntFunction<Component> make) {
        Text changing = new Text("0");
        Component content = make.apply(0);
        UI ui = new UI(new FakePlatform(), ".card { padding: 14; border: 1px solid #ccc; }", false);
        ui.resize(390, 844, 0, 0);
        Screen screen = new Screen() {{ add(changing, content); }};
        ui.start(new App() {
            @Override public Page start() { return screen; }
        });
        double[] now = {0};
        int runs = 60;
        double[] millis = new double[runs];
        long limit = System.nanoTime() + 6_000_000_000L;
        int done = 0;
        for (int i = -40; i < runs && (System.nanoTime() < limit || done < 1); i++) {
            changing.invalidate();
            long begin = System.nanoTime();
            ui.advance(now[0] += 16);
            if (i >= 0 || System.nanoTime() > limit) millis[done++] = (System.nanoTime() - begin) / 1e6;
        }
        double[] sorted = Arrays.copyOf(millis, done);
        Arrays.sort(sorted);
        System.out.printf(Locale.ROOT, "%-36s %9.2f ms%n", name, sorted[done / 2]);
        ui.dispose();
    }
}
