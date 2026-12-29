package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import roboj.anim.Curve;
import roboj.signal.Reactive;

/** Dialogs, sheets and side menus open over the page. */
final class Overlays {
    /** In points per second, and how much of a sheet has to be left for it to come back. */
    private static final float THROWN = 600, KEPT = 0.6f;

    private final UI ui;
    private final List<Overlay> open = new ArrayList<>();

    Overlays(UI ui) {
        this.ui = ui;
    }

    void open(Overlay o) {
        ui.focus(null);
        open.add(o);
        Reactive.untracked(() -> {
            o.panel.mount(ui);
            return null;
        });
        slide(o, 1, null);
    }

    void close(Component panel) {
        for (Overlay o : open) {
            if (o.panel != panel || o.closing) continue;
            o.closing = true;
            ui.focus(null);
            slide(o, 0, () -> {
                open.remove(o);
                o.panel.unmount();
                ui.invalidateLayout();
            });
            if (o.onClose != null) o.onClose.run();
            return;
        }
    }

    /** The one that receives touches, or null. */
    Overlay top() {
        for (int i = open.size() - 1; i >= 0; i--) if (!open.get(i).closing) return open.get(i);
        return null;
    }

    /** The finger takes it from where it is. */
    void hold(Overlay o) {
        if (o.anim != null) o.anim.cancel();
        o.anim = null;
    }

    /** A positive {@code by} moves a sheet down. It never goes higher than its place. */
    void drag(Overlay o, float by) {
        o.progress = Math.max(0, Math.min(1, o.progress - by / (o.panel.h + ui.insetBottom)));
        ui.requestFrame();
    }

    /** It goes on down if it was thrown, or if little of it was left. */
    void letGo(Overlay o, float velocity) {
        if (velocity > THROWN || velocity > -THROWN && o.progress < KEPT) close(o.panel);
        else slide(o, 1, null);
    }

    private void slide(Overlay o, float to, Runnable end) {
        if (o.anim != null) o.anim.cancel();
        float from = o.progress;
        double millis = o.kind == Overlay.Kind.DIALOG ? 180 : 300;
        o.anim = ui.animate(to == 1 ? millis : millis * 0.75, 0, Curve.EMPHASIZED, v -> o.progress = Transform.lerp(from, to, v), end);
        ui.invalidateLayout();
    }

    void layout(boolean force) {
        for (Overlay o : new ArrayList<>(open)) layout(o, force);
    }

    void settle() {
        for (Overlay o : open) o.panel.settle();
    }

    private void layout(Overlay o, boolean force) {
        Component p = o.panel;
        p.applyStyle(force);
        float side = ui.insetLeft, width = ui.width - side - ui.insetRight, free = ui.height - ui.insetTop - ui.insetBottom;
        switch (o.kind) {
            case DIALOG -> {
                p.layout(Math.min(width - 40, 380), true, free - 24, false);
                p.x = side + (width - p.w) / 2;
                p.y = ui.insetTop + (free - p.h) / 2;
            }
            case SHEET -> {
                p.layout(Math.min(width, 560), true, free * 0.9f, false);
                p.x = side + (width - p.w) / 2;
                p.y = ui.height - ui.insetBottom - p.h;
            }
            case DRAWER -> {
                p.layout(Math.min(width * 0.82f, 300), true, free, true);
                p.x = side;
                p.y = ui.insetTop;
            }
        }
    }

    void paint(Canvas c) {
        for (Overlay o : new ArrayList<>(open)) paint(c, o);
    }

    private void paint(Canvas c, Overlay o) {
        Component p = o.panel;
        float width = ui.width;
        c.save();
        c.alpha(o.progress);
        c.beginLayer(o);
        c.fillRect(0, 0, width, ui.height, 0x6E000000);
        c.endLayer();
        c.restore();
        c.save();
        switch (o.kind) {
            case DIALOG -> {
                c.alpha(o.progress);
                float s = 0.94f + 0.06f * o.progress;
                float middle = p.x + p.w / 2;
                c.translate(middle, p.y + p.h / 2);
                c.scale(s);
                c.translate(-middle, -p.y - p.h / 2);
                c.beginLayer(p);
            }
            case SHEET -> {
                c.translate(0, (p.h + ui.insetBottom) * (1 - o.progress));
                c.beginLayer(p);
                // The rounded background goes down to the window edge.
                c.fillRoundRect(p.x, p.y, p.w, p.h + ui.insetBottom + 40, 20, p.visual(Prop.BACKGROUND_COLOR, 0));
            }
            case DRAWER -> {
                c.translate(-(p.x + p.w) * (1 - o.progress), 0);
                c.beginLayer(p);
            }
        }
        p.paint(c);
        c.endLayer();
        c.restore();
    }

    void clear() {
        List<Overlay> all = new ArrayList<>(open);
        open.clear();
        for (Overlay o : all) {
            // One that was closing would end after there is nothing to close.
            hold(o);
            if (o.panel.ui != null) o.panel.unmount();
        }
    }
}
