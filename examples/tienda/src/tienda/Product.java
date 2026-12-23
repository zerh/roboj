package tienda;

/** Un producto. Su foto, si tiene, se guarda aparte con {@link #photoKey()}. */
public record Product(int id, String name, String category, int stock, String notes) {
    Product withStock(int n) {
        return new Product(id, name, category, Math.max(0, n), notes);
    }

    /** Los tres productos de ejemplo traen su imagen en res/. */
    boolean isSample() {
        return id <= 3;
    }

    String photoKey() {
        return "foto-" + id;
    }

    String encode() {
        return String.join("\t", "" + id, name, category, "" + stock, notes);
    }

    static Product decode(String line) {
        String[] p = line.split("\t", -1);
        return new Product(Integer.parseInt(p[0]), p[1], p[2], Integer.parseInt(p[3]), p[4]);
    }
}
