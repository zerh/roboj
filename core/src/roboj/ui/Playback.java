package roboj.ui;

import java.util.List;
import java.util.Map;

/**
 * A CSS animation running on one component. It does not move by itself: it answers what a property
 * is worth at a given moment, so what is not drawn costs nothing.
 */
final class Playback {
    /** Value of a property at a point of the animation, from 0 to 1. */
    record Stop(double at, Object value) {}

    final Style.Play play;
    /** Text of its {@code @keyframes}: if it changes, the animation starts again. */
    final String source;
    private final double begin;

    Playback(Style.Play play, String source, double now) {
        this.play = play;
        this.source = source;
        begin = now + play.delay();
    }

    /** True once it no longer changes anything. With {@code still}, the phone asks for less motion. */
    boolean over(double now, boolean still) {
        return still || (now - begin) / play.millis() >= play.count();
    }

    boolean endless() {
        return play.count() == Double.POSITIVE_INFINITY;
    }

    /** Value of the property, or null if the animation does not change it now. {@code own} is the one it has without it. */
    Object value(Prop p, Object own, Map<Prop, List<Stop>> tracks, double now, boolean still) {
        List<Stop> stops = tracks.get(p);
        if (stops == null) return null;
        double cycles = (now - begin) / play.millis();
        if (over(now, still)) {
            if (!play.forwards() || endless()) return null;
            cycles = play.count();
        } else if (cycles < 0) {
            if (!play.backwards()) return null;
            cycles = 0;
        }
        double turn = Math.floor(cycles), t = cycles - turn;
        if (cycles >= play.count() && t == 0 && turn > 0) {
            turn--;
            t = 1;
        }
        if (play.alternate() && turn % 2 == 1) t = 1 - t;
        return at(stops, t, own);
    }

    private Object at(List<Stop> stops, double t, Object own) {
        // Without 0% or 100%, it starts from or returns to the component's own value.
        Stop from = new Stop(0, own), to = new Stop(1, own);
        for (Stop s : stops) {
            if (s.at() <= t) {
                from = s;
            } else {
                to = s;
                break;
            }
        }
        if (from.at() >= 1) return from.value();
        return Component.mix(from.value(), to.value(), play.curve().at((t - from.at()) / (to.at() - from.at())));
    }
}
