public class Contacts extends Screen {
    private final Signal<List<String>> people = signal(null);

    public Contacts() {
        title("{Contacts|Contactos}");
        add(new Dynamic(() -> people.get() == null
            ? new Column(skeleton(), skeleton(), skeleton())
            : new ListView<>(people, name -> name, Text::new)).addClass("page"));
    }

    private static Component skeleton() {
        return new Row(
            new Column().addClass("bone").addClass("face"),
            new Column(new Column().addClass("bone").addClass("line"), new Column().addClass("bone").addClass("short"))
        );
    }
}
