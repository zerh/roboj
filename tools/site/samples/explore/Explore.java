public class Explore extends Screen {
    private final List<String> kinds = List.of("{All|Todo}", "{Beach|Playa}", "{Mountain|Montaña}", "{City|Ciudad}", "{Camping|Acampar}");
    private final Signal<String> kind = signal(kinds.get(0));

    public Explore() {
        title("{Explore|Explorar}");
        actions(new Button(Icon.SEARCH, () -> {}).label("{Search|Buscar}"), new Button(Icon.HEART, () -> {}).label("{Saved|Guardados}"));
        add(new ScrollView(
            new ScrollRow(kinds.stream().map(this::filter).toArray(Component[]::new)).addClass("filters"),
            new ScrollRow(
                place("{Quiet cove|Cala tranquila}", "$80", "sea", Icon.SUN),
                place("{Cabin in the pines|Cabaña en el pinar}", "$65", "forest", Icon.HOME),
                place("{Old town loft|Loft en el casco viejo}", "$95", "brick", Icon.STORE)
            ).snap().addClass("places"),
            new Text("{Pull down to see what is new|Tira hacia abajo para ver lo nuevo}").addClass("hint")
        ).onRefresh(this::load));
    }

    /** {A real app asks its server here, and runs done when it answers|Una app de verdad le pregunta aquí a su servidor, y llama a done cuando responde} */
    private void load(Runnable done) {
        Tasks.run(() -> { Thread.sleep(1500); return 0; }, x -> done.run(), error -> done.run());
    }

    private Component filter(String name) {
        return new Text(name).addClass("filter").addClass("on", () -> kind.get().equals(name)).onTap(() -> kind.set(name));
    }

    private Component place(String name, String price, String color, Icon icon) {
        return new Column(
            new Stack(new Column(new IconView(icon).addClass("drawing")).addClass("photo", color))
                .over(new Text(price).addClass("price"), Place.BOTTOM_LEFT)
                .over(new Button(Icon.HEART, () -> toast(name)).label("{Save|Guardar}").addClass("save"), Place.TOP_RIGHT),
            new Text(name).addClass("name")
        ).addClass("place");
    }
}
