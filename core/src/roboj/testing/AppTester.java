package roboj.testing;

import java.util.ArrayList;
import java.util.List;
import roboj.ui.App;
import roboj.ui.UI;

/**
 * Usa una app como lo haría una persona, sin pantalla ni teléfono.
 *
 * <pre>
 * var app = new AppTester(new Tienda());
 * app.tap("Agregar producto");
 * assert app.shows("Nuevo producto");
 * </pre>
 */
public final class AppTester {
    /** El teléfono de mentira: decide aquí qué foto devuelve la cámara o qué permiso se niega. */
    public final FakePlatform phone;
    private final UI ui;
    private double now;

    public AppTester(App app) {
        this(app, new FakePlatform());
    }

    public AppTester(App app, FakePlatform phone) {
        this.phone = phone;
        ui = new UI(phone, "", false);
        ui.resize(390, 844, 0, 0);
        ui.start(app);
        settle(600);
    }

    /** Deja pasar el tiempo, para que terminen las animaciones. */
    public void settle(double millis) {
        phone.finishBackgroundWork();
        for (double end = now + millis; now < end; now += 16) ui.advance(now);
    }

    /** Todo lo que se ve, de arriba abajo. */
    public List<String> texts() {
        List<String> out = new ArrayList<>();
        for (UI.Accessible e : ui.accessibleElements()) out.add(e.text);
        return out;
    }

    /** Si algún elemento visible contiene el texto. */
    public boolean shows(String text) {
        return texts().stream().anyMatch(t -> t.contains(text));
    }

    /** Toca el primer elemento cuyo texto sea ese o, si no hay, que lo contenga. */
    public void tap(String text) {
        List<UI.Accessible> all = ui.accessibleElements();
        UI.Accessible target = null;
        for (UI.Accessible e : all) if (target == null && e.text.equals(text)) target = e;
        for (UI.Accessible e : all) if (target == null && e.text.contains(text)) target = e;
        if (target == null) throw new AssertionError("No veo \"" + text + "\". En pantalla: " + texts());
        float x = target.x + target.w / 2, y = target.y + target.h / 2;
        ui.pointer(UI.Pointer.DOWN, x, y, now, false);
        settle(120);
        ui.pointer(UI.Pointer.UP, x, y, now, false);
        settle(600);
    }

    /** Escribe en el campo activo. Toca primero el campo. */
    public void type(String text) {
        if (!ui.editing()) throw new AssertionError("Ningún campo está activo; tócalo antes de escribir");
        ui.type(text);
        settle(50);
    }

    /** El botón de volver del teléfono. */
    public void back() {
        ui.back();
        settle(600);
    }
}
