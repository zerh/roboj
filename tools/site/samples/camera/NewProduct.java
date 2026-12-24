public class NewProduct extends Screen {
    private final Signal<Photo> photo = signal(null);
    private final Signal<String> name = signal("{Latte|Café con leche}");
    private final Signal<String> category = signal("{Drinks|Bebidas}");

    public NewProduct() {
        title("{New product|Nuevo producto}");
        add(
            new Image(photo, "{Product photo|Foto del producto}").visible(() -> photo.get() != null),
            new Button(Icon.CAMERA, "{Take photo|Tomar foto}", () -> Camera.takePhoto(photo::set))
                .addClass("secondary"),
            new TextField("{Name|Nombre}").bind(name),
            new Select<>("{Category|Categoría}", List.of("{Drinks|Bebidas}", "{Food|Comida}")).bind(category),
            new Button("{Save|Guardar}", this::back).enabled(() -> photo.get() != null)
        );
    }
}
