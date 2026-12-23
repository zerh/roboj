// La física de este archivo es una adaptación a Java de Flutter
// (friction_simulation.dart, spring_simulation.dart, scroll_simulation.dart, scroll_physics.dart).
// Copyright 2014 The Flutter Authors. Licencia BSD de 3 cláusulas: ver NOTICE.
package roboj.anim;

/** Simulaciones de movimiento. El tiempo va en segundos y la posición en puntos. */
public final class Physics {
    private Physics() {}

    public static final double MIN_FLING = 50, MAX_FLING = 8000, TOUCH_SLOP = 18;

    public sealed interface Simulation permits Friction, Spring, Bouncing, Clamping {
        double x(double t);
        double dx(double t);
        boolean done(double t);
    }

    public static final class Friction implements Simulation {
        private final double drag, dragLog, x0, v0;

        public Friction(double drag, double position, double velocity) {
            this.drag = drag;
            this.dragLog = Math.log(drag);
            this.x0 = position;
            this.v0 = velocity;
        }

        public double x(double t) {
            return x0 + v0 * Math.pow(drag, t) / dragLog - v0 / dragLog;
        }

        public double dx(double t) {
            return v0 * Math.pow(drag, t);
        }

        public double finalX() {
            return x0 - v0 / dragLog;
        }

        public double timeAt(double x) {
            if (x == x0) return 0;
            if (v0 == 0 || (v0 > 0 ? (x < x0 || x > finalX()) : (x > x0 || x < finalX()))) return Double.POSITIVE_INFINITY;
            double guess = 0;
            for (int i = 0; i < 10; i++) guess -= (x(guess) - x) / dx(guess);
            return guess;
        }

        public boolean done(double t) {
            return Math.abs(dx(t)) < 1;
        }
    }

    public static final class Spring implements Simulation {
        private final double end, m, c, k, distance, velocity, posTolerance, velTolerance;

        public Spring(double mass, double stiffness, double damping, double start, double end, double velocity,
                      double posTolerance, double velTolerance) {
            this.m = mass;
            this.k = stiffness;
            this.c = damping;
            this.end = end;
            this.distance = start - end;
            this.velocity = velocity;
            this.posTolerance = posTolerance;
            this.velTolerance = velTolerance;
        }

        /** El resorte que usa el scroll al pasarse del borde. */
        public static Spring scroll(double start, double end, double velocity) {
            double mass = 0.5, stiffness = 100, ratio = 1.1;
            return new Spring(mass, stiffness, ratio * 2 * Math.sqrt(mass * stiffness), start, end, velocity, 0.3, 5);
        }

        private double solve(double t, boolean derivative) {
            double cmk = c * c - 4 * m * k;
            if (Math.abs(cmk) < 1e-9) {
                double r = -c / (2 * m), c1 = distance, c2 = velocity - r * distance, p = Math.exp(r * t);
                return derivative ? r * (c1 + c2 * t) * p + c2 * p : (c1 + c2 * t) * p;
            }
            if (cmk > 0) {
                double r1 = (-c - Math.sqrt(cmk)) / (2 * m), r2 = (-c + Math.sqrt(cmk)) / (2 * m);
                double c2 = (velocity - r1 * distance) / (r2 - r1), c1 = distance - c2;
                return derivative
                        ? c1 * r1 * Math.exp(r1 * t) + c2 * r2 * Math.exp(r2 * t)
                        : c1 * Math.exp(r1 * t) + c2 * Math.exp(r2 * t);
            }
            double w = Math.sqrt(-cmk) / (2 * m), r = -c / 2 / m, c1 = distance, c2 = (velocity - r * distance) / w;
            double p = Math.exp(r * t), cos = Math.cos(w * t), sin = Math.sin(w * t);
            return derivative
                    ? p * (c2 * w * cos - c1 * w * sin) + r * p * (c2 * sin + c1 * cos)
                    : p * (c1 * cos + c2 * sin);
        }

        public double x(double t) {
            return done(t) ? end : end + solve(t, false);
        }

        public double dx(double t) {
            return solve(t, true);
        }

        public boolean done(double t) {
            return Math.abs(solve(t, false)) < posTolerance && Math.abs(solve(t, true)) < velTolerance;
        }
    }

    /** Scroll de iOS: frena por fricción y rebota en los bordes. */
    public static final class Bouncing implements Simulation {
        private Friction friction;
        private Spring spring;
        private double springTime;

        public Bouncing(double position, double velocity, double min, double max) {
            if (position < min) {
                spring = Spring.scroll(position, min, velocity);
                springTime = Double.NEGATIVE_INFINITY;
            } else if (position > max) {
                spring = Spring.scroll(position, max, velocity);
                springTime = Double.NEGATIVE_INFINITY;
            } else {
                friction = new Friction(0.135, position, velocity);
                double finalX = friction.finalX();
                if (velocity > 0 && finalX > max) {
                    springTime = friction.timeAt(max);
                    spring = Spring.scroll(max, max, Math.min(friction.dx(springTime), 5000));
                } else if (velocity < 0 && finalX < min) {
                    springTime = friction.timeAt(min);
                    spring = Spring.scroll(min, min, Math.min(friction.dx(springTime), 5000));
                } else {
                    springTime = Double.POSITIVE_INFINITY;
                }
            }
        }

        private boolean inSpring(double t) {
            return t > springTime;
        }

        private double offset() {
            return Double.isInfinite(springTime) ? 0 : springTime;
        }

        public double x(double t) {
            return inSpring(t) ? spring.x(t - offset()) : friction.x(t);
        }

        public double dx(double t) {
            return inSpring(t) ? spring.dx(t - offset()) : friction.dx(t);
        }

        public boolean done(double t) {
            return inSpring(t) ? spring.done(t - offset()) : friction.done(t);
        }
    }

    /** Scroll de Android: se detiene en seco al llegar al borde. */
    public static final class Clamping implements Simulation {
        private static final double RATE = Math.log(0.78) / Math.log(0.9), INFLEXION = 0.35;
        private static final double COEFF = 9.80665 * 39.37 * 160.0 * 0.84, FRICTION = 0.015;
        private final double position, velocity, duration, distance, min, max;

        public Clamping(double position, double velocity, double min, double max) {
            this.position = position;
            this.velocity = velocity;
            this.min = min;
            this.max = max;
            double reference = FRICTION * COEFF / INFLEXION;
            this.duration = RATE * INFLEXION * Math.pow(Math.abs(velocity) / reference, 1 / (RATE - 1));
            this.distance = velocity * duration / RATE;
        }

        private double progress(double t) {
            return duration == 0 ? 1 : Math.max(0, Math.min(1, t / duration));
        }

        private double raw(double t) {
            return position + distance * (1 - Math.pow(1 - progress(t), RATE));
        }

        public double x(double t) {
            return Math.max(min, Math.min(max, raw(t)));
        }

        public double dx(double t) {
            return velocity * Math.pow(1 - progress(t), RATE - 1);
        }

        public boolean done(double t) {
            return t >= duration || raw(t) < min || raw(t) > max;
        }
    }

    /** Resistencia al arrastrar más allá del borde, como en iOS. */
    public static double rubberBand(double overscroll, double delta, double viewport, boolean easing) {
        double fraction = easing ? (overscroll - Math.abs(delta)) / viewport : overscroll / viewport;
        double gamma = 0.52 * Math.pow(1 - Math.max(0, Math.min(1, fraction)), 2);
        double sign = Math.signum(delta), abs = Math.abs(delta), total = 0;
        if (easing && overscroll > 0 && gamma > 0) {
            double toLimit = overscroll / gamma;
            if (abs < toLimit) return sign * abs * gamma;
            total += overscroll;
            abs -= toLimit;
            return sign * (total + abs);
        }
        return sign * abs * gamma;
    }
}
