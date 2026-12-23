package tienda;

import java.util.List;
import roboj.device.Storage;
import roboj.signal.ListSignal;

/** Datos de la tienda. Se guardan solos. */
final class Store {
    private Store() {}

    static final List<String> CATEGORIES = List.of("Bebidas", "Despensa", "Limpieza");
    static final ListSignal<Product> products = Storage.list("productos", Product::encode, Product::decode);

    static {
        if (products.peek().isEmpty()) {
            products.set(List.of(
                new Product(1, "Café molido", "Despensa", 12, ""),
                new Product(2, "Jugo de chinola", "Bebidas", 3, "Pedir los martes"),
                new Product(3, "Jabón", "Limpieza", 0, "")));
        }
    }

    static int lowStock() {
        return (int) products.stream().filter(p -> p.stock() < 5).count();
    }

    static int nextId() {
        return products.peek().stream().mapToInt(Product::id).max().orElse(0) + 1;
    }

    static void save(Product p) {
        products.peek().stream().filter(old -> old.id() == p.id()).findFirst()
            .ifPresentOrElse(old -> products.replace(old, p), () -> products.add(p));
    }
}
