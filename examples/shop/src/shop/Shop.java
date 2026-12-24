package shop;

import roboj.ui.App;
import roboj.ui.AppLayout;
import roboj.ui.Icon;
import roboj.ui.Screen;
import roboj.ui.Tab;

public class Shop extends App {
    @Override
    public Screen start() {
        return new MainLayout();
    }

    static class MainLayout extends AppLayout {
        MainLayout() {
            title("My shop");
            addTabs(
                new Tab("Products", Icon.BOX, ProductsScreen::new).badge(Store::lowStock),
                new Tab("Orders", Icon.CART, OrdersScreen::new),
                new Tab("Settings", Icon.SETTINGS, SettingsScreen::new)
            );
        }
    }
}
