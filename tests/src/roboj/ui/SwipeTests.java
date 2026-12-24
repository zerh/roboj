package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import roboj.signal.ListSignal;
import roboj.signal.Signal;
import roboj.testing.AppTester;
import roboj.testing.FakePlatform;

/** Rows that are swiped to the sides, and the message with a button. */
final class SwipeTests {
    private SwipeTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static final class Mail extends Screen {
        final ListSignal<String> mails = Signal.listSignal("One", "Two", "Three");
        final List<String> done = new ArrayList<>();
        final ListView<String> list = new ListView<>(mails, m -> m, m -> new Text(m).style("height: 60; margin: 0 10").onTap(() -> done.add("tap " + m)));

        Mail() {
            add(list);
            style("padding: 0");
            list.onSwipeLeft(Icon.TRASH, "Delete", m -> {
                int at = mails.get().indexOf(m);
                mails.remove(m);
                toast("Deleted " + m, "Undo", () -> mails.add(at, m));
            }).onSwipeRight(m -> new Text("Archive " + m), m -> done.add("archive " + m));
        }
    }

    private static final class Rig {
        final FakePlatform phone = new FakePlatform();
        final UI ui = new UI(phone, "", false);
        double t;

        Rig(Screen screen) {
            ui.resize(400, 800, 0, 0);
            ui.start(new App() {
                @Override public Page start() { return screen; }
            });
            run(300);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.frame(AllTests.BLANK, t);
        }

        void drag(float x1, float y1, float x2, float y2, double wait) {
            ui.pointer(UI.Pointer.DOWN, x1, y1, t, false);
            for (int i = 1; i <= 12; i++) {
                run(10);
                ui.pointer(UI.Pointer.MOVE, x1 + (x2 - x1) * i / 12, y1 + (y2 - y1) * i / 12, t, false);
            }
            run(wait);
        }

        void up(float x, float y) {
            ui.pointer(UI.Pointer.UP, x, y, t, false);
        }
    }

    static void all(MapTests.Runner on) {
        on.test("swipe: past the middle it acts, before it comes back", () -> {
            Mail m = new Mail();
            Rig r = new Rig(m);
            r.drag(300, 30, 200, 32, 100);
            check(m.list.children.get(0).children.size() == 2, "nothing is seen under it");
            r.up(200, 32);
            r.run(500);
            check(m.mails.get().size() == 3 && m.list.children.get(0).children.size() == 1, "it was not far enough");
            r.drag(300, 30, 80, 32, 100);
            check(r.phone.vibrations == 1, r.phone.vibrations);
            r.up(80, 32);
            r.run(1000);
            check(m.mails.get().equals(List.of("Two", "Three")), m.mails.get());
            check(m.done.isEmpty(), "it was also a tap: " + m.done);
        });
        on.test("swipe: a quick one is enough, and going back at the end is regretting", () -> {
            Mail m = new Mail();
            Rig r = new Rig(m);
            r.drag(300, 30, 170, 30, 0);
            r.up(170, 30);
            r.run(1000);
            check(m.mails.get().size() == 2, "quick");
            r.drag(350, 30, 60, 30, 100);
            for (int i = 1; i <= 5; i++) {
                r.run(10);
                r.ui.pointer(UI.Pointer.MOVE, 60 + i * 10, 30, r.t, false);
            }
            r.up(110, 30);
            r.run(1000);
            check(m.mails.get().size() == 2, "it was regretted");
            r.drag(350, 30, 60, 30, 100);
            r.ui.pointer(UI.Pointer.CANCEL, 60, 30, r.t, false);
            r.run(1000);
            check(m.mails.get().size() == 2, "the system took the finger away");
        });
        on.test("swipe: if the row stays in the list, it comes back to its place", () -> {
            Mail m = new Mail();
            Rig r = new Rig(m);
            r.drag(60, 90, 320, 90, 100);
            r.up(320, 90);
            r.run(1000);
            check(m.done.equals(List.of("archive Two")), m.done);
            Component row = m.list.children.get(1);
            check(row.children.size() == 1 && row.children.get(0).x == 10, row.children.get(0).x);
        });
        on.test("swipe: up and down still scrolls, and a tap is still a tap", () -> {
            Mail m = new Mail();
            for (int i = 0; i < 40; i++) m.mails.add("More " + i);
            Rig r = new Rig(m);
            r.drag(200, 400, 210, 200, 100);
            r.up(210, 200);
            check(m.list.offset > 100 && m.mails.get().size() == 43, m.list.offset);
            m.list.wheel(-999);
            r.run(50);
            r.ui.pointer(UI.Pointer.DOWN, 200, 30, r.t, false);
            r.run(30);
            r.ui.pointer(UI.Pointer.UP, 200, 30, r.t, false);
            check(m.done.equals(List.of("tap One")), m.done);
        });
        on.test("swipe: from a test, with Undo, and by name for a screen reader", () -> {
            Mail m = new Mail();
            AppTester app = new AppTester(new App() {
                @Override public Page start() { return m; }
            });
            app.swipeLeft("Two");
            check(!m.mails.get().contains("Two") && app.shows("Deleted Two"), app.texts());
            app.tap("Undo");
            check(m.mails.get().equals(List.of("One", "Two", "Three")) && !app.shows("Undo"), m.mails.get());
            app.swipeRight("One");
            check(m.done.equals(List.of("archive One")), m.done);
            Rig r = new Rig(new Mail());
            UI.Accessible first = r.ui.accessibleElements().get(0);
            check(first.actions.stream().map(UI.Action::name).toList().equals(List.of("Delete", "Archive One")), first.actions);
            first.actions.get(0).run().run();
            r.run(500);
            check(r.ui.accessibleElements().get(0).text.equals("Two"), "the action by name does nothing");
        });
        on.test("toast: the button goes away by itself, and what is under it is not tapped", () -> {
            int[] taps = {0, 0};
            Screen[] s = new Screen[1];
            s[0] = new Screen() {{ add(new Column().onTap(() -> taps[0]++).grow()); style("padding: 0"); }};
            Rig r = new Rig(s[0]);
            s[0].toast("Sent", "Undo", () -> taps[1]++);
            r.run(4000);
            float[] at = null;
            for (UI.Accessible e : r.ui.accessibleElements()) if (e.text.equals("Undo")) at = new float[] {e.x + e.w / 2, e.y + e.h / 2};
            check(at != null, "it left too soon");
            r.ui.pointer(UI.Pointer.DOWN, at[0], at[1], r.t, false);
            r.ui.pointer(UI.Pointer.UP, at[0], at[1], r.t, false);
            check(taps[0] == 0 && taps[1] == 1, taps[0] + " " + taps[1]);
            s[0].toast("Sent", "Undo", () -> taps[1]++);
            r.run(5200);
            r.ui.pointer(UI.Pointer.DOWN, at[0], at[1], r.t, false);
            r.ui.pointer(UI.Pointer.UP, at[0], at[1], r.t, false);
            check(taps[0] == 1 && taps[1] == 1, "after it left: " + taps[0] + " " + taps[1]);
        });
    }
}
