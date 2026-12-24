public class Shop extends AppLayout {
    public Shop() {
        title("{My shop|Mi tienda}");
        addTabs(
            new Tab("{Products|Productos}", Icon.BOX, Products::new),
            new Tab("{Orders|Pedidos}", Icon.CART, Orders::new),
            new Tab("{Settings|Ajustes}", Icon.SETTINGS, Settings::new)
        );
    }
}

class Products extends Screen {
    private final ListSignal<String> products = listSignal(
        "{Ground coffee|Café molido}", "{Passion fruit juice|Jugo de chinola}", "{Soap|Jabón}", "{White rice|Arroz selecto}");

    Products() {
        title("{Products|Productos}");
        add(new ListView<>(products, name -> name, name ->
            new Row(
                new Text(name).grow(),
                new IconView(Icon.FORWARD)
            ).addClass("card")));
    }
}
