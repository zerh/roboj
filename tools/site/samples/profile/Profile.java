public class Profile extends Screen {
    private final Signal<Boolean> following = signal(false);

    public Profile() {
        add(new Column().addClass("cover"),
            new Column(
                new Column(new Text("AR").addClass("initials")).addClass("photo"),
                new Text("Ana Reyes").addClass("name"),
                new Text("{Photographer in Santiago|Fotógrafa en Santiago}").addClass("about"),
                new Row(number("128", "{Photos|Fotos}"), number("4.2k", "{Followers|Seguidores}"), number("310", "{Following|Siguiendo}")).addClass("numbers"),
                new Row(
                    new Button("{Follow|Seguir}", () -> following.update(f -> !f)).addClass("follow").addClass("secondary", following::get).grow(),
                    new Button(Icon.MAIL, () -> {}).label("{Write to Ana|Escribirle a Ana}").addClass("secondary", "square"))
            ).addClass("sheet"));
    }

    private Component number(String value, String what) {
        return new Column(new Text(value).addClass("value"), new Text(what).addClass("what")).addClass("number").grow();
    }
}
