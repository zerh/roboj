package roboj.ui;

import roboj.anim.Curve;
import roboj.anim.Physics;
import roboj.signal.Reactive;

/** Turns what the finger or the mouse does into taps, drags and the gesture to go back. */
final class Touch {
    private final UI ui;

    Touch(UI ui) {
        this.ui = ui;
    }

    private static final int SAMPLES = 20;
    private final double[] st = new double[SAMPLES];
    private final float[] sx = new float[SAMPLES], sy = new float[SAMPLES];
    private int samples;
    private float downX, downY, lastX, lastY, slop = (float) Physics.TOUCH_SLOP;
    private Component pressed;
    private Scroller<?> candidate, dragged;
    private boolean down, edge, swiping, moved, precise;
    private Component pressTimer;
    private Overlay outside;
    private double pressAt;

    boolean dragging(Scroller<?> s) {
        return dragged == s;
    }

    void pointer(UI.Pointer type, float px, float py, double millis, boolean mouse) {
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
        Component root = ui.root();
        return root == null ? null : root.hit(px, py);
    }

    private void down(float px, float py, double t) {
        ui.navigator.finish(); // Touching during a transition finishes it, instead of losing the touch.
        down = true;
        moved = false;
        samples = 0;
        sample(px, py, t);
        downX = lastX = px;
        downY = lastY = py;
        edge = ui.platform.cupertino() && px < 24 && ui.depth() > 1 && ui.overlays.top() == null;
        candidate = null;
        dragged = null;
        pressed = null;
        Component target = hit(px, py);
        outside = target == null ? ui.overlays.top() : null;
        boolean wasMoving = false;
        for (Component c = target; c != null; c = c.parent) {
            if (c instanceof Scroller<?> s && candidate == null) {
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
                ui.requestFrame();
            } else {
                pressed.state("active", true);
            }
        }
        if (precise && pressed instanceof Field<?> f && f == ui.focused) f.placeCaret(px - f.windowPosition()[0], py - f.windowPosition()[1]);
        if (candidate != null && (candidate.offset < 0 || candidate.offset > candidate.maxOffset())) dragged = candidate;
    }

    /** The press of something inside a list is shown a moment later, in case it is a drag. */
    void tick(double now) {
        if (pressTimer == null || now < pressAt) return;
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
            if (precise && pressed instanceof Field<?> f && f == ui.focused) {
                lastX = px;
            } else if (edge && dx > Math.abs(dy)) {
                release();
                swiping = true;
                ui.navigator.startSwipe();
            } else if (candidate != null && Math.abs(dy) >= Math.abs(dx)) {
                release();
                dragged = candidate;
                lastY = py - Math.signum(dy) * (Math.abs(dy) - slop);
            }
        }
        if (swiping) {
            ui.navigator.swipe(dx);
        } else if (dragged != null) {
            if (py != lastY) dragged.drag(py - lastY);
        } else if (precise && moved && pressed instanceof Field<?> f && f == ui.focused) {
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
            ui.navigator.endSwipe(velocity(t, sx));
            return;
        }
        if (dragged != null) {
            Scroller<?> s = dragged;
            dragged = null;
            s.fling(velocity(t, sy));
            return;
        }
        Component target = pressed;
        boolean selecting = precise && moved && target instanceof Field;
        if (target == null) {
            if (outside != null && !moved && ui.focused == null) ui.close(outside.panel);
            if (!moved && ui.focused != null) ui.focus(null);
            return;
        }
        float[] p = target.windowPosition();
        boolean inside = px >= p[0] - 20 && py >= p[1] - 20 && px <= p[0] + target.w + 20 && py <= p[1] + target.h + 20;
        boolean quick = pressTimer != null;
        release();
        if (quick) {
            // On a quick tap inside a list, the button still looks pressed for a moment.
            target.state("active", true);
            ui.animate(90, 0, Curve.LINEAR, v -> {}, () -> target.state("active", false));
        }
        if (inside && !selecting && target.ui != null) {
            if (!(target instanceof Field) && ui.focused != null && candidate != null) ui.focus(null);
            target.tapped(px - p[0], py - p[1]);
        }
    }

    private void cancel() {
        down = false;
        release();
        if (swiping) {
            swiping = false;
            ui.navigator.cancelSwipe();
        }
        if (dragged != null) {
            Scroller<?> s = dragged;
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

    void wheel(float px, float py, float dy) {
        for (Component c = hit(px, py); c != null; c = c.parent) {
            if (c instanceof Scroller<?> s && s.maxOffset() > 0) {
                s.wheel(dy);
                return;
            }
        }
    }
}
