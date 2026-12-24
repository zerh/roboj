package roboj.ui;

import roboj.anim.Physics;

/** Base of everything that scrolls vertically. */
abstract class Scroller<S extends Scroller<S>> extends Fluent<S> {
    private final Object bar = new Object();

    float offset;
    float contentHeight;
    private Physics.Simulation simulation;
    private double simulationStart;
    private double barUntil;
    private float shifted;

    final float maxOffset() {
        return Math.max(0, contentHeight - innerH());
    }

    @Override
    float childOffsetY() {
        return -offset;
    }

    /** Called when the position changed. */
    void scrolled() {}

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

    /** Finger drag: positive {@code dy} moves the content down. */
    final void drag(float dy) {
        float next = offset - dy, max = maxOffset();
        if (!ui.platform.cupertino()) {
            moveTo(Math.max(0, Math.min(max, next)));
            return;
        }
        float over = offset < 0 ? -offset : offset > max ? offset - max : 0;
        if (over > 0) {
            boolean easing = offset < 0 ? dy < 0 : dy > 0;
            next = offset - (float) Physics.rubberBand(over, dy, Math.max(1, innerH()), easing);
        }
        moveTo(next);
    }

    /** Releases the finger with velocity {@code vy}, in points per second. */
    final void fling(float vy) {
        double v = -Math.max(-Physics.MAX_FLING, Math.min(Physics.MAX_FLING, vy));
        float max = maxOffset();
        boolean outside = offset < 0 || offset > max;
        if (Math.abs(v) < Physics.MIN_FLING) {
            if (!outside) return;
            v = 0;
        }
        simulation = ui.platform.cupertino() ? new Physics.Bouncing(offset, v, 0, max) : new Physics.Clamping(offset, v, 0, max);
        simulationStart = ui.now();
        shifted = 0;
        ui.follow(this);
        repaint();
    }

    @Override
    void unmount() {
        stop(); // On return, arrange() leaves it in a valid position.
        super.unmount();
    }

    /** Mouse wheel: direct movement, no bounce. */
    final void wheel(float dy) {
        stop();
        moveTo(Math.max(0, Math.min(maxOffset(), offset + dy)));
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
        float max = maxOffset();
        if (!moving() && !ui.dragging(this)) offset = Math.max(0, Math.min(max, offset));
    }

    @Override
    void paintChildren(Canvas c) {
        c.save();
        c.clipRoundRect(0, 0, w, h, visual(Prop.BORDER_RADIUS, 0f));
        c.translate(0, -offset);
        super.paintChildren(c);
        c.restore();
        paintBar(c);
    }

    private void paintBar(Canvas c) {
        double left = barUntil - ui.now();
        if (left <= 0 || contentHeight <= h) return;
        float size = Math.max(36, h * h / contentHeight), max = maxOffset();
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
