package shop;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import java.util.List;
import java.util.Map;

/** Only for CI: a library on the phone itself. */
final class JsonCheck {
    private JsonCheck() {}

    enum Kind { FRUIT, @SerializedName("veg") VEGETABLE }

    record Size(int w, double h) {}

    record Item(int id, String name, double price, boolean sale, Kind kind, List<Size> sizes, Map<String, Integer> stock, String missing) {}

    static void run() {
        try {
            Gson gson = new Gson();
            String text = "[{\"id\":7,\"name\":\"Café ñ\",\"price\":4.5,\"sale\":true,\"kind\":\"veg\",\"sizes\":[{\"w\":1,\"h\":2.5}],\"stock\":{\"a\":3}}]";
            List<Item> all = gson.fromJson(text, new TypeToken<List<Item>>() {}.getType());
            if (!all.equals(List.of(new Item(7, "Café ñ", 4.5, true, Kind.VEGETABLE, List.of(new Size(1, 2.5)), Map.of("a", 3), null)))) throw new AssertionError(all);
            // Each phone writes the fields in its own order.
            String written = gson.toJson(all);
            if (written.length() != text.length() || !gson.fromJson(written, new TypeToken<List<Item>>() {}.getType()).equals(all)) throw new AssertionError(written);
            System.out.println("LIBRARY OK " + all.get(0));
        } catch (Throwable e) {
            System.out.println("LIBRARY FAILED " + e);
            e.printStackTrace();
        }
    }
}
