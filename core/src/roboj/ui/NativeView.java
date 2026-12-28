package roboj.ui;

import roboj.plugin.NativeBox;

/**
 * A component that shows a view of the phone, such as a map, a web page or the camera. It has its
 * place, its size and its styles like any other; the phone draws what is inside.
 *
 * <pre>
 * public final class Signature extends NativeView&lt;Signature&gt; {
 *     private Pad.Sheet sheet;
 *
 *     &#64;Override protected NativeBox open() {
 *         sheet = Plugins.get(Pad.class).open();
 *         return sheet.box();
 *     }
 * }
 * </pre>
 *
 * The phone draws it over everything else, so it hides by itself while there is a dialog or the
 * screen is changing. {@code S} is the class itself, so that its methods can be chained.
 */
public abstract class NativeView<S extends NativeView<S>> extends Fluent<S> {
    private NativeBox box;

    /** Makes the view of the phone. It is called each time that the component gets on screen. */
    protected abstract NativeBox open();

    /** The view has been closed, because the component is no longer on screen. */
    protected void closed() {}

    /** Its shape when nobody says its height: the width divided by the height. */
    protected float shape() {
        return 4 / 3f;
    }

    /** Draws it again, where RoboJ does it: in the simulator. */
    protected final void refresh() {
        if (box != null && !box.embedded()) repaint();
    }

    @Override
    void mount(UI owner) {
        box = open();
        if (box == null) throw new IllegalStateException(typeName() + ".open() did not give a view");
        owner.natives.add(this);
        super.mount(owner);
    }

    @Override
    void unmount() {
        ui.natives.remove(this);
        NativeBox old = box;
        box = null;
        super.unmount();
        old.close();
        closed();
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 320 : availW;
        contentH = contentW / shape();
    }

    /** In each frame: the view of the phone goes where this is, or hides. */
    void follow(boolean free) {
        float[] p = windowPosition();
        float left = Math.max(0, p[0]), top = Math.max(0, p[1]), right = Math.min(ui.width, p[0] + w), bottom = Math.min(ui.height, p[1] + h);
        boolean seen = free && present();
        for (Component c = parent; c != null; c = c.parent) {
            seen &= c.present();
            if (!(c instanceof Scroller)) continue;
            float[] s = c.windowPosition();
            left = Math.max(left, s[0]);
            top = Math.max(top, s[1]);
            right = Math.min(right, s[0] + c.w);
            bottom = Math.min(bottom, s[1] + c.h);
        }
        if (seen && right > left && bottom > top) box.place(p[0], p[1], w, h, left, top, right, bottom);
        else box.hide();
    }

    @Override
    void paintContent(Canvas c) {
        if (box != null && !box.embedded()) box.paint(c, w, h);
    }

    @Override
    boolean tappable() {
        return box != null && !box.embedded() || super.tappable();
    }

    @Override
    void tapped(float px, float py) {
        if (box != null && !box.embedded()) box.tapped();
        super.tapped(px, py);
    }

    @Override
    String role() {
        return tappable() ? "button" : "image";
    }
}
