package tienda;

import roboj.device.Photo;
import roboj.testing.AppTester;

class ProductsTest {
    private final AppTester app = new AppTester(new Tienda());

    void createsAProductWithPhoto() {
        app.phone.nextPhoto = new Photo(new byte[] {40, 30});
        app.tap("Agregar producto");
        app.tap("Agregar foto");
        app.tap("Tomar foto");
        assert app.shows("Foto del producto");
        app.tap("Nombre");
        app.type("Arroz");
        app.tap("Categoría");
        app.tap("Despensa");
        app.tap("Guardar");
        assert app.shows("Arroz") : app.texts();
    }

    void explainsADeniedPermission() {
        app.phone.denied.add("camera");
        app.tap("Agregar producto");
        app.tap("Agregar foto");
        app.tap("Tomar foto");
        assert app.phone.settingsOpened == 0;
        assert app.texts().size() > 2 : app.texts();
    }
}
