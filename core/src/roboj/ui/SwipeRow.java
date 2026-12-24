package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import roboj.anim.Curve;
import roboj.device.Vibration;
import roboj.signal.Reactive;

/** A row that follows the finger to the sides. Under it is what will happen if it is let go. */
final class SwipeRow<T> extends Fluent<SwipeRow<T>> implements Sliding {
    /** How much of the width decides it, or how fast. */
    private static final float ENOUGH = 0.4f, FAST = 900;

    private final T item;
    private final Component content;
    private final Swipe<T> left, right;
    /** Whether the row is still in its list after the action: if so, it comes back. */
    private final BooleanSupplier stays;
    private Component under;
    private boolean underLeft, ready, leaving;
    private float from, moved;
    private Animation back;

    SwipeRow(T item, Component content, Swipe<T> left, Swipe<T> right, BooleanSupplier stays) {
        this.item = item;
        this.content = content;
        this.left = left;
        this.right = right;
        this.stays = stays;
        addChild(0, content);
    }

    @Override
    String typeName() {
        return "SwipeRow";
    }

    private float left() {
        return content.style.num(Prop.MARGIN_LEFT, 0);
    }

    private float top() {
        return content.style.num(Prop.MARGIN_TOP, 0);
    }

    // ---- layout ----

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        float marginW = left() + content.style.num(Prop.MARGIN_RIGHT, 0), marginH = top() + content.style.num(Prop.MARGIN_BOTTOM, 0);
        content.layout(Math.max(0, availW - marginW), fillW, availH >= INF ? INF : Math.max(0, availH - marginH), fillH);
        contentW = content.w + marginW;
        contentH = content.h + marginH;
    }

    @Override
    void arrange() {
        content.y = top();
        if (under != null) {
            under.layout(content.w, true, content.h, true);
            under.x = left();
            under.y = top();
        }
        place();
    }

    private void place() {
        content.x = left() + moved;
    }

    // ---- finger ----

    @Override
    public void grab(float px, boolean toTheRight) {
        if (leaving) return;
        if (back != null) back.cancel();
        from = px - moved;
    }

    @Override
    public void slide(float px) {
        if (leaving) return;
        float next = px - from;
        // To the side where there is nothing, it only gives a little.
        if ((next < 0 ? left : right) == null) next = Math.signum(next) * Math.min(24, Math.abs(next) * 0.15f);
        else if (under == null || underLeft != next < 0) show(next < 0);
        boolean enough = under != null && Math.abs(next) >= w * ENOUGH;
        if (enough && !ready) Vibration.tap();
        ready = enough;
        moved = Math.max(-w, Math.min(w, next));
        place();
        repaint();
    }

    private void show(boolean toLeft) {
        clear();
        underLeft = toLeft;
        under = Reactive.untracked(() -> (toLeft ? left : right).under().apply(item));
        addChild(0, under);
    }

    private void clear() {
        if (under == null) return;
        Component old = under;
        under = null;
        removeChild(old);
    }

    @Override
    public void letGo(float velocity, boolean cancelled) {
        if (leaving) return;
        Swipe<T> chosen = moved < 0 ? left : right;
        boolean fast = Math.abs(velocity) > FAST && velocity < 0 == moved < 0 && Math.abs(moved) > 30;
        // Going back at the last moment is changing one's mind.
        boolean regrets = Math.abs(velocity) > FAST / 3 && velocity < 0 != moved < 0;
        if (cancelled || chosen == null || under == null || regrets || !ready && !fast) slideTo(0, 220, this::clear);
        else leave(chosen);
        ready = false;
    }

    private void leave(Swipe<T> chosen) {
        leaving = true;
        slideTo(moved < 0 ? -w : w, 160, () -> {
            leaving = false;
            chosen.action().accept(item);
            if (ui != null && stays.getAsBoolean()) slideTo(0, 260, this::clear);
        });
    }

    private void slideTo(float to, double millis, Runnable end) {
        if (back != null) back.cancel();
        float start = moved;
        back = ui.animate(ui.lessMotion() ? 1 : millis, 0, Curve.EASE_OUT, v -> {
            moved = Transform.lerp(start, to, v);
            place();
        }, end);
    }

    @Override
    void unmount() {
        super.unmount();
        if (back != null) back.cancel();
        moved = 0;
        leaving = ready = false;
        clear();
        place();
    }

    // ---- drawing ----

    @Override
    void paintChildren(Canvas c) {
        if (under != null && Math.abs(moved) > 0.5f) {
            float r = Math.min(content.visual(Prop.BORDER_RADIUS, 0f), Math.min(content.w, content.h) / 2);
            // Only where the row left, plus its round corners: a row can be transparent.
            float seen = Math.min(content.w, Math.abs(moved) + r);
            c.save();
            c.clipRoundRect(left(), top(), content.w, content.h, r);
            c.clipRoundRect(moved > 0 ? left() : left() + content.w - seen, top(), seen, content.h, 0);
            under.paint(c);
            c.restore();
        }
        content.paint(c);
    }

    @Override
    Component hit(float px, float py) {
        Component found = super.hit(px, py);
        // What is under is seen, not touched.
        for (Component c = found; c != null; c = c.parent) if (c == under && under != null) return this;
        return found;
    }

    // ---- without gestures ----

    /** The same actions by name, for screen readers and tests. */
    List<UI.Action> actions() {
        List<UI.Action> out = new ArrayList<>();
        if (left != null) add(out, left, true);
        if (right != null) add(out, right, false);
        return out;
    }

    private void add(List<UI.Action> out, Swipe<T> swipe, boolean toLeft) {
        String name = Reactive.untracked(() -> swipe.under().apply(item).accessibleText());
        out.add(new UI.Action(name, toLeft, () -> {
            if (ui != null) swipe.action().accept(item);
        }));
    }

    @Override
    String accessibleText() {
        return content.accessibleText();
    }
}
