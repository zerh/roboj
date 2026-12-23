package roboj.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import roboj.signal.Effect;

/** Base de todo lo que se ve en pantalla. */
public abstract class Component {
    /** Cómo aparece y desaparece un componente con {@code visible(...)}. */
    public enum Motion { NONE, FADE, SCALE, SLIDE }

    static final float INF = 1e7f;

    UI ui;
    Component parent;
    final List<Component> children = new ArrayList<>();
    float x, y, w, h;
    Style style = new Style();

    private final Set<String> classes = new HashSet<>();
    final Set<String> states = new HashSet<>();
    private List<Css.Decl> inline = List.of();
    private final List<Runnable> bindings = new ArrayList<>();
    private final List<Effect> effects = new ArrayList<>();
    private boolean styled;

    Runnable tap;
    private String label;

    boolean shown = true;
    private Motion motion = Motion.NONE;
    private float presence = 1;
    private UI.Animation presenceAnim;

    private record Running(Object from, Object to, UI.Animation anim) {}

    private final Map<Prop, Object> animated = new EnumMap<>(Prop.class);
    private final Map<Prop, Running> running = new EnumMap<>(Prop.class);

    // ---- API común ----

    public Component addClass(String... names) {
        for (String n : names) classes.add(n);
        restyle();
        return this;
    }

    public Component removeClass(String name) {
        if (classes.remove(name)) restyle();
        return this;
    }

    /** Agrega o quita la clase cada vez que cambian los signals que lee la condición. */
    public Component addClass(String name, Supplier<Boolean> when) {
        bind(() -> {
            if (when.get() ? classes.add(name) : classes.remove(name)) restyle();
        });
        return this;
    }

    /** CSS directo: {@code style("padding: 16; gap: 12")}. */
    public Component style(String css) {
        inline = Css.inline(css);
        restyle();
        return this;
    }

    public Component style(Supplier<String> css) {
        bind(() -> style(css.get()));
        return this;
    }

    public Component onTap(Runnable action) {
        tap = action;
        return this;
    }

    public Component enabled(Supplier<Boolean> condition) {
        bind(() -> state("disabled", !condition.get()));
        return this;
    }

    public Component enabled(boolean value) {
        state("disabled", !value);
        return this;
    }

    public Component visible(Supplier<Boolean> condition) {
        return visible(condition, Motion.NONE);
    }

    public Component visible(Supplier<Boolean> condition, Motion with) {
        motion = with;
        boolean[] first = {true};
        bind(() -> {
            show(condition.get(), !first[0]);
            first[0] = false;
        });
        return this;
    }

    /** Ocupa el espacio libre, igual que {@code flex-grow: 1}. */
    public Component grow() {
        List<Css.Decl> next = new ArrayList<>(inline);
        next.addAll(Css.inline("flex-grow: 1"));
        inline = next;
        restyle();
        return this;
    }

    /** Descripción para los lectores de pantalla. */
    public Component label(String text) {
        label = text;
        return this;
    }

    /** Abre otra pantalla. */
    protected final void navigate(Screen screen) {
        requireUi().push(screen);
    }

    protected final void back() {
        requireUi().back();
    }

    /** Muestra un aviso breve en la parte de abajo. */
    protected final void toast(String message) {
        requireUi().toast(message);
    }

    protected final roboj.platform.Platform.Kind platform() {
        return requireUi().platform.kind();
    }

    private UI requireUi() {
        if (ui == null) throw new IllegalStateException(getClass().getSimpleName() + " todavía no está en pantalla");
        return ui;
    }

    protected void onMount() {}

    protected void onUnmount() {}

    // ---- árbol ----

    /** Ejecuta {@code body} al montarse y de nuevo cuando cambie un signal que haya leído. */
    protected final void bind(Runnable body) {
        bindings.add(body);
        if (ui != null) effects.add(Effect.of(body));
    }

    void addChild(int index, Component c) {
        if (c.parent != null) throw new IllegalStateException(c.typeName() + " ya está dentro de otro componente");
        c.parent = this;
        children.add(index, c);
        if (ui != null) c.mount(ui);
        invalidate();
    }

    void removeChild(Component c) {
        if (!children.remove(c)) return;
        if (ui != null) c.unmount();
        c.parent = null;
        invalidate();
    }

    void mount(UI owner) {
        ui = owner;
        styled = false;
        for (Runnable b : bindings) effects.add(Effect.of(b));
        // Un vínculo pudo haber agregado hijos que ya están montados.
        for (Component c : new ArrayList<>(children)) if (c.ui == null) c.mount(owner);
        onMount();
        owner.invalidateStyle();
    }

    void unmount() {
        onUnmount();
        for (Effect e : effects) e.dispose();
        effects.clear();
        for (Component c : new ArrayList<>(children)) c.unmount();
        for (Running r : running.values()) r.anim.cancel();
        running.clear();
        animated.clear();
        states.remove("active");
        if (ui.focused == this) ui.focus(null);
        ui = null;
    }

    final void invalidate() {
        if (ui != null) ui.invalidateLayout();
    }

    final void repaint() {
        if (ui != null) ui.requestFrame();
    }

    // ---- estilo ----

    String typeName() {
        return getClass().getSimpleName();
    }

    private void restyle() {
        styled = false;
        if (ui != null) ui.invalidateStyle();
    }

    final void state(String name, boolean on) {
        if (on ? states.add(name) : states.remove(name)) restyle();
    }

    final boolean disabled() {
        for (Component c = this; c != null; c = c.parent) if (c.states.contains("disabled")) return true;
        return false;
    }

    void applyStyle(boolean force) {
        if (!styled || force) {
            Style next = ui.theme.style(typeName(), classes, states, inline);
            Style old = style;
            boolean first = !styled && old.equals(new Style());
            styled = true;
            style = next;
            if (!first) startTransitions(old, next);
        }
        for (int i = 0; i < children.size(); i++) children.get(i).applyStyle(force);
    }

    private void startTransitions(Style old, Style next) {
        for (Style.Transition t : next.transitions()) {
            for (Prop p : new Prop[] {Prop.OPACITY, Prop.TRANSFORM, Prop.BACKGROUND_COLOR, Prop.COLOR, Prop.BORDER_COLOR, Prop.BORDER_RADIUS}) {
                if (t.prop() != null && t.prop() != p) continue;
                Object from = animated.containsKey(p) ? animated.get(p) : old.get(p, rest(p));
                Object to = next.get(p, rest(p));
                Running before = running.get(p);
                if (before != null ? before.to.equals(to) : from.equals(to)) continue;
                if (before != null) before.anim.cancel();
                animated.put(p, from);
                UI.Animation a = ui.animate(t.millis(), t.delay(), t.curve(), v -> animated.put(p, mix(from, to, v)), () -> {
                    animated.remove(p);
                    running.remove(p);
                });
                running.put(p, new Running(from, to, a));
            }
        }
    }

    private static Object rest(Prop p) {
        return switch (p) {
            case OPACITY -> 1f;
            case TRANSFORM -> Transform.NONE;
            case BORDER_RADIUS -> 0f;
            default -> 0;
        };
    }

    private static Object mix(Object from, Object to, double t) {
        if (from instanceof Transform a && to instanceof Transform b) return a.mix(b, t);
        if (from instanceof Float a && to instanceof Float b) return Transform.lerp(a, b, t);
        return mixColor((Integer) from, (Integer) to, t);
    }

    static int mixColor(int a, int b, double t) {
        // Hacia o desde transparente se conserva el tono, para que no pase por negro.
        if (a >>> 24 == 0) a = b & 0xFFFFFF;
        if (b >>> 24 == 0) b = a & 0xFFFFFF;
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            double v = Transform.lerp(a >>> shift & 255, b >>> shift & 255, t);
            out |= Math.max(0, Math.min(255, (int) Math.round(v))) << shift;
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    final <T> T visual(Prop p, T fallback) {
        Object v = animated.get(p);
        return v != null ? (T) v : style.get(p, fallback);
    }

    // ---- visibilidad ----

    private void show(boolean on, boolean animate) {
        if (on == shown) return;
        shown = on;
        if (presenceAnim != null) presenceAnim.cancel();
        if (!animate || motion == Motion.NONE) {
            presence = on ? 1 : 0;
        } else {
            float from = presence, to = on ? 1 : 0;
            presenceAnim = ui.animate(200, 0, roboj.anim.Curve.EASE_OUT, v -> {
                presence = Transform.lerp(from, to, v);
                if (motion == Motion.SLIDE) invalidate();
            }, this::invalidate);
        }
        invalidate();
    }

    /** Muestra u oculta sin animación; para usar durante el layout. */
    final void appear(boolean on) {
        shown = on;
        presence = on ? 1 : 0;
    }

    /** Desplazamiento visual que vuelve solo a cero: así se mueven las filas de una lista. */
    private float nudge;
    private UI.Animation nudgeAnim;

    final void slideFrom(float dy) {
        if (nudgeAnim != null) nudgeAnim.cancel();
        float from = nudge + dy;
        nudge = from;
        nudgeAnim = ui.animate(260, 0, roboj.anim.Curve.EMPHASIZED, v -> nudge = Transform.lerp(from, 0, v), null);
    }

    final void fadeIn() {
        presence = 0;
        presenceAnim = ui.animate(220, 0, roboj.anim.Curve.EASE_OUT, v -> presence = (float) v, null);
    }

    /** Sigue ocupando lugar mientras termina de desaparecer. */
    final boolean present() {
        return shown || presence > 0.001f;
    }

    // ---- layout ----

    /** Mide y coloca. {@code fillW/fillH} indican que debe ocupar todo lo disponible. */
    final void layout(float availW, boolean fillW, float availH, boolean fillH) {
        Style.Size sw = style.get(Prop.WIDTH, null), sh = style.get(Prop.HEIGHT, null);
        if (sw != null) {
            availW = sw.percent() ? availW * sw.value() / 100 : sw.value();
            fillW = true;
        }
        if (sh != null && !(sh.percent() && availH >= INF)) {
            availH = sh.percent() ? availH * sh.value() / 100 : sh.value();
            fillH = true;
        }
        float maxW = style.num(Prop.MAX_WIDTH, INF), maxH = style.num(Prop.MAX_HEIGHT, INF);
        availW = Math.min(availW, maxW);
        availH = Math.min(availH, maxH);
        float bw = style.num(Prop.BORDER_WIDTH, 0) * 2;
        float innerW = Math.max(0, availW - style.padX() - bw), innerH = availH >= INF ? INF : Math.max(0, availH - style.padY() - bw);
        measure(innerW, fillW, innerH, fillH);
        w = fillW ? availW : Math.min(availW, contentW + style.padX() + bw);
        h = fillH && availH < INF ? availH : Math.min(availH, contentH + style.padY() + bw);
        float minW = style.num(Prop.MIN_WIDTH, 0), minH = style.num(Prop.MIN_HEIGHT, 0);
        w = Math.max(w, minW);
        h = Math.max(h, minH);
        if (motion == Motion.SLIDE && presence < 1) h *= presence;
        arrange();
    }

    /** Resultado de {@link #measure}. */
    float contentW, contentH;

    /** Calcula {@code contentW} y {@code contentH} con el espacio interior disponible. */
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = 0;
        contentH = 0;
    }

    /** Se llama con {@code w} y {@code h} ya definitivos. */
    void arrange() {}

    final float insetX() {
        return style.num(Prop.PADDING_LEFT, 0) + style.num(Prop.BORDER_WIDTH, 0);
    }

    final float insetY() {
        return style.num(Prop.PADDING_TOP, 0) + style.num(Prop.BORDER_WIDTH, 0);
    }

    final float innerW() {
        return w - style.padX() - 2 * style.num(Prop.BORDER_WIDTH, 0);
    }

    final float innerH() {
        return h - style.padY() - 2 * style.num(Prop.BORDER_WIDTH, 0);
    }

    // ---- dibujo ----

    final void paint(Canvas c) {
        if (!present() || w <= 0 || h <= 0) return;
        float opacity = visual(Prop.OPACITY, 1f) * presence;
        if (opacity <= 0.002f) return;
        c.save();
        c.translate(x, y + nudge);
        Transform t = visual(Prop.TRANSFORM, Transform.NONE);
        float scale = t.scale() * (motion == Motion.SCALE ? 0.92f + 0.08f * presence : 1);
        if (t.x() != 0 || t.y() != 0) c.translate(t.x(), t.y());
        if (scale != 1 || t.rotate() != 0) {
            c.translate(w / 2, h / 2);
            if (t.rotate() != 0) c.rotate(t.rotate());
            if (scale != 1) c.scale(scale);
            c.translate(-w / 2, -h / 2);
        }
        if (opacity < 1) c.alpha(opacity);
        paintBox(c);
        if (motion == Motion.SLIDE && presence < 1) c.clipRoundRect(0, 0, w, h, 0);
        paintContent(c);
        paintChildren(c);
        c.restore();
    }

    private void paintBox(Canvas c) {
        float r = Math.min(visual(Prop.BORDER_RADIUS, 0f), Math.min(w, h) / 2);
        Style.Shadow s = style.get(Prop.BOX_SHADOW, null);
        if (s != null && s.color() >>> 24 != 0) c.shadow(s.x(), s.y(), w, h, r, s.blur(), s.color());
        int bg = visual(Prop.BACKGROUND_COLOR, 0);
        if (bg >>> 24 != 0) c.fillRoundRect(0, 0, w, h, r, bg);
        float bw = style.num(Prop.BORDER_WIDTH, 0);
        int bc = visual(Prop.BORDER_COLOR, 0);
        if (bw > 0 && bc >>> 24 != 0) c.strokeRoundRect(bw / 2, bw / 2, w - bw, h - bw, Math.max(0, r - bw / 2), bw, bc);
    }

    void paintContent(Canvas c) {}

    void paintChildren(Canvas c) {
        for (int i = 0; i < children.size(); i++) children.get(i).paint(c);
    }

    // ---- toques ----

    boolean tappable() {
        return tap != null;
    }

    /** Punto en coordenadas de este componente. */
    void tapped(float px, float py) {
        if (tap != null) tap.run();
    }

    /** Componente más profundo bajo el punto, en coordenadas del padre. */
    Component hit(float px, float py) {
        if (!shown || px < x || py < y || px >= x + w || py >= y + h) return null;
        for (int i = children.size() - 1; i >= 0; i--) {
            Component found = children.get(i).hit(px - x - childOffsetX(), py - y - childOffsetY());
            if (found != null) return found;
        }
        return this;
    }

    float childOffsetX() {
        return 0;
    }

    float childOffsetY() {
        return 0;
    }

    /** Posición en la ventana. */
    final float[] windowPosition() {
        float ax = 0, ay = 0;
        for (Component c = this; c != null; c = c.parent) {
            ax += c.x;
            ay += c.y;
            if (c.parent != null) {
                ax += c.parent.childOffsetX();
                ay += c.parent.childOffsetY();
            }
        }
        return new float[] {ax, ay};
    }

    // ---- accesibilidad ----

    /** Rol para el lector de pantalla, o nulo si no es un elemento por sí mismo. */
    String role() {
        return tappable() ? "button" : null;
    }

    String accessibleText() {
        if (label != null) return label;
        StringBuilder b = new StringBuilder();
        for (Component c : children) {
            String t = c.accessibleText();
            if (!t.isEmpty()) b.append(b.isEmpty() ? "" : ", ").append(t);
        }
        return b.toString();
    }
}
