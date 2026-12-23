package app;

import static roboj.signal.Signal.signal;

import roboj.signal.Signal;
import roboj.ui.Button;
import roboj.ui.Column;
import roboj.ui.Screen;
import roboj.ui.Text;

public class HomeScreen extends Screen {
    private final Signal<Integer> count = signal(0);

    public HomeScreen() {
        title("@NAME@");
        add(new Column(
            new Text(() -> "" + count.get()).addClass("number"),
            new Text(this::message).addClass("muted"),
            new Button("Sumar", () -> count.update(n -> n + 1)),
            new Button("Reiniciar", () -> count.set(0)).addClass("secondary").enabled(() -> count.get() > 0)
        ).addClass("page"));
    }

    private String message() {
        return switch (count.get()) {
            case 0 -> "Toca el botón para empezar";
            case Integer n when n < 10 -> "Vas bien";
            default -> "¡Imparable!";
        };
    }
}
