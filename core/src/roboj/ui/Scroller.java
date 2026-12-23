package roboj.ui;

import roboj.anim.Physics;

/** Base de lo que se desplaza en vertical. */
abstract class Scroller extends Component {
    float offset;
    float contentHeight;
    private Physics.Simulation simulation;
    private double simulationStart;
    private double barUntil;
    private float shifted;

    final float maxOffset() {
        return Math.max(0, contentHeight - innerH());
    }

    @Override
    float childOffsetY() {
        return -offset;
    }

    /** Se llama cuando cambió la posición. */
    void scrolled() {}

    final boolean moving() {
        return simulation != null;
    }

    final void stop() {
        simulation = null;
    }

    /** Corre la posición cuando cambió el tamaño de lo que quedó arriba, sin cortar la inercia. */
    final void shift(float by) {
        offset += by;
        shifted += by;
    }

    private void moveTo(float next) {
        if (next == offset) return;
        offset = next;
        barUntil = ui.now() + 900;
        scrolled();
        repaint();
    }

    /** Arrastre con el dedo: {@code dy} positivo mueve el contenido hacia abajo. */
    final void drag(float dy) {
        float next = offset - dy, max = maxOffset();
        if (!ui.platform.cupertino()) {
            moveTo(Math.max(0, Math.min(max, next)));
            return;
        }
        float over = offset < 0 ? -offset : offset > max ? offset - max : 0;
        if (over > 0) {
            boolean easing = offset < 0 ? dy < 0 : dy > 0;
            next = offset - (float) Physics.rubberBand(over, dy, Math.max(1, innerH()), easing);
        }
        moveTo(next);
    }

    /** Suelta el dedo con velocidad {@code vy}, en puntos por segundo. */
    final void fling(float vy) {
        double v = -Math.max(-Physics.MAX_FLING, Math.min(Physics.MAX_FLING, vy));
        float max = maxOffset();
        boolean outside = offset < 0 || offset > max;
        if (Math.abs(v) < Physics.MIN_FLING) {
            if (!outside) return;
            v = 0;
        }
        simulation = ui.platform.cupertino() ? new Physics.Bouncing(offset, v, 0, max) : new Physics.Clamping(offset, v, 0, max);
        simulationStart = ui.now();
        shifted = 0;
        ui.activeScrollers.add(this);
        repaint();
    }

    @Override
    void unmount() {
        stop(); // Al volver, arrange() la deja en una posición válida.
        super.unmount();
    }

    /** Rueda del ratón: movimiento directo, sin rebote. */
    final void wheel(float dy) {
        stop();
        moveTo(Math.max(0, Math.min(maxOffset(), offset + dy)));
    }

    /** Avanza la inercia. Devuelve falso cuando terminó. */
    final boolean tick(double now) {
        if (simulation == null || ui == null) return false;
        double t = (now - simulationStart) / 1000;
        moveTo((float) simulation.x(t) + shifted);
        if (simulation.done(t)) {
            simulation = null;
            return false;
        }
        return true;
    }

    @Override
    void arrange() {
        float max = maxOffset();
        if (!moving() && !ui.dragging(this)) offset = Math.max(0, Math.min(max, offset));
    }

    @Override
    void paintChildren(Canvas c) {
        c.save();
        c.clipRoundRect(0, 0, w, h, visual(Prop.BORDER_RADIUS, 0f));
        c.translate(0, -offset);
        super.paintChildren(c);
        c.restore();
        paintBar(c);
    }

    private void paintBar(Canvas c) {
        double left = barUntil - ui.now();
        if (left <= 0 || contentHeight <= h) return;
        float size = Math.max(36, h * h / contentHeight), max = maxOffset();
        float at = max == 0 ? 0 : Math.max(0, Math.min(1, offset / max)) * (h - size - 6) + 3;
        int alpha = (int) (110 * Math.min(1, left / 250));
        c.fillRoundRect(w - 6, at, 3, size, 1.5f, alpha << 24 | 0x808080);
        repaint();
    }

    @Override
    Component hit(float px, float py) {
        if (px < x || py < y || px >= x + w || py >= y + h) return null;
        return super.hit(px, py);
    }
}
