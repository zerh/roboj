package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import roboj.signal.Signal;

/**
 * Ventana sobre la pantalla actual. Para lo común están los métodos estáticos:
 *
 * <pre>Dialog.confirm("¿Eliminar producto?", () -> products.remove(p));</pre>
 *
 * Para algo a medida: {@code new Dialog("Título", componentes...).open()}.
 */
public class Dialog extends Column {
    private Runnable onClose;

    public Dialog(String title, Component... items) {
        if (title != null && !title.isEmpty()) add(new Text(title).addClass("dialog-title"));
        add(items);
    }

    @Override
    String typeName() {
        return "Dialog";
    }

    /** Se ejecuta al cerrarse, sea como sea. */
    public Dialog onClose(Runnable action) {
        onClose = action;
        return this;
    }

    public void open() {
        UI.current().open(new Overlay(Overlay.Kind.DIALOG, this, onClose));
    }

    public void close() {
        if (ui != null) ui.close(this);
    }

    private Component buttons(String accept, Runnable action, boolean cancel) {
        Row row = new Row();
        if (cancel) row.add(new Button(Words.say("Cancelar", "Cancel"), this::close).addClass("secondary").grow());
        row.add(new Button(accept, () -> {
            close();
            action.run();
        }).grow());
        return row.addClass("dialog-buttons");
    }

    public static void alert(String message) {
        alert(null, message);
    }

    public static void alert(String title, String message) {
        Dialog d = new Dialog(title, new Text(message));
        d.add(d.buttons(Words.say("Aceptar", "OK"), () -> {}, false));
        d.open();
    }

    public static void confirm(String question, Runnable yes) {
        confirm(question, null, Words.say("Aceptar", "OK"), yes);
    }

    public static void confirm(String title, String message, String accept, Runnable yes) {
        Dialog d = new Dialog(title);
        if (message != null) d.add(new Text(message));
        d.add(d.buttons(accept, yes, true));
        d.open();
    }

    /** Pide un texto. */
    public static void prompt(String title, String initial, Consumer<String> done) {
        Signal<String> value = Signal.signal(initial == null ? "" : initial);
        Dialog d = new Dialog(title);
        d.add(new TextField("").bind(value).onSubmit(() -> {
            d.close();
            done.accept(value.get());
        }));
        d.add(d.buttons(Words.say("Aceptar", "OK"), () -> done.accept(value.get()), true));
        d.open();
    }

    /** Muestra las opciones en una hoja inferior. */
    public static <T> void choose(String title, List<T> options, Consumer<T> done) {
        choose(title, options, String::valueOf, null, done);
    }

    static <T> void choose(String title, List<T> options, Function<T, String> show, T selected, Consumer<T> done) {
        Column rows = new Column();
        Sheet sheet = new Sheet(title, options.size() > 7 ? new ScrollView(rows).style("height: 380; flex-grow: 0") : rows);
        rows.style("gap: 0");
        for (T option : new ArrayList<>(options)) {
            boolean on = option.equals(selected);
            Row row = new Row(new Text(show.apply(option)).grow());
            if (on) row.add(new IconView(Icon.CHECK).style("color: var(--primary); width: 20; height: 20"));
            rows.add(row.addClass("option").onTap(() -> {
                sheet.close();
                done.accept(option);
            }));
        }
        UI.current().open(new Overlay(Overlay.Kind.SHEET, sheet, null));
    }

    private static final class Sheet extends Dialog {
        Sheet(String title, Component... items) {
            super(title, items);
        }

        @Override
        String typeName() {
            return "Sheet";
        }
    }
}
