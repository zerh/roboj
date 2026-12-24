public class SignUp extends Screen {
    private final Signal<String> email = signal("");
    private final Signal<String> size = signal(null);
    private final Signal<LocalDate> date = signal(null);
    private final Signal<Boolean> terms = signal(false);

    public SignUp() {
        title("{Your order|Tu pedido}");
        add(new ScrollView(
            new TextField("{Email|Correo}").keyboard(Keyboard.EMAIL).bind(email),
            new Select<>("{Size|Talla}", List.of("S", "M", "L")).bind(size),
            new DatePicker("{Delivery|Entrega}").bind(date),
            new TextArea("{Notes|Notas}"),
            new Checkbox("{I accept the terms|Acepto los términos}").bind(terms),
            new Button("{Send|Enviar}", this::send).enabled(() -> terms.get() && email.get().contains("@"))
        ));
    }

    private void send() {
        toast("{Order sent|Pedido enviado}");
        back();
    }
}
