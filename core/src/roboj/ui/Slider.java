package roboj.ui;

import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import roboj.signal.Signal;

/**
 * Chooses a number by moving a finger, or two of them for a range.
 *
 * <pre>
 * new Slider(0, 100).bind(volume)
 * new Slider(0, 500).step(10).bind(from, to).show(v -> "$" + (int) v)
 * </pre>
 */
public class Slider extends Fluent<Slider> implements Sliding {
    private static final float RADIUS = 12, TRACK = 4, LABEL = 24;

    private final double min, max;
    private double step;
    private double low, high;
    private boolean range, movingHigh, held;
    private Consumer<Double> lowChanged, highChanged;
    private Runnable released;
    private DoubleFunction<String> show;

    public Slider(double min, double max) {
        if (!(max > min)) throw new IllegalArgumentException("Slider: " + max + " must be more than " + min);
        this.min = min;
        this.max = max;
        low = high = min;
    }

    /** Only values that far apart, such as 5, 10, 15. */
    public Slider step(double step) {
        if (!(step > 0)) throw new IllegalArgumentException("Slider: the step must be more than 0");
        this.step = step;
        return this;
    }

    public Slider bind(Signal<Double> value) {
        return follow(value::get, null, null, value::set);
    }

    /** From one value to another: it has two thumbs, and they do not cross. */
    public Slider bind(Signal<Double> from, Signal<Double> to) {
        return follow(to::get, from::get, from::set, to::set);
    }

    /** For whole numbers. */
    public Slider bindWhole(Signal<Integer> value) {
        whole();
        return follow(() -> (double) value.get(), null, null, v -> value.set((int) Math.round(v)));
    }

    public Slider bindWhole(Signal<Integer> from, Signal<Integer> to) {
        whole();
        return follow(() -> (double) to.get(), () -> (double) from.get(), v -> from.set((int) Math.round(v)), v -> to.set((int) Math.round(v)));
    }

    private void whole() {
        if (step == 0) step = 1;
    }

    private Slider follow(Supplier<Double> top, Supplier<Double> bottom, Consumer<Double> setBottom, Consumer<Double> setTop) {
        range = bottom != null;
        lowChanged = setBottom;
        highChanged = setTop;
        bind(() -> {
            high = inside(top.get());
            low = range ? Math.min(high, inside(bottom.get())) : min;
            repaint();
        });
        return this;
    }

    /** Runs when the finger leaves. For something expensive, such as asking a server. */
    public Slider onRelease(Runnable action) {
        released = action;
        return this;
    }

    /** Writes the value over the thumb while it moves, and tells it to screen readers. */
    public Slider show(DoubleFunction<String> text) {
        show = text;
        return this;
    }

    private double inside(double v) {
        return Math.max(min, Math.min(max, v));
    }

    // ---- finger ----

    private float place(double v) {
        return insetX() + RADIUS + (float) ((v - min) / (max - min)) * (innerW() - RADIUS * 2);
    }

    private double value(float px) {
        double v = inside(min + (px - insetX() - RADIUS) / Math.max(1, innerW() - RADIUS * 2) * (max - min));
        // The last one can be closer than a step.
        return step == 0 || v >= max ? v : Math.min(max, min + Math.round((v - min) / step) * step);
    }

    private void choose(float px, boolean toTheRight) {
        float a = Math.abs(px - place(low)), b = Math.abs(px - place(high));
        // One over the other: the direction says which one is wanted.
        movingHigh = !range || (Math.abs(a - b) < 1 ? low == high ? toTheRight && high < max || low <= min : true : b < a);
    }

    private void move(float px) {
        double v = value(px);
        if (movingHigh) {
            v = Math.max(range ? low : min, v);
            if (v == high) return;
            high = v;
            if (highChanged != null) highChanged.accept(v);
        } else {
            v = Math.min(high, v);
            if (v == low) return;
            low = v;
            if (lowChanged != null) lowChanged.accept(v);
        }
        repaint();
    }

    @Override
    public void grab(float px, boolean toTheRight) {
        choose(px, toTheRight);
        held = true;
        state("active", true);
    }

    @Override
    public void slide(float px) {
        move(px);
    }

    @Override
    public void letGo(float velocity, boolean cancelled) {
        held = false;
        state("active", false);
        if (released != null) released.run();
        repaint();
    }

    @Override
    boolean tappable() {
        return true;
    }

    @Override
    void tapped(float px, float py) {
        choose(px, px > place(high));
        move(px);
        if (released != null) released.run();
    }

    // ---- drawing ----

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = RADIUS * 2 + 8 + (show == null ? 0 : LABEL);
    }

    @Override
    void paintContent(Canvas c) {
        float y = h - insetY() - RADIUS - 4, left = place(range ? low : min), right = place(high);
        int color = visual(Prop.COLOR, 0xFF000000);
        c.fillRoundRect(insetX() + RADIUS, y - TRACK / 2, innerW() - RADIUS * 2, TRACK, TRACK / 2, ui.theme.color("--border"));
        c.fillRoundRect(left, y - TRACK / 2, right - left, TRACK, TRACK / 2, color);
        if (range) thumb(c, left, y, color, held && !movingHigh);
        thumb(c, right, y, color, held && movingHigh);
        if (show == null) return;
        if (range) label(c, low, left, right, true);
        label(c, high, right, left, false);
    }

    private void thumb(Canvas c, float x, float y, int color, boolean down) {
        float r = down ? RADIUS : RADIUS - 1.5f;
        c.shadow(x - r, y - r + 1, r * 2, r * 2, r, 5, 0x40000000);
        c.fillCircle(x, y, r, 0xFFFFFFFF);
        c.strokeRoundRect(x - r + 1, y - r + 1, r * 2 - 2, r * 2 - 2, r - 1, 2, color);
    }

    /** The two values are pushed apart when their thumbs are close. */
    private void label(Canvas c, double v, float at, float other, boolean first) {
        Font f = style.font();
        String text = show.apply(v);
        float tw = ui.textWidth(text, f), x = at - tw / 2;
        if (range) {
            float half = (ui.textWidth(show.apply(first ? high : low), f) + tw) / 2 + 10, missing = half - Math.abs(at - other);
            if (missing > 0) x += (first ? -1 : 1) * missing / 2;
        }
        x = Math.max(insetX(), Math.min(w - insetX() - tw, x));
        c.text(text, x, insetY() + f.size(), f, ui.theme.color("--text"));
    }

    @Override
    String role() {
        return "text";
    }

    private String say(double v) {
        return show != null ? show.apply(v) : v == Math.rint(v) ? "" + (long) v : "" + Math.round(v * 100) / 100.0;
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), value = range ? say(low) + " - " + say(high) : say(high);
        return own.isEmpty() ? value : own + ", " + value;
    }
}
