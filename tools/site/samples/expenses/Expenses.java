public class Expenses extends Screen {
    record Total(String category, int amount) {}

    private static final Database db = Database.open("expenses")
        .version(1, "CREATE TABLE expense (id INTEGER PRIMARY KEY, category TEXT, amount INTEGER)");

    private final Signal<String> category = signal("");
    private final Signal<String> amount = signal("");
    private final Computed<List<Total>> totals = db.live(Total.class, """
        SELECT category, sum(amount) AS amount
        FROM expense
        GROUP BY category
        ORDER BY sum(amount) DESC
        """);

    public Expenses() {
        title("{Expenses|Gastos}");
        add(
            new Row(
                new TextField("{Category|Categoría}").bind(category).grow(),
                new TextField("$").keyboard(Keyboard.NUMBER).bind(amount).addClass("amount"),
                new Button(Icon.PLUS, this::save).addClass("plus").label("{Add|Agregar}")
            ).addClass("form"),
            new ListView<>(totals, Total::category, t -> new Row(
                new Text(t.category()).grow(),
                new Text("$" + t.amount()).addClass("total")
            ).addClass("card"))
        );
    }

    private void save() {
        db.run("INSERT INTO expense (category, amount) VALUES (?, ?)",
            category.get(), Integer.parseInt(amount.get()));
        category.set("");
        amount.set("");
    }
}
