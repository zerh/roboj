package tareas;

import static roboj.signal.Signal.listSignal;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import roboj.signal.ListSignal;
import roboj.ui.Column;
import roboj.ui.Component;
import roboj.ui.ListView;
import roboj.ui.Screen;
import roboj.ui.Text;

/** Prueba de rendimiento: 1,000 filas de altura variable. */
public class ThousandScreen extends Screen {
    record Item(int number, String text) {}

    private final ListSignal<Item> items = listSignal();

    public ThousandScreen() {
        title("1,000 filas");
        items.set(IntStream.rangeClosed(1, 1000).mapToObj(i -> new Item(i, "Detalle " + "de la fila ".repeat(i % 7 + 1))).collect(Collectors.toList()));
        add(new ListView<>(items, Item::number, this::row).addClass("list"));
    }

    private Component row(Item item) {
        return new Column(
            new Text("Fila " + item.number()).addClass("title"),
            new Text(item.text()).addClass("muted")
        ).addClass("card-column").onTap(() -> toast("Tocaste la fila " + item.number()));
    }
}
