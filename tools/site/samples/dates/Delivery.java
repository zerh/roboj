public class Delivery extends Screen {
    private final Signal<LocalDate> date = signal(null);

    public Delivery() {
        title("{Delivery|Entrega}");
        add(
            new DatePicker("{Delivery date|Fecha de entrega}").bind(date),
            new Button(Icon.BELL, "{Remind me|Recordarme}", () ->
                Notifications.after(Duration.ofHours(2), "{My shop|Mi tienda}", "{Pack the order|Prepara el pedido}"))
                .enabled(() -> date.get() != null)
        );
    }
}
