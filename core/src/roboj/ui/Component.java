package roboj.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import roboj.platform.Platform;
import roboj.signal.Effect;
import roboj.signal.Reactive;

/** Base of everything seen on screen. */
public abstract class Component {
    /** How a component appears and disappears with {@code visible(...)}. */
    public enum Motion { NONE, FADE, SCALE, SLIDE }

    static final float INF = 1e7f;

    /** Only RoboJ draws components of its own. Yours extend {@link Composite}. */
    Component() {}

    UI ui;
    Component parent;
    final List<Component> children = new ArrayList<>();
    float x, y, w, h;
    Style style = new Style();

    final Set<String> classes = new HashSet<>();
    final Set<String> states = new HashSet<>();
    private static final List<Css.Decl> GROW = Css.inline("flex-grow: 1");

    List<Css.Decl> inline = List.of();
    private boolean grows;
    /** Each one gives what to run, new for each time that this is mounted. */
    private final List<Supplier<Runnable>> bindings = new ArrayList<>();
    private final List<Effect> effects = new ArrayList<>();
    private boolean styled;

    Runnable tap;
    private String label;

    boolean shown = true;
    private Motion motion = Motion.NONE;
    private float presence = 1;
    private Animation presenceAnim;

    private record Running(Object from, Object to, Animation anim) {}

    private final Map<Prop, Object> animated = new EnumMap<>(Prop.class);
    private final Map<Prop, Running> running = new EnumMap<>(Prop.class);

    private List<Playback> playing = List.of();

    // ---- common API ----

    public Component addClass(String... names) {
        for (String n : names) classes.add(n);
        restyle();
        return this;
    }

    public Component removeClass(String name) {
        if (classes.remove(name)) restyle();
        return this;
    }

    /** Adds or removes the class whenever the signals read by the condition change. */
    public Component addClass(String name, Supplier<Boolean> when) {
        bind(() -> {
            if (when.get() ? classes.add(name) : classes.remove(name)) restyle();
        });
        return this;
    }

    /** Direct CSS: {@code style("padding: 16; gap: 12")}. */
    public Component style(String css) {
        inline = new ArrayList<>(grows ? GROW : List.of());
        inline.addAll(Css.inline(css));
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

    /** Takes the free space, same as {@code flex-grow: 1}. */
    public Component grow() {
        grows = true;
        inline = new ArrayList<>(inline);
        inline.addAll(GROW);
        restyle();
        return this;
    }

    /** Description for screen readers. */
    public Component label(String text) {
        label = text;
        return this;
    }

    /** A description that changes with the signals it reads, such as the language. */
    public Component label(Supplier<String> text) {
        bind(() -> label(text.get()));
        return this;
    }

    /** Opens another {@link Screen}, with its button to go back. */
    protected final void navigate(Page page) {
        requireUi().push(page);
    }

    /** Closes everything that is over the first screen, as when a link takes the user to another place. */
    protected final void backToStart() {
        requireUi().backToStart();
    }

    protected final void back() {
        requireUi().back();
    }

    /** Shows a short message at the bottom. */
    protected final void toast(String message) {
        requireUi().toast(message);
    }

    /** With something to tap, such as "Undo". It stays a little longer. */
    protected final void toast(String message, String button, Runnable action) {
        requireUi().toast(message, button, action);
    }

    protected final Platform.Kind platform() {
        return requireUi().platform.kind();
    }

    private UI requireUi() {
        if (ui == null) throw new IllegalStateException(getClass().getSimpleName() + " is not on screen yet");
        return ui;
    }

    protected void onMount() {}

    protected void onUnmount() {}

    // ---- tree ----

    /** Runs {@code body} when mounted and again when a signal it read changes. */
    protected final void bind(Runnable body) {
        attach(() -> body);
    }

    /**
     * Gives {@code body} the value of {@code source} when mounted, and again when it is another one.
     * Other signals that {@code body} reads do not run it again.
     */
    protected final <T> void bind(Supplier<T> source, Consumer<? super T> body) {
        attach(() -> new Follower<>(source, body));
    }

    private void attach(Supplier<Runnable> binding) {
        bindings.add(binding);
        if (ui != null) effects.add(Effect.of(binding.get()));
    }

    private static final class Follower<T> implements Runnable {
        private final Supplier<T> source;
        private final Consumer<? super T> body;
        private boolean began;
        private T last;

        Follower(Supplier<T> source, Consumer<? super T> body) {
            this.source = source;
            this.body = body;
        }

        @Override
        public void run() {
            T now = source.get();
            if (began && Objects.equals(now, last)) return;
            began = true;
            last = now;
            Reactive.untracked(() -> {
                body.accept(now);
                return null;
            });
        }
    }

    void addChild(int index, Component c) {
        if (c.parent != null) throw new IllegalStateException(c.typeName() + " is already inside another component");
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
        for (Supplier<Runnable> b : bindings) effects.add(Effect.of(b.get()));
        // A binding may have added children that are already mounted.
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
        playing = List.of();
        states.remove("active");
        if (ui.focused == this) ui.focus(null);
        ui = null;
    }

    final boolean isInside(Component other) {
        for (Component c = this; c != null; c = c.parent) if (c == other) return true;
        return false;
    }

    final void invalidate() {
        if (ui != null) ui.invalidateLayout();
    }

    final void repaint() {
        if (ui != null) ui.requestFrame();
    }

    // ---- style ----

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
            startAnimations();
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
                Animation a = ui.animate(t.millis(), t.delay(), t.curve(), v -> animated.put(p, mix(from, to, v)), () -> {
                    animated.remove(p);
                    running.remove(p);
                });
                running.put(p, new Running(from, to, a));
            }
        }
    }

    /** What was already playing goes on; what is new, or changed in {@code styles.css}, starts now. */
    private void startAnimations() {
        List<Style.Play> wanted = style.get(Prop.ANIMATION, List.of());
        if (wanted.isEmpty() && playing.isEmpty()) return;
        List<Playback> next = new ArrayList<>();
        for (Style.Play play : wanted) {
            String source = ui.theme.source(play.name());
            Playback same = null;
            for (Playback b : playing) if (b.play.equals(play) && b.source.equals(source)) same = b;
            next.add(same != null ? same : new Playback(play, source, ui.now()));
        }
        playing = next;
    }

    /** Plays the animations again, as when it appears for the first time. */
    private void replay() {
        playing = List.of();
        styled = false;
        for (Component c : children) c.replay();
    }

    /** Asks for the next frame while there is something to see. */
    private void keepPlaying() {
        for (Playback p : playing) {
            if (p.over(ui.now(), ui.lessMotion()) || p.endless() && !onScreen()) continue;
            ui.keepMoving();
            return;
        }
    }

    private boolean onScreen() {
        float left = x, top = y;
        for (Component p = parent; p != null; p = p.parent) {
            left += p.childOffsetX();
            top += p.childOffsetY();
            if (p instanceof Scroller && (top + h <= 0 || top >= p.h || left + w <= 0 || left >= p.w)) return false;
            left += p.x;
            top += p.y;
        }
        return left + w > 0 && top + h > 0 && left < ui.width && top < ui.height;
    }

    private static Object rest(Prop p) {
        return switch (p) {
            case OPACITY -> 1f;
            case TRANSFORM -> Transform.NONE;
            case BORDER_RADIUS -> 0f;
            default -> 0;
        };
    }

    static Object mix(Object from, Object to, double t) {
        if (from instanceof Transform a && to instanceof Transform b) return a.mix(b, t);
        if (from instanceof Float a && to instanceof Float b) return Transform.lerp(a, b, t);
        return mixColor((Integer) from, (Integer) to, t);
    }

    static int mixColor(int a, int b, double t) {
        // To or from transparent the hue is kept, so it does not pass through black.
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
        T own = v != null ? (T) v : style.get(p, fallback);
        // As in CSS, an animation wins over a transition and the last one over the others.
        for (int i = playing.size() - 1; i >= 0; i--) {
            Playback b = playing.get(i);
            Object now = b.value(p, own, ui.theme.tracks(b.play.name()), ui.now(), ui.lessMotion());
            if (now != null) return (T) now;
        }
        return own;
    }

    // ---- visibility ----

    private void show(boolean on, boolean animate) {
        if (on == shown) return;
        shown = on;
        if (on && ui != null) {
            replay();
            ui.invalidateStyle();
        }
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

    /** Shows or hides without animation; for use during layout. */
    final void appear(boolean on) {
        shown = on;
        presence = on ? 1 : 0;
    }

    /** Visual offset that returns to zero by itself: this is how list rows move. */
    private float nudge;
    private Animation nudgeAnim;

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

    /** Still takes up space while it finishes disappearing. */
    final boolean present() {
        return shown || presence > 0.001f;
    }

    // ---- layout ----

    /** The space a component was given, and the size it took. */
    private record Fit(float availW, boolean fillW, float availH, boolean fillH, float w, float h) {
        boolean same(float aw, boolean fw, float ah, boolean fh) {
            return availW == aw && fillW == fw && availH == ah && fillH == fh;
        }
    }

    /** What was already calculated in this pass. A box asks its contents for their size several times. */
    private final List<Fit> fits = new ArrayList<>(3);
    /** The one the contents are really placed for, and the one they still have to be placed for. */
    private Fit placed, owed;
    private int pass = -1;
    /** Only a test turns it off, to check that it changes nothing. */
    static boolean remember = true;

    /**
     * Measures and places. {@code fillW/fillH} mean it must take all the available space. Without
     * remembering what was already calculated, each box inside another would double the work: when the
     * size is known, the contents are left as they are until {@link #settle}.
     */
    final void layout(float availW, boolean fillW, float availH, boolean fillH) {
        if (pass != ui.pass()) {
            pass = ui.pass();
            fits.clear();
            placed = null;
        }
        owed = null;
        for (Fit f : fits) {
            if (!remember || !f.same(availW, fillW, availH, fillH)) continue;
            w = f.w;
            h = f.h;
            if (f != placed) owed = f;
            return;
        }
        place(availW, fillW, availH, fillH);
        placed = new Fit(availW, fillW, availH, fillH, w, h);
        fits.add(placed);
    }

    /** Places what {@link #layout} left for later. Whoever starts a layout calls it at the end. */
    final void settle() {
        if (owed != null) {
            Fit f = owed;
            owed = null;
            place(f.availW, f.fillW, f.availH, f.fillH);
            placed = f;
        }
        for (int i = 0; i < children.size(); i++) if (children.get(i).pass == ui.pass()) children.get(i).settle();
    }

    private void place(float availW, boolean fillW, float availH, boolean fillH) {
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
        float bw = style.num(Prop.BORDER_WIDTH, 0) * 2, ratio = style.num(Prop.ASPECT_RATIO, 0);
        if (ratio > 0) {
            if (!fillW && !fillH) {
                // Nobody decides either side: the width is that of its contents.
                measure(Math.max(0, availW - style.padX() - bw), false, availH >= INF ? INF : Math.max(0, availH - style.padY() - bw), false);
                availW = Math.min(availW, contentW + style.padX() + bw);
                fillW = true;
            }
            if (fillW && sh == null && (sw != null || !fillH)) {
                availH = Math.min(maxH, availW / ratio);
                fillH = true;
            } else if (fillH && !fillW) {
                availW = Math.min(maxW, availH * ratio);
                fillW = true;
            }
        }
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

    /** Result of {@link #measure}. */
    float contentW, contentH;

    /** Computes {@code contentW} and {@code contentH} from the available inner space. */
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = 0;
        contentH = 0;
    }

    /** Called once {@code w} and {@code h} are final. */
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

    // ---- drawing ----

    final void paint(Canvas c) {
        if (!present() || w <= 0 || h <= 0) return;
        if (!playing.isEmpty()) keepPlaying();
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
        boolean layer = opacity < 1 || t.x() != 0 || t.y() != 0 || scale != 1 || t.rotate() != 0 || movesAlone();
        if (layer) c.beginLayer(this);
        paintBox(c);
        if (motion == Motion.SLIDE && presence < 1) c.clipRoundRect(0, 0, w, h, 0);
        paintContent(c);
        paintChildren(c);
        if (layer) c.endLayer();
        c.restore();
    }

    /** Whether it moves, or changes all the time, while what surrounds it stays the same. */
    boolean movesAlone() {
        return !animated.isEmpty() || !playing.isEmpty() || nudge != 0 || parent instanceof Scroller || parent instanceof MapView || parent instanceof SwipeRow;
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

    // ---- touch ----

    boolean tappable() {
        return tap != null;
    }

    /** Point in this component's coordinates. */
    void tapped(float px, float py) {
        if (tap != null) tap.run();
    }

    /** Deepest component under the point, in the parent's coordinates. */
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

    /** Position in the window. */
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

    // ---- accessibility ----

    /** Role for the screen reader, or null if it is not an element by itself. */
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
