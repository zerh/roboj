public class Delivery extends Screen {
    private final Position store = new Position(18.46107, -69.90123);
    private final Position home = new Position(18.47948, -69.89582);
    private final Signal<Position> truck = signal(new Position(18.47054, -69.89705));

    public Delivery() {
        title("{Your order|Tu pedido}");
        List<Position> route = List.of(store,
            new Position(18.46215, -69.89533),
            new Position(18.47893, -69.89877), home);
        add(new MapView(store, 15)
            .add(new Tiles("map/{z}/{x}/{y}.png",
                "© {Sample map|Mapa de ejemplo}").zooms(15, 15))
            .add(Shape.circle(home, 120).stroke("var(--primary)", 1))
            .add(Shape.line(route).stroke("var(--primary)", 5))
            .marker(store, new IconView(Icon.STORE).addClass("pin"))
            .marker(home, new IconView(Icon.HOME).addClass("pin"))
            .marker(truck::get, new IconView(Icon.TRUCK)
                .addClass("pin", "truck"))
            .fit(route)
            .grow());
    }
}
