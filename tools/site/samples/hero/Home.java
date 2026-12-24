public class Home extends Screen {
    private final Signal<Integer> cups = signal(2);

    public Home() {
        title("{Coffee|Café}");
        add(
            new Image("coffee.png", "{A cup of coffee|Una taza de café}"),
            new Text(() -> cups.get() + " {cups today|tazas hoy}").addClass("total"),
            new Button(Icon.PLUS, "{Add one|Sumar una}", () -> cups.update(n -> n + 1))
        );
    }
}
