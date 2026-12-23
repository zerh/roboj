package tareas;

import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.signal;

import java.util.List;
import java.util.stream.Collectors;
import roboj.signal.Computed;
import roboj.signal.Signal;
import roboj.ui.Button;
import roboj.ui.Checkbox;
import roboj.ui.Column;
import roboj.ui.Component;
import roboj.ui.ListView;
import roboj.ui.Row;
import roboj.ui.Screen;
import roboj.ui.Text;
import roboj.ui.TextField;

public class HomeScreen extends Screen {
    /** Los filtros son un tipo sellado: si agregas uno, el switch de abajo no compila hasta que lo manejes. */
    sealed interface Filter {}
    record All() implements Filter {}
    record ByState(boolean done) implements Filter {}

    private final Signal<String> input = signal("");
    private final Signal<Filter> filter = signal(new All());
    private final Computed<List<Task>> visible = computed(this::filtered);

    public HomeScreen() {
        title("Tareas");
        add(
            new Column(
                new Text(this::summary).addClass("muted"),
                new Row(
                    new TextField("Nueva tarea").bind(input).onSubmit(this::addTask).grow(),
                    new Button("Agregar", this::addTask).enabled(() -> !input.get().isBlank())
                ),
                new Row(
                    chip("Todas", new All()),
                    chip("Pendientes", new ByState(false)),
                    chip("Hechas", new ByState(true))
                )
            ).addClass("top"),

            new Column(
                new Text("Nada por aquí").addClass("title"),
                new Text("Escribe una tarea y pulsa Agregar.").addClass("muted")
            ).addClass("empty").visible(() -> visible.get().isEmpty(), Motion.FADE),

            new ListView<>(visible, Task::id, this::taskRow).addClass("list"),

            new Row(
                new Button("Componentes", () -> navigate(new GalleryScreen())).addClass("secondary").grow(),
                new Button("1,000 filas", () -> navigate(new ThousandScreen())).addClass("secondary").grow()
            ).addClass("bottom")
        );
    }

    private Component taskRow(Task task) {
        return new Row(
            new Checkbox("", task.done(), _ -> Store.tasks.replace(task, task.toggled())).label(task.title()),
            new Text(task.title()).addClass(task.done() ? "done" : "pending").grow()
        ).addClass("card").onTap(() -> navigate(new DetailScreen(task.id())));
    }

    private Component chip(String text, Filter value) {
        return new Button(text, () -> filter.set(value)).addClass("chip").addClass("selected", () -> filter.get().equals(value));
    }

    private void addTask() {
        if (input.get().isBlank()) return;
        Store.add(input.get());
        input.set("");
    }

    private List<Task> filtered() {
        return Store.tasks.stream().filter(task -> switch (filter.get()) {
            case All() -> true;
            case ByState(var done) -> task.done() == done;
        }).collect(Collectors.toList());
    }

    private String summary() {
        long n = Store.pending();
        return n == 0 ? "Todo al día" : n == 1 ? "1 pendiente" : n + " pendientes";
    }
}
