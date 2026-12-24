public class Summary extends Screen {
    private final Signal<Integer> goal = signal(68);

    public Summary() {
        title("{Today|Hoy}");
        add(new Column(
            new Column(
                new Text("{Sales|Ventas}").addClass("over"),
                new Text("$1,284").addClass("total"),
                new Text("{+12% since yesterday|+12% desde ayer}").addClass("over"),
                new ProgressBar(() -> goal.get() / 100.0).addClass("bar"),
                new Text(() -> goal.get() + "{% of the goal|% de la meta}").addClass("over")
            ).addClass("main"),
            new Row(stat(Icon.CART, "36", "{Orders|Pedidos}", "blue"), stat(Icon.USERS, "9", "{New customers|Clientes nuevos}", "green")).addClass("pair"),
            new Row(stat(Icon.TRUCK, "14", "{On the way|En camino}", "orange"), stat(Icon.STAR, "4.8", "{Rating|Valoración}", "pink")).addClass("pair")
        ).addClass("page"));
    }

    private Component stat(Icon icon, String value, String what, String color) {
        return new Column(
            new Column(new IconView(icon).addClass("icon", color)).addClass("tile", color + "-tile"),
            new Text(value).addClass("value"),
            new Text(what).addClass("what")
        ).addClass("stat").grow();
    }
}
