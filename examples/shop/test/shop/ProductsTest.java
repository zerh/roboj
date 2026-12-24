package shop;

import roboj.device.Photo;
import roboj.testing.AppTester;

class ProductsTest {
    private final AppTester app = new AppTester(new Shop());

    void createsAProductWithPhoto() {
        app.phone.nextPhoto = new Photo(new byte[] {40, 30});
        app.tap("Add product");
        app.tap("Add photo");
        app.tap("Take photo");
        assert app.shows("Product photo");
        app.tap("Name");
        app.type("Rice");
        app.tap("Category");
        app.tap("Pantry");
        app.tap("Save");
        assert app.shows("Rice") : app.texts();
    }

    void explainsADeniedPermission() {
        app.phone.denied.add("camera");
        app.tap("Add product");
        app.tap("Add photo");
        app.tap("Take photo");
        assert app.phone.settingsOpened == 0;
        assert app.texts().size() > 2 : app.texts();
    }
}
