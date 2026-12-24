public class Chat extends Screen {
    record Message(int id, String text, boolean mine) {}

    private final Signal<String> draft = signal("");
    private final ListSignal<Message> messages = listSignal(
        new Message(1, "{Hi! Is the blue bicycle still for sale?|¡Hola! ¿Todavía vendes la bicicleta azul?}", false),
        new Message(2, "{Yes, it is|Sí, todavía}", true),
        new Message(3, "{I can show it to you today after five, if that works for you|Te la puedo enseñar hoy después de las cinco, si te viene bien}", true),
        new Message(4, "{Perfect, see you there|Perfecto, nos vemos ahí}", false));

    public Chat() {
        title("Marcos");
        add(new ListView<>(messages, Message::id, this::bubble).grow(),
            new Row(
                new TextField("{Message|Mensaje}").bind(draft).addClass("write").grow(),
                new Button(Icon.UP, this::send).label("{Send|Enviar}").addClass("send").enabled(() -> !draft.get().isBlank())
            ).addClass("bottom"));
    }

    private Component bubble(Message m) {
        return new Row(new Text(m.text()).addClass("bubble", m.mine() ? "mine" : "theirs")).addClass(m.mine() ? "right" : "left");
    }

    private void send() {
        messages.add(new Message(messages.get().size() + 1, draft.get(), true));
        draft.set("");
    }
}
