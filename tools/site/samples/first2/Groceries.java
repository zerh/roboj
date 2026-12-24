public class Groceries extends Screen {
    record Item(long id, String name) {}

    private final Signal<String> name = signal("");
    private final ListSignal<Item> items = listSignal(
        new Item(1, "{Coffee|Café}"), new Item(2, "{Bread|Pan}"));

    public Groceries() {
        title("{Groceries|Compras}");
        add(
            new Row(
                new TextField("{What do you need?|¿Qué hace falta?}").bind(name).grow(),
                new Button("{Add|Agregar}", this::save).enabled(() -> !name.get().isBlank())
            ).addClass("form"),
            new ListView<>(items, Item::id, item ->
                new Text(item.name()).addClass("card"))
        );
    }

    private void save() {
        items.add(new Item(System.currentTimeMillis(), name.get()));
        name.set("");
    }
}
