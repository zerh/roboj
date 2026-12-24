public class Gallery extends Screen {
    private final Signal<String> name = signal("");
    private final Signal<Boolean> gift = signal(true);
    private final Signal<Boolean> alerts = signal(true);

    public Gallery() {
        title("{Components|Componentes}");
        add(new Column(
            new Row(new Button("{Save|Guardar}", () -> {}), new Button("{Cancel|Cancelar}", () -> {}).addClass("secondary"),
                new Button("{Delete|Borrar}", () -> {}).addClass("danger")),
            new TextField("{Name|Nombre}").bind(name),
            new Select<>("{Size|Talla}", List.of("S", "M", "L")),
            new DatePicker("{Date|Fecha}"),
            new Checkbox("{Gift wrap|Envolver para regalo}").bind(gift),
            new Switch("{Notifications|Notificaciones}").bind(alerts),
            new ProgressBar(() -> 0.6),
            new Divider(),
            new Row(new IconView(Icon.HOME), new IconView(Icon.HEART), new IconView(Icon.CAMERA), new IconView(Icon.TRUCK), new Spinner())
        ).addClass("page"));
    }
}
