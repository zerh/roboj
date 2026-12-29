package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import roboj.anim.Curve;
import roboj.signal.Reactive;

/** The open pages, and the transition between two of them. */
final class Navigator {
    private record Change(Page from, Page to, boolean forward) {}

    private static final Object DIM = "dim", SHADOW = "shadow";
    /** How far the shadow of the page on top gets. */
    private static final float EDGE = 48;

    private final UI ui;
    private final List<Page> stack = new ArrayList<>();
    private Change change;
    private float progress;
    private Animation anim;

    Navigator(UI ui) {
        this.ui = ui;
    }

    int depth() {
        return stack.size();
    }

    List<Page> pages() {
        return new ArrayList<>(stack);
    }

    /** Whether a screen is entering or leaving. */
    boolean moving() {
        return change != null;
    }

    Page top() {
        return stack.isEmpty() ? null : stack.get(stack.size() - 1);
    }

    private Page previous() {
        return stack.get(stack.size() - 2);
    }

    List<Page> visible() {
        if (change != null) return List.of(change.from, change.to);
        return top() == null ? List.of() : List.of(top());
    }

    void push(Page p, boolean animate) {
        finish();
        ui.focus(null);
        Page from = top();
        stack.add(p);
        Reactive.untracked(() -> {
            p.mount(ui);
            return null;
        });
        if (from != null && animate) {
            change = new Change(from, p, true);
            progress = 0;
            run(1, true);
        }
        ui.invalidateLayout();
    }

    /** False if there is no page to go back to. */
    boolean back() {
        finish();
        if (stack.size() < 2) return false;
        startBack();
        run(1, true);
        return true;
    }

    /** Leaves only the first page, without a transition: what is opened next has its own. */
    void backToStart() {
        finish();
        if (stack.size() < 2) return;
        ui.focus(null);
        while (stack.size() > 1) stack.remove(stack.size() - 1).unmount();
        ui.invalidateLayout();
    }

    private void startBack() {
        ui.focus(null);
        change = new Change(top(), previous(), false);
        progress = 0;
    }

    private void run(float to, boolean commit) {
        float from = progress;
        double millis = (ui.platform.cupertino() ? 420 : 260) * Math.max(0.35, Math.abs(to - from));
        anim = ui.animate(millis, 0, Curve.EMPHASIZED, v -> progress = Transform.lerp(from, to, v), () -> end(commit));
    }

    private void end(boolean commit) {
        Change c = change;
        change = null;
        anim = null;
        if (c != null && !c.forward && commit) {
            stack.remove(c.from);
            c.from.unmount();
        }
        ui.invalidateLayout();
    }

    /** Ends a transition right now, as if it had been seen whole. */
    void finish() {
        if (change == null) return;
        if (anim != null) anim.cancel();
        end(true);
    }

    // ---- edge gesture ----

    void startSwipe() {
        startBack();
        ui.invalidateLayout();
    }

    void swipe(float dx) {
        progress = Math.max(0, Math.min(1, dx / ui.width));
        ui.requestFrame();
    }

    /** Released with velocity {@code v}: goes back or stays, whichever is closer. */
    void endSwipe(float v) {
        boolean commit = v > 300 || (progress > 0.5f && v > -300);
        run(commit ? 1 : 0, commit);
    }

    void cancelSwipe() {
        run(0, false);
    }

    // ---- frame ----

    void settle() {
        for (Page p : visible()) p.settle();
    }

    void layout(boolean restyle, boolean force) {
        for (Page p : visible()) {
            if (restyle || force) p.applyStyle(force);
            p.x = ui.insetLeft;
            p.y = ui.insetTop;
            p.layout(ui.width - ui.insetLeft - ui.insetRight, true, ui.height - ui.insetTop - ui.insetBottom, true);
        }
    }

    /** Pages that are not visible also need the new theme, for when they return. */
    void restyleHidden() {
        for (Page p : stack) if (!visible().contains(p)) p.applyStyle(true);
    }

    void paint(Canvas c) {
        if (change != null) paintChange(c);
        else if (top() != null) paintPage(c, top(), 0);
    }

    private void paintPage(Canvas c, Page p, float dx) {
        c.save();
        c.translate(dx, 0);
        c.beginLayer(p);
        c.fillRect(0, 0, ui.width, ui.height, p.visual(Prop.BACKGROUND_COLOR, 0));
        p.paint(c);
        c.endLayer();
        c.restore();
    }

    private void paintChange(Canvas c) {
        // "over" is the page moving on top; p goes from 0 (covers everything) to 1 (outside).
        Page over = change.forward ? change.to : change.from, under = change.forward ? change.from : change.to;
        float p = change.forward ? 1 - progress : progress, width = ui.width;
        if (ui.platform.cupertino()) {
            paintPage(c, under, -width * 0.3f * (1 - p));
            c.save();
            c.alpha(1 - p);
            c.beginLayer(DIM);
            c.fillRect(0, 0, width, ui.height, 0x28000000);
            c.endLayer();
            c.restore();
            c.save();
            c.translate(width * p, 0);
            c.beginLayer(SHADOW);
            // Only the edge that is seen: the page covers the rest, and blurring a whole screen takes longer than a frame.
            c.clipRoundRect(-EDGE, 0, EDGE, ui.height, 0);
            c.shadow(0, 0, EDGE * 2, ui.height, 0, EDGE / 2, 0x30000000);
            c.endLayer();
            c.restore();
            paintPage(c, over, width * p);
        } else {
            paintPage(c, under, 0);
            c.save();
            c.alpha(1 - p);
            c.translate(0, 56 * p);
            paintPage(c, over, 0);
            c.restore();
        }
    }

    void clear() {
        for (Page p : stack) if (p.ui != null) p.unmount();
        stack.clear();
    }
}
