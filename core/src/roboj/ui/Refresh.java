package roboj.ui;

import java.util.function.Consumer;
import roboj.anim.Curve;
import roboj.device.Vibration;
import roboj.platform.Services;

/**
 * Pulling a list down to load it again. As people expect on each phone, on iOS the list comes down
 * and the circle is behind it, and on Android the circle comes down over the list.
 */
final class Refresh {
    /** How far to pull, and how much room the circle has while it loads. */
    private static final float ENOUGH = 72, ROOM = 56;
    private static final double TOO_LONG = 30_000;

    private final Scroller<?> list;
    private final Consumer<Runnable> load;
    private final Object owner = new Object();
    private float pulled;
    private boolean loading, ready;
    private double since;
    /** Different in each load, so that a late answer does not end another one. */
    private int turn;
    private Animation back;

    Refresh(Scroller<?> list, Consumer<Runnable> load) {
        this.list = list;
        this.load = load;
    }

    float room() {
        return loading && list.ui != null && list.ui.platform.cupertino() ? ROOM : 0;
    }

    boolean loading() {
        return loading;
    }

    // ---- finger ----

    /** On Android the list does not move past its top: what is left over moves the circle. */
    float pull(float by) {
        if (loading || list.ui.platform.cupertino()) return by;
        if (back != null) back.cancel();
        if (by > 0 && list.offset <= 0 || pulled > 0) {
            float next = Math.max(0, pulled + by * 0.5f), rest = pulled + by * 0.5f < 0 ? (pulled + by * 0.5f) * 2 : 0;
            pulled(Math.min(next, ENOUGH * 1.4f));
            list.repaint();
            return rest;
        }
        return by;
    }

    void pulled(float now) {
        if (loading) return;
        pulled = Math.max(0, now);
        boolean enough = pulled >= ENOUGH;
        if (enough && !ready) Vibration.tap();
        ready = enough;
    }

    void release() {
        if (loading) return;
        if (ready) start();
        else settle(0);
        ready = false;
    }

    // ---- loading ----

    void start() {
        if (loading || list.ui == null) return;
        loading = true;
        since = list.ui.now();
        settle(ROOM);
        int mine = ++turn;
        load.accept(() -> Services.onUi(() -> {
            if (turn == mine) finish();
        }));
        list.repaint();
    }

    private void finish() {
        if (!loading) return;
        loading = false;
        turn++;
        if (list.ui == null) return;
        settle(0);
        if (!list.ui.dragging(list)) list.fling(0);
        list.repaint();
    }

    void forget() {
        loading = ready = false;
        pulled = 0;
        turn++;
    }

    private void settle(float to) {
        if (back != null) back.cancel();
        float from = pulled;
        back = list.ui.animate(200, 0, Curve.EASE_OUT, v -> pulled = Transform.lerp(from, to, v), null);
    }

    // ---- drawing ----

    void paint(Canvas c) {
        if (!loading && pulled < 1) return;
        boolean ios = list.ui.platform.cupertino();
        if (loading) {
            list.repaint();
            if (list.ui.now() - since > TOO_LONG) {
                System.err.println("RoboJ: onRefresh has been loading for 30 seconds. Did you forget to run done, for example after an error?");
                finish();
            }
        }
        float shown = Math.min(1, pulled / ENOUGH), y = ios ? Math.max(pulled, -list.offset) / 2 : pulled - 22;
        int color = list.ui.theme.color("--primary");
        c.save();
        c.translate(list.w / 2, y);
        c.alpha(loading ? 1 : shown);
        c.beginLayer(owner);
        if (!ios) {
            c.shadow(-20, -18, 40, 40, 20, 8, 0x38000000);
            c.fillCircle(0, 0, 20, list.ui.theme.color("--surface"));
        }
        if (loading) c.arc(0, 0, 10, (float) (list.ui.now() * 0.4 % 360), 270, 2.6f, color);
        else c.arc(0, 0, 10, -90 + shown * 120, Math.max(1, 300 * shown), 2.6f, color);
        c.endLayer();
        c.restore();
    }
}
