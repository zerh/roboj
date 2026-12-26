package roboj.ui;

import java.util.function.Consumer;
import roboj.anim.Physics;

/** Base of everything that scrolls: down, or sideways in {@link ScrollRow}. */
abstract class Scroller<S extends Scroller<S>> extends Fluent<S> {
    private final Object bar = new Object();

    float offset;
    /** How much there is to scroll through, in the direction it moves. */
    float length;
    private Physics.Simulation simulation;
    private double simulationStart;
    private double barUntil;
    private float shifted;
    private Refresh refresh;

    /** Whether it moves to the sides. */
    boolean sideways() {
        return false;
    }

    /**
     * Pulling down from the top runs {@code load}, and the circle keeps turning until it runs what
     * it receives.
     *
     * <pre>list.onRefresh(done -> Http.get(url, body -> { show(body); done.run(); }, e -> done.run()))</pre>
     */
    public S onRefresh(Consumer<Runnable> load) {
        if (sideways()) throw new IllegalStateException("Only what scrolls down can be pulled to refresh");
        refresh = new Refresh(this, load);
        return self();
    }

    final Refresh refresh() {
        return refresh;
    }

    private float visibleLength() {
        return sideways() ? innerW() : innerH();
    }

    /** Below zero while it waits for the new data, to leave room for the circle. */
    private float minOffset() {
        return refresh == null ? 0 : -refresh.room();
    }

    final float maxOffset() {
        return Math.max(0, length - visibleLength());
    }

    final boolean outside() {
        return offset < minOffset() || offset > maxOffset();
    }

    @Override
    float childOffsetX() {
        return sideways() ? -offset : 0;
    }

    @Override
    float childOffsetY() {
        return sideways() ? 0 : -offset;
    }

    /** Called when the position changed. */
    void scrolled() {}

    /** Where it should stop, if it was going to stop in {@code at}. */
    float rest(float at) {
        return at;
    }

    /** Whether there is nothing before what is seen, and pulling does nothing here. */
    final boolean atStart() {
        return refresh == null && offset <= minOffset() + 0.5f;
    }

    final boolean moving() {
        return simulation != null;
    }

    final void stop() {
        simulation = null;
    }

    /** Shifts the position when what is above changed size, without cutting the momentum. */
    final void shift(float by) {
        offset += by;
        shifted += by;
    }

    private void moveTo(float next) {
        if (next == offset) return;
        offset = next;
        barUntil = ui.now() + 900;
        scrolled();
        repaint();
    }

    /** Finger drag: a positive {@code by} moves the content down, or to the right. */
    final void drag(float by) {
        if (refresh != null) by = refresh.pull(by);
        float next = offset - by, min = minOffset(), max = maxOffset();
        if (!ui.platform.cupertino()) {
            moveTo(Math.max(min, Math.min(max, next)));
            return;
        }
        float over = offset < min ? min - offset : offset > max ? offset - max : 0;
        if (over > 0) {
            boolean easing = offset < min ? by < 0 : by > 0;
            next = offset - (float) Physics.rubberBand(over, by, Math.max(1, visibleLength()), easing);
        }
        moveTo(next);
        if (refresh != null) refresh.pulled(-offset);
    }

    /** Releases the finger with this velocity, in points per second. */
    final void fling(float velocity) {
        if (refresh != null) refresh.release();
        double v = -Math.max(-Physics.MAX_FLING, Math.min(Physics.MAX_FLING, velocity));
        float min = minOffset(), max = maxOffset();
        boolean outside = outside();
        if (Math.abs(v) < Physics.MIN_FLING) v = 0;
        float natural = (float) (offset + v / 2), rest = outside ? natural : Math.max(min, Math.min(max, rest(natural)));
        if (rest != natural && rest(natural) != natural) {
            simulation = Physics.Spring.scroll(offset, rest, v);
        } else {
            if (v == 0 && !outside) return;
            simulation = ui.platform.cupertino() ? new Physics.Bouncing(offset, v, min, max) : new Physics.Clamping(offset, v, min, max);
        }
        simulationStart = ui.now();
        shifted = 0;
        ui.follow(this);
        repaint();
    }

    @Override
    void unmount() {
        stop(); // On return, arrange() leaves it in a valid position.
        if (refresh != null) refresh.forget();
        super.unmount();
    }

    /** Mouse wheel: direct movement, no bounce. */
    final void wheel(float by) {
        stop();
        moveTo(Math.max(minOffset(), Math.min(maxOffset(), offset + by)));
    }

    /** Advances the momentum. Returns false when it finished. */
    final boolean tick(double now) {
        if (simulation == null || ui == null) return false;
        double t = (now - simulationStart) / 1000;
        moveTo((float) simulation.x(t) + shifted);
        if (simulation.done(t)) {
            simulation = null;
            return false;
        }
        return true;
    }

    @Override
    void arrange() {
        if (!moving() && !ui.dragging(this)) offset = Math.max(minOffset(), Math.min(maxOffset(), offset));
    }

    @Override
    void paintChildren(Canvas c) {
        c.save();
        c.clipRoundRect(0, 0, w, h, visual(Prop.BORDER_RADIUS, 0f));
        if (refresh != null && ui.platform.cupertino()) refresh.paint(c);
        c.save();
        c.translate(childOffsetX(), childOffsetY());
        super.paintChildren(c);
        c.restore();
        if (refresh != null && !ui.platform.cupertino()) refresh.paint(c);
        c.restore();
        if (!sideways()) paintBar(c);
    }

    private void paintBar(Canvas c) {
        double left = barUntil - ui.now();
        if (left <= 0 || length <= h) return;
        float size = Math.max(36, h * h / length), max = maxOffset();
        float at = max == 0 ? 0 : Math.max(0, Math.min(1, offset / max)) * (h - size - 6) + 3;
        c.save();
        c.translate(w - 6, at);
        c.alpha((float) Math.min(1, left / 250));
        c.beginLayer(bar);
        c.fillRoundRect(0, 0, 3, size, 1.5f, 0x6E808080);
        c.endLayer();
        c.restore();
        repaint();
    }

    @Override
    Component hit(float px, float py) {
        if (px < x || py < y || px >= x + w || py >= y + h) return null;
        return super.hit(px, py);
    }
}
