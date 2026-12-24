package roboj.ui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleConsumer;
import roboj.anim.Curve;
import roboj.anim.Physics;
import roboj.platform.Editable;
import roboj.platform.Platform;
import roboj.signal.Reactive;

/** Connects the app with a platform: screens, animations, touch and drawing. */
public final class UI {
    private static UI current;

    final Platform platform;
    Theme theme;
    Component focused;
    boolean nativeInput;
    final Set<Scroller> activeScrollers = new LinkedHashSet<>();

    private String css;
    private boolean dark;
    private final List<Screen> stack = new ArrayList<>();
    private final List<Animation> animations = new ArrayList<>();
    private float width, height, insetTop, insetBottom;
    private double now;
    private boolean styleDirty = true, layoutDirty = true;

    public UI(Platform platform, String css, boolean dark) {
        this.platform = platform;
        Device.install(platform);
        this.css = css;
        this.dark = dark;
        theme = new Theme(css, dark);
        current = this;
    }

    static UI current() {
        return current;
    }

    void requestFrame() {
        platform.window().requestFrame();
    }

    float textWidth(String text, Font font) {
        return platform.texts().width(text, font);
    }

    float insetTop() {
        return insetTop;
    }

    float insetBottom() {
        return insetBottom;
    }

    public void start(App app) {
        push(app.start(), false);
    }

    /** Unmounts everything. */
    public void dispose() {
        focus(null);
        for (Overlay o : overlays) if (o.panel.ui != null) o.panel.unmount();
        overlays.clear();
        for (Screen s : stack) if (s.ui != null) s.unmount();
        stack.clear();
        animations.clear();
        activeScrollers.clear();
    }

    // ---- setup ----

    public void resize(float w, float h, float top, float bottom) {
        if (w == width && h == height && top == insetTop && bottom == insetBottom) return;
        width = w;
        height = h;
        insetTop = top;
        insetBottom = bottom;
        reveal = true;
        invalidateLayout();
    }

    public void dark(boolean on) {
        if (dark == on) return;
        dark = on;
        theme = new Theme(css, dark);
        forceStyle = true;
        invalidateStyle();
    }

    /** Changes the styles without restarting. Throws {@link CssException} and keeps the previous ones on error. */
    public void css(String source) {
        theme = new Theme(source, dark);
        css = source;
        Image.clearCache();
        forceStyle = true;
        invalidateStyle();
    }

    private boolean forceStyle;

    void invalidateStyle() {
        styleDirty = true;
        layoutDirty = true;
        requestFrame();
    }

    void invalidateLayout() {
        layoutDirty = true;
        requestFrame();
    }

    double now() {
        return now;
    }

    // ---- navigation ----

    private record Change(Screen from, Screen to, boolean forward) {}

    private Change change;
    private float changeProgress;
    private Animation changeAnim;

    int depth() {
        return stack.size();
    }

    public List<Screen> screens() {
        return new ArrayList<>(stack);
    }

    /** Used by the simulator's reload: opens in {@code to} the same sections that were open in {@code from}. */
    public static void restoreTabs(AppLayout from, AppLayout to, java.util.function.BiConsumer<Screen, Screen> copy) {
        to.restore(from, copy);
    }

    /** Replaces all the screens, without animation. Used by the simulator's reload. */
    public void restore(List<Screen> screens) {
        for (Screen s : screens) push(s, false);
    }

    void push(Screen s) {
        push(s, true);
    }

    private void push(Screen s, boolean animate) {
        finishChange();
        focus(null);
        Screen from = stack.isEmpty() ? null : stack.get(stack.size() - 1);
        stack.add(s);
        Reactive.untracked(() -> {
            s.mount(this);
            return null;
        });
        if (from != null && animate) {
            change = new Change(from, s, true);
            changeProgress = 0;
            runChange(1, true);
        }
        invalidateLayout();
    }

    /** Closes whatever is on top or goes back one screen. Returns false if there is nothing to close. */
    public boolean back() {
        if (topOverlay() != null) {
            close(topOverlay().panel);
            return true;
        }
        finishChange();
        if (stack.size() < 2) return false;
        focus(null);
        change = new Change(stack.get(stack.size() - 1), stack.get(stack.size() - 2), false);
        changeProgress = 0;
        runChange(1, true);
        return true;
    }

    private void runChange(float to, boolean commit) {
        float from = changeProgress;
        double millis = (platform.cupertino() ? 420 : 260) * Math.max(0.35, Math.abs(to - from));
        changeAnim = animate(millis, 0, Curve.EMPHASIZED, v -> changeProgress = Transform.lerp(from, to, v), () -> endChange(commit));
    }

    private void endChange(boolean commit) {
        Change c = change;
        change = null;
        changeAnim = null;
        if (c != null && !c.forward && commit) {
            stack.remove(c.from);
            c.from.unmount();
        }
        invalidateLayout();
    }

    private void finishChange() {
        if (change == null) return;
        if (changeAnim != null) changeAnim.cancel();
        endChange(true);
    }

    private Screen top() {
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    // ---- dialogs and menus ----

    private final List<Overlay> overlays = new ArrayList<>();

    void open(Overlay o) {
        focus(null);
        overlays.add(o);
        Reactive.untracked(() -> {
            o.panel.mount(this);
            return null;
        });
        slide(o, 1, null);
    }

    void close(Component panel) {
        for (Overlay o : overlays) {
            if (o.panel != panel || o.closing) continue;
            o.closing = true;
            focus(null);
            slide(o, 0, () -> {
                overlays.remove(o);
                o.panel.unmount();
                invalidateLayout();
            });
            if (o.onClose != null) o.onClose.run();
            return;
        }
    }

    private void slide(Overlay o, float to, Runnable end) {
        if (o.anim != null) o.anim.cancel();
        float from = o.progress;
        double millis = o.kind == Overlay.Kind.DIALOG ? 180 : 300;
        o.anim = animate(to == 1 ? millis : millis * 0.75, 0, Curve.EMPHASIZED, v -> o.progress = Transform.lerp(from, to, v), end);
        invalidateLayout();
    }

    private Overlay topOverlay() {
        for (int i = overlays.size() - 1; i >= 0; i--) if (!overlays.get(i).closing) return overlays.get(i);
        return null;
    }

    private void layoutOverlay(Overlay o, boolean force) {
        Component p = o.panel;
        p.applyStyle(force);
        float free = height - insetTop - insetBottom;
        switch (o.kind) {
            case DIALOG -> {
                p.layout(Math.min(width - 40, 380), true, free - 24, false);
                p.x = (width - p.w) / 2;
                p.y = insetTop + (free - p.h) / 2;
            }
            case SHEET -> {
                p.layout(Math.min(width, 560), true, free * 0.9f, false);
                p.x = (width - p.w) / 2;
                p.y = height - insetBottom - p.h;
            }
            case DRAWER -> {
                p.layout(Math.min(width * 0.82f, 300), true, free, true);
                p.x = 0;
                p.y = insetTop;
            }
        }
    }

    private void paintOverlay(Canvas c, Overlay o) {
        Component p = o.panel;
        c.fillRect(0, 0, width, height, Math.round(110 * o.progress) << 24);
        c.save();
        switch (o.kind) {
            case DIALOG -> {
                c.alpha(o.progress);
                float s = 0.94f + 0.06f * o.progress;
                c.translate(width / 2, p.y + p.h / 2);
                c.scale(s);
                c.translate(-width / 2, -p.y - p.h / 2);
            }
            case SHEET -> {
                c.translate(0, (p.h + insetBottom) * (1 - o.progress));
                // The rounded background goes down to the window edge.
                c.fillRoundRect(p.x, p.y, p.w, p.h + insetBottom + 40, 20, p.visual(Prop.BACKGROUND_COLOR, 0));
            }
            case DRAWER -> c.translate(-p.w * (1 - o.progress), 0);
        }
        p.paint(c);
        c.restore();
    }

    // ---- toasts ----

    private String toast;
    private float toastAlpha;
    private Animation toastAnim;

    void toast(String message) {
        toast = message;
        if (toastAnim != null) toastAnim.cancel();
        toastAnim = animate(2600, 0, Curve.LINEAR, v -> toastAlpha = (float) Math.min(1, Math.min(v * 14, (1 - v) * 10)), () -> toast = null);
    }

    private void paintToast(Canvas c) {
        if (toast == null) return;
        Font f = new Font(15, 400);
        List<String> lines = Text.breakLines(platform.texts(), toast, f, width - 80, 3);
        float tw = 0;
        for (String l : lines) tw = Math.max(tw, textWidth(l, f));
        float bw = tw + 32, bh = lines.size() * 21 + 20, bx = (width - bw) / 2, by = height - insetBottom - bh - 20 + (1 - toastAlpha) * 12;
        c.save();
        c.alpha(toastAlpha);
        c.shadow(bx, by + 3, bw, bh, 14, 14, 0x40000000);
        c.fillRoundRect(bx, by, bw, bh, 14, dark ? 0xFFE5E7EB : 0xFF1F2937);
        for (int i = 0; i < lines.size(); i++) c.text(lines.get(i), bx + 16, by + 26 + i * 21, f, dark ? 0xFF111827 : 0xFFFFFFFF);
        c.restore();
    }

    // ---- animations ----

    final class Animation {
        private final double begin, millis;
        private final Curve curve;
        private final DoubleConsumer step;
        private final Runnable end;
        private boolean cancelled;

        private Animation(double begin, double millis, Curve curve, DoubleConsumer step, Runnable end) {
            this.begin = begin;
            this.millis = millis;
            this.curve = curve;
            this.step = step;
            this.end = end;
        }

        void cancel() {
            cancelled = true;
        }
    }

    Animation animate(double millis, double delay, Curve curve, DoubleConsumer step, Runnable end) {
        Animation a = new Animation(now + delay, Math.max(1, millis), curve, step, end);
        animations.add(a);
        requestFrame();
        return a;
    }

    private void tick() {
        for (Animation a : new ArrayList<>(animations)) {
            if (a.cancelled) {
                animations.remove(a);
                continue;
            }
            double t = (now - a.begin) / a.millis;
            if (t < 0) continue;
            a.step.accept(a.curve.at(Math.min(1, t)));
            if (t >= 1) {
                animations.remove(a);
                a.cancelled = true;
                if (a.end != null) a.end.run();
            }
        }
        for (Scroller s : new ArrayList<>(activeScrollers)) if (!s.tick(now)) activeScrollers.remove(s);
    }

    // ---- frame ----

    /** Draws a frame. {@code millis} is a clock that only moves forward. */
    public void frame(Canvas c, double millis) {
        current = this;
        advance(millis);
        c.save();
        c.clipRoundRect(0, 0, width, height, 0);
        c.fillRect(0, 0, width, height, theme.color("--background"));
        if (change == null) {
            if (top() != null) paintScreen(c, top(), 0);
        } else {
            paintChange(c);
        }
        for (Overlay o : new ArrayList<>(overlays)) paintOverlay(c, o);
        paintToast(c);
        c.restore();
        if (!animations.isEmpty() || !activeScrollers.isEmpty()) requestFrame();
    }

    /** Advances animations and recalculates what is needed, without drawing. */
    public void advance(double millis) {
        now = millis;
        if (pressTimer != null && now >= pressAt) firePress();
        tick();
        for (int guard = 0; (styleDirty || layoutDirty) && guard < 4; guard++) {
            boolean force = forceStyle;
            forceStyle = false;
            boolean restyle = styleDirty;
            styleDirty = false;
            layoutDirty = false;
            for (Screen s : visibleScreens()) {
                if (restyle || force) s.applyStyle(force);
                s.x = 0;
                s.y = insetTop;
                s.layout(width, true, height - insetTop - insetBottom, true);
            }
            for (Overlay o : new ArrayList<>(overlays)) layoutOverlay(o, force);
            if (force) forceHidden();
            if (reveal) {
                reveal = false;
                revealFocused();
            }
        }
        if (focused instanceof Editable f && nativeInput) platform.textInput().update(f);
    }

    private boolean reveal;

    /** Moves the content up if the keyboard covered the active field. */
    private void revealFocused() {
        if (focused == null) return;
        for (Component c = focused.parent; c != null; c = c.parent) {
            if (!(c instanceof Scroller s)) continue;
            float top = focused.windowPosition()[1], from = s.windowPosition()[1] + 12, to = from + s.h - 24;
            float by = top + focused.h > to ? top + focused.h - to : top < from ? top - from : 0;
            if (by != 0) s.wheel(by);
            return;
        }
    }

    private void forceHidden() {
        for (Screen s : stack) if (!visibleScreens().contains(s)) s.applyStyle(true);
    }

    private List<Screen> visibleScreens() {
        if (change != null) return List.of(change.from, change.to);
        return top() == null ? List.of() : List.of(top());
    }

    private void paintScreen(Canvas c, Screen s, float dx) {
        c.save();
        c.translate(dx, 0);
        c.fillRect(0, 0, width, height, s.visual(Prop.BACKGROUND_COLOR, 0));
        s.paint(c);
        c.restore();
    }

    private void paintChange(Canvas c) {
        // "over" is the screen moving on top; p goes from 0 (covers everything) to 1 (outside).
        Screen over = change.forward ? change.to : change.from, under = change.forward ? change.from : change.to;
        float p = change.forward ? 1 - changeProgress : changeProgress;
        if (platform.cupertino()) {
            paintScreen(c, under, -width * 0.3f * (1 - p));
            c.fillRect(0, 0, width, height, (int) (40 * (1 - p)) << 24);
            c.shadow(width * p, 0, width, height, 0, 24, 0x30000000);
            paintScreen(c, over, width * p);
        } else {
            paintScreen(c, under, 0);
            c.save();
            c.alpha(1 - p);
            c.translate(0, 56 * p);
            paintScreen(c, over, 0);
            c.restore();
        }
    }

    // ---- focus and keyboard ----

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
            if (next instanceof Editable f) nativeInput = platform.textInput().begin(f);
        }
        requestFrame();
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

    public void key(Field.Key key, boolean select) {
        if (focused instanceof Field<?> f) Reactive.batch(() -> f.key(key, select));
    }

    // ---- touch ----

    public enum Pointer { DOWN, MOVE, UP, CANCEL }

    private static final int SAMPLES = 20;
    private final double[] st = new double[SAMPLES];
    private final float[] sx = new float[SAMPLES], sy = new float[SAMPLES];
    private int samples;
    private float downX, downY, lastX, lastY, slop = (float) Physics.TOUCH_SLOP;
    private Component pressed;
    private Scroller candidate, dragged;
    private boolean down, edge, swiping, moved, precise;
    private Component pressTimer;
    private Overlay outside;
    private double pressAt;

    boolean dragging(Scroller s) {
        return dragged == s;
    }

    /** {@code mouse} uses a smaller margin before treating it as a drag. */
    public void pointer(Pointer type, float px, float py, double millis, boolean mouse) {
        current = this;
        now = Math.max(now, millis);
        slop = mouse ? 5 : (float) Physics.TOUCH_SLOP;
        precise = mouse;
        Reactive.batch(() -> {
            switch (type) {
                case DOWN -> down(px, py, millis);
                case MOVE -> move(px, py, millis);
                case UP -> up(px, py, millis);
                case CANCEL -> cancel();
            }
        });
    }

    private Component hit(float px, float py) {
        Overlay o = topOverlay();
        if (o != null) return o.panel.hit(px, py);
        Screen s = top();
        return s == null ? null : s.hit(px, py);
    }

    private void down(float px, float py, double t) {
        finishChange(); // Touching during a transition finishes it, instead of losing the touch.
        down = true;
        moved = false;
        samples = 0;
        sample(px, py, t);
        downX = lastX = px;
        downY = lastY = py;
        edge = platform.cupertino() && px < 24 && stack.size() > 1 && topOverlay() == null;
        candidate = null;
        dragged = null;
        pressed = null;
        Component target = hit(px, py);
        outside = target == null ? topOverlay() : null;
        boolean wasMoving = false;
        for (Component c = target; c != null; c = c.parent) {
            if (c instanceof Scroller s && candidate == null) {
                candidate = s;
                wasMoving = s.moving();
                s.stop();
            }
            if (pressed == null && c.tappable()) pressed = c;
        }
        // Touching a moving list only stops it.
        if (wasMoving || (pressed != null && pressed.disabled())) pressed = null;
        if (pressed != null) {
            if (candidate != null) {
                pressTimer = pressed;
                pressAt = t + 100;
                requestFrame();
            } else {
                pressed.state("active", true);
            }
        }
        if (precise && pressed instanceof Field<?> f && f == focused) f.placeCaret(px - f.windowPosition()[0], py - f.windowPosition()[1]);
        if (candidate != null && (candidate.offset < 0 || candidate.offset > candidate.maxOffset())) dragged = candidate;
    }

    private void firePress() {
        if (pressTimer == pressed && pressed != null) pressed.state("active", true);
        pressTimer = null;
    }

    private void sample(float px, float py, double t) {
        int i = samples++ % SAMPLES;
        st[i] = t;
        sx[i] = px;
        sy[i] = py;
    }

    private void move(float px, float py, double t) {
        if (!down) return;
        sample(px, py, t);
        float dx = px - downX, dy = py - downY;
        if (!moved && dragged == null && Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
            moved = true;
            if (precise && pressed instanceof Field<?> f && f == focused) {
                lastX = px;
            } else if (edge && dx > Math.abs(dy)) {
                release();
                swiping = true;
                focus(null);
                change = new Change(stack.get(stack.size() - 1), stack.get(stack.size() - 2), false);
                changeProgress = 0;
                invalidateLayout();
            } else if (candidate != null && Math.abs(dy) >= Math.abs(dx)) {
                release();
                dragged = candidate;
                lastY = py - Math.signum(dy) * (Math.abs(dy) - slop);
            }
        }
        if (swiping) {
            changeProgress = Math.max(0, Math.min(1, dx / width));
            requestFrame();
        } else if (dragged != null) {
            if (py != lastY) dragged.drag(py - lastY);
        } else if (precise && moved && pressed instanceof Field<?> f && f == focused) {
            f.selectTo(px - f.windowPosition()[0], py - f.windowPosition()[1]);
        } else if (pressed != null) {
            float[] p = pressed.windowPosition();
            boolean inside = px >= p[0] - 20 && py >= p[1] - 20 && px <= p[0] + pressed.w + 20 && py <= p[1] + pressed.h + 20;
            if (pressTimer == null) pressed.state("active", inside);
            if (!inside) pressTimer = null;
        }
        lastX = px;
        lastY = py;
    }

    /** Clears the pressed state without running the action. */
    private void release() {
        if (pressed != null) pressed.state("active", false);
        pressed = null;
        pressTimer = null;
    }

    private void up(float px, float py, double t) {
        if (!down) return;
        down = false;
        if (swiping) {
            swiping = false;
            float v = velocity(t, sx);
            boolean commit = v > 300 || (changeProgress > 0.5f && v > -300);
            runChange(commit ? 1 : 0, commit);
            return;
        }
        if (dragged != null) {
            Scroller s = dragged;
            dragged = null;
            s.fling(velocity(t, sy));
            return;
        }
        Component target = pressed;
        boolean selecting = precise && moved && target instanceof Field;
        if (target == null) {
            if (outside != null && !moved && focused == null) close(outside.panel);
            if (!moved && focused != null) focus(null);
            return;
        }
        float[] p = target.windowPosition();
        boolean inside = px >= p[0] - 20 && py >= p[1] - 20 && px <= p[0] + target.w + 20 && py <= p[1] + target.h + 20;
        boolean quick = pressTimer != null;
        release();
        if (quick) {
            // On a quick tap inside a list, the button still looks pressed for a moment.
            target.state("active", true);
            animate(90, 0, Curve.LINEAR, v -> {}, () -> target.state("active", false));
        }
        if (inside && !selecting && target.ui != null) {
            if (!(target instanceof Field) && focused != null && candidate != null) focus(null);
            target.tapped(px - p[0], py - p[1]);
        }
    }

    private void cancel() {
        down = false;
        release();
        if (swiping) {
            swiping = false;
            runChange(0, false);
        }
        if (dragged != null) {
            Scroller s = dragged;
            dragged = null;
            s.fling(0);
        }
    }

    /** Velocity in points per second, over the last 100 ms. */
    private float velocity(double t, float[] axis) {
        int last = samples - 1, first = last;
        if (t - st[last % SAMPLES] > 40) return 0;
        while (first > 0 && last - first < SAMPLES - 1 && st[last % SAMPLES] - st[(first - 1) % SAMPLES] < 100) first--;
        double dt = st[last % SAMPLES] - st[first % SAMPLES];
        return dt <= 0 ? 0 : (float) ((axis[last % SAMPLES] - axis[first % SAMPLES]) / dt * 1000);
    }

    public void wheel(float px, float py, float dy) {
        for (Component c = hit(px, py); c != null; c = c.parent) {
            if (c instanceof Scroller s && s.maxOffset() > 0) {
                s.wheel(dy);
                return;
            }
        }
    }

    // ---- accessibility ----

    /** Element that a screen reader can announce. */
    public static final class Accessible {
        public final String role, text;
        public final float x, y, w, h;
        private final Component component;

        private Accessible(Component c, float[] p) {
            component = c;
            role = c.role();
            text = c.accessibleText();
            x = p[0];
            y = p[1];
            w = c.w;
            h = c.h;
        }

        public boolean enabled() {
            return !component.disabled();
        }

        public void activate() {
            if (component.ui != null && component.tappable() && enabled()) component.tapped(component.w / 2, component.h / 2);
        }
    }

    public List<Accessible> accessibleElements() {
        List<Accessible> out = new ArrayList<>();
        Overlay o = topOverlay();
        if (o != null) collect(o.panel, out);
        else if (top() != null) collect(top(), out);
        return out;
    }

    private void collect(Component c, List<Accessible> out) {
        if (!c.present()) return;
        if (c.role() != null && !c.accessibleText().isEmpty()) {
            float[] p = c.windowPosition();
            if (p[1] + c.h > 0 && p[1] < height) out.add(new Accessible(c, p));
            if (c.tappable()) return;
        }
        for (Component child : c.children) collect(child, out);
    }
}
