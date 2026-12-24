package shop;

import static roboj.signal.Signal.signal;

import java.time.Duration;
import java.time.LocalDate;
import roboj.device.Notifications;
import roboj.device.Share;
import roboj.signal.Signal;
import roboj.ui.*;

public class OrdersScreen extends Screen {
    private final Signal<LocalDate> date = signal(LocalDate.now().plusDays(1));

    public OrdersScreen() {
        title("Orders");
        add(new Column(
            new Column(
                new Text("Delivery").addClass("name"),
                new DatePicker("Date").bind(date),
                new ProgressBar(() -> Math.min(1.0, Store.products.get().stream().filter(p -> p.stock() > 4).count() / (double) Math.max(1, Store.products.get().size()))),
                new Text(() -> Store.lowStock() + " products to restock").addClass("muted")
            ).addClass("card-column"),
            new Button(Icon.BELL, "Remind me in 5 seconds", () ->
                Notifications.after(Duration.ofSeconds(5), "My shop", "" + Store.lowStock() + " products to restock")),
            new Button(Icon.SHARE, "Share list", () -> Share.text(list())).addClass("secondary")
        ).addClass("page"));
    }

    private static String list() {
        StringBuilder b = new StringBuilder("To restock:");
        for (Product p : Store.products.get()) if (p.stock() < 5) b.append("\n- ").append(p.name());
        return b.toString();
    }
}
