package tienda;

import roboj.device.Links;
import roboj.device.Storage;
import roboj.device.Vibration;
import roboj.signal.Signal;
import roboj.ui.*;

public class SettingsScreen extends Screen {
    private final Signal<String> owner = Storage.signal("dueño", "");
    private final Signal<Boolean> alerts = Storage.signal("avisos", true);

    public SettingsScreen() {
        title("Ajustes");
        add(new Column(
            new TextField("Tu nombre").bind(owner),
            new Column(
                new Switch("Avisar cuando falte algo").bind(alerts),
                new Divider(),
                new Text(() -> alerts.get() ? "Te avisaremos" + (owner.get().isBlank() ? "" : ", " + owner.get()) + "." : "No recibirás avisos.").addClass("muted")
            ).addClass("card-column"),
            new Button("Probar vibración", Vibration::tap).addClass("secondary"),
            new Button(Icon.GLOBE, "Página de RoboJ", () -> Links.open("https://zerh.github.io/roboj/")).addClass("secondary"),
            new Button("Restaurar datos", () -> Dialog.confirm("¿Borrar los productos?", "Esta acción no se puede deshacer.", "Borrar", () -> Store.products.clear())).addClass("danger")
        ).addClass("page"));
    }
}
