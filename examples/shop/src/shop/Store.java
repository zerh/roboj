package shop;

import java.util.List;
import roboj.device.Storage;
import roboj.signal.ListSignal;

/** The shop's data. It saves itself. */
final class Store {
    private Store() {}

    static final List<String> CATEGORIES = List.of("Drinks", "Pantry", "Cleaning");
    static final ListSignal<Product> products = Storage.list("products", Product::encode, Product::decode);

    static {
        if (products.peek().isEmpty()) {
            products.set(List.of(
                new Product(1, "Ground coffee", "Pantry", 12, ""),
                new Product(2, "Passion fruit juice", "Drinks", 3, "Order on Tuesdays"),
                new Product(3, "Soap", "Cleaning", 0, "")));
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
