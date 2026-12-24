package shop;

import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.signal;

import java.util.List;
import roboj.device.Photo;
import roboj.device.Storage;
import roboj.signal.Computed;
import roboj.signal.Signal;
import roboj.ui.*;

public class ProductsScreen extends Screen {
    private final Signal<String> search = signal("");
    private final Computed<List<Product>> visible = computed(() -> Store.products.stream()
        .filter(p -> p.name().toLowerCase().contains(search.get().strip().toLowerCase()))
        .toList());

    public ProductsScreen() {
        title("Products");
        add(
            new Row(
                new TextField("Search").bind(search).grow(),
                new Button(Icon.PLUS, () -> navigate(new EditScreen(null))).addClass("square").label("Add product")
            ).addClass("top"),
            new ListView<>(visible, Product::id, this::row).addClass("list")
        );
    }

    private Component row(Product p) {
        return new Row(
            thumbnail(p),
            new Column(
                new Text(p.name()).addClass("name"),
                new Text(stockText(p.stock())).addClass(p.stock() < 5 ? "low" : "muted")
            ).grow(),
            new Button(Icon.MINUS, () -> Store.save(p.withStock(p.stock() - 1))).addClass("step").enabled(p.stock() > 0).label("Remove one"),
            new Button(Icon.PLUS, () -> Store.save(p.withStock(p.stock() + 1))).addClass("step").label("Add one")
        ).addClass("card").onTap(() -> navigate(new EditScreen(p)));
    }

    private static Component thumbnail(Product p) {
        byte[] photo = Storage.read(p.photoKey());
        if (photo != null) return new Image(() -> new Photo(photo), "").addClass("thumb");
        if (p.isSample()) return new Image("product-" + p.id() + ".png", "").addClass("thumb");
        return new Row(new IconView(Icon.IMAGE).addClass("no-photo-icon")).addClass("thumb").addClass("no-photo");
    }

    private static String stockText(Integer stock) {
        return switch (stock) {
            case 0 -> "Out of stock";
            case Integer n when n < 5 -> n + " left";
            case Integer n -> n + " in stock";
        };
    }
}
