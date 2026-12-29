package roboj.ui;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.DoubleConsumer;
import roboj.anim.Curve;
import roboj.platform.Key;
import roboj.platform.Platform;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.signal.Reactive;
import roboj.signal.Signal;

/**
 * The app, as seen by the platform that hosts it: it receives the window's size, touches and keys,
 * and draws each frame. Apps do not use it. The work is done by {@link Navigator}, {@link Overlays},
 * {@link Touch}, {@link Animator} and {@link Toast}.
 */
public final class UI {
    private static UI current;

    final Platform platform;
    final Navigator navigator = new Navigator(this);
    final Overlays overlays = new Overlays(this);
    private final Touch touch = new Touch(this);
    private final Animator animator = new Animator(this::requestFrame);
    private final Toast toast = new Toast(this);

    StyleSheet theme;
    private final Signal<Boolean> dark = Signal.signal(false);
    private final Signal<AppState> state = Signal.signal(AppState.ACTIVE);
    private App app;
    private boolean phoneDark;
    /** What the app decided, or null to follow the phone. */
    private Boolean forcedDark;
    private Map<String, String> inLight = Map.of(), inDark = Map.of();
    float width, height, insetTop, insetBottom, insetLeft, insetRight;
    /** How much bigger than normal the person asked the phone to write. */
    private float textScale = 1;
    private String css;
    private boolean styleDirty = true, layoutDirty = true, forceStyle, moving, lessMotion;
    final List<NativeView<?>> natives = new ArrayList<>();
    private int layoutPass;
    private double askAgain = Double.NEGATIVE_INFINITY;

    public UI(Platform platform, String css, boolean dark) {
        this.platform = platform;
        this.css = css;
        phoneDark = dark;
        this.dark.set(dark);
        theme = new StyleSheet(css, dark);
        current = this;
        Services.install(platform, new Services.Feedback() {
            @Override
            public void toast(String message) {
                UI.this.toast(message);
            }

            @Override
            public void denied(String what) {
                Dialog.confirm(Words.say("Falta un permiso", "Permission needed"),
                        Words.say("Para usar " + what + ", actívalo en los ajustes de la app.", "To use " + what + ", turn it on in the app's settings."),
                        Words.say("Abrir ajustes", "Open settings"), platform::openSettings);
            }
        });
        Language.start();
    }

    static UI current() {
        return current;
    }

    // ---- the app ----

    public void start(App app) {
        this.app = app;
        navigator.push(app.start(), false);
    }

    /** Opens several pages of an app that has already started, without animation. Used by the simulator's reload. */
    public void restore(App app, List<Page> pages) {
        this.app = app;
        for (Page p : pages) navigator.push(p, false);
    }

    /** A link of the app that someone tapped outside of it. False if it is not a link. */
    public boolean link(String text) {
        URI link = LinkText.read(text);
        if (link == null || app == null) return false;
        current = this;
        app.onLink(link);
        return true;
    }

    /** Unmounts everything. */
    public void dispose() {
        focus(null);
        overlays.clear();
        navigator.clear();
        animator.clear();
    }

    /** Open pages, from the first to the current one. */
    public List<Page> pages() {
        return navigator.pages();
    }

    /** Used by the simulator's reload: opens in {@code to} the same sections that were open in {@code from}. */
    public static void restoreTabs(AppLayout from, AppLayout to, BiConsumer<Screen, Screen> copy) {
        to.restore(from, copy);
    }

    /** Closes whatever is on top or goes back one page. Returns false if there is nothing to close. */
    public boolean back() {
        Overlay o = overlays.top();
        if (o == null) return navigator.back();
        overlays.close(o.panel);
        return true;
    }

    /**
     * The person left or came back. What the app does about it has already been done when this
     * returns, because the phone may stop it right after. An app starts {@link AppState#ACTIVE}.
     */
    public void appState(AppState next) {
        current = this;
        state.set(next);
    }

    AppState appState() {
        return state.get();
    }

    // ---- window ----

    public void resize(float w, float h, float top, float bottom) {
        resize(w, h, top, bottom, 0, 0);
    }

    /** {@code left} and {@code right} are what the camera and the system's bars cover when the phone is turned. */
    public void resize(float w, float h, float top, float bottom, float left, float right) {
        if (w == width && h == height && top == insetTop && bottom == insetBottom && left == insetLeft && right == insetRight) return;
        width = w;
        height = h;
        insetTop = top;
        insetBottom = bottom;
        insetLeft = left;
        insetRight = right;
        reveal = true;
        invalidateLayout();
    }

    /** The size of the letters in the phone's settings: 1 is normal. More than double leaves no room for anything else. */
    public void textScale(float scale) {
        float next = Math.max(0.8f, Math.min(2, scale));
        if (next == textScale) return;
        textScale = next;
        theme(sheet(css, inLight, inDark));
    }

    float textScale() {
        return textScale;
    }

    /** What the phone says. The app can decide otherwise with {@link Theme#dark}. */
    public void dark(boolean on) {
        phoneDark = on;
        if (theme.dark() != wantsDark()) theme(sheet(css, inLight, inDark));
    }

    private boolean wantsDark() {
        return forcedDark != null ? forcedDark : phoneDark;
    }

    boolean isDark() {
        return dark.get();
    }

    void forceDark(Boolean on) {
        forcedDark = on;
        platform.window().appearance(on);
        dark(phoneDark);
    }

    void variable(String name, String light, String dark) {
        Map<String, String> a = new HashMap<>(inLight), b = new HashMap<>(inDark);
        a.put(name, light);
        b.put(name, dark);
        // Both are tried, so that a mistake is noticed now and not when night falls.
        new StyleSheet(css, !wantsDark(), wantsDark() ? a : b, textScale);
        theme(sheet(css, a, b));
        inLight = a;
        inDark = b;
    }

    void resetVariables() {
        inLight = inDark = Map.of();
        theme(sheet(css, inLight, inDark));
    }

    private StyleSheet sheet(String source, Map<String, String> light, Map<String, String> dark) {
        return new StyleSheet(source, wantsDark(), wantsDark() ? dark : light, textScale);
    }

    /** Changes the styles without restarting. Throws {@link CssException} and keeps the previous ones on error. */
    public void css(String source) {
        StyleSheet next = sheet(source, inLight, inDark);
        css = source;
        Image.clearCache();
        Svg.clearCache();
        theme(next);
    }

    private void theme(StyleSheet next) {
        theme = next;
        dark.set(next.dark());
        forceStyle = true;
        invalidateStyle();
    }

    // ---- for components ----

    void push(Page p) {
        navigator.push(p, true);
    }

    void backToStart() {
        overlays.clear();
        navigator.backToStart();
    }

    int depth() {
        return navigator.depth();
    }

    void open(Overlay o) {
        overlays.open(o);
    }

    void close(Component panel) {
        overlays.close(panel);
    }

    void toast(String message) {
        toast(message, null, null);
    }

    void toast(String message, String button, Runnable action) {
        toast.show(message, button, action);
    }

    Animation animate(double millis, double delay, Curve curve, DoubleConsumer step, Runnable end) {
        return animator.animate(millis, delay, curve, step, end);
    }

    void follow(Scroller<?> s) {
        animator.follow(s);
    }

    boolean dragging(Scroller<?> s) {
        return touch.dragging(s);
    }

    double now() {
        return animator.now();
    }

    /** The component being drawn needs another frame. */
    void keepMoving() {
        moving = true;
    }

    /** True if the person asked the phone for less motion. */
    boolean lessMotion() {
        if (now() >= askAgain) {
            askAgain = now() + 1000;
            lessMotion = platform.reduceMotion();
        }
        return lessMotion;
    }

    /** Different each time everything is placed again. */
    int pass() {
        return layoutPass;
    }

    float textWidth(String text, Font font) {
        return platform.texts().width(text, font);
    }

    void requestFrame() {
        platform.window().requestFrame();
    }

    void invalidateStyle() {
        styleDirty = true;
        invalidateLayout();
    }

    void invalidateLayout() {
        layoutDirty = true;
        requestFrame();
    }

    /** What receives touches and is read aloud: the top dialog or, without one, the page. */
    Component root() {
        Overlay o = overlays.top();
        return o != null ? o.panel : navigator.top();
    }

    // ---- frame ----

    /** Draws a frame. {@code millis} is a clock that only moves forward. */
    public void frame(Canvas c, double millis) {
        current = this;
        advance(millis);
        moving = false;
        c.save();
        c.clipRoundRect(0, 0, width, height, 0);
        c.fillRect(0, 0, width, height, theme.color("--background"));
        navigator.paint(c);
        overlays.paint(c);
        toast.paint(c);
        c.restore();
        if (animator.busy() || moving) requestFrame();
    }

    /** Advances animations and recalculates what is needed, without drawing. */
    public void advance(double millis) {
        Language.keep();
        animator.now(millis);
        touch.tick(millis);
        animator.tick();
        // Laying out can ask for another pass, for example when a list measures new rows.
        for (int pass = 0; (styleDirty || layoutDirty) && pass < 4; pass++) {
            boolean force = forceStyle, restyle = styleDirty;
            forceStyle = false;
            styleDirty = false;
            layoutDirty = false;
            layoutPass++;
            navigator.layout(restyle, force);
            overlays.layout(force);
            navigator.settle();
            overlays.settle();
            if (force) navigator.restyleHidden();
            if (reveal) {
                reveal = false;
                revealFocused();
            }
        }
        if (nativeInput && focused instanceof Field<?> f) platform.textInput().update(f.editable);
        if (!natives.isEmpty()) {
            Component top = navigator.top();
            boolean free = overlays.top() == null && !navigator.moving();
            for (NativeView<?> v : List.copyOf(natives)) v.follow(free && v.isInside(top));
        }
    }

    // ---- focus and keyboard ----

    Component focused;
    boolean nativeInput;
    private boolean reveal;

    void focus(Component next) {
        if (next == focused) return;
        if (focused != null) {
            focused.state("focus", false);
            if (nativeInput) platform.textInput().end();
        }
        focused = next;
        nativeInput = false;
        if (next != null) {
            next.state("focus", true);
            reveal = true;
            layoutDirty = true;
            if (next instanceof Field<?> f) nativeInput = platform.textInput().begin(f.editable);
        }
        requestFrame();
    }

    /** Moves the content up if the keyboard covered the active field. */
    private void revealFocused() {
        if (focused == null) return;
        for (Component c = focused.parent; c != null; c = c.parent) {
            if (!(c instanceof Scroller<?> s) || s.sideways()) continue;
            float top = focused.windowPosition()[1], from = s.windowPosition()[1] + 12, to = from + s.h - 24;
            float by = top + focused.h > to ? top + focused.h - to : top < from ? top - from : 0;
            if (by != 0) s.wheel(by);
            return;
        }
    }

    /** The native keyboard was closed. */
    public void blur() {
        focus(null);
    }

    public boolean editing() {
        return focused instanceof Field;
    }

    public void type(String text) {
        if (focused instanceof Field<?> f) Reactive.batch(() -> f.type(text));
    }

    public void key(Key key, boolean select) {
        if (focused instanceof Field<?> f) Reactive.batch(() -> f.key(key, select));
    }

    // ---- touch ----

    public enum Pointer { DOWN, MOVE, UP, CANCEL }

    /** {@code mouse} uses a smaller margin before treating it as a drag. */
    public void pointer(Pointer type, float px, float py, double millis, boolean mouse) {
        pointer(type, 0, px, py, millis, mouse);
    }

    /** {@code finger} tells apart those that touch at the same time. */
    public void pointer(Pointer type, int finger, float px, float py, double millis, boolean mouse) {
        current = this;
        animator.now(Math.max(now(), millis));
        boolean[] taken = {false};
        Reactive.batch(() -> taken[0] = toast.pointer(type, px, py));
        if (!taken[0]) touch.pointer(type, finger, px, py, millis, mouse);
    }

    public void wheel(float px, float py, float dy) {
        wheel(px, py, 0, dy);
    }

    public void wheel(float px, float py, float dx, float dy) {
        touch.wheel(px, py, dx, dy);
    }

    /** As if someone had pulled the first list down until it loads again. False if none does. */
    public boolean refresh() {
        return root() != null && refresh(root());
    }

    private static boolean refresh(Component c) {
        if (!c.present()) return false;
        if (c instanceof Scroller<?> s && s.refresh() != null) {
            s.refresh().start();
            return true;
        }
        for (Component child : c.children) if (refresh(child)) return true;
        return false;
    }

    // ---- accessibility ----

    /** Something that is done with a gesture, for those who cannot make it. {@code left} is the direction. */
    public record Action(String name, boolean left, Runnable run) {}

    /** Element that a screen reader can announce. */
    public static final class Accessible {
        public final String role, text;
        public final float x, y, w, h;
        /** What can be done with it besides tapping it. */
        public final List<Action> actions;
        private final Component component;
        private final Runnable tap;

        private Accessible(Component c, float[] p) {
            component = c;
            tap = null;
            actions = actionsOf(c);
            role = c.role();
            text = c.accessibleText();
            x = p[0];
            y = p[1];
            w = c.w;
            h = c.h;
        }

        /** Something that is not a component. */
        private Accessible(String role, String text, float[] box, Runnable tap) {
            component = null;
            this.role = role;
            this.text = text;
            this.tap = tap;
            actions = List.of();
            x = box[0];
            y = box[1];
            w = box[2];
            h = box[3];
        }

        private static List<Action> actionsOf(Component c) {
            for (; c != null; c = c.parent) if (c instanceof SwipeRow<?> s) return s.actions();
            return List.of();
        }

        public boolean enabled() {
            return component == null || !component.disabled();
        }

        public void activate() {
            if (component == null) {
                if (tap != null) tap.run();
            } else if (component.ui != null && component.tappable() && enabled()) component.tapped(component.w / 2, component.h / 2);
        }
    }

    public List<Accessible> accessibleElements() {
        List<Accessible> out = new ArrayList<>();
        if (root() != null) collect(root(), out);
        if (toast.message() != null) out.add(new Accessible("text", toast.message(), toast.box(), null));
        if (toast.button() != null) out.add(new Accessible("button", toast.button(), toast.buttonBox(), toast::run));
        return out;
    }

    private void collect(Component c, List<Accessible> out) {
        if (!c.present()) return;
        if (c.role() != null && !c.accessibleText().isEmpty()) {
            float[] p = c.windowPosition();
            if (p[1] + c.h > 0 && p[1] < height) out.add(new Accessible(c, p));
            if (c.tappable() && !(c instanceof Field)) return; // A password has its own button inside.
        }
        for (Component child : c.children) collect(child, out);
    }
}
