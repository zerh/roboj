public class Groceries extends Screen {
    record Item(long id, String name, boolean done) {
        String encode() { return id + "\t" + done + "\t" + name; }

        static Item decode(String line) {
            String[] p = line.split("\t", 3);
            return new Item(Long.parseLong(p[0]), p[2], Boolean.parseBoolean(p[1]));
        }
    }

    private final Signal<String> name = signal("");
    private final ListSignal<Item> items = Storage.list("items", Item::encode, Item::decode);

    public Groceries() {
        title("{Groceries|Compras}");
        add(
            new Row(
                new TextField("{What do you need?|¿Qué hace falta?}").bind(name).onSubmit(this::save).grow(),
                new Button("{Add|Agregar}", this::save).enabled(() -> !name.get().isBlank())
            ).addClass("form"),
            new Text("{Nothing yet. Add the first one.|Nada todavía. Agrega lo primero.}").addClass("empty")
                .visible(() -> items.get().isEmpty()),
            new ListView<>(items, Item::id, this::row)
        );
    }

    private Component row(Item item) {
        Row row = new Row(
            new IconView(item.done() ? Icon.CHECK : Icon.CART),
            new Text(item.name()).grow(),
            new Button(Icon.TRASH, () -> items.remove(item)).addClass("trash").label("{Remove|Quitar}")
        );
        if (item.done()) row.addClass("done");
        return row.addClass("card").onTap(() ->
            items.replace(item, new Item(item.id(), item.name(), !item.done())));
    }

    private void save() {
        if (name.get().isBlank()) return;
        items.add(new Item(System.currentTimeMillis(), name.get(), false));
        name.set("");
    }
}
