package tareas;

import static roboj.signal.Signal.signal;

import roboj.signal.Signal;
import roboj.ui.Button;
import roboj.ui.Column;
import roboj.ui.Screen;
import roboj.ui.Text;
import roboj.ui.TextField;

public class DetailScreen extends Screen {
    private final Signal<String> name = signal("");

    public DetailScreen(int id) {
        Task task = Store.tasks.stream().filter(t -> t.id() == id).findFirst().orElseThrow();
        name.set(task.title());
        title("Detalle");
        add(new Column(
            new Text("Nombre").addClass("muted"),
            new TextField("Nombre").bind(name).onSubmit(() -> save(task)),
            new Text(task.done() ? "Esta tarea está hecha." : "Esta tarea está pendiente."),
            new Button("Guardar", () -> save(task)).enabled(() -> !name.get().isBlank()),
            new Button("Eliminar", () -> {
                Store.tasks.remove(task);
                toast("Tarea eliminada");
                back();
            }).addClass("danger")
        ).addClass("page"));
    }

    private void save(Task task) {
        Store.tasks.replace(task, task.renamed(name.get().strip()));
        back();
    }
}
