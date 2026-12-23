package tareas;

import static roboj.signal.Signal.signal;

import roboj.signal.Signal;
import roboj.ui.Button;
import roboj.ui.Canvas;
import roboj.ui.Checkbox;
import roboj.ui.Column;
import roboj.ui.Component;
import roboj.ui.Divider;
import roboj.ui.Drawing;
import roboj.ui.Dynamic;
import roboj.ui.Row;
import roboj.ui.Screen;
import roboj.ui.ScrollView;
import roboj.ui.Spinner;
import roboj.ui.Switch;
import roboj.ui.Tasks;
import roboj.ui.Text;
import roboj.ui.TextField;

public class GalleryScreen extends Screen {
    sealed interface Load {}
    record Idle() implements Load {}
    record Loading() implements Load {}
    record Ready(String message) implements Load {}
    record Failed(String reason) implements Load {}

    private final Signal<Integer> count = signal(3);
    private final Signal<Boolean> details = signal(false);
    private final Signal<Boolean> terms = signal(true);
    private final Signal<String> password = signal("");
    private final Signal<Load> load = signal(new Idle());

    public GalleryScreen() {
        title("Componentes");
        add(new ScrollView(new Column(
            section("Estado", new Row(
                new Button("−", () -> count.update(n -> n - 1)).addClass("round").enabled(() -> count.get() > 0),
                new Text(() -> "" + count.get()).addClass("number"),
                new Button("+", () -> count.update(n -> n + 1)).addClass("round").enabled(() -> count.get() < 10)
            )),
            section("Dibujo propio", new Drawing(() -> {
                int n = count.get();
                return (c, w, h) -> gauge(c, w, h, n / 10f);
            }).style("height: 90").label("Medidor")),
            section("Formulario",
                new Switch("Mostrar detalles").bind(details),
                new Text("Este texto aparece y desaparece con una animación, y empuja lo que está debajo.")
                    .addClass("note").visible(details::get, Motion.SLIDE),
                new Divider(),
                new Checkbox("Acepto los términos").bind(terms),
                new TextField("Contraseña").password().bind(password),
                new Button("Continuar", () -> toast("Listo")).enabled(() -> terms.get() && password.get().length() >= 4)
            ),
            section("Carga con switch de Java 25", new Dynamic(() -> switch (load.get()) {
                case Idle() -> new Button("Cargar", this::fetch).addClass("secondary");
                case Loading() -> new Spinner();
                case Ready(var message) -> new Text(message);
                case Failed(var reason) -> new Text(reason).style("color: var(--danger)");
            }))
        ).addClass("page")));
    }

    private void fetch() {
        load.set(new Loading());
        Tasks.run(() -> {
            Thread.sleep(1200);
            return "Datos recibidos";
        }, message -> load.set(new Ready(message)), error -> load.set(new Failed(error.getMessage())));
    }

    private static Component section(String name, Component... items) {
        return new Column(new Text(name).addClass("title")).add(items).addClass("card-column");
    }

    private static void gauge(Canvas c, float w, float h, float value) {
        float cx = w / 2, cy = h - 8, r = h - 20;
        c.arc(cx, cy, r, 180, 180, 12, 0x30808080);
        if (value > 0) c.arc(cx, cy, r, 180, 180 * value, 12, 0xFF22C55E);
    }
}
