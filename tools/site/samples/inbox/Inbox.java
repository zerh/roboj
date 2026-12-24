public class Inbox extends Screen {
    record Chat(String name, String last, String time, int unread, String color) {}

    private final ListSignal<Chat> chats = listSignal(
        new Chat("Laura Peña", "{See you at eight, then|Entonces nos vemos a las ocho}", "9:41", 2, "teal"),
        new Chat("Marcos", "{I sent you the photos of the house|Te mandé las fotos de la casa}", "9:12", 0, "orange"),
        new Chat("{Family|Familia}", "{Mom: who is bringing the cake?|Mamá: ¿quién lleva el bizcocho?}", "8:30", 5, "violet"),
        new Chat("{Workshop|Taller}", "{Your car is ready|Su carro está listo}", "{Yesterday|Ayer}", 0, "slate"));

    public Inbox() {
        title("{Messages|Mensajes}");
        add(new ListView<>(chats, Chat::name, this::row)
            .onSwipeLeft(Icon.TRASH, "{Delete|Borrar}", this::delete)
            .onSwipeRight(Icon.SAVE, "{Archive|Archivar}", chats::remove));
    }

    private void delete(Chat c) {
        int at = chats.get().indexOf(c);
        chats.remove(c);
        toast("{Chat deleted|Chat borrado}", "{Undo|Deshacer}", () -> chats.add(at, c));
    }

    private Component row(Chat c) {
        Text badge = new Text("" + c.unread()).addClass("badge").visible(() -> c.unread() > 0);
        return new Column(
            new Row(
                new Column(new Text(c.name().substring(0, 1)).addClass("letter")).addClass("avatar", c.color()),
                new Column(new Text(c.name()).addClass("name"), new Text(c.last()).maxLines(1).addClass("last")).addClass("texts").grow(),
                new Column(new Text(c.time()).addClass("time"), badge).addClass("side")
            ).addClass("chat").onTap(() -> toast(c.name())),
            new Divider().addClass("line"));
    }
}
