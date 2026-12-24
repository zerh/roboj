public class Plans extends Screen {
    private final Signal<String> chosen = signal("Pro");

    public Plans() {
        title("{Choose your plan|Elige tu plan}");
        add(new Column(
            plan("{Basic|Básico}", "$0", "{One store, up to 50 products|Una tienda, hasta 50 productos}", false),
            plan("Pro", "$12", "{Three stores and reports|Tres tiendas y reportes}", true),
            plan("{Company|Empresa}", "$40", "{No limits, with support|Sin límites, con soporte}", false),
            new Button(() -> "{Continue with|Seguir con} " + chosen.get(), () -> {}).addClass("go")
        ).addClass("page"));
    }

    private Component plan(String name, String price, String about, boolean popular) {
        return new Row(
            new Column(
                new Row(new Text(name).addClass("name"), new Text("{Popular|Popular}").addClass("popular").visible(() -> popular)),
                new Text(about).addClass("about")
            ).addClass("texts").grow(),
            new Column(new Text(price).addClass("price"), new Text("{a month|al mes}").addClass("about")).addClass("cost")
        ).addClass("plan").addClass("chosen", () -> chosen.get().equals(name)).onTap(() -> chosen.set(name));
    }
}
