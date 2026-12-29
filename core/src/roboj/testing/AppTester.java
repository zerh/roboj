package roboj.testing;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import roboj.device.Http;
import roboj.ui.App;
import roboj.ui.AppState;
import roboj.ui.UI;

/**
 * Uses an app the way a person would, without a screen or a phone.
 *
 * <pre>
 * var app = new AppTester(new Shop());
 * app.tap("Add product");
 * assert app.shows("New product");
 * </pre>
 */
public final class AppTester {
    /** The fake phone: decide here which photo the camera returns or which permission is denied. */
    public final FakePlatform phone;
    private final UI ui;
    private double now;

    public AppTester(App app) {
        this(app, new FakePlatform());
    }

    public AppTester(App app, FakePlatform phone) {
        this.phone = phone;
        try {
            phone.responses.read(Path.of(System.getProperty("roboj.project", "."), Responses.FILE));
        } catch (IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
        Http.through(phone.responses);
        ui = new UI(phone, "", false);
        ui.resize(390, 844, 0, 0);
        ui.start(app);
        settle(600);
    }

    /** Lets time pass, so animations finish. */
    public void settle(double millis) {
        phone.finishBackgroundWork();
        for (double end = now + millis; now < end; now += 16) ui.advance(now);
    }

    /** Everything visible, from top to bottom. */
    public List<String> texts() {
        List<String> out = new ArrayList<>();
        for (UI.Accessible e : ui.accessibleElements()) out.add(e.text);
        return out;
    }

    /** Whether any visible element contains the text. */
    public boolean shows(String text) {
        return texts().stream().anyMatch(t -> t.contains(text));
    }

    /** Taps the first element with that exact text or, if there is none, one that contains it. */
    public void tap(String text) {
        List<UI.Accessible> all = ui.accessibleElements();
        UI.Accessible target = null;
        for (UI.Accessible e : all) if (target == null && e.text.equals(text)) target = e;
        for (UI.Accessible e : all) if (target == null && e.text.contains(text)) target = e;
        if (target == null) throw new AssertionError("Cannot see \"" + text + "\". On screen: " + texts());
        float x = target.x + target.w / 2, y = target.y + target.h / 2;
        ui.pointer(UI.Pointer.DOWN, x, y, now, false);
        settle(120);
        ui.pointer(UI.Pointer.UP, x, y, now, false);
        settle(600);
    }

    /** Swipes the row that has that text, as a finger would. */
    public void swipeLeft(String text) {
        swipe(text, true);
    }

    public void swipeRight(String text) {
        swipe(text, false);
    }

    private void swipe(String text, boolean left) {
        for (UI.Accessible e : ui.accessibleElements()) {
            if (!e.text.contains(text) || e.actions.stream().noneMatch(a -> a.left() == left)) continue;
            float y = e.y + e.h / 2, from = left ? 360 : 30, to = left ? 60 : 330;
            ui.pointer(UI.Pointer.DOWN, from, y, now, false);
            for (int i = 1; i <= 10; i++) {
                settle(16);
                ui.pointer(UI.Pointer.MOVE, from + (to - from) * i / 10, y, now, false);
            }
            ui.pointer(UI.Pointer.UP, to, y, now, false);
            settle(800);
            return;
        }
        throw new AssertionError("No row with \"" + text + "\" can be swiped to the " + (left ? "left" : "right") + ". On screen: " + texts());
    }

    /** Pulls the list down to load it again. */
    public void refresh() {
        if (!ui.refresh()) throw new AssertionError("Nothing on this screen has onRefresh");
        settle(600);
    }

    /** Types into the active field. Tap the field first. */
    public void type(String text) {
        if (!ui.editing()) throw new AssertionError("No field is active; tap it before typing");
        ui.type(text);
        settle(50);
    }

    /** The person goes to another app. {@link #show} comes back. */
    public void hide() {
        ui.appState(AppState.COVERED);
        ui.appState(AppState.HIDDEN);
        settle(50);
    }

    /** Something is over the app, such as a call or the notifications. {@link #show} takes it away. */
    public void cover() {
        ui.appState(AppState.COVERED);
        settle(50);
    }

    /** The person is back in the app. */
    public void show() {
        ui.appState(AppState.ACTIVE);
        settle(600);
    }

    /** Taps a link of the app in a web page or in another app, such as {@code shop://product/7}. */
    public void open(String link) {
        if (!ui.link(link)) throw new AssertionError("\"" + link + "\" is not a link");
        settle(600);
    }

    /** The phone's back button. */
    public void back() {
        ui.back();
        settle(600);
    }
}
