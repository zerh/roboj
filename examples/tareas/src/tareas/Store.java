package tareas;

import roboj.signal.ListSignal;
import roboj.signal.Signal;

/** Estado compartido entre pantallas. */
final class Store {
    private Store() {}

    static final ListSignal<Task> tasks = Signal.listSignal();
    private static int nextId = 1;

    static {
        add("Probar RoboJ en el escritorio");
        add("Cambiar este texto y guardar");
        add("Activar el modo oscuro");
    }

    static void add(String title) {
        tasks.add(new Task(nextId++, title.strip(), false));
    }

    static long pending() {
        return tasks.stream().filter(t -> !t.done()).count();
    }
}
