public class Coffees extends Screen {
    public Coffees() {
        title("{Coffees|Cafés}");
        add(new ScrollView(new Column(
            card("{Mountain|Montaña}", "{Notes of cacao and orange|Notas de cacao y naranja}", "$8", "mountain", Icon.SUN),
            card("{Midnight|Medianoche}", "{Dark roast, for espresso|Tueste oscuro, para espresso}", "$9", "midnight", Icon.MOON),
            card("{Harvest|Cosecha}", "{Soft, for the whole day|Suave, para todo el día}", "$7", "harvest", Icon.HEART)
        ).addClass("page")));
    }

    private Component card(String name, String about, String price, String color, Icon icon) {
        return new Column(
            new Column(new IconView(icon).addClass("drawing")).addClass("cover", color),
            new Row(
                new Column(new Text(name).addClass("name"), new Text(about).addClass("about")).addClass("texts").grow(),
                new Text(price).addClass("price")
            ).addClass("info")
        ).addClass("card").onTap(() -> toast(name));
    }
}
