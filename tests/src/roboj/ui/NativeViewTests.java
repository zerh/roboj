package roboj.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import roboj.cli.LibraryTests;
import roboj.plugin.NativeBox;
import roboj.signal.Signal;
import roboj.testing.AppTester;

/** A view of the phone in the place of a component. */
final class NativeViewTests {
    private NativeViewTests() {}

    private static final class Pad extends NativeView<Pad> {
        final List<String> log = new ArrayList<>();
        boolean embedded = true;

        @Override
        protected NativeBox open() {
            log.add("open");
            return new NativeBox() {
                @Override public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) { add("at " + (int) x + "," + (int) y + " " + (int) w + "x" + (int) h + " sees " + (int) (bottom - top)); }
                @Override public void hide() { add("hide"); }
                @Override public void close() { add("close"); }
                @Override public boolean embedded() { return embedded; }
                @Override public void tapped() { add("tap"); }
            };
        }

        private void add(String what) {
            if (log.isEmpty() || !log.getLast().equals(what)) log.add(what);
        }

        @Override
        protected void closed() {
            log.add("closed");
        }

        String last() {
            return log.getLast();
        }
    }

    static void all(LibraryTests.Runner on) {
        on.test("NativeView: has its size, a new view each time it is on screen, and the touches are of the phone", () -> {
            Pad pad = new Pad();
            Signal<Boolean> there = Signal.signal(true);
            AppTester t = new AppTester(new App() {
                @Override public Page start() { return new Screen() {{ add(new Column(new Text("Sign here"), new Dynamic(() -> there.get() ? pad : new Text("Done")).style("width: 100%"))); }}; }
            });
            check(pad.h == pad.w * 3 / 4 && pad.last().endsWith("sees " + (int) pad.h), pad.log);
            check(!pad.tappable(), "a tap is for the phone");
            there.set(false);
            t.settle(100);
            check(pad.log.subList(pad.log.size() - 2, pad.log.size()).equals(List.of("close", "closed")), pad.log);
            pad.embedded = false;
            there.set(true);
            t.settle(100);
            check(pad.tappable() && Collections.frequency(pad.log, "open") == 2, pad.log);
            pad.tapped(1, 1);
            check(pad.last().equals("tap"), pad.log);
        });
    }

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }
}
