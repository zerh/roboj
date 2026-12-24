public class Groceries extends Screen {
    public Groceries() {
        title("{Groceries|Compras}");
        add(
            new Row(
                new TextField("{What do you need?|¿Qué hace falta?}").grow(),
                new Button("{Add|Agregar}", () -> toast("{Not yet|Todavía no}"))
            ).addClass("form")
        );
    }
}
