package tienda;

import roboj.ui.App;
import roboj.ui.AppLayout;
import roboj.ui.Icon;
import roboj.ui.Screen;

public class Tienda extends App {
    @Override
    public Screen start() {
        return new MainLayout();
    }

    static class MainLayout extends AppLayout {
        MainLayout() {
            title("Mi tienda");
            item("Productos", Icon.BOX, ProductsScreen::new, Store::lowStock);
            item("Pedidos", Icon.CART, OrdersScreen::new);
            item("Ajustes", Icon.SETTINGS, SettingsScreen::new);
        }
    }
}
