package roboj.ui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleConsumer;
import roboj.anim.Curve;
import roboj.anim.Physics;
import roboj.signal.Reactive;

/** Une la app con una plataforma: pantallas, animaciones, toques y dibujo. */
public final class UI {
    private static UI current;

    final Host host;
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

    public UI(Host host, String css, boolean dark) {
        this.host = host;
        this.css = css;
        this.dark = dark;
        theme = new Theme(css, dark);
        current = this;
    }

    static UI current() {
        return current;
    }

    public void start(App app) {
        push(app.start(), false);
    }

    /** Desmonta todo. */
    public void dispose() {
        focus(null);
        for (Screen s : stack) if (s.ui != null) s.unmount();
        stack.clear();
        animations.clear();
        activeScrollers.clear();
    }

    // ---- configuración ----

    public void resize(float w, float h, float top, float bottom) {
        if (w == width && h == height && top == insetTop && bottom == insetBottom) return;
        width = w;
        height = h;
        insetTop = top;
        insetBottom = bottom;
        invalidateLayout();
    }

    public void dark(boolean on) {
        if (dark == on) return;
        dark = on;
        theme = new Theme(css, dark);
        forceStyle = true;
        invalidateStyle();
    }

    /** Cambia los estilos sin reiniciar. Lanza {@link CssException} y conserva los anteriores si hay un error. */
    public void css(String source) {
        theme = new Theme(source, dark);
        css = source;
        forceStyle = true;
        invalidateStyle();
    }

    private boolean forceStyle;

    void invalidateStyle() {
        styleDirty = true;
        layoutDirty = true;
        host.requestFrame();
    }

    void invalidateLayout() {
        layoutDirty = true;
        host.requestFrame();
    }

    double now() {
        return now;
    }

    // ---- navegación ----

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

    /** Reemplaza todas las pantallas, sin animación. Lo usa la recarga del simulador. */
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

    /** Vuelve a la pantalla anterior. Devuelve falso si no hay ninguna. */
    public boolean back() {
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
        double millis = (host.cupertino() ? 420 : 260) * Math.max(0.35, Math.abs(to - from));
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

    // ---- avisos ----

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
        List<String> lines = Text.breakLines(host, toast, f, width - 80, 3);
        float tw = 0;
        for (String l : lines) tw = Math.max(tw, host.textWidth(l, f));
        float bw = tw + 32, bh = lines.size() * 21 + 20, bx = (width - bw) / 2, by = height - insetBottom - bh - 20 + (1 - toastAlpha) * 12;
        c.save();
        c.alpha(toastAlpha);
        c.shadow(bx, by + 3, bw, bh, 14, 14, 0x40000000);
        c.fillRoundRect(bx, by, bw, bh, 14, dark ? 0xFFE5E7EB : 0xFF1F2937);
        for (int i = 0; i < lines.size(); i++) c.text(lines.get(i), bx + 16, by + 26 + i * 21, f, dark ? 0xFF111827 : 0xFFFFFFFF);
        c.restore();
    }

    // ---- animaciones ----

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
        host.requestFrame();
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

    // ---- cuadro ----

    /** Dibuja un cuadro. {@code millis} es un reloj que solo avanza. */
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
        paintToast(c);
        c.restore();
        if (!animations.isEmpty() || !activeScrollers.isEmpty()) host.requestFrame();
    }

    /** Avanza animaciones y recalcula lo necesario, sin dibujar. */
    void advance(double millis) {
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
            if (force) forceHidden();
        }
        if (focused instanceof TextField f && nativeInput) host.moveTextInput(f);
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
        // "over" es la pantalla que se mueve por encima; p va de 0 (tapa todo) a 1 (fuera).
        Screen over = change.forward ? change.to : change.from, under = change.forward ? change.from : change.to;
        float p = change.forward ? 1 - changeProgress : changeProgress;
        if (host.cupertino()) {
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

    // ---- foco y teclado ----

    void focus(Component next) {
        if (next == focused) return;
        if (focused != null) {
            focused.state("focus", false);
            if (nativeInput) host.endTextInput();
        }
        focused = next;
        nativeInput = false;
        if (next != null) {
            next.state("focus", true);
            if (next instanceof TextField f) nativeInput = host.beginTextInput(f);
        }
        host.requestFrame();
    }

    /** El teclado nativo se cerró. */
    public void blur() {
        focus(null);
    }

    public boolean editing() {
        return focused instanceof TextField;
    }

    public void type(String text) {
        if (focused instanceof TextField f) Reactive.batch(() -> f.type(text));
    }

    public void key(TextField.Key key, boolean select) {
        if (focused instanceof TextField f) Reactive.batch(() -> f.key(key, select));
    }

    // ---- toques ----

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
    private double pressAt;

    boolean dragging(Scroller s) {
        return dragged == s;
    }

    /** {@code mouse} usa un margen menor antes de considerar que se está arrastrando. */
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
        Screen s = top();
        return s == null ? null : s.hit(px, py);
    }

    private void down(float px, float py, double t) {
        if (change != null) return;
        down = true;
        moved = false;
        samples = 0;
        sample(px, py, t);
        downX = lastX = px;
        downY = lastY = py;
        edge = host.cupertino() && px < 24 && stack.size() > 1;
        candidate = null;
        dragged = null;
        pressed = null;
        Component target = hit(px, py);
        boolean wasMoving = false;
        for (Component c = target; c != null; c = c.parent) {
            if (c instanceof Scroller s && candidate == null) {
                candidate = s;
                wasMoving = s.moving();
                s.stop();
            }
            if (pressed == null && c.tappable()) pressed = c;
        }
        // Tocar una lista en movimiento solo la detiene.
        if (wasMoving || (pressed != null && pressed.disabled())) pressed = null;
        if (pressed != null) {
            if (candidate != null) {
                pressTimer = pressed;
                pressAt = t + 100;
                host.requestFrame();
            } else {
                pressed.state("active", true);
            }
        }
        if (precise && pressed instanceof TextField f && f == focused) f.placeCaret(px - f.windowPosition()[0]);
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
            if (precise && pressed instanceof TextField f && f == focused) {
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
            host.requestFrame();
        } else if (dragged != null) {
            if (py != lastY) dragged.drag(py - lastY);
        } else if (precise && moved && pressed instanceof TextField f && f == focused) {
            f.selectTo(px - f.windowPosition()[0]);
        } else if (pressed != null) {
            float[] p = pressed.windowPosition();
            boolean inside = px >= p[0] - 20 && py >= p[1] - 20 && px <= p[0] + pressed.w + 20 && py <= p[1] + pressed.h + 20;
            if (pressTimer == null) pressed.state("active", inside);
            if (!inside) pressTimer = null;
        }
        lastX = px;
        lastY = py;
    }

    /** Quita el estado de pulsado sin ejecutar la acción. */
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
        boolean selecting = precise && moved && target instanceof TextField;
        if (target == null) {
            if (!moved && focused != null) focus(null);
            return;
        }
        float[] p = target.windowPosition();
        boolean inside = px >= p[0] - 20 && py >= p[1] - 20 && px <= p[0] + target.w + 20 && py <= p[1] + target.h + 20;
        boolean quick = pressTimer != null;
        release();
        if (quick) {
            // En un toque rápido dentro de una lista, el botón igual se ve pulsado un instante.
            target.state("active", true);
            animate(90, 0, Curve.LINEAR, v -> {}, () -> target.state("active", false));
        }
        if (inside && !selecting && target.ui != null) {
            if (!(target instanceof TextField) && focused != null && candidate != null) focus(null);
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

    /** Velocidad en puntos por segundo, con los últimos 100 ms. */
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

    // ---- accesibilidad ----

    /** Elemento que puede anunciar un lector de pantalla. */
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
        if (top() != null) collect(top(), out);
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
