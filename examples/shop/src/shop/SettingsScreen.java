package shop;

import roboj.device.Links;
import roboj.device.Storage;
import roboj.device.Vibration;
import roboj.signal.Signal;
import roboj.ui.*;

public class SettingsScreen extends Screen {
    private final Signal<String> owner = Storage.signal("owner", "");
    private final Signal<Boolean> alerts = Storage.signal("alerts", true);

    public SettingsScreen() {
        title("Settings");
        add(new Column(
            new TextField("Your name").bind(owner),
            new Column(
                new Switch("Tell me when stock is low").bind(alerts),
                new Divider(),
                new Text(() -> alerts.get() ? "We will let you know" + (owner.get().isBlank() ? "" : ", " + owner.get()) + "." : "You will not get alerts.").addClass("muted")
            ).addClass("card-column"),
            new Button("Try vibration", Vibration::tap).addClass("secondary"),
            new Button(Icon.GLOBE, "RoboJ website", () -> Links.open("https://zerh.github.io/roboj/")).addClass("secondary"),
            new Button("Clear data", () -> Dialog.confirm("Delete all products?", "This cannot be undone.", "Delete", () -> Store.products.clear())).addClass("danger")
        ).addClass("page"));
    }
}
