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
    private Scroller<?> candidate, sideCandidate, dragged;
    /** What moves to the sides under the finger, and whether it is already moving. */
    private Component slider;
    private boolean sliding;
    /** The sheet under the finger, and whether it is already going down with it. */
    private Overlay sheet;
    private boolean pulling;
    private boolean down, edge, swiping, moved, precise;
    private Component pressTimer;
    private Overlay outside;
    private double pressAt;

    /** The fingers in use: the second one only matters on a {@link Movable}. */
    private static final int NONE = -1;
    private int first = NONE, second = NONE;
    private float secondX, secondY;
    private Component movable, tappedOn;
    private boolean carrying;
    private double tappedAt = Double.NEGATIVE_INFINITY;
    private float tappedX, tappedY;

    boolean dragging(Scroller<?> s) {
        return dragged == s;
    }

    void pointer(UI.Pointer type, int finger, float px, float py, double millis, boolean mouse) {
        slop = mouse ? 5 : (float) Physics.TOUCH_SLOP;
        precise = mouse;
        Reactive.batch(() -> {
            switch (type) {
                case DOWN -> {
                    if (down && finger != first) {
                        if (movable != null && !swiping && second == NONE) join(finger, px, py);
                    } else {
                        first = finger;
                        second = NONE;
                        down(px, py, millis);
                    }
                }
                case MOVE -> {
                    if (second != NONE && (finger == first || finger == second)) pinch(finger, px, py);
                    else if (finger == first) move(px, py, millis);
                }
                case UP -> {
                    if (second != NONE && (finger == first || finger == second)) part(finger);
                    else if (finger == first) up(px, py, millis);
                }
                case CANCEL -> cancel();
            }
        });
    }

    // ---- two fingers ----

    private void join(int finger, float px, float py) {
        release();
        second = finger;
        secondX = px;
        secondY = py;
        moved = carrying = true;
        tappedAt = Double.NEGATIVE_INFINITY;
    }

    private void pinch(int finger, float px, float py) {
        float midX = (lastX + secondX) / 2, midY = (lastY + secondY) / 2, before = distance();
        if (finger == first) {
            lastX = px;
            lastY = py;
        } else {
            secondX = px;
            secondY = py;
        }
        float nowX = (lastX + secondX) / 2, nowY = (lastY + secondY) / 2;
        float[] p = movable.windowPosition();
        ((Movable) movable).drag(nowX - midX, nowY - midY);
        ((Movable) movable).pinch(distance() / before, nowX - p[0], nowY - p[1]);
    }

    /** Two fingers on the same point would be an infinite zoom. */
    private float distance() {
        return Math.max(20, (float) Math.hypot(secondX - lastX, secondY - lastY));
    }

    /** One finger left: the other one goes on, from where it is. */
    private void part(int finger) {
        if (finger == first) {
            first = second;
            lastX = secondX;
            lastY = secondY;
        }
        second = NONE;
        samples = 0;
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
        sideCandidate = null;
        slider = null;
        sliding = false;
        dragged = null;
        pressed = null;
        movable = null;
        carrying = false;
        pulling = false;
        Component target = hit(px, py);
        Overlay top = ui.overlays.top();
        outside = target == null ? top : null;
        sheet = target != null && top != null && top.kind == Overlay.Kind.SHEET ? top : null;
        boolean wasMoving = false;
        for (Component c = target; c != null; c = c.parent) {
            if (c instanceof Scroller<?> s && (s.sideways() ? sideCandidate : candidate) == null && movable == null) {
                if (s.sideways()) sideCandidate = s;
                else candidate = s;
                wasMoving |= s.moving();
                s.stop();
            }
            if (c instanceof Sliding && slider == null && movable == null && sideCandidate == null && !c.disabled()) slider = c;
            if (c instanceof Movable m && candidate == null && movable == null) {
                movable = c;
                m.grab();
            }
            if (pressed == null && c.tappable()) pressed = c;
        }
        // Touching a moving list only stops it.
        if (wasMoving || (pressed != null && pressed.disabled())) pressed = null;
        if (pressed != null) {
            if (candidate != null || sideCandidate != null) {
                pressTimer = pressed;
                pressAt = t + 100;
                ui.requestFrame();
            } else {
                pressed.state("active", true);
            }
        }
        if (precise && pressed instanceof Field<?> f && f == ui.focused) f.placeCaret(px - f.windowPosition()[0], py - f.windowPosition()[1]);
        if (candidate != null && candidate.outside()) dragged = candidate;
        else if (sideCandidate != null && sideCandidate.outside()) dragged = sideCandidate;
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
            } else if (movable != null) {
                release();
                carrying = true;
                lastX = px - Math.signum(dx) * Math.min(Math.abs(dx), slop);
                lastY = py - Math.signum(dy) * Math.min(Math.abs(dy), slop);
            } else if (slider != null && Math.abs(dx) > Math.abs(dy)) {
                release();
                sliding = true;
                ((Sliding) slider).grab(downX - slider.windowPosition()[0], dx > 0);
            } else if (sideCandidate != null && Math.abs(dx) > Math.abs(dy)) {
                release();
                dragged = sideCandidate;
                lastX = px - Math.signum(dx) * (Math.abs(dx) - slop);
            } else if (sheet != null && dy > Math.abs(dx) && (candidate == null || candidate.atStart())) {
                // What scrolls inside goes first, until there is nothing above.
                release();
                pulling = true;
                ui.overlays.hold(sheet);
                lastY = py - (dy - slop);
            } else if (candidate != null && Math.abs(dy) >= Math.abs(dx)) {
                release();
                dragged = candidate;
                lastY = py - Math.signum(dy) * (Math.abs(dy) - slop);
            }
        }
        if (swiping) {
            ui.navigator.swipe(dx);
        } else if (pulling) {
            ui.overlays.drag(sheet, py - lastY);
        } else if (sliding) {
            ((Sliding) slider).slide(px - slider.windowPosition()[0]);
        } else if (carrying) {
            ((Movable) movable).drag(px - lastX, py - lastY);
        } else if (dragged != null) {
            float by = dragged.sideways() ? px - lastX : py - lastY;
            if (by != 0) dragged.drag(by);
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
        if (sliding) {
            sliding = false;
            ((Sliding) slider).letGo(velocity(t, sx), false);
            return;
        }
        if (pulling) {
            pulling = false;
            ui.overlays.letGo(sheet, velocity(t, sy));
            return;
        }
        if (carrying) {
            carrying = false;
            ((Movable) movable).release(velocity(t, sx), velocity(t, sy));
            return;
        }
        if (dragged != null) {
            Scroller<?> s = dragged;
            dragged = null;
            s.fling(velocity(t, s.sideways() ? sx : sy));
            return;
        }
        if (movable != null && !moved && (pressed == null || pressed == movable) && twice(px, py, t)) {
            release();
            float[] p = movable.windowPosition();
            ((Movable) movable).doubleTap(px - p[0], py - p[1]);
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
            if (!(target instanceof Field) && target.parent != ui.focused && ui.focused != null && candidate != null) ui.focus(null);
            target.tapped(px - p[0], py - p[1]);
        }
    }

    /** Whether this tap is the second one on the same place. */
    private boolean twice(float px, float py, double t) {
        boolean yes = tappedOn == movable && t - tappedAt < 300 && Math.hypot(px - tappedX, py - tappedY) < 40;
        tappedOn = movable;
        tappedAt = yes ? Double.NEGATIVE_INFINITY : t;
        tappedX = px;
        tappedY = py;
        return yes;
    }

    private void cancel() {
        down = false;
        second = NONE;
        if (sliding) {
            sliding = false;
            ((Sliding) slider).letGo(0, true);
        }
        if (carrying) {
            carrying = false;
            ((Movable) movable).release(0, 0);
        }
        release();
        if (pulling) {
            pulling = false;
            ui.overlays.letGo(sheet, 0);
        }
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
        if (samples == 0) return 0;
        int last = samples - 1, first = last;
        if (t - st[last % SAMPLES] > 40) return 0;
        while (first > 0 && last - first < SAMPLES - 1 && st[last % SAMPLES] - st[(first - 1) % SAMPLES] < 100) first--;
        double dt = st[last % SAMPLES] - st[first % SAMPLES];
        return dt <= 0 ? 0 : (float) ((axis[last % SAMPLES] - axis[first % SAMPLES]) / dt * 1000);
    }

    void wheel(float px, float py, float dx, float dy) {
        for (Component c = hit(px, py); c != null; c = c.parent) {
            if (c instanceof Movable m) {
                float[] p = c.windowPosition();
                m.wheel(px - p[0], py - p[1], dy);
                return;
            }
            if (c instanceof Scroller<?> s && s.maxOffset() > 0 && s.sideways() == (dx != 0)) {
                s.wheel(dx != 0 ? dx : dy);
                return;
            }
        }
    }
}
