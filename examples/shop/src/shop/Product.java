package shop;

/** A row of the product table. The id is 0 until it is saved. */
public record Product(long id, String name, String category, int stock, String notes) {
    /** The three sample products bring their image in res/. */
    boolean isSample() {
        return id >= 1 && id <= 3;
    }
}
