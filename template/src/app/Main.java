package app;

import roboj.ui.App;
import roboj.ui.Screen;

public class Main extends App {
    @Override
    public Screen start() {
        return new HomeScreen();
    }
}
