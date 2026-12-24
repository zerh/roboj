public class Notes extends Screen {
    private final ListSignal<String> notes = listSignal(
        "{Call the bank|Llamar al banco}", "{Ideas for the trip|Ideas para el viaje}", "{Buy paint|Comprar pintura}",
        "{Read chapter 4|Leer el capítulo 4}", "{Fix the bicycle|Arreglar la bicicleta}", "{Dinner on Friday|Cena del viernes}");

    public Notes() {
        title("{Notes|Notas}");
        add(new Row(round(Icon.STAR), round(Icon.CLOCK), round(Icon.TAG), round(Icon.TRASH)).addClass("tools"),
            new Stack(new ListView<>(notes, n -> n, n -> new Text(n).addClass("note")))
                .over(new Button(Icon.PLUS, this::create).label("{New note|Nueva nota}").addClass("floating"), Place.BOTTOM_RIGHT)
                .grow());
    }

    private void create() {
        notes.add(0, "{Note|Nota} " + (notes.get().size() + 1));
    }

    private Button round(Icon icon) {
        return new Button(icon, () -> {}).addClass("round");
    }
}
