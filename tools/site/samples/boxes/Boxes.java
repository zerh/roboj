public class Boxes extends Screen {
    public Boxes() {
        title("{Boxes|Cajas}");
        add(new Column(
            new Text("Row"),
            new Row(box("A"), box("B"), box("C")),

            new Text("{Row, B grows|Row, B crece}"),
            new Row(box("A"), box("B").grow(), box("C")),

            new Text("{Row, space between|Row, espacio entre medio}"),
            new Row(box("A"), box("B"), box("C")).style("justify-content: space-between"),

            new Text("Column"),
            new Column(box("A"), box("B"))
        ).addClass("page"));
    }

    private static Text box(String name) {
        return new Text(name).addClass("box");
    }
}
