package shop;

import java.util.List;
import roboj.data.Database;
import roboj.data.Files;
import roboj.device.Photo;
import roboj.signal.Computed;

/** The shop's data: the products in a database, and their photos in files. */
final class Store {
    private Store() {}

    static final List<String> CATEGORIES = List.of("Drinks", "Pantry", "Cleaning");

    private static final Database db = Database.open("shop")
        .version(1, """
            CREATE TABLE product (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                stock INTEGER NOT NULL,
                notes TEXT NOT NULL
            );
            INSERT INTO product VALUES
                (1, 'Ground coffee', 'Pantry', 12, ''),
                (2, 'Passion fruit juice', 'Drinks', 3, 'Order on Tuesdays'),
                (3, 'Soap', 'Cleaning', 0, '');
            """);

    /** All of them. It updates itself. */
    static final Computed<List<Product>> products = db.live(Product.class, "SELECT * FROM product ORDER BY id");

    static int lowStock() {
        return (int) products.get().stream().filter(p -> p.stock() < 5).count();
    }

    /** Saves a product. Without an id, it is a new one. */
    static void save(Product p, Photo photo) {
        db.transaction(() -> {
            long id = p.id();
            if (id == 0) {
                id = db.insert("INSERT INTO product (name, category, stock, notes) VALUES (?, ?, ?, ?)", p.name(), p.category(), p.stock(), p.notes());
            } else {
                db.run("UPDATE product SET name = ?, category = ?, stock = ?, notes = ? WHERE id = ?", p.name(), p.category(), p.stock(), p.notes(), id);
            }
            if (photo != null) Files.write(photoOf(id), photo.data());
        });
    }

    static void stock(Product p, int change) {
        db.run("UPDATE product SET stock = max(0, stock + ?) WHERE id = ?", change, p.id());
    }

    static void delete(Product p) {
        db.run("DELETE FROM product WHERE id = ?", p.id());
        Files.delete(photoOf(p.id()));
    }

    static void clear() {
        db.run("DELETE FROM product");
        Files.delete("photos");
    }

    /** Null if it has none. */
    static Photo photo(Product p) {
        byte[] data = Files.read(photoOf(p.id()));
        return data == null ? null : new Photo(data);
    }

    private static String photoOf(long id) {
        return "photos/" + id + ".jpg";
    }
}
