package tareas;

import roboj.ui.App;
import roboj.ui.Screen;

public class TareasApp extends App {
    @Override
    public Screen start() {
        return new HomeScreen();
    }
}
