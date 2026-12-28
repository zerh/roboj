package app;

import @SLUG@.@TYPE@;
import roboj.ui.Column;
import roboj.ui.Screen;
import roboj.ui.Text;

public class HomeScreen extends Screen {
    public HomeScreen() {
        title("@NAME@");
        add(new Column(new Text("This phone is: " + @TYPE@.now().model())).style("padding: 16"));
    }
}
