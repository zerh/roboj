package shop;

import roboj.ui.App;
import roboj.ui.AppLayout;
import roboj.ui.Icon;
import roboj.ui.Screen;

public class Shop extends App {
    @Override
    public Screen start() {
        return new MainLayout();
    }

    static class MainLayout extends AppLayout {
        MainLayout() {
            title("My shop");
            item("Products", Icon.BOX, ProductsScreen::new, Store::lowStock);
            item("Orders", Icon.CART, OrdersScreen::new);
            item("Settings", Icon.SETTINGS, SettingsScreen::new);
        }
    }
}
