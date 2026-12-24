package roboj.ui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleConsumer;
import roboj.anim.Curve;

/** The clock, and everything that moves with it: animations and lists with momentum. */
final class Animator {
    private final Runnable requestFrame;
    private final List<Animation> animations = new ArrayList<>();
    private final Set<Scroller<?>> scrollers = new LinkedHashSet<>();
    private double now;

    Animator(Runnable requestFrame) {
        this.requestFrame = requestFrame;
    }

    double now() {
        return now;
    }

    void now(double millis) {
        now = millis;
    }

    Animation animate(double millis, double delay, Curve curve, DoubleConsumer step, Runnable end) {
        Animation a = new Animation(now + delay, Math.max(1, millis), curve, step, end);
        animations.add(a);
        requestFrame.run();
        return a;
    }

    void follow(Scroller<?> s) {
        scrollers.add(s);
    }

    void tick() {
        // Copies, because a step can start or cancel others.
        for (Animation a : new ArrayList<>(animations)) if (!a.advance(now)) animations.remove(a);
        for (Scroller<?> s : new ArrayList<>(scrollers)) if (!s.tick(now)) scrollers.remove(s);
    }

    boolean busy() {
        return !animations.isEmpty() || !scrollers.isEmpty();
    }

    void clear() {
        animations.clear();
        scrollers.clear();
    }
}
