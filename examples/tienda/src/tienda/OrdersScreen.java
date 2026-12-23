package tienda;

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
        title("Pedidos");
        add(new Column(
            new Column(
                new Text("Entrega").addClass("name"),
                new DatePicker("Fecha").bind(date),
                new ProgressBar(() -> Math.min(1.0, Store.products.stream().filter(p -> p.stock() > 4).count() / (double) Math.max(1, Store.products.size()))),
                new Text(() -> Store.lowStock() + " productos por reponer").addClass("muted")
            ).addClass("card-column"),
            new Button(Icon.BELL, "Recordarme en 5 segundos", () ->
                Notifications.after(Duration.ofSeconds(5), "Mi tienda", "Hay " + Store.lowStock() + " productos por reponer")),
            new Button(Icon.SHARE, "Compartir lista", () -> Share.text(list())).addClass("secondary")
        ).addClass("page"));
    }

    private static String list() {
        StringBuilder b = new StringBuilder("Por reponer:");
        for (Product p : Store.products.peek()) if (p.stock() < 5) b.append("\n- ").append(p.name());
        return b.toString();
    }
}
