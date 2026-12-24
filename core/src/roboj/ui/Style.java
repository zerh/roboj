package roboj.ui;

import java.util.Arrays;
import java.util.List;
import roboj.anim.Curve;

/** Computed values of a component. Whatever was not set keeps its default. */
final class Style {
    /** Size in points or, if {@code percent}, as a percentage of the parent. */
    record Size(float value, boolean percent) {}

    record Shadow(float x, float y, float blur, int color) {}

    /** Null {@code prop} means "all". With a {@code spring}, the duration comes from the spring. */
    record Transition(Prop prop, double millis, double delay, Curve curve) {}

    /** One {@code animation}. {@code count} is infinite for a loop. Two written the same are the same. */
    record Play(String name, double millis, double delay, double count, boolean alternate, boolean forwards,
                boolean backwards, Curve curve, String text) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Play p && text.equals(p.text);
        }

        @Override
        public int hashCode() {
            return text.hashCode();
        }
    }

    final Object[] values = new Object[Prop.values().length];

    void put(Prop p, Object v) {
        values[p.ordinal()] = v;
    }

    boolean has(Prop p) {
        return values[p.ordinal()] != null;
    }

    @SuppressWarnings("unchecked")
    <T> T get(Prop p, T fallback) {
        Object v = values[p.ordinal()];
        return v == null ? fallback : (T) v;
    }

    float num(Prop p, float fallback) {
        Object v = values[p.ordinal()];
        return v == null ? fallback : (Float) v;
    }

    int color(Prop p, int fallback) {
        Object v = values[p.ordinal()];
        return v == null ? fallback : (Integer) v;
    }

    String word(Prop p, String fallback) {
        return get(p, fallback);
    }

    float padX() {
        return num(Prop.PADDING_LEFT, 0) + num(Prop.PADDING_RIGHT, 0);
    }

    float padY() {
        return num(Prop.PADDING_TOP, 0) + num(Prop.PADDING_BOTTOM, 0);
    }

    Font font() {
        return new Font(num(Prop.FONT_SIZE, 16), get(Prop.FONT_WEIGHT, 400));
    }

    List<Transition> transitions() {
        return get(Prop.TRANSITION, List.of());
    }

    Style copy() {
        Style s = new Style();
        System.arraycopy(values, 0, s.values, 0, values.length);
        return s;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Style s && Arrays.equals(values, s.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }
}
