package roboj.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;
import roboj.anim.Curve;
import roboj.platform.Words;
import roboj.signal.Signal;

/** Base of {@link Checkbox} and {@link Switch}: something on or off, with a label. */
abstract class Toggle<S extends Toggle<S>> extends Fluent<S> {
    String text;
    boolean on;
    float progress;
    private Consumer<Boolean> change;
    private Animation anim;

    Toggle(String text, boolean on, Consumer<Boolean> change) {
        this.text = text;
        this.on = on;
        this.progress = on ? 1 : 0;
        this.change = change;
        if (on) states.add("checked");
        tap = () -> {
            set(!this.on);
            if (this.change != null) this.change.accept(this.on);
        };
    }

    final void text(Supplier<String> next) {
        bind(() -> {
            text = next.get();
            invalidate();
        });
    }

    /** Binds it to a signal, in both directions. */
    public S bind(Signal<Boolean> signal) {
        change = signal::set;
        bind(() -> set(signal.get()));
        return self();
    }

    private void set(boolean next) {
        if (next == on) return;
        on = next;
        state("checked", on);
        if (anim != null) anim.cancel();
        if (ui == null) {
            progress = on ? 1 : 0;
            return;
        }
        float from = progress, to = on ? 1 : 0;
        anim = ui.animate(160, 0, Curve.EASE_OUT, v -> progress = Transform.lerp(from, to, v), null);
    }

    abstract float boxWidth();

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        float label = text.isEmpty() ? 0 : 10 + (float) Math.ceil(ui.textWidth(text, style.font()));
        contentW = boxWidth() + label;
        contentH = Math.max(24, style.num(Prop.FONT_SIZE, 16) * 1.4f);
    }

    final void paintLabel(Canvas c, float at) {
        Font f = style.font();
        c.text(text, at, h / 2 + f.size() * 0.355f, f, visual(Prop.COLOR, 0xFF000000));
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText();
        return (own.isEmpty() ? text : own) + (on ? Words.say(", activado", ", on") : Words.say(", desactivado", ", off"));
    }
}
