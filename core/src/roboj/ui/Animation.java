package roboj.ui;

import java.util.function.DoubleConsumer;
import roboj.anim.Curve;

/** A value moving from 0 to 1. Created with {@link Animator#animate}. */
final class Animation {
    private final double begin, millis;
    private final Curve curve;
    private final DoubleConsumer step;
    private final Runnable end;
    private boolean over;

    Animation(double begin, double millis, Curve curve, DoubleConsumer step, Runnable end) {
        this.begin = begin;
        this.millis = millis;
        this.curve = curve;
        this.step = step;
        this.end = end;
    }

    /** Stops where it is, without running the end action. */
    void cancel() {
        over = true;
    }

    /** False when it finished or was cancelled. */
    boolean advance(double now) {
        if (over) return false;
        double t = (now - begin) / millis;
        if (t < 0) return true;
        step.accept(curve.at(Math.min(1, t)));
        if (t < 1) return true;
        over = true;
        if (end != null) end.run();
        return false;
    }
}
